package passplease.advancedRocketry.gametest;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.world.biome.BiomeGenSpace;
import passplease.advancedRocketry.world.biome.BiomeRegister;
import passplease.advancedRocketry.world.biome.BuiltinPlanetBiome;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class BuiltinBiomeRegistrationGameTests {
    private static final List<ResourceKey<Biome>> BUILTINS = List.of(
            BiomeRegister.MOON, BiomeRegister.MOON_DARK, BiomeRegister.ALIEN_FOREST,
            BiomeRegister.HOT_DRY_ROCK, BiomeRegister.STORMLAND, BiomeRegister.CRYSTAL_CHASMS,
            BiomeRegister.DEEP_SWAMP, BiomeRegister.MARSH, BiomeRegister.OCEAN_SPIRES,
            BiomeRegister.VOLCANIC, BiomeRegister.VOLCANIC_BARREN, BiomeRegister.SPACE);

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void builtinBiomesExistInRegistry(GameTestHelper helper) {
        Registry<Biome> registry = BiomeGameTestSupport.registry(helper);
        for (ResourceKey<Biome> key : BUILTINS) {
            helper.assertTrue(registry.containsKey(key), "missing built-in biome " + key.location());
            helper.assertTrue(registry.getHolder(key).isPresent(),
                    "built-in biome should be bound " + key.location());
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void builtinKeysResolveToCodeAdapters(GameTestHelper helper) {
        for (ResourceKey<Biome> key : BUILTINS) {
            PlanetBiome details = BiomeRegister.getDetails(key);
            helper.assertTrue(details instanceof BuiltinPlanetBiome,
                    key.location() + " should have a code adapter, got " + details);
            helper.assertTrue(details.getBiome().equals(key),
                    "adapter key should match query key " + key.location());
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceAdapterCannotBeReplacedByData(GameTestHelper helper) {
        BiomeGameTestSupport.preserveState(helper);
        PlanetBiome original = BiomeRegister.getDetails(BiomeRegister.SPACE);
        helper.assertTrue(original instanceof BiomeGenSpace,
                "space should use BiomeGenSpace, got " + original);
        JsonObject json = new JsonObject();
        json.addProperty("weight", 55);
        BiomeGameTestSupport.reload(helper, Map.of(BiomeRegister.SPACE.location(), json));
        PlanetBiome after = BiomeRegister.getDetails(BiomeRegister.SPACE);
        helper.assertTrue(after == original, "data file must not replace the space adapter");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceForbidsTerraforming(GameTestHelper helper) {
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        PlanetBiome space = BiomeRegister.getDetails(BiomeRegister.SPACE);
        helper.assertTrue(space != null && !space.canTerraformInto(planet),
                "space must reject terraform into");
        helper.assertTrue(!space.canTerraformFrom(planet),
                "space must not terraform into other biomes");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void vacuumPlanetChoosesOnlyLunarBiomes(GameTestHelper helper) {
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        planet.setAtmosphereDensityDirect(0);
        Map<ResourceKey<Biome>, Integer> selected = planet.getBiomes();
        helper.assertTrue(selected.size() == 2
                        && selected.containsKey(BiomeRegister.MOON)
                        && selected.containsKey(BiomeRegister.MOON_DARK)
                        && selected.get(BiomeRegister.MOON) == 30
                        && selected.get(BiomeRegister.MOON_DARK) == 30,
                "vacuum planet should select only lunar biomes with weight 30, got " + selected);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void oceanSpiresParticipatesInOceanTag(GameTestHelper helper) {
        Registry<Biome> registry = BiomeGameTestSupport.registry(helper);
        Holder<Biome> holder = registry.getHolderOrThrow(BiomeRegister.OCEAN_SPIRES);
        helper.assertTrue(holder.is(BiomeRegister.OCEAN),
                "oceanspires should be in minecraft:is_ocean tag");
        PlanetBiome details = BiomeRegister.getDetails(BiomeRegister.OCEAN_SPIRES);
        helper.assertTrue(details != null && details.isOcean(),
                "oceanspires adapter should report ocean");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stormlandRequiresPressureAboveTwoHundred(GameTestHelper helper) {
        BiomeGameTestSupport.TestPlanet planet = BiomeGameTestSupport.planet();
        PlanetBiome stormland = BiomeRegister.getDetails(BiomeRegister.STORMLAND);
        planet.setAtmosphereDensityDirect(200);
        helper.assertTrue(!stormland.isSuitable(planet),
                "stormland should reject density 200");
        planet.setAtmosphereDensityDirect(201);
        helper.assertTrue(stormland.isSuitable(planet),
                "stormland should accept density 201 at 286 K");
        helper.succeed();
    }
}
