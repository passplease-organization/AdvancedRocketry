package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.SpaceObjectDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.stations.SpaceLayout;
import passplease.advancedRocketry.tile.TileSolarPanel;
import passplease.advancedRocketry.tile.multiblock.energy.TileSolarArray;

/** Shared fixtures for space dimensions, space objects, atmosphere overrides, and solar tests. */
final class SpaceGameTestSupport {
    static final SpaceLayout LAYOUT = new SpaceLayout(1024);
    static final int TEST_Y = 128;
    private static final Object LOCK = new Object();
    private static final BlockPos SOLAR_OUT_1 = new BlockPos(-1, 0, 0);
    private static final BlockPos SOLAR_OUT_2 = new BlockPos(1, 0, 0);
    private static final List<BlockPos> SOLAR_OFFSETS = solarOffsets();

    private SpaceGameTestSupport() {}

    static BlockPos center(int id) {
        return LAYOUT.center(id, TEST_Y);
    }

    static void registerTestType(DimensionManager manager) {
        var stations = manager.getStationManager();
        if (!stations.isTypeRegistered(TestSpaceObject.class))
            stations.registerType(DimensionGameTestSupport.testId("test_space_object"), TestSpaceObject.class,
                    (id, level, planet, spawn) -> new TestSpaceObject(id, level, planet, spawn, AtmosphereType.VACUUM, 0));
    }

    static void ensureServerSpace(MinecraftServer server, ResourceKey<Level> key) {
        synchronized (LOCK) {
            DimensionManager manager = DimensionManager.get(server);
            registerTestType(manager);
            if (manager.getSpaceDimension(key).isEmpty()) {
                manager.register(SpaceObjectDimension.existing(key, LAYOUT));
            }
        }
    }

    static void registerSpaceObject(MinecraftServer server, ISpaceObject object) {
        synchronized (LOCK) {
            ensureServerSpace(server, object.getLevelKey());
            DimensionManager manager = DimensionManager.get(server);
            var body = object.getOrbitingBody();
            var existing = manager.getBody(body.getId()).orElse(null);
            if (existing == null) manager.registerBody(body);
            else if (existing != body)
                throw new IllegalStateException("unexpected existing body " + body.getId());
            manager.register(object);
        }
    }

    /** Shared planet bound to the dedicated solar surface dimension; its day follows that world. */
    static Planet solarPlanet(MinecraftServer server) {
        synchronized (LOCK) {
            DimensionManager manager = DimensionManager.get(server);
            Planet bound = manager.getPlanet(DimensionGameTestSupport.SOLAR_SURFACE).orElse(null);
            if (bound != null) return bound;
            StellarBody star = new StellarBody(DimensionGameTestSupport.testId("solar_star"), "Test Solar Star");
            star.setTemperature(100);
            Planet planet = new Planet(DimensionGameTestSupport.testId("solar_planet"), "Test Solar Planet");
            planet.setStar(star);
            planet.averageTemperature = 286;
            manager.register(PlanetDimension.existing(DimensionGameTestSupport.SOLAR_SURFACE, planet));
            return planet;
        }
    }

    static void loadChunkAt(ServerLevel level, BlockPos pos) {
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, true);
        }
    }

    static void setTimeAndSky(ServerLevel level, long time) {
        level.setDayTime(time);
        level.updateSkyBrightness();
    }

    static void setPlanetDay(ServerLevel surface, boolean day) {
        setTimeAndSky(surface, day ? 6000L : 18000L);
    }

    static TileSolarPanel placeSolarPanel(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, BlockRegister.SOLAR_GENERATOR.get().defaultBlockState(), Block.UPDATE_ALL);
        loadChunkAt(level, pos);
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof TileSolarPanel solar))
            throw new AssertionError("expected solar generator block entity at " + pos);
        return solar;
    }

    static void tickSolarPanel(ServerLevel level, BlockPos pos, TileSolarPanel solar) {
        TileSolarPanel.serverTick(level, pos, level.getBlockState(pos), solar);
    }

    private static List<BlockPos> solarOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        offsets.add(SOLAR_OUT_1);
        offsets.add(SOLAR_OUT_2);
        for (int z = -1; z >= -21; z--)
            for (int x = -1; x <= 1; x++) offsets.add(new BlockPos(x, 0, z));
        return List.copyOf(offsets);
    }

    static TileSolarArray placeSolarArray(ServerLevel level, BlockPos controller, Direction facing) {
        level.setBlock(controller, BlockRegister.SOLAR_ARRAY.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing), Block.UPDATE_ALL);
        for (BlockPos offset : SOLAR_OFFSETS) {
            Block block = offset.equals(SOLAR_OUT_1) || offset.equals(SOLAR_OUT_2)
                    ? BlockRegister.ENERGY_INPUT_PORT.get()
                    : BlockRegister.SOLAR_ARRAY_PANEL.get();
            BlockPos target = GameTestSupport.local(controller, facing,
                    offset.getX(), offset.getY(), offset.getZ());
            level.setBlock(target, block.defaultBlockState(), Block.UPDATE_ALL);
        }
        loadChunkAt(level, controller);
        BlockEntity entity = level.getBlockEntity(controller);
        if (!(entity instanceof TileSolarArray array))
            throw new AssertionError("expected solar array block entity at " + controller);
        if (MultiBlockController.construct(level, array) != MultiBlockController.Validation.VALID)
            throw new AssertionError("solar array should assemble at " + controller);
        if (!array.isEnabled()) array.toggleEnabled();
        return array;
    }

    /** Configurable space object for dimension selection, atmosphere, and solar direction tests. */
    static final class TestSpaceObject implements ISpaceObject {
        float gravity = 1f;
        private final int id;
        private final ResourceKey<Level> levelKey;
        private final IOrbitable body;
        private final BlockPos spawn;
        private final AtmosphereType.Holder atmosphere;
        private final double insolation;
        private final Set<Direction> allowedDirections;

        TestSpaceObject(int id, ResourceKey<Level> levelKey, IOrbitable body, BlockPos spawn,
                        AtmosphereType.Holder atmosphere, double insolation, Direction... allowedDirections) {
            this.id = id;
            this.levelKey = levelKey;
            this.body = body;
            this.spawn = spawn.immutable();
            this.atmosphere = atmosphere;
            this.insolation = insolation;
            this.allowedDirections = Set.of(allowedDirections);
        }

        @Override public int getId() { return id; }
        @Override public ResourceKey<Level> getLevelKey() { return levelKey; }
        @Override public IOrbitable getOrbitingBody() { return body; }
        @Override public BlockPos getSpawnLocation() { return spawn; }
        @Override public AtmosphereType.Holder getAtmosphere() { return atmosphere; }
        @Override public float getGravitationalMultiplier() { return gravity; }
        @Override public double getInsolationMultiplier() { return insolation; }

        @Override
        public boolean canReceiveSunlight(ServerLevel world, BlockPos pos, Direction direction) {
            if (direction.getAxis() != Direction.Axis.Y) return false;
            if (!levelKey.equals(world.dimension()) || !allowedDirections.contains(direction)) return false;
            return world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putInt("id", id);
            return tag;
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider registries, CompoundTag data) {}

        @Override
        public CompoundTag writeSyncData(HolderLookup.Provider registries) {
            return serializeNBT(registries);
        }

        @Override
        public void readSyncData(HolderLookup.Provider registries, CompoundTag data) {}
    }
}
