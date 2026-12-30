package passplease.advancedRocketry.gametest;

import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.LaserDrillOres;
import passplease.advancedRocketry.world.biome.PlanetBiomeChanges;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetDimensionGameTests {
    private static final class RecordingBiome extends BiomeGameTestSupport.ControllableBiome {
        int exits;
        int enters;

        RecordingBiome(ResourceKey<Biome> key) {
            super(key);
        }

        @Override
        public void onExit(ISmallCelestialBody planet, ServerLevel level, BlockPos pos, PlanetBiome next) {
            exits++;
        }

        @Override
        public void onEnter(ISmallCelestialBody planet, ServerLevel level, BlockPos pos, PlanetBiome previous) {
            enters++;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetDimensionResolvesServerWorldByKey(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Planet planet = new Planet(DimensionGameTestSupport.testId("earth"), "Test Earth");
        PlanetDimension binding = PlanetDimension.existing(Level.OVERWORLD, planet);
        helper.assertTrue(binding.getLevel(server).orElse(null) == server.overworld(),
                "existing overworld binding should resolve to the server overworld instance");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetDimensionMissingKeyDoesNotCreateLevel(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ResourceKey<Level> missing = DimensionGameTestSupport.MISSING;
        helper.assertFalse(server.levelKeys().contains(missing),
                "test:missing must not be present before the query");
        Set<ResourceKey<Level>> before = Set.copyOf(server.levelKeys());
        PlanetDimension binding = PlanetDimension.existing(missing,
                new Planet(DimensionGameTestSupport.testId("missing_planet"), "Missing"));
        helper.assertTrue(binding.getLevel(server).isEmpty(),
                "unregistered dimension key must resolve to empty");
        helper.assertTrue(before.equals(server.levelKeys()),
                "querying an unregistered dimension must not create or load a world");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void asteroidGeneratorTypePreserved(GameTestHelper helper) {
        Planet planet = new Planet(DimensionGameTestSupport.testId("asteroid_planet"), "Asteroid");
        planet.setGenType(2);
        helper.assertTrue(planet.isAsteroid(), "generator type 2 should report asteroid");
        planet.setGenType(0);
        helper.assertFalse(planet.isAsteroid(), "generator type 0 should not report asteroid");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void crossDimensionBiomeChangeRejected(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Planet earth = DimensionManager.get(server).getPlanet(Level.OVERWORLD).orElseThrow();
        ServerLevel other = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SOLAR_SURFACE);
        BlockPos pos = new BlockPos(8, 64, 8);
        LevelChunk chunk = other.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        int qx = QuartPos.fromBlock(pos.getX());
        int qy = QuartPos.fromBlock(pos.getY());
        int qz = QuartPos.fromBlock(pos.getZ());
        Holder<Biome> original = chunk.getNoiseBiome(qx, qy, qz);
        helper.assertTrue(original.is(BiomeGameTestSupport.MEADOW),
                "cross-dimension test cell should start as test:meadow");

        BiomeGameTestSupport.preserveState(helper);
        RecordingBiome meadow = new RecordingBiome(BiomeGameTestSupport.MEADOW);
        RecordingBiome field = new RecordingBiome(DimensionGameTestSupport.FIELD_KEY);
        BiomeGameTestSupport.putCodeBiome(BiomeGameTestSupport.MEADOW, meadow);
        BiomeGameTestSupport.putCodeBiome(DimensionGameTestSupport.FIELD_KEY, field);
        BiomeGameTestSupport.reload(helper, Map.of());

        boolean changed = PlanetBiomeChanges.changeBiome(earth, other, pos, DimensionGameTestSupport.FIELD_KEY);
        helper.assertFalse(changed, "biome change must be rejected when the level planet does not match");
        Holder<Biome> after = chunk.getNoiseBiome(qx, qy, qz);
        helper.assertTrue(after.unwrapKey().equals(original.unwrapKey()),
                "rejected biome change must leave the original cell unchanged");
        helper.assertTrue(meadow.exits == 0 && meadow.enters == 0 && field.exits == 0 && field.enters == 0,
                "rejected biome change must not invoke any biome callbacks, meadow=" + meadow.exits + "/" + meadow.enters
                        + " field=" + field.exits + "/" + field.enters);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void laserDrillOresQueryByTargetDimension(GameTestHelper helper) {
        ServerLevel oreA = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.key("laser_ore_a"));
        ServerLevel oreB = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.key("laser_ore_b"));
        Set<Block> first = LaserDrillOres.find(oreA);
        helper.assertTrue(first.equals(Set.of(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE)),
                "first ore dimension should contain only deduplicated iron ore blocks, got " + first);
        Set<Block> second = LaserDrillOres.find(oreB);
        helper.assertTrue(second.equals(Set.of(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE)),
                "second ore dimension should contain only gold ore blocks, got " + second);
        helper.succeed();
    }
}
