package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.world.biome.BiomeRegister;

/** Shared fixtures for live planet, station, and powered multiblock GameTests. */
final class PlanetMachineGameTestSupport {
    static final ResourceKey<Level> PLANET_MACHINE = DimensionGameTestSupport.key("planet_machine");
    static final ResourceLocation MACHINE_PLANET = DimensionGameTestSupport.testId("machine_world");
    private static final AtomicInteger NEXT_SPOT = new AtomicInteger(1);

    private PlanetMachineGameTestSupport() {}

    static Planet machinePlanet(MinecraftServer server) {
        DimensionManager manager = DimensionManager.get(server);
        Planet existing = manager.getPlanet(PLANET_MACHINE).orElse(null);
        if (existing != null) return existing;
        Planet planet = new Planet(MACHINE_PLANET, "Machine Test Planet");
        planet.setInitiallyKnown(false);
        planet.setAtmosphereDensityDirect(100);
        planet.averageTemperature = 286;
        planet.orbitalDist = 100;
        planet.orbitTheta = 0;
        planet.setBiomeLists(Set.of(BiomeRegister.ALIEN_FOREST, BiomeRegister.OCEAN_SPIRES), Set.of());
        manager.register(PlanetDimension.existing(PLANET_MACHINE, planet));
        return planet;
    }

    static Planet resetPlanet(MinecraftServer server) {
        Planet planet = machinePlanet(server);
        for (BlockPos pos : List.copyOf(planet.getBeacons())) planet.removeBeaconLocation(pos);
        planet.setAtmosphereDensityDirect(100);
        planet.setBiomeLists(Set.of(BiomeRegister.ALIEN_FOREST, BiomeRegister.OCEAN_SPIRES), Set.of());
        return planet;
    }

    static ServerLevel machineLevel(GameTestHelper helper) {
        ServerLevel level = DimensionGameTestSupport.requiredLevel(helper, PLANET_MACHINE);
        Planet planet = machinePlanet(helper.getLevel().getServer());
        PlanetWorldGameTestSupport.bind(PlanetWorldGameTestSupport.generator(helper, level),
                PlanetDimension.existing(PLANET_MACHINE, planet));
        return level;
    }

    static ServerLevel spaceLevel(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        SpaceGameTestSupport.ensureServerSpace(server, DimensionGameTestSupport.SPACE_A);
        return DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_A);
    }

    static ItemStack dataUnit(Research type, int amount) {
        ItemStack stack = new ItemStack(passplease.advancedRocketry.item.ItemRegister.DATA_UNIT.get());
        if (!passplease.advancedRocketry.item.ItemRegister.DATA_UNIT.get().setData(stack, type, amount))
            throw new IllegalStateException("could not write " + amount + " " + type + " to data unit");
        return stack;
    }

    static ItemStack asteroidChip(long seed, ResourceLocation type, int maxData) {
        var item = passplease.advancedRocketry.item.ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(item);
        item.setUUID(stack, seed);
        item.setType(stack, type.toString());
        item.setMaxData(stack, maxData);
        return stack;
    }

    static BlockPos nextSpot(ServerLevel level) {
        int index = NEXT_SPOT.getAndIncrement();
        int y = level.dimension().equals(DimensionManager.SPACE_STATION) ? 120 : 160;
        return new BlockPos(2048 + (index % 32) * 48, y, 2048 + (index / 32) * 48);
    }

    static SpaceStation station(MinecraftServer server, int id, IOrbitable body) {
        return stationIn(server, DimensionGameTestSupport.SPACE_A, id, body);
    }

    static SpaceStation stationIn(MinecraftServer server, ResourceKey<Level> key, int id, IOrbitable body) {
        DimensionManager manager = DimensionManager.get(server);
        if (key.equals(DimensionGameTestSupport.SPACE_A)) SpaceGameTestSupport.ensureServerSpace(server, key);
        var layout = manager.getSpaceDimension(key).orElseThrow(
                () -> new IllegalStateException("space dimension is not registered: " + key.location())).layout();
        BlockPos center = layout.center(id, 128);
        SpaceStation station = new SpaceStation(id, key, body, center);
        manager.register(station);
        return station;
    }

    // Unregistered station IDs stay reserved until the next server startup.
    static int retryStationId(DimensionManager manager, int first) {
        var stations = manager.getStationManager();
        int id = first;
        while (stations.isPendingCleanup(DimensionGameTestSupport.SPACE_A, id)
                || stations.getSpaceObject(DimensionGameTestSupport.SPACE_A, id).isPresent()) id += 1000;
        return id;
    }

    static BlockPos stationControllerPos(int id) {
        return SpaceGameTestSupport.center(id).atY(110);
    }

    static BlockPos stationSpot(MinecraftServer server, ResourceKey<Level> key, int id, int y) {
        var layout = DimensionManager.get(server).getSpaceDimension(key).orElseThrow(
                () -> new IllegalStateException("space dimension is not registered: " + key.location())).layout();
        return layout.center(id, y);
    }

    static PoweredSatellite attachSatellite(DimensionManager manager, Planet planet, ResourceLocation type,
                                            long requestedId, int generation, int capacity, int dataCapacity,
                                            @Nullable UUID owner) {
        PoweredSatellite satellite = (PoweredSatellite) (requestedId < 0
                ? manager.createSatellite(type)
                : manager.restoreSatellite(type, requestedId).orElseThrow());
        satellite.configure(generation, capacity, dataCapacity);
        if (owner != null) satellite.launchedBy(owner);
        planet.addSatellite(satellite);
        return satellite;
    }

    static void removeSatellites(Planet planet, long... ids) {
        for (long id : ids) planet.removeSatellite(id);
    }

    static Planet unboundPlanet(DimensionManager manager, String path, @Nullable StellarBody star) {
        return unboundPlanet(manager, path, star, false);
    }

    static Planet unboundPlanet(DimensionManager manager, String path, @Nullable StellarBody star, boolean initiallyKnown) {
        Planet planet = new Planet(DimensionGameTestSupport.testId(path), path);
        planet.setInitiallyKnown(initiallyKnown);
        if (star != null) planet.setStar(star);
        manager.registerPlanet(planet);
        return planet;
    }

    static StellarBody star(DimensionManager manager, String path, boolean blackHole) {
        StellarBody star = new StellarBody(DimensionGameTestSupport.testId(path), path);
        star.setTemperature(100);
        star.setSize(1);
        star.setBlackHole(blackHole);
        manager.registerStar(star);
        return star;
    }

    static boolean hasBlockTag(String id) {
        TagKey<Block> tag = TagKey.create(Registries.BLOCK, ResourceLocation.parse(id));
        return BuiltInRegistries.BLOCK.getTagOrEmpty(tag).iterator().hasNext();
    }

    static void requireBlockTag(GameTestHelper helper, String id) {
        helper.assertTrue(hasBlockTag(id), "missing block tag " + id + " required by this multiblock test");
    }

    static MultiblockGameTestSupport.Placed placeInWorld(ServerLevel level, String structure, Direction facing,
                                                         MultiblockGameTestSupport.Chooser chooser) {
        return MultiblockGameTestSupport.placeLevel(level, nextSpot(level), facing, structure, chooser);
    }

    static MultiblockGameTestSupport.Placed placeInWorldAt(ServerLevel level, BlockPos controller, String structure,
                                                           Direction facing, MultiblockGameTestSupport.Chooser chooser) {
        return MultiblockGameTestSupport.placeLevel(level, controller, facing, structure, chooser);
    }

    static void clearInWorld(ServerLevel level, MultiblockGameTestSupport.Placed placed, String structure, Direction facing) {
        MultiblockGameTestSupport.clearLevel(level, placed, structure, facing);
    }

    static ServerPlayer playerAt(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0);
        return player;
    }

    static InteractionResult useBlock(ServerLevel level, BlockPos pos, ServerPlayer player) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
    }

    static void useBlock(GameTestHelper helper, ServerLevel level, BlockPos pos, ServerPlayer player) {
        InteractionResult result = useBlock(level, pos, player);
        helper.assertTrue(result.consumesAction(), "block interaction should be handled at " + pos);
    }

    static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            throw new IllegalStateException("could not give " + stack + " to test player");
        }
    }


    static <T extends BlockEntity> T blockEntity(ServerLevel level, BlockPos pos, Class<T> type) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (!type.isInstance(entity)) throw new AssertionError("expected " + type.getSimpleName() + " at " + pos
                + ", got " + entity);
        return type.cast(entity);
    }

    static BlockPos memberWithRole(Layout layout, ResourceLocation role) {
        for (var member : layout.members()) {
            if (member.option().role().filter(role::equals).isPresent()) return member.pos();
        }
        throw new IllegalStateException("no member with role " + role + " in " + layout.definition());
    }

    static List<BlockPos> membersWithRole(Layout layout, ResourceLocation role) {
        return layout.members().stream().filter(member -> member.option().role().filter(role::equals).isPresent())
                .map(MultiblockDefinitions.Member::pos).toList();
    }

    static BlockPos memberWithBlock(Layout layout, Block block) {
        for (var member : layout.members()) {
            if (member.option().block().map(id -> BuiltInRegistries.BLOCK.get(id) == block).orElse(false)) return member.pos();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> T replaceAndReload(ServerLevel level, BlockPos pos, T entity) {
        var registries = level.registryAccess();
        var saved = entity.saveWithFullMetadata(registries);
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        T loaded = (T) level.getBlockEntity(pos);
        if (loaded == null) throw new AssertionError("missing reloaded block entity at " + pos);
        loaded.loadWithComponents(saved, registries);
        return loaded;
    }

    static void invokeRunMachine(Object machine, ServerLevel level, int times) {
        try {
            Method method = machine.getClass().getDeclaredMethod("runMachine", ServerLevel.class);
            method.setAccessible(true);
            for (int i = 0; i < times; i++) method.invoke(machine, level);
        } catch (ReflectiveOperationException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("could not invoke runMachine", e);
        }
    }

    static void setField(Object target, Class<?> owner, String name, Object value) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not set " + name, e);
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T getField(Object target, Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not read " + name, e);
        }
    }

    static Object callMethod(Object target, Class<?> owner, String name, Class<?>[] types, Object... args) {
        try {
            Method method = owner.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(target, args);
        } catch (ReflectiveOperationException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("could not invoke " + name, e);
        }
    }

    static int callInt(Object target, Class<?> owner, String name, Class<?>[] types, Object... args) {
        return (Integer) callMethod(target, owner, name, types, args);
    }

    static long callLong(Object target, Class<?> owner, String name, Class<?>[] types, Object... args) {
        return (Long) callMethod(target, owner, name, types, args);
    }
}
