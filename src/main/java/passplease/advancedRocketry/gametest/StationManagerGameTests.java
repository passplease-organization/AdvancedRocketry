package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.SpaceObjectDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.stations.SpaceLayout;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.stations.StationModule;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class StationManagerGameTests {
    private static final SpaceLayout LAYOUT = SpaceGameTestSupport.LAYOUT;

    private static DimensionManager withSpaces(ResourceKey<Level>... keys) {
        DimensionManager manager = newManager();
        for (ResourceKey<Level> key : keys) manager.register(SpaceObjectDimension.existing(key, LAYOUT));
        return manager;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void unifiedStationQueriesReturnSameInstance(GameTestHelper helper) {
        DimensionManager manager = withSpaces(SPACE_A);
        Planet planet = new Planet(testId("station_query_planet"), "Query Planet");
        manager.registerPlanet(planet);
        BlockPos spawn = LAYOUT.center(1, SpaceGameTestSupport.TEST_Y);
        SpaceStation station = new SpaceStation(1, SPACE_A, planet, spawn);
        manager.getStationManager().register(station);

        var stations = manager.getStationManager();
        helper.assertTrue(stations.getSpaceObject(SPACE_A, 1).orElse(null) == station,
                "station should be found by id");
        helper.assertTrue(stations.getSpaceObject(SPACE_A, spawn).orElse(null) == station,
                "station should be found by spawn coordinate");
        helper.assertTrue(manager.getSpaceObject(SPACE_A, spawn).orElse(null) == station,
                "DimensionManager query should return the same station");
        List<ISpaceObject> listed = stations.getSpaceObjects(SPACE_A);
        helper.assertTrue(listed.size() == 1 && listed.get(0) == station,
                "StationManager.getSpaceObjects should list the same station");
        helper.assertTrue(manager.getEffectivePlanet(SPACE_A, spawn).orElse(null) == planet,
                "effective planet query should return the orbiting planet");
        expectThrows(UnsupportedOperationException.class, () -> listed.add(station));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stationsAreIsolatedByDimension(GameTestHelper helper) {
        DimensionManager manager = withSpaces(SPACE_A, SPACE_B);
        Planet earth = new Planet(testId("station_dimension_earth"), "Earth");
        manager.registerPlanet(earth);
        Planet moon = new Planet(testId("station_dimension_moon"), "Moon");
        moon.setParentPlanet(earth);
        manager.registerPlanet(moon);
        BlockPos center = LAYOUT.center(1, SpaceGameTestSupport.TEST_Y);
        SpaceStation inA = new SpaceStation(1, SPACE_A, earth, center);
        SpaceStation inB = new SpaceStation(1, SPACE_B, moon, center);
        manager.register(inA);
        manager.register(inB);

        var stations = manager.getStationManager();
        helper.assertTrue(stations.getSpaceObject(SPACE_A, center).orElse(null) == inA
                        && stations.getSpaceObject(SPACE_B, center).orElse(null) == inB,
                "same coordinate should resolve independently in each dimension");
        helper.assertTrue(manager.getEffectivePlanet(SPACE_A, center).orElse(null) == earth
                        && manager.getEffectivePlanet(SPACE_B, center).orElse(null) == moon,
                "stations in different dimensions should orbit their own planets");
        helper.assertTrue(stations.getSpaceObjects(SPACE_A).size() == 1
                        && stations.getSpaceObjects(SPACE_B).size() == 1,
                "each dimension should contain exactly one station");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void duplicateDimensionKeyRejectedAndForeignStationIsolated(GameTestHelper helper) {
        DimensionManager first = withSpaces(SPACE_A);
        expectThrows(IllegalArgumentException.class,
                () -> first.register(SpaceObjectDimension.existing(SPACE_A, LAYOUT)));
        helper.assertTrue(first.getSpaceDimension(SPACE_A).isPresent(),
                "duplicate registration must keep the original space dimension");
        Planet blocked = new Planet(testId("station_blocked_planet"), "Blocked");
        expectThrows(IllegalArgumentException.class,
                () -> first.register(PlanetDimension.existing(SPACE_A, blocked)));
        helper.assertTrue(first.getDimension(SPACE_A).isEmpty(),
                "planet binding must not claim an existing space dimension key");

        DimensionManager second = withSpaces(SPACE_A);
        Planet firstEarth = first.getPlanet(DimensionManager.EARTH).orElseThrow();
        SpaceStation foreign = new SpaceStation(1, SPACE_A, firstEarth,
                LAYOUT.center(1, SpaceGameTestSupport.TEST_Y));
        expectThrows(IllegalArgumentException.class,
                () -> second.getStationManager().register(foreign));
        helper.assertTrue(second.getStationManager().getSpaceObjects(SPACE_A).isEmpty(),
                "foreign manager station must not enter the space object list");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void atmosphereAndSolarQueriesThroughManager(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        ServerLevel surface = requiredLevel(helper, SOLAR_SURFACE);
        SpaceGameTestSupport.ensureServerSpace(server, SPACE_A);
        Planet planet = SpaceGameTestSupport.solarPlanet(server);
        BlockPos spawn = SpaceGameTestSupport.center(60);
        SpaceGameTestSupport.loadChunkAt(space, spawn);
        SpaceStation station = new SpaceStation(60, SPACE_A, planet, spawn);
        SpaceGameTestSupport.registerSpaceObject(server, station);
        long previousDayTime = surface.getDayTime();
        try {
            SpaceGameTestSupport.setPlanetDay(surface, true);
            var stations = manager.getStationManager();
            helper.assertTrue(AtmosphereRegister.requiresOxygenSupport(space),
                    "test:space_a should require oxygen atmosphere support");
            var effective = AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(space, spawn)).orElseThrow();
            helper.assertTrue(effective.toLong() == AtmosphereType.VACUUM.toLong(),
                    "station center should resolve to VACUUM, got " + effective);
            helper.assertTrue(stations.canReceiveSunlight(space, spawn, Direction.UP),
                    "unobstructed upward face should receive sunlight during planet day");
            helper.assertTrue(stations.getInsolationMultiplier(SPACE_A, spawn) > 0,
                    "station daytime insolation should be positive");
            BlockPos isolated = spawn.east(512);
            helper.assertTrue(stations.getSpaceObject(SPACE_A, isolated).isEmpty(),
                    "isolation gap must not resolve a station");
            helper.assertTrue(stations.getInsolationMultiplier(SPACE_A, isolated) == 0,
                    "isolation gap insolation should be zero");
            helper.succeed();
        } finally {
            SpaceGameTestSupport.setTimeAndSky(surface, previousDayTime);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dimensionKeyConflicts(GameTestHelper helper) {
        DimensionManager manager = newManager();
        expectThrows(IllegalArgumentException.class,
                () -> manager.register(SpaceObjectDimension.existing(Level.OVERWORLD, LAYOUT)));
        helper.assertTrue(manager.getSpaceDimension(Level.OVERWORLD).isEmpty(),
                "overworld key must not be registered as a space dimension");
        manager.register(SpaceObjectDimension.existing(SPACE_A, LAYOUT));
        Planet planet = new Planet(testId("station_conflict_planet"), "Conflict Planet");
        manager.registerPlanet(planet);
        SpaceStation station = new SpaceStation(1, SPACE_A, planet, LAYOUT.center(1, SpaceGameTestSupport.TEST_Y));
        manager.register(station);
        expectThrows(IllegalArgumentException.class,
                () -> manager.register(PlanetDimension.existing(SPACE_A, planet)));
        helper.assertTrue(manager.getSpaceDimension(SPACE_A).isPresent()
                        && manager.getSpaceObject(SPACE_A, station.getSpawnLocation()).orElse(null) == station,
                "space dimension and station must remain after conflicting binding");
        helper.assertTrue(manager.getPlanet(Level.OVERWORLD).orElse(null)
                        == manager.getPlanet(DimensionManager.EARTH).orElse(null),
                "earth should stay bound to the overworld");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void nextAvailableIdAllocatesUniqueStation(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        SpaceGameTestSupport.ensureServerSpace(server, SPACE_A);
        Planet planet = new Planet(testId("station_alloc_planet"), "Allocation Planet");
        planet.setInitiallyKnown(true);
        manager.registerPlanet(planet);
        var stations = manager.getStationManager();
        int first = stations.nextAvailableId(SPACE_A);
        SpaceStation created = stations.createStation(SPACE_A, planet, SpaceGameTestSupport.TEST_Y);
        helper.assertTrue(created.getId() == first, "created station should use the first available id");
        helper.assertTrue(created.getOrbitingBody() == planet, "created station should orbit the given planet");
        helper.assertTrue(created.getSpawnLocation().equals(
                        SpaceGameTestSupport.LAYOUT.center(first, SpaceGameTestSupport.TEST_Y)),
                "created station spawn should use the layout center for its id");
        helper.assertTrue(stations.getSpaceObject(SPACE_A, first).orElse(null) == created,
                "created station should be registered under its id");
        int next = stations.nextAvailableId(SPACE_A);
        helper.assertTrue(next > first, "next available id should advance past the allocated id");
        helper.assertTrue(stations.getSpaceObject(SPACE_A, next).isEmpty(),
                "next available id should not already be occupied");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void packingModuleDoesNotReserveId(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        SpaceGameTestSupport.ensureServerSpace(server, SPACE_A);
        var stations = manager.getStationManager();
        int nextBefore = stations.nextAvailableId(SPACE_A);
        int countBefore = stations.getSpaceObjects(SPACE_A).size();
        ItemStack first = new ItemStack(Items.PAPER);
        ItemStack second = new ItemStack(Items.PAPER);
        StationModule.pack(first, new StructureTemplate());
        StationModule.pack(second, new StructureTemplate());
        helper.assertTrue(stations.nextAvailableId(SPACE_A) == nextBefore,
                "packing modules must not consume a station id");
        helper.assertTrue(stations.getSpaceObjects(SPACE_A).size() == countBefore,
                "packing modules must not create a station");
        helper.assertTrue(StationModule.read(first, SPACE_A).orElseThrow().stationId() == 0,
                "packed new-station module should not carry a target address");
        helper.assertTrue(StationModule.read(second, SPACE_A).orElseThrow().stationId() == 0,
                "second packed new-station module should not carry a target address");
        helper.succeed();
    }
}
