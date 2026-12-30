package passplease.advancedRocketry.integration.viewer;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.rocket.RocketFuels;
import passplease.advancedRocketry.rocket.StarChart;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.LaserDrillOres;

/** Server-only datapack rules and the subset of surfaces visible on the player's chart. */
public record GuideSync(CompoundTag data) implements CustomPacketPayload {
    private static final Type<GuideSync> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:guide"));
    private static final StreamCodec<RegistryFriendlyByteBuf, GuideSync> CODEC =
            ByteBufCodecs.COMPOUND_TAG.map(GuideSync::new, GuideSync::data).cast();
    private static final Set<ServerGamePacketListenerImpl> watching = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerPlayer, List<ResourceLocation>> visible = new WeakHashMap<>();
    static volatile CompoundTag current = new CompoundTag();
    static Runnable refreshJei = () -> {};
    static Runnable refreshEmi = () -> {};

    @Override public Type<GuideSync> type() { return TYPE; }

    private record Subscribe() implements CustomPacketPayload {
        static final Type<Subscribe> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:guide_subscribe"));
        @Override public Type<Subscribe> type() { return TYPE; }
    }

    public static void subscribe() {
        var mods = net.neoforged.fml.ModList.get();
        if (mods.isLoaded("emi") || mods.isLoaded("jei")) PacketDistributor.sendToServer(new Subscribe());
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Subscribe.TYPE, StreamCodec.unit(new Subscribe()), (packet, context) -> {
            if (context.player() instanceof ServerPlayer player) watching.add(player.connection);
        });
        registrar.playToClient(TYPE, CODEC, (packet, context) -> {
            if (current.equals(packet.data)) return;
            current = packet.data;
            refreshJei.run();
            refreshEmi.run();
        });
        NeoForge.EVENT_BUS.addListener(GuideSync::sync);
        NeoForge.EVENT_BUS.addListener(GuideSync::tick);
    }

    public static void clear() {
        current = new CompoundTag();
        refreshEmi = () -> {};
        refreshJei = () -> {};
    }

    private static void sync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) visible.clear();
        else visible.remove(event.getPlayer());
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !watching.contains(player.connection)
                || player.tickCount % 100 != 0 && visible.containsKey(player)) return;
        var manager = DimensionManager.get(player);
        var planets = manager.getPlanets().stream()
                .filter(p -> StarChart.visible(player.level(), player.blockPosition(), p)).toList();
        var ids = planets.stream().map(Planet::getId).sorted().toList();
        if (ids.equals(visible.put(player, ids))) return;

        var config = ARConfiguration.getCurrentConfig();
        var data = new CompoundTag();
        data.putBoolean("wood", config.allowSawmillVanillaWood);
        data.putFloat("gravity", config.crystalliserMaximumGravity);
        data.putInt("warp", config.fuelPointsPerDilithium);
        data.putInt("default", config.defaultItemTimeBlackHole);
        data.putInt("power", Math.max(0, (int) (500f * config.blackHolePowerMultiplier)));
        var burn = new CompoundTag();
        config.blackHoleGeneratorBlocks.forEach((stack, ticks) ->
                burn.putInt(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), ticks));
        data.put("burn", burn);
        var fuels = new CompoundTag();
        for (var rule : RocketFuels.rules())
            fuels.putDouble(rule.kind().name() + "/" + rule.fluid(), rule.multiplier());
        data.put("fuels", fuels);
        var gases = new CompoundTag();
        var ores = new CompoundTag();
        for (Planet planet : planets) {
            String id = planet.getId().toString();
            var info = new CompoundTag();
            info.putString("name", planet.getName());
            var outputs = new CompoundTag();
            info.put("outputs", outputs);
            if (planet.isGasGiant()) {
                for (var fluid : config.harvestableGases(planet.getHarvestableGasses()))
                    outputs.putBoolean(BuiltInRegistries.FLUID.getKey(fluid).toString(), true);
                gases.put(id, info);
            } else if (config.enableLaserDrill) {
                manager.getDimension(planet).flatMap(d -> d.getLevel(player.getServer())).ifPresent(surface -> {
                    if (config.laserBlackListDims.contains(surface.dimension().location())) return;
                    LaserDrillOres.weights(surface).forEach((block, chance) ->
                            outputs.putDouble(BuiltInRegistries.BLOCK.getKey(block).toString(), chance));
                    ores.put(id, info);
                });
            }
        }
        data.put("gases", gases);
        data.put("ores", ores);
        PacketDistributor.sendToPlayer(player, new GuideSync(data));
    }
}
