package passplease.advancedRocketry.gametest;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetChunkGenerator;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetGenerationGameTests {
    private static final BlockPos RIVER_SAMPLE = new BlockPos(-1024, 80, -940);

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void riversAppearWhenEnabled(GameTestHelper helper) {
        assertRiverSample(helper, requiredLevel(helper, PLANET_SEED_A), Biomes.RIVER);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 200)
    public static void riversStayLandWhenDisabled(GameTestHelper helper) {
        assertRiverSample(helper, requiredLevel(helper, PLANET_RIVER_OFF), Biomes.PLAINS);
    }

    private static void assertRiverSample(GameTestHelper helper, ServerLevel level, ResourceKey<Biome> expected) {
        var future = PlanetWorldGameTestSupport.load(level, RIVER_SAMPLE.getX() >> 4,
                RIVER_SAMPLE.getZ() >> 4, ChunkStatus.FULL);
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "river sample chunk still loading");
            future.join();
            var biome = level.getBiome(RIVER_SAMPLE);
            helper.assertTrue(biome.is(expected), "expected " + expected.location() + " at " + RIVER_SAMPLE
                    + " in " + level.dimension().location() + ", got " + biome);
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void mismatchedRandomDimensionRejected(GameTestHelper helper) {
        var planetId = DimensionManager.SOL.withPrefix("generated/").withSuffix("/planet_0");
        ServerLevel generated = helper.getLevel().getServer().getLevel(
                ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, planetId));
        helper.assertTrue(generated != null, "missing generated planet world");
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, generated);
        Planet planet = DimensionManager.get(helper.getLevel().getServer()).getPlanet(planetId).orElseThrow();
        var error = expectThrows(IllegalArgumentException.class, () -> PlanetWorldGameTestSupport.bind(
                generator, PlanetDimension.existing(PLANET_SEED_A, planet)));
        helper.assertTrue(String.valueOf(error.getMessage()).contains("Mismatched random dimension"),
                "wrong mismatch error: " + error.getMessage());
        helper.assertTrue(generator.generation() == planet.getGeneration().orElseThrow(),
                "correct binding was lost after rejection");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void biomeSamplingStaysInsidePlanetTable(GameTestHelper helper) {
        ServerLevel first = requiredLevel(helper, PLANET_BIOMES_A);
        ServerLevel second = requiredLevel(helper, PLANET_BIOMES_B);
        Set<ResourceKey<Biome>> allowedA = Set.of(Biomes.PLAINS, Biomes.FOREST);
        Set<ResourceKey<Biome>> allowedB = Set.of(Biomes.DESERT, Biomes.SAVANNA);
        var sourceA = first.getChunkSource().getGenerator().getBiomeSource();
        var sourceB = second.getChunkSource().getGenerator().getBiomeSource();
        var samplerA = first.getChunkSource().randomState().sampler();
        var samplerB = second.getChunkSource().randomState().sampler();
        for (int x = -48; x <= 48; x += 8) {
            for (int z = -48; z <= 48; z += 8) {
                var biomeA = sourceA.getNoiseBiome(QuartPos.fromBlock(x), 0, QuartPos.fromBlock(z), samplerA);
                var biomeB = sourceB.getNoiseBiome(QuartPos.fromBlock(x), 0, QuartPos.fromBlock(z), samplerB);
                helper.assertTrue(biomeA.unwrapKey().filter(allowedA::contains).isPresent(),
                        "planet A sampled foreign biome " + biomeA);
                helper.assertTrue(biomeB.unwrapKey().filter(allowedB::contains).isPresent(),
                        "planet B sampled foreign biome " + biomeB);
            }
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void lunarGeneratorKeepsBoundSnapshot(GameTestHelper helper) {
        ServerLevel luna = PlanetWorldGameTestSupport.luna(helper);
        Planet planet = DimensionManager.get(luna.getServer()).getPlanet(DimensionManager.LUNA).orElseThrow();
        PlanetChunkGenerator generator = PlanetWorldGameTestSupport.generator(helper, luna);
        helper.assertTrue(planet.getGeneration().isPresent()
                        && generator.generation() == planet.getGeneration().orElseThrow(),
                "luna generator snapshot is not the planet generation instance");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void overworldKeepsVanillaGenerator(GameTestHelper helper) {
        var manager = DimensionManager.get(helper.getLevel().getServer());
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        ChunkGenerator generator = helper.getLevel().getChunkSource().getGenerator();
        helper.assertTrue(earth.getGeneration().isEmpty(), "earth should not own a planet generation snapshot");
        // GameTestServer always builds its overworld from the vanilla flat preset.
        var expected = helper.getLevel().getServer() instanceof GameTestServer
                ? FlatLevelSource.class : NoiseBasedChunkGenerator.class;
        helper.assertTrue(expected.isInstance(generator),
                "expected " + expected.getName() + " for overworld, got " + generator.getClass().getName());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatedSurfaceOwnership(GameTestHelper helper) {
        var manager = DimensionManager.get(helper.getLevel().getServer());
        int surfaces = 0;
        int giants = 0;
        for (Planet planet : manager.getPlanets()) {
            if (!planet.getId().getPath().startsWith("generated/")) continue;
            if (planet.isGasGiant()) {
                giants++;
                helper.assertTrue(planet.getGeneration().isEmpty(), planet.getId() + " giant has generation");
            } else {
                surfaces++;
                helper.assertTrue(planet.getGeneration().isPresent(), planet.getId() + " missing generation");
            }
        }
        helper.assertTrue(surfaces == 73 && giants == 2, "generated surface " + surfaces + " giants " + giants);
        var seen = new HashSet<passplease.advancedRocketry.dimension.PlanetGeneration>();
        for (Planet planet : manager.getPlanets())
            planet.getGeneration().ifPresent(settings -> helper.assertTrue(seen.add(settings),
                    "shared generation snapshot " + planet.getId()));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hotPlanetStartsWithLavaOceans(GameTestHelper helper) {
        Planet hot = isolated(helper, "hot_ocean", 451, 100);
        Planet warm = isolated(helper, "warm_ocean", 450, 100);
        var hotGen = PlanetWorldGameTestSupport.initial(hot, 1);
        var warmGen = PlanetWorldGameTestSupport.initial(warm, 1);
        helper.assertTrue(hotGen.ocean().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("lava"))
                && hotGen.volcanoes(), "451 K should use lava and volcanoes");
        helper.assertTrue(warmGen.ocean().equals(net.minecraft.resources.ResourceLocation.withDefaultNamespace("water"))
                && !warmGen.volcanoes(), "450 K should use water and no volcanoes");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void craterPressureBoundary(GameTestHelper helper) {
        helper.assertTrue(PlanetWorldGameTestSupport.initial(isolated(helper, "crater_75", 286, 75), 2).craters(),
                "pressure 75 should allow craters");
        helper.assertTrue(!PlanetWorldGameTestSupport.initial(isolated(helper, "crater_76", 286, 76), 2).craters(),
                "pressure 76 should disable craters");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void geodePressureBoundary(GameTestHelper helper) {
        helper.assertTrue(!PlanetWorldGameTestSupport.initial(isolated(helper, "geode_125", 286, 125), 3).geodes(),
                "pressure 125 should disable geodes");
        helper.assertTrue(PlanetWorldGameTestSupport.initial(isolated(helper, "geode_126", 286, 126), 3).geodes(),
                "pressure 126 should allow geodes");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 40)
    public static void generationSnapshotIgnoresRuntimePressure(GameTestHelper helper) {
        var manager = DimensionManager.get(helper.getLevel().getServer());
        Planet planet = manager.getPlanets().stream()
                .filter(p -> p.getId().getPath().startsWith("generated/") && p.hasSurface())
                .findFirst().orElseThrow();
        var snapshot = planet.getGeneration().orElseThrow();
        var biomes = snapshot.biomes();
        int original = planet.getAtmosphereDensity();
        GameTestSupport.onFinish(helper, () -> planet.setAtmosphereDensity(original));
        planet.setAtmosphereDensity(original == 0 ? 100 : 0);
        planet.getBiomes();
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(planet.getGeneration().orElseThrow() == snapshot
                            && planet.getGeneration().orElseThrow().biomes().equals(biomes),
                    "runtime pressure changed the generation snapshot");
            helper.succeed();
        });
    }

    private static Planet isolated(GameTestHelper helper, String path, int temperature, int pressure) {
        Planet planet = new Planet(testId(path));
        planet.averageTemperature = temperature;
        planet.setAtmosphereDensityDirect(pressure);
        planet.getBiomes();
        return planet;
    }
}
