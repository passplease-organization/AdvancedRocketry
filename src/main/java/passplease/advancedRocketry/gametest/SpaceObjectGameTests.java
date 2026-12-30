package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.SpaceObjectDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.stations.SpaceLayout;
import passplease.advancedRocketry.stations.SpaceStation;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SpaceObjectGameTests {
    private static DimensionManager managerWithSpaces(ResourceKey<Level>... keys) {
        DimensionManager manager = DimensionGameTestSupport.newManager();
        SpaceGameTestSupport.registerTestType(manager);
        for (ResourceKey<Level> key : keys) {
            manager.register(SpaceObjectDimension.existing(key, SpaceGameTestSupport.LAYOUT));
        }
        return manager;
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sameSpaceDimensionSeparateOrbits(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel spaceA = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_A);
        DimensionManager manager = managerWithSpaces(DimensionGameTestSupport.SPACE_A);
        Planet p = new Planet(DimensionGameTestSupport.testId("orbit_p"), "Orbit P");
        Planet q = new Planet(DimensionGameTestSupport.testId("orbit_q"), "Orbit Q");
        manager.registerPlanet(p);
        manager.registerPlanet(q);
        BlockPos center1 = SpaceGameTestSupport.center(1);
        BlockPos center2 = SpaceGameTestSupport.center(2);
        SpaceStation first = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, p, center1);
        SpaceStation second = new SpaceStation(2, DimensionGameTestSupport.SPACE_A, q, center2);
        manager.register(first);
        manager.register(second);
        helper.assertTrue(manager.getEffectivePlanet(DimensionGameTestSupport.SPACE_A, center1).orElse(null) == p,
                "station 1 should orbit planet P");
        helper.assertTrue(manager.getEffectivePlanet(DimensionGameTestSupport.SPACE_A, center2).orElse(null) == q,
                "station 2 should orbit planet Q");
        helper.assertTrue(first.getLevel(server).orElse(null) == spaceA,
                "station 1 should resolve to dimension A");
        helper.assertTrue(second.getLevel(server).orElse(null) == spaceA,
                "station 2 should resolve to dimension A");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceObjectSelectedByDimension(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = managerWithSpaces(DimensionGameTestSupport.SPACE_A,
                DimensionGameTestSupport.SPACE_B);
        Planet p = new Planet(DimensionGameTestSupport.testId("select_p"), "Select P");
        Planet q = new Planet(DimensionGameTestSupport.testId("select_q"), "Select Q");
        manager.registerPlanet(p);
        manager.registerPlanet(q);
        BlockPos center = SpaceGameTestSupport.center(1);
        SpaceStation station = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, p, center);
        SpaceGameTestSupport.TestSpaceObject sphere = new SpaceGameTestSupport.TestSpaceObject(
                1, DimensionGameTestSupport.SPACE_B, q, center, AtmosphereType.VACUUM, 0.0);
        manager.register(station);
        manager.register(sphere);
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_A, center).orElse(null) == station,
                "dimension A should return the station at id 1");
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_B, center).orElse(null) == sphere,
                "dimension B should return the test sphere at the same coordinates");
        ServerLevel spaceB = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_B);
        helper.assertTrue(sphere.getLevel(server).orElse(null) == spaceB,
                "test sphere should resolve to dimension B");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void unregisteredSpaceDimensionRejected(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = managerWithSpaces(DimensionGameTestSupport.SPACE_A,
                DimensionGameTestSupport.SPACE_B);
        SpaceObjectDimension a = manager.getSpaceDimension(DimensionGameTestSupport.SPACE_A).orElseThrow();
        SpaceObjectDimension b = manager.getSpaceDimension(DimensionGameTestSupport.SPACE_B).orElseThrow();
        var stations = manager.getStationManager();
        int aCount = stations.getSpaceObjects(a.levelKey()).size();
        int bCount = stations.getSpaceObjects(b.levelKey()).size();
        ResourceKey<Level> missing = DimensionGameTestSupport.key("space_missing");
        BlockPos spawn = SpaceGameTestSupport.center(1);
        SpaceStation station = new SpaceStation(1, missing,
                new Planet(DimensionGameTestSupport.testId("missing_station_planet"), "Missing"), spawn);
        DimensionGameTestSupport.expectThrows(IllegalArgumentException.class,
                () -> manager.register(station));
        helper.assertTrue(stations.getSpaceObjects(a.levelKey()).size() == aCount && stations.getSpaceObjects(b.levelKey()).size() == bCount,
                "failed registration must not change object counts in A or B");
        helper.assertTrue(server.getLevel(missing) == null, "server must not create a missing space world");
        helper.assertFalse(server.levelKeys().contains(missing),
                "missing space key must not enter the server level key set");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void duplicateSpaceObjectIdRejected(GameTestHelper helper) {
        DimensionManager manager = managerWithSpaces(DimensionGameTestSupport.SPACE_A);
        Planet p = new Planet(DimensionGameTestSupport.testId("dup_station_p"), "Duplicate P");
        Planet q = new Planet(DimensionGameTestSupport.testId("dup_station_q"), "Duplicate Q");
        manager.registerPlanet(p);
        manager.registerPlanet(q);
        BlockPos center = SpaceGameTestSupport.center(1);
        SpaceStation original = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, p, center);
        manager.register(original);
        SpaceStation duplicate = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, q, center);
        DimensionGameTestSupport.expectThrows(IllegalArgumentException.class,
                () -> manager.register(duplicate));
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_A, center).orElse(null) == original,
                "duplicate registration must keep the original space object");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void crossSaveCelestialBodyRejected(GameTestHelper helper) {
        DimensionManager manager = managerWithSpaces(DimensionGameTestSupport.SPACE_A);
        Planet registered = new Planet(DimensionGameTestSupport.testId("cross_save_planet"), "Registered");
        manager.registerPlanet(registered);
        BlockPos spawn = SpaceGameTestSupport.center(1);
        Planet impostor = new Planet(DimensionGameTestSupport.testId("cross_save_planet"), "Impostor");
        SpaceStation invalid = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, impostor, spawn);
        DimensionGameTestSupport.expectThrows(IllegalArgumentException.class,
                () -> manager.register(invalid));
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_A, spawn).isEmpty(),
                "rejected cross-save object must not occupy the id");
        SpaceStation valid = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, registered, spawn);
        manager.register(valid);
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_A, spawn).orElse(null) == valid,
                "id should remain available for the registered planet instance");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceLayoutRoundTripNearNegativeCorners(GameTestHelper helper) {
        SpaceLayout layout = new SpaceLayout(1024);
        int[][] offsets = {{-512, -512}, {-512, 511}, {511, -512}, {511, 511}};
        for (int id = 1; id <= 24; id++) {
            BlockPos center = layout.center(id, 64);
            helper.assertTrue(layout.idAt(center) == id,
                    "center of id " + id + " should map back to " + id + ", got " + layout.idAt(center));
            for (int[] offset : offsets) {
                BlockPos corner = center.offset(offset[0], 0, offset[1]);
                helper.assertTrue(layout.idAt(corner) == id,
                        "corner " + offset[0] + "/" + offset[1] + " of id " + id
                                + " should stay in the region, got " + layout.idAt(corner));
            }
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spaceLayoutIsolationQueries(GameTestHelper helper) {
        DimensionManager manager = managerWithSpaces(DimensionGameTestSupport.SPACE_A);
        Planet p = new Planet(DimensionGameTestSupport.testId("isolation_planet"), "Isolation");
        manager.registerPlanet(p);
        SpaceLayout layout = SpaceGameTestSupport.LAYOUT;
        BlockPos center = SpaceGameTestSupport.center(1);
        SpaceStation station = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, p, center);
        manager.register(station);
        BlockPos origin = new BlockPos(0, SpaceGameTestSupport.TEST_Y, 0);
        BlockPos east = center.east(512);
        helper.assertTrue(layout.idAt(origin) == 0 && layout.idAt(east) == 0,
                "origin and the east isolation gap should have region id 0");
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_A, origin).isEmpty(),
                "origin must not resolve a space object");
        helper.assertTrue(manager.getSpaceObject(DimensionGameTestSupport.SPACE_A, east).isEmpty(),
                "east isolation gap must not resolve a space object");
        helper.assertTrue(manager.getEffectivePlanet(DimensionGameTestSupport.SPACE_A, origin).isEmpty(),
                "origin must not resolve an orbiting planet");
        helper.assertTrue(manager.getEffectivePlanet(DimensionGameTestSupport.SPACE_A, east).isEmpty(),
                "east isolation gap must not resolve an orbiting planet");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void atmosphereProvidedBySpaceObject(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = DimensionGameTestSupport.requiredLevel(helper, DimensionGameTestSupport.SPACE_A);
        SpaceGameTestSupport.ensureServerSpace(server, DimensionGameTestSupport.SPACE_A);
        BlockPos vacuumPos = SpaceGameTestSupport.center(1);
        BlockPos airPos = SpaceGameTestSupport.center(2);
        Planet vacuumPlanet = new Planet(DimensionGameTestSupport.testId("atmo_vacuum_planet"), "Vacuum");
        Planet airPlanet = new Planet(DimensionGameTestSupport.testId("atmo_air_planet"), "Air");
        SpaceStation station = new SpaceStation(1, DimensionGameTestSupport.SPACE_A, vacuumPlanet, vacuumPos);
        SpaceGameTestSupport.TestSpaceObject sphere = new SpaceGameTestSupport.TestSpaceObject(
                2, DimensionGameTestSupport.SPACE_A, airPlanet, airPos, AtmosphereType.AIR, 0.0);
        SpaceGameTestSupport.registerSpaceObject(server, station);
        SpaceGameTestSupport.registerSpaceObject(server, sphere);
        helper.assertTrue(AtmosphereRegister.requiresOxygenSupport(space),
                "test:space_a should support the oxygen atmosphere system");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(space, vacuumPos).isEmpty()
                        && AtmosphereHandler.getAtmosphere(space, airPos).isEmpty(),
                "test space positions must not have local atmosphere supplies");
        var vacuum = AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(space, vacuumPos)).orElseThrow();
        helper.assertTrue(vacuum.toLong() == AtmosphereType.VACUUM.toLong(),
                "vacuum station center should resolve to VACUUM, got " + vacuum);
        var air = AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(space, airPos)).orElseThrow();
        helper.assertTrue(air.toLong() == AtmosphereType.AIR.toLong(),
                "air sphere center should resolve to AIR, got " + air);
        helper.succeed();
    }
}
