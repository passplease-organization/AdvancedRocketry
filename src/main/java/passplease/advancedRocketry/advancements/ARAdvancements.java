package passplease.advancedRocketry.advancements;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.PlayerTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.stations.SpaceStation;

public final class ARAdvancements {
    private static final DeferredRegister<CriterionTrigger<?>> TYPES =
            DeferredRegister.create(Registries.TRIGGER_TYPE, Constants.MODID);
    private static final Supplier<PlayerTrigger> LAND = TYPES.register("moonlanding", PlayerTrigger::new);
    private static final Supplier<PlayerTrigger> FIRST_LAND = TYPES.register("onesmallstep", PlayerTrigger::new);
    private static final Supplier<PlayerTrigger> BEER = TYPES.register("beer", PlayerTrigger::new);
    private static final Supplier<PlayerTrigger> APOLLO = TYPES.register("wenttothemoon", PlayerTrigger::new);
    private static final Supplier<PlayerTrigger> WARP = TYPES.register("givingitallshesgot", PlayerTrigger::new);
    private static final Supplier<PlayerTrigger> FIRST_WARP = TYPES.register("flightofpheonix", PlayerTrigger::new);

    private static final net.minecraft.core.BlockPos APOLLO_SITE = new net.minecraft.core.BlockPos(2347, 80, 67);

    private ARAdvancements() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener(ARAdvancements::interact);
        NeoForge.EVENT_BUS.addListener(ARAdvancements::visit);
    }

    private static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItemStack().is(BlockRegister.SEAT.get().asItem())
                && event.getLevel().getBlockState(event.getPos()).is(Blocks.TNT)) BEER.get().trigger(player);
    }

    private static boolean onMoon(ServerLevel level) {
        return DimensionManager.getPlanet(level).filter(p -> DimensionManager.LUNA.equals(p.getId())).isPresent();
    }

    private static void visit(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0
                && player.blockPosition().distSqr(APOLLO_SITE) < 512 && onMoon(player.serverLevel()))
            APOLLO.get().trigger(player);
    }

    public static void land(ServerLevel level, List<Entity> passengers) {
        if (!onMoon(level)) return;
        var crew = passengers.stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).toList();
        award(level, crew, FirstFlights.Event.MOON, LAND, FIRST_LAND);
    }

    public static void warp(ServerLevel level, SpaceStation station) {
        var crew = level.players().stream().filter(player ->
                SpaceStation.at(level, player.blockPosition()).orElse(null) == station).toList();
        award(level, crew, FirstFlights.Event.WARP, WARP, FIRST_WARP);
    }

    private static void award(ServerLevel level, List<ServerPlayer> crew, FirstFlights.Event event,
                              Supplier<PlayerTrigger> normal, Supplier<PlayerTrigger> challenge) {
        if (crew.isEmpty()) return;
        boolean first = FirstFlights.claim(level, event);
        for (var player : crew) {
            normal.get().trigger(player);
            if (first) challenge.get().trigger(player);
        }
    }
}
