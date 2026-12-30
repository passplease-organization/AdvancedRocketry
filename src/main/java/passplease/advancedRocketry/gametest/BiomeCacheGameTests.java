package passplease.advancedRocketry.gametest;

import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class BiomeCacheGameTests {
    private static final ResourceKey<Biome> MEADOW = BiomeGameTestSupport.MEADOW;

    private static BiomeGameTestSupport.ControllableBiome installMeadow(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.ControllableBiome meadow =
                new BiomeGameTestSupport.ControllableBiome(MEADOW);
        BiomeGameTestSupport.putCodeBiome(MEADOW, meadow);
        BiomeGameTestSupport.reload(helper, Map.of());
        return meadow;
    }

    private static BiomeGameTestSupport.TestPlanet planetWithMeadow(GameTestHelper helper) {
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        planet.setBiomeLists(Set.of(MEADOW), Set.of());
        planet.invalidations = 0;
        return planet;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void repeatedQueriesReuseCachedBiomeMap(GameTestHelper helper) {
        BiomeGameTestSupport.ControllableBiome meadow = installMeadow(helper);
        BiomeGameTestSupport.TestPlanet planet = planetWithMeadow(helper);
        Map<ResourceKey<Biome>, Integer> first = planet.getBiomes();
        Map<ResourceKey<Biome>, Integer> second = planet.getBiomes();
        helper.assertTrue(first == second, "repeated queries should return the same cached map");
        helper.assertTrue(meadow.weightCalls == 1,
                "weight should be read once, got " + meadow.weightCalls);
        helper.assertTrue(first.get(MEADOW) != null && first.get(MEADOW) == 30,
                "meadow should have weight 30, got " + first);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void manualRefreshRecomputesWeights(GameTestHelper helper) {
        BiomeGameTestSupport.ControllableBiome meadow = installMeadow(helper);
        BiomeGameTestSupport.TestPlanet planet = planetWithMeadow(helper);
        helper.assertTrue(planet.getBiomes().get(MEADOW) == 30, "initial weight should be 30");
        meadow.weight = 45;
        planet.refreshBiomes();
        helper.assertTrue(planet.invalidations == 1,
                "refresh should invoke hook once, got " + planet.invalidations);
        helper.assertTrue(meadow.weightCalls == 1,
                "refresh should not recompute weights eagerly, got " + meadow.weightCalls);
        Map<ResourceKey<Biome>, Integer> refreshed = planet.getBiomes();
        helper.assertTrue(refreshed.get(MEADOW) != null && refreshed.get(MEADOW) == 45,
                "next query should use weight 45, got " + refreshed);
        helper.assertTrue(meadow.weightCalls == 2,
                "weights should be read twice after refresh, got " + meadow.weightCalls);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void samePressureTierChangeUpdatesCachedWeight(GameTestHelper helper) {
        BiomeGameTestSupport.ControllableBiome meadow = installMeadow(helper);
        meadow.weightFunction = planetView -> planetView.getAtmosphereDensity();
        BiomeGameTestSupport.TestPlanet planet = planetWithMeadow(helper);
        planet.setAtmosphereDensityDirect(100);
        planet.invalidations = 0;
        helper.assertTrue(planet.getBiomes().get(MEADOW) == 100,
                "weight should mirror initial density 100");
        ISmallCelestialBody view = planet;
        view.setAtmosphereDensity(101);
        helper.assertTrue(!planet.isTerraformed(),
                "density 100 to 101 stays in same pressure tier");
        helper.assertTrue(planet.getBiomes().get(MEADOW) == 101,
                "cached weight should update to density 101, got " + planet.getBiomes());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void temperatureChangeInvalidatesBiomeCache(GameTestHelper helper) {
        BiomeGameTestSupport.ControllableBiome meadow = installMeadow(helper);
        meadow.suitableOverride = null;
        BiomeGameTestSupport.TestPlanet planet = planetWithMeadow(helper);
        planet.setAtmosphereDensityDirect(100);
        planet.invalidations = 0;
        helper.assertTrue(planet.getBiomes().containsKey(MEADOW),
                "meadow should be suitable at 286 K");
        planet.averageTemperature = 200;
        Map<ResourceKey<Biome>, Integer> next = planet.getBiomes();
        helper.assertTrue(next.size() == 1 && next.containsKey(Biomes.THE_VOID)
                        && next.get(Biomes.THE_VOID) == 1,
                "200 K should exclude meadow and use void, got " + next);
        helper.assertTrue(planet.invalidations == 1,
                "temperature change should invalidate cache once, got " + planet.invalidations);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformRestrictionDoesNotHideBiome(GameTestHelper helper) {
        BiomeGameTestSupport.ControllableBiome meadow = installMeadow(helper);
        meadow.suitableOverride = true;
        meadow.terraformInto = false;
        BiomeGameTestSupport.TestPlanet planet = planetWithMeadow(helper);
        planet.setAtmosphereDensityDirect(100);
        planet.invalidations = 0;
        ISmallCelestialBody view = planet;
        view.setAtmosphereDensity(201);
        helper.assertTrue(planet.isTerraformed(), "crossing pressure tier should mark terraformed");
        helper.assertTrue(!meadow.canTerraformInto(planet), "terraform into should be false");
        Map<ResourceKey<Biome>, Integer> selected = planet.getBiomes();
        helper.assertTrue(selected.size() == 1 && selected.get(MEADOW) != null
                        && selected.get(MEADOW) == 30,
                "natural generation should still include meadow, got " + selected);
        helper.succeed();
    }
}
