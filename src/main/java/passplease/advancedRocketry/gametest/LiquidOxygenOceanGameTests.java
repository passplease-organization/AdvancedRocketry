package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.dimension.PlanetGeneration;
import passplease.advancedRocketry.dimension.body.Planet;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LiquidOxygenOceanGameTests {
    private static final ResourceKey<Level> PLANET_LIQUID_OCEAN = key("planet_liquid_ocean");

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void liquidOxygenFluidAndBlockRegistered(GameTestHelper helper) {
        Fluid source = FluidsRegister.fluidLiquidOxygen;
        helper.assertTrue(source != null && source != FluidsRegister.fluidOxygen,
                "liquid oxygen source must exist and differ from gaseous oxygen");
        helper.assertTrue(source instanceof FlowingFluid, "liquid oxygen should be a flowing fluid");
        Fluid flowing = ((FlowingFluid) source).getFlowing();
        helper.assertTrue(flowing != null && flowing != source, "flowing liquid oxygen must be distinct");
        helper.assertTrue(BuiltInRegistries.FLUID.getKey(source).equals(
                        ResourceLocation.fromNamespaceAndPath(Constants.MODID, "liquid_oxygen")),
                "unexpected liquid oxygen id " + BuiltInRegistries.FLUID.getKey(source));
        helper.assertTrue(BuiltInRegistries.FLUID.getKey(flowing).equals(
                        ResourceLocation.fromNamespaceAndPath(Constants.MODID, "flowing_liquid_oxygen")),
                "unexpected flowing liquid oxygen id " + BuiltInRegistries.FLUID.getKey(flowing));

        ResourceLocation ocean = FluidsRegister.liquidOxygenOcean().orElseThrow();
        BlockState sourceState = source.defaultFluidState().createLegacyBlock();
        BlockState flowingState = flowing.defaultFluidState().createLegacyBlock();
        helper.assertTrue(!sourceState.isAir() && sourceState.getBlock() == BuiltInRegistries.BLOCK.get(ocean),
                "source should convert to the liquid oxygen ocean block");
        helper.assertTrue(!flowingState.isAir() && flowingState.getBlock() == BuiltInRegistries.BLOCK.get(ocean),
                "flowing source should convert to the liquid oxygen ocean block");
        helper.assertTrue(sourceState.getFluidState().isSource()
                        && BuiltInRegistries.FLUID.getKey(sourceState.getFluidState().getType())
                                .equals(BuiltInRegistries.FLUID.getKey(source)),
                "source fluid state should be a liquid oxygen source");
        helper.assertTrue(BuiltInRegistries.FLUID.getKey(sourceState.getFluidState().getType())
                        .equals(BuiltInRegistries.FLUID.getKey(source)),
                "source block should retain the liquid oxygen fluid type");
        var legacyKey = BuiltInRegistries.FLUID.getKey(flowingState.getFluidState().getType());
        helper.assertTrue(legacyKey.equals(BuiltInRegistries.FLUID.getKey(source))
                        || legacyKey.equals(BuiltInRegistries.FLUID.getKey(flowing)),
                "flowing legacy block should retain the liquid oxygen fluid type, got " + legacyKey);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void vacuumSeaLevelUsesLiquidOxygen(GameTestHelper helper) {
        Planet planet = coldVacuumPlanet(helper, "liquid_ocean_vacuum");
        ResourceLocation ocean = FluidsRegister.liquidOxygenOcean().orElseThrow();
        PlanetGeneration generation = initial(planet, new ScriptedRandom(0, 5, 5));
        helper.assertTrue(generation.ocean().equals(ocean),
                "vacuum ocean should be liquid oxygen, got " + generation.ocean());
        helper.assertTrue(generation.seaLevel() == 77, "sea level should be 72 + 5, got " + generation.seaLevel());
        PlanetGeneration restored = roundTrip(generation);
        helper.assertTrue(restored.equals(generation),
                "saved liquid oxygen generation should restore, got ocean=" + restored.ocean()
                        + " sea=" + restored.seaLevel());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void independentSeaLevelOverride(GameTestHelper helper) {
        Planet planet = coldVacuumPlanet(helper, "liquid_ocean_override");
        ResourceLocation ocean = FluidsRegister.liquidOxygenOcean().orElseThrow();
        PlanetGeneration generation = initial(planet, new ScriptedRandom(0, 5, 0, 7));
        helper.assertTrue(generation.ocean().equals(ocean),
                "oxygen ocean should remain when the independent sea roll hits");
        helper.assertTrue(generation.seaLevel() == 50, "sea level should be 43 + 7, got " + generation.seaLevel());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void atmosphereAboveVacuumPreventsOxygenOcean(GameTestHelper helper) {
        Planet planet = coldVacuumPlanet(helper, "liquid_ocean_pressure");
        planet.setAtmosphereDensityDirect(26);
        PlanetGeneration generation = initial(planet, new ScriptedRandom(0, 5, 5));
        helper.assertTrue(generation.ocean().equals(ResourceLocation.withDefaultNamespace("water")),
                "pressure 26 should not create a liquid oxygen ocean, got " + generation.ocean());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void lavaOceanTakesPriorityWhenHot(GameTestHelper helper) {
        Planet planet = coldVacuumPlanet(helper, "liquid_ocean_hot");
        planet.averageTemperature = 1000;
        PlanetGeneration generation = initial(planet, new ScriptedRandom(0, 5, 5));
        helper.assertTrue(generation.ocean().equals(ResourceLocation.withDefaultNamespace("lava")),
                "hot vacuum planet should keep lava ocean, got " + generation.ocean());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 80)
    public static void liquidOxygenFlowsAndKeepsBlock(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, SKY_PLAIN);
        GameTestSupport.keepChunkTicking(helper, level, 4, 4);
        level.getChunkSource().getChunk(4, 4, ChunkStatus.FULL, true);
        BlockPos center = new BlockPos(72, 151, 72);
        Map<BlockPos, BlockState> previous = new HashMap<>();
        for (int x = 68; x <= 76; x++)
            for (int z = 68; z <= 76; z++)
                for (int y = 150; y <= 152; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    previous.put(pos, level.getBlockState(pos));
                }
        GameTestSupport.onFinish(helper, () -> restore(level, previous));
        for (int x = 68; x <= 76; x++)
            for (int z = 68; z <= 76; z++)
                level.setBlock(new BlockPos(x, 150, z), Blocks.BASALT.defaultBlockState(), Block.UPDATE_ALL);
        Fluid fluid = FluidsRegister.fluidLiquidOxygen;
        BlockState sourceState = fluid.defaultFluidState().createLegacyBlock();
        helper.assertTrue(!sourceState.isAir() && !sourceState.getFluidState().isEmpty(),
                "liquid oxygen source state is missing");
        level.setBlock(center, sourceState, Block.UPDATE_ALL);
        ResourceLocation sourceKey = BuiltInRegistries.FLUID.getKey(fluid);
        helper.runAfterDelay(60, () -> {
            try {
                BlockState source = level.getBlockState(center);
                helper.assertTrue(source.getFluidState().isSource()
                                && fluidKey(source).equals(sourceKey),
                        "source should remain liquid oxygen, got " + fluidKey(source));
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    BlockPos pos = center.relative(direction);
                    BlockState flowing = level.getBlockState(pos);
                    helper.assertTrue(!flowing.getFluidState().isEmpty(),
                            "liquid oxygen did not flow to " + direction + " at " + pos);
                    ResourceLocation key = fluidKey(flowing);
                    helper.assertTrue(fluid.isSame(flowing.getFluidState().getType()),
                            "neighbor fluid is not liquid oxygen: " + key);
                    helper.assertTrue(flowing.getFluidState().createLegacyBlock().getBlock() == sourceState.getBlock(),
                            "flowing state should convert back to the liquid oxygen block, got "
                                    + flowing.getFluidState().createLegacyBlock().getBlock());
                }
                helper.succeed();
            } finally {
                restore(level, previous);
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void liquidOxygenOceanFillsBelowSeaLevel(GameTestHelper helper) {
        ServerLevel level = requiredLevel(helper, PLANET_LIQUID_OCEAN);
        var generator = PlanetWorldGameTestSupport.generator(helper, level);
        var random = level.getChunkSource().randomState();
        int targetX = 0;
        int targetZ = 0;
        boolean foundColumn = false;
        for (int radius = 64; radius <= 4096 && !foundColumn; radius += 64) {
            for (int x = -radius; x <= radius && !foundColumn; x += 64) {
                for (int z = -radius; z <= radius && !foundColumn; z += 64) {
                    int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    if (floor < 77) {
                        targetX = x;
                        targetZ = z;
                        foundColumn = true;
                    }
                }
            }
        }
        helper.assertTrue(foundColumn, "no seabed below Y=77 found in the liquid oxygen terrain height field");
        int chunkX = targetX >> 4;
        int chunkZ = targetZ >> 4;
        var future = PlanetWorldGameTestSupport.load(level, chunkX, chunkZ, ChunkStatus.NOISE);
        ResourceLocation oceanBlock = FluidsRegister.liquidOxygenOcean().orElseThrow();
        ResourceLocation oceanFluid = BuiltInRegistries.FLUID.getKey(FluidsRegister.fluidLiquidOxygen);
        int columnX = targetX;
        int columnZ = targetZ;
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "liquid oxygen ocean chunk still generating");
            ChunkAccess chunk = future.join();
            BlockState at76 = chunk.getBlockState(new BlockPos(columnX, 76, columnZ));
            BlockState at77 = chunk.getBlockState(new BlockPos(columnX, 77, columnZ));
            helper.assertTrue(at76.getBlock() == BuiltInRegistries.BLOCK.get(oceanBlock)
                            && at76.getFluidState().isSource()
                            && fluidKey(at76).equals(oceanFluid),
                    "Y=76 should be a liquid oxygen source, got " + at76);
            helper.assertTrue(!fluidKey(at77).equals(oceanFluid),
                    "Y=77 must not contain liquid oxygen, got " + at77);
        });
    }

    private static Planet coldVacuumPlanet(GameTestHelper helper, String path) {
        Planet planet = new Planet(testId(path), path);
        planet.setAtmosphereDensityDirect(0);
        planet.averageTemperature = 100;
        return planet;
    }

    private static PlanetGeneration initial(Planet planet, Random random) {
        try {
            var method = PlanetGeneration.class.getDeclaredMethod("initial", Planet.class, Random.class);
            method.setAccessible(true);
            return (PlanetGeneration) method.invoke(null, planet, random);
        } catch (ReflectiveOperationException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("cannot compute initial generation", e);
        }
    }

    private static PlanetGeneration roundTrip(PlanetGeneration generation) {
        try {
            var save = PlanetGeneration.class.getDeclaredMethod("save");
            save.setAccessible(true);
            CompoundTag tag = (CompoundTag) save.invoke(generation);
            var load = PlanetGeneration.class.getDeclaredMethod("load", CompoundTag.class);
            load.setAccessible(true);
            return (PlanetGeneration) load.invoke(null, tag.copy());
        } catch (ReflectiveOperationException e) {
            if (e.getCause() instanceof RuntimeException runtime) throw runtime;
            throw new IllegalStateException("cannot round-trip generation", e);
        }
    }

    private static ResourceLocation fluidKey(BlockState state) {
        return BuiltInRegistries.FLUID.getKey(state.getFluidState().getType());
    }

    private static void restore(ServerLevel level, Map<BlockPos, BlockState> previous) {
        previous.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL));
    }

    private static final class ScriptedRandom extends Random {
        private final int[] values;
        private int index;

        ScriptedRandom(int... values) {
            this.values = values;
        }

        @Override
        public int nextInt(int bound) {
            if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
            int value = values[index < values.length ? index++ : values.length - 1];
            if (value < 0 || value >= bound) throw new IllegalStateException("scripted int " + value + " for bound " + bound);
            return value;
        }

        @Override
        public long nextLong() {
            return 123456789L;
        }
    }
}
