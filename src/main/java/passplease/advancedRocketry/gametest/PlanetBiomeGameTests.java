package passplease.advancedRocketry.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.world.biome.BiomeRegister;
import passplease.advancedRocketry.world.biome.DataPlanetBiome;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetBiomeGameTests {
    private static final ResourceKey<Biome> MEADOW = BiomeGameTestSupport.MEADOW;

    private static JsonObject meadowJson() {
        return new JsonObject();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void biomeAdapterDefaultsToWeightThirty(GameTestHelper helper) {
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        PlanetBiome details = BiomeRegister.getDetails(MEADOW);
        helper.assertTrue(details != null, "test:meadow should have an adapted planet biome");
        helper.assertTrue(details instanceof DataPlanetBiome,
                "unconfigured biome should use default data adapter, got " + details);
        helper.assertTrue(details.getWeight(planet) == 30,
                "default weight should be 30, got " + details.getWeight(planet));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void codeRegisteredBiomeOverridesDataFile(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        PlanetBiome custom = new PlanetBiome(MEADOW, PlanetBiome.Temperature.NORMAL, 21,
                false, false, Set.of(), Set.of()) {};
        BiomeGameTestSupport.putCodeBiome(MEADOW, custom);
        JsonObject json = meadowJson();
        json.addProperty("weight", 55);
        BiomeGameTestSupport.reload(helper, Map.of(MEADOW.location(), json));
        PlanetBiome details = BiomeRegister.getDetails(MEADOW);
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        helper.assertTrue(details == custom, "code-registered biome should win over data file");
        helper.assertTrue(details.getWeight(planet) == 21,
                "code-registered weight should stay 21, got " + details.getWeight(planet));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void removingDataFileRestoresDefaultWeight(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        planet.setBiomeLists(Set.of(MEADOW), Set.of());
        JsonObject json = meadowJson();
        json.addProperty("weight", 55);
        BiomeGameTestSupport.reload(helper, Map.of(MEADOW.location(), json));
        Integer withFile = planet.getBiomes().get(MEADOW);
        helper.assertTrue(withFile != null && withFile == 55,
                "data file should set weight 55, got " + withFile);
        BiomeGameTestSupport.reload(helper, Map.of());
        Integer withoutFile = planet.getBiomes().get(MEADOW);
        helper.assertTrue(withoutFile != null && withoutFile == 30,
                "removing data file should restore weight 30, got " + withoutFile);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void declaredTemperatureOverridesColdTag(GameTestHelper helper) {
        BiomeGameTestSupport.Snapshot snapshot = BiomeGameTestSupport.preserveState(helper);
        snapshot.addToColdTag(MEADOW);
        helper.assertTrue(BiomeRegister.hasTag(MEADOW, BiomeRegister.COLD),
                "meadow should be present in the cold tag");
        helper.assertTrue(BiomeRegister.getDetails(MEADOW).getTemperature() == PlanetBiome.Temperature.COLD,
                "automatic temperature should fall back to the cold tag");
        JsonObject json = meadowJson();
        json.addProperty("temperature", "hot");
        BiomeGameTestSupport.reload(helper, Map.of(MEADOW.location(), json));
        helper.assertTrue(BiomeRegister.getDetails(MEADOW).getTemperature() == PlanetBiome.Temperature.HOT,
                "declared hot temperature should override the cold tag");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void automaticTemperatureFallsBackToTag(GameTestHelper helper) {
        BiomeGameTestSupport.Snapshot snapshot = BiomeGameTestSupport.preserveState(helper);
        snapshot.addToColdTag(MEADOW);
        BiomeGameTestSupport.reload(helper, Map.of());
        helper.assertTrue(BiomeRegister.getDetails(MEADOW).getTemperature() == PlanetBiome.Temperature.COLD,
                "AUTO temperature should read the cold tag");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetBlacklistTakesPriorityOverWhitelist(GameTestHelper helper) {
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        PlanetBiome details = BiomeRegister.getDetails(MEADOW);
        helper.assertTrue(details.isSuitable(planet), "meadow should be naturally suitable in setup");
        planet.setBiomeLists(Set.of(MEADOW), Set.of(MEADOW));
        Map<ResourceKey<Biome>, Integer> selected = planet.getBiomes();
        helper.assertTrue(selected.size() == 1 && selected.containsKey(Biomes.THE_VOID)
                        && selected.get(Biomes.THE_VOID) == 1,
                "blacklisted meadow should leave only the void fallback, got " + selected);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void biomeWhitelistCanRejectPlanet(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        planet.setBiomeLists(Set.of(MEADOW), Set.of());
        JsonObject json = meadowJson();
        JsonArray planets = new JsonArray();
        planets.add(BiomeGameTestSupport.MARS_ID.toString());
        json.add("planet_whitelist", planets);
        BiomeGameTestSupport.reload(helper, Map.of(MEADOW.location(), json));
        PlanetBiome details = BiomeRegister.getDetails(MEADOW);
        helper.assertTrue(!details.allowsPlanet(planet), "biome should reject test:earth");
        Map<ResourceKey<Biome>, Integer> selected = planet.getBiomes();
        helper.assertTrue(selected.size() == 1 && selected.containsKey(Biomes.THE_VOID)
                        && selected.get(Biomes.THE_VOID) == 1,
                "biome-side planet whitelist should fall back to void, got " + selected);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void mutualWhitelistStillRequiresSuitableClimate(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        planet.setBiomeLists(Set.of(MEADOW), Set.of());
        JsonObject json = meadowJson();
        json.addProperty("temperature", "hot");
        BiomeGameTestSupport.reload(helper, Map.of(MEADOW.location(), json));
        PlanetBiome details = BiomeRegister.getDetails(MEADOW);
        helper.assertTrue(details.allowsPlanet(planet), "biome-side list should allow test:earth");
        helper.assertTrue(!details.isSuitable(planet),
                "hot meadow should not suit a 286 K planet without ocean tag");
        Map<ResourceKey<Biome>, Integer> selected = planet.getBiomes();
        helper.assertTrue(selected.size() == 1 && selected.containsKey(Biomes.THE_VOID)
                        && selected.get(Biomes.THE_VOID) == 1,
                "unsuitable meadow should leave only void, got " + selected);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void highPressureCrossingRefreshesBiomeCache(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        planet.setBiomeLists(Set.of(MEADOW), Set.of());
        JsonObject json = meadowJson();
        json.addProperty("high_pressure", true);
        BiomeGameTestSupport.reload(helper, Map.of(MEADOW.location(), json));
        planet.setAtmosphereDensityDirect(200);
        Map<ResourceKey<Biome>, Integer> before = planet.getBiomes();
        helper.assertTrue(before.size() == 1 && before.containsKey(Biomes.THE_VOID),
                "density 200 should not allow high pressure meadow, got " + before);
        ISmallCelestialBody view = planet;
        view.setAtmosphereDensity(201);
        helper.assertTrue(planet.isTerraformed(), "crossing pressure tier should mark terraformed");
        Map<ResourceKey<Biome>, Integer> after = planet.getBiomes();
        helper.assertTrue(after.size() == 1 && after.get(MEADOW) != null && after.get(MEADOW) == 30,
                "density 201 should allow only meadow with weight 30, got " + after);
        helper.succeed();
    }
}
