package passplease.advancedRocketry.gametest;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.TileSolarPanel;
import passplease.advancedRocketry.tile.multiblock.energy.TileSolarArray;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SolarSpaceGameTests {
    // DerivedLevelData delegates reads to the overworld and ignores setDayTime.
    private static void setSharedTime(ServerLevel level, long time) {
        level.getServer().overworld().setDayTime(time);
        level.updateSkyBrightness();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void solarFollowsOrbitingPlanetDayNight(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        ServerLevel surface = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SOLAR_SURFACE);
        Planet planet = SpaceGameTestSupport.solarPlanet(server);
        BlockPos pos = SpaceGameTestSupport.center(1);
        SpaceGameTestSupport.registerSpaceObject(server,
                new SpaceStation(1, DimensionGameTestSupport.SPACE_B, planet, pos));
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousSurface = surface.getDayTime();
        long previousSpace = space.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            setSharedTime(space, 18000L);
            setSharedTime(surface, 6000L);
            helper.assertTrue(surface.isDay() && !space.isDay(),
                    "surface and station must have opposite sky brightness");
            TileSolarPanel panel = SpaceGameTestSupport.placeSolarPanel(space, pos);
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            int expected = TileSolarPanel.generationRate(
                    planet.getPeakInsolationMultiplierWithoutAtmosphere(), 1);
            helper.assertTrue(expected > 0, "test planet should have positive insolation");
            helper.assertTrue(panel.getEnergyStored() == expected,
                    "planet daytime should generate " + expected + " FE, got " + panel.getEnergyStored());
            helper.assertTrue(panel.getLastGenerated() == expected,
                    "lastGenerated should be " + expected + ", got " + panel.getLastGenerated());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.GENERATING,
                    "status should be GENERATING, got " + panel.getStatus());

            setSharedTime(space, 6000L);
            setSharedTime(surface, 18000L);
            helper.assertTrue(!surface.isDay() && space.isDay(),
                    "surface and station must have opposite sky brightness");
            int stored = panel.getEnergyStored();
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            helper.assertTrue(panel.getLastGenerated() == 0,
                    "planet night should not generate power, got " + panel.getLastGenerated());
            helper.assertTrue(panel.getEnergyStored() == stored,
                    "planet night should not add energy, expected " + stored + " got " + panel.getEnergyStored());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "planet night should report NO_SUNLIGHT, got " + panel.getStatus());
            helper.succeed();
        } finally {
            config.solarGeneratorMult = previousMult;
            setSharedTime(surface, previousSurface);
            SpaceGameTestSupport.setTimeAndSky(space, previousSpace);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceStationShadingBlocksAndGlassRestoresSolar(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        ServerLevel surface = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SOLAR_SURFACE);
        Planet planet = SpaceGameTestSupport.solarPlanet(server);
        BlockPos pos = SpaceGameTestSupport.center(2);
        SpaceGameTestSupport.registerSpaceObject(server,
                new SpaceStation(2, DimensionGameTestSupport.SPACE_B, planet, pos));
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousSurface = surface.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            SpaceGameTestSupport.setPlanetDay(surface, true);
            TileSolarPanel panel = SpaceGameTestSupport.placeSolarPanel(space, pos);
            BlockPos shade = pos.above(20);
            space.setBlock(shade, Blocks.STONE.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            helper.assertTrue(panel.getEnergyStored() == 0,
                    "stone above the station solar panel must block generation, got " + panel.getEnergyStored());
            helper.assertTrue(panel.getLastGenerated() == 0, "blocked panel must not generate");
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "blocked panel should report NO_SUNLIGHT, got " + panel.getStatus());

            space.setBlock(shade, Blocks.GLASS.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            int expected = TileSolarPanel.generationRate(
                    planet.getPeakInsolationMultiplierWithoutAtmosphere(), 1);
            helper.assertTrue(panel.getEnergyStored() == expected,
                    "glass should restore generation of " + expected + " FE, got " + panel.getEnergyStored());
            helper.assertTrue(panel.getLastGenerated() == expected,
                    "glass should restore lastGenerated " + expected + ", got " + panel.getLastGenerated());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.GENERATING,
                    "glass should restore GENERATING status, got " + panel.getStatus());
            helper.succeed();
        } finally {
            config.solarGeneratorMult = previousMult;
            SpaceGameTestSupport.setTimeAndSky(surface, previousSurface);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void solarArrayReceivesDownwardLightWhenTopBlocked(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        ServerLevel surface = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SOLAR_SURFACE);
        Planet planet = SpaceGameTestSupport.solarPlanet(server);
        BlockPos pos = SpaceGameTestSupport.center(3);
        SpaceGameTestSupport.registerSpaceObject(server,
                new SpaceStation(3, DimensionGameTestSupport.SPACE_B, planet, pos));
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousSurface = surface.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            SpaceGameTestSupport.setPlanetDay(surface, true);
            TileSolarArray array = SpaceGameTestSupport.placeSolarArray(space, pos, Direction.NORTH);
            int expected = TileSolarArray.generationRate(63,
                    planet.getPeakInsolationMultiplierWithoutAtmosphere(), 1);
            helper.assertTrue(expected > 0, "test planet should provide positive array generation");
            space.setBlock(pos.above(2), Blocks.STONE.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
            array.tick(space);
            helper.assertTrue(array.getPowerMadeLastTick() == expected,
                    "top-blocked array with open bottom should produce " + expected
                            + " FE/t, got " + array.getPowerMadeLastTick());

            space.setBlock(pos.below(), Blocks.STONE.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_ALL);
            array.tick(space);
            helper.assertTrue(array.getPowerMadeLastTick() == 0,
                    "blocking both top and bottom should produce 0 FE/t, got " + array.getPowerMadeLastTick());
            helper.succeed();
        } finally {
            config.solarGeneratorMult = previousMult;
            SpaceGameTestSupport.setTimeAndSky(surface, previousSurface);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceObjectDirectionControlsSolarOutput(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        ServerLevel surface = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SOLAR_SURFACE);
        Planet planet = SpaceGameTestSupport.solarPlanet(server);
        BlockPos center = SpaceGameTestSupport.center(4);
        SpaceGameTestSupport.TestSpaceObject object = new SpaceGameTestSupport.TestSpaceObject(
                4, DimensionGameTestSupport.SPACE_B, planet, center, AtmosphereType.VACUUM, 2.0, Direction.DOWN);
        SpaceGameTestSupport.registerSpaceObject(server, object);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousSurface = surface.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            SpaceGameTestSupport.setPlanetDay(surface, true);
            BlockPos panelPos = center.offset(100, 0, 0);
            helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(panelPos) == 4,
                    "single panel should stay inside station region 4");
            TileSolarPanel panel = SpaceGameTestSupport.placeSolarPanel(space, panelPos);
            SpaceGameTestSupport.tickSolarPanel(space, panelPos, panel);
            helper.assertTrue(panel.getEnergyStored() == 0,
                    "DOWN-only object must not power a panel using upward sunlight, got " + panel.getEnergyStored());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "DOWN-only panel should report NO_SUNLIGHT, got " + panel.getStatus());

            BlockPos arrayPos = center.offset(-100, 0, 0);
            helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(arrayPos) == 4,
                    "array controller should stay inside station region 4");
            TileSolarArray array = SpaceGameTestSupport.placeSolarArray(space, arrayPos, Direction.NORTH);
            array.tick(space);
            helper.assertTrue(array.getPowerMadeLastTick() == 252,
                    "DOWN-only object with 2x insolation should produce 252 FE/t, got "
                            + array.getPowerMadeLastTick());
            helper.succeed();
        } finally {
            config.solarGeneratorMult = previousMult;
            SpaceGameTestSupport.setTimeAndSky(surface, previousSurface);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void worldlessPlanetDayNightControlsSolar(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        SpaceGameTestSupport.ensureServerSpace(server, DimensionGameTestSupport.SPACE_B);
        Planet planet = new Planet(DimensionGameTestSupport.testId("worldless_planet"), "Worldless Planet");
        planet.rotationalPeriod = 100;
        BlockPos pos = SpaceGameTestSupport.center(5);
        SpaceGameTestSupport.TestSpaceObject object = new SpaceGameTestSupport.TestSpaceObject(
                5, DimensionGameTestSupport.SPACE_B, planet, pos, AtmosphereType.VACUUM, 1.0, Direction.UP);
        Set<ResourceKey<Level>> keysBefore = Set.copyOf(server.levelKeys());
        SpaceGameTestSupport.registerSpaceObject(server, object);
        ServerLevel overworld = server.overworld();
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousTime = overworld.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            TileSolarPanel panel = SpaceGameTestSupport.placeSolarPanel(space, pos);
            overworld.setDayTime(49L);
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            helper.assertTrue(panel.getEnergyStored() == 2,
                    "time 49 should be daytime for a 100 tick period and generate 2 FE, got "
                            + panel.getEnergyStored());
            helper.assertTrue(panel.getLastGenerated() == 2,
                    "daytime should report lastGenerated 2, got " + panel.getLastGenerated());
            overworld.setDayTime(50L);
            int stored = panel.getEnergyStored();
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            helper.assertTrue(panel.getLastGenerated() == 0,
                    "time 50 should be night for a 100 tick period, got " + panel.getLastGenerated());
            helper.assertTrue(panel.getEnergyStored() == stored,
                    "night tick must not add energy, expected " + stored + " got " + panel.getEnergyStored());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "worldless planet night should report NO_SUNLIGHT, got " + panel.getStatus());
            helper.assertTrue(Set.copyOf(server.levelKeys()).equals(keysBefore),
                    "a worldless planet must not create any server level");
            helper.succeed();
        } finally {
            overworld.setDayTime(previousTime);
            config.solarGeneratorMult = previousMult;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void unclaimedSpaceRegionGetsNoSunlight(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        SpaceGameTestSupport.ensureServerSpace(server, DimensionGameTestSupport.SPACE_B);
        BlockPos pos = SpaceGameTestSupport.center(6);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousSpace = space.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            SpaceGameTestSupport.setTimeAndSky(space, 6000L);
            TileSolarPanel panel = SpaceGameTestSupport.placeSolarPanel(space, pos);
            SpaceGameTestSupport.tickSolarPanel(space, pos, panel);
            helper.assertTrue(panel.getEnergyStored() == 0,
                    "unclaimed space region must not generate power, got " + panel.getEnergyStored());
            helper.assertTrue(panel.getLastGenerated() == 0,
                    "unclaimed space region must report zero generation, got " + panel.getLastGenerated());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "unclaimed space region should report NO_SUNLIGHT, got " + panel.getStatus());
            helper.succeed();
        } finally {
            config.solarGeneratorMult = previousMult;
            SpaceGameTestSupport.setTimeAndSky(space, previousSpace);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void unregisteredDimensionFallsBackToSkySolar(GameTestHelper helper) {
        ServerLevel level = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SKY_PLAIN);
        MinecraftServer server = level.getServer();
        DimensionManager manager = DimensionManager.get(server);
        helper.assertTrue(manager.getPlanet(DimensionGameTestSupport.SKY_PLAIN).isEmpty(),
                "test:sky_plain must not have a planet binding");
        helper.assertTrue(manager.getSpaceDimension(DimensionGameTestSupport.SKY_PLAIN).isEmpty(),
                "test:sky_plain must not be registered as a space dimension");
        BlockPos pos = new BlockPos(8, 100, 8);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousMult = config.solarGeneratorMult;
        long previousTime = level.getDayTime();
        config.solarGeneratorMult = 1;
        try {
            setSharedTime(level, 6000L);
            TileSolarPanel panel = SpaceGameTestSupport.placeSolarPanel(level, pos);
            SpaceGameTestSupport.tickSolarPanel(level, pos, panel);
            helper.assertTrue(panel.getEnergyStored() == 2,
                    "sunny noon in an unbound overworld-type dimension should generate 2 FE, got "
                            + panel.getEnergyStored());
            helper.assertTrue(panel.getLastGenerated() == 2,
                    "fallback noon should report lastGenerated 2, got " + panel.getLastGenerated());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.GENERATING,
                    "fallback noon should report GENERATING, got " + panel.getStatus());

            setSharedTime(level, 18000L);
            int stored = panel.getEnergyStored();
            SpaceGameTestSupport.tickSolarPanel(level, pos, panel);
            helper.assertTrue(panel.getLastGenerated() == 0,
                    "fallback night must not generate power, got " + panel.getLastGenerated());
            helper.assertTrue(panel.getEnergyStored() == stored,
                    "fallback night must not add energy, expected " + stored + " got " + panel.getEnergyStored());
            helper.assertTrue(panel.getStatus() == TileSolarPanel.Status.NO_SUNLIGHT,
                    "fallback night should report NO_SUNLIGHT, got " + panel.getStatus());
            helper.succeed();
        } finally {
            config.solarGeneratorMult = previousMult;
            setSharedTime(level, previousTime);
        }
    }
}
