package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.stations.SpaceStation;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SpaceStationGameTests {
    private static Planet registerPlanet(DimensionManager manager, String path) {
        Planet planet = new Planet(testId("station_planet_" + path), path);
        planet.setInitiallyKnown(true);
        manager.registerPlanet(planet);
        return planet;
    }

    private static SpaceStation registerStation(GameTestHelper helper, DimensionManager manager, int id, Planet planet) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        SpaceStation station = new SpaceStation(id, SPACE_A, planet, SpaceGameTestSupport.center(id));
        manager.register(station);
        return station;
    }

    private static void closeTo(GameTestHelper helper, double actual, double expected, String message) {
        helper.assertTrue(Math.abs(actual - expected) < 1e-9, message + ", expected " + expected + " got " + actual);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void orbitChangeRejectsUnregisteredPlanet(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet origin = registerPlanet(manager, "orbit_origin");
        Planet target = registerPlanet(manager, "orbit_target");
        SpaceStation station = registerStation(helper, manager, 30, origin);

        Planet impostor = new Planet(target.getId(), "Impostor");
        expectThrows(IllegalArgumentException.class,
                () -> manager.getStationManager().changeOrbit(station, impostor));
        helper.assertTrue(station.getOrbitingBody() == origin, "rejected orbit change must keep the original planet");
        helper.assertTrue(manager.getStationManager().changeOrbit(station, target),
                "orbit change to a registered planet should succeed");
        helper.assertTrue(station.getOrbitingBody() == target, "station should orbit the new planet");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void spawnBoundaryEnforced(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet planet = registerPlanet(manager, "spawn_planet");
        SpaceStation station = registerStation(helper, manager, 31, planet);
        BlockPos original = station.getSpawnLocation();
        BlockPos moved = original.above();
        helper.assertTrue(manager.getStationManager().setSpawnLocation(station, moved),
                "moving spawn up one block inside the region should succeed");
        helper.assertTrue(station.getSpawnLocation().equals(moved), "spawn should move up one block");
        expectThrows(IllegalArgumentException.class, () -> manager.getStationManager().setSpawnLocation(
                station, SpaceGameTestSupport.LAYOUT.center(2, SpaceGameTestSupport.TEST_Y + 1)));
        helper.assertTrue(station.getSpawnLocation().equals(moved),
                "rejected spawn change must keep the one-block-up location");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void oldStationTagUsesDefaults(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        Planet planet = new Planet(testId("station_old_planet"), "Old Station Planet");
        SpaceStation station = new SpaceStation(1, SPACE_A, planet,
                SpaceGameTestSupport.center(1));
        CompoundTag tag = new CompoundTag();
        tag.putFloat("gravity", 0.35f);
        station.deserializeNBT(registries, tag);
        closeTo(helper, station.getGravitationalMultiplier(), 0.35f, "saved gravity");
        helper.assertTrue(station.getTargetGravity() == 10, "default target gravity should be 10");
        closeTo(helper, station.getTargetOrbitalDistance(), 4, "default target orbital distance");
        helper.assertTrue(station.getOrbitalDistance() == 4, "default orbital distance should be 4");
        closeTo(helper, station.getAltitude(), 900, "altitude should be 4 * 200 + 100");
        helper.assertTrue(station.getForwardDirection() == Direction.NORTH, "default forward direction");
        helper.assertFalse(station.isAnchored(), "old station should not be anchored by default");
        for (Direction.Axis axis : Direction.Axis.values()) {
            helper.assertTrue(station.getRotationState(axis).getAngularVelocity() == 0,
                    "old station axis " + axis + " should be stationary");
            helper.assertTrue(station.getRotation(axis, 0, 0) == 0,
                    "old station axis " + axis + " should start at zero rotation");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void rotationAxesTrackIndependentTime(GameTestHelper helper) {
        Planet planet = new Planet(testId("station_rotation_planet"), "Rotation Planet");
        SpaceStation station = new SpaceStation(1, SPACE_A, planet, SpaceGameTestSupport.center(1));
        station.setAngularVelocity(Direction.Axis.X, 0.125, 100);
        station.setAngularVelocity(Direction.Axis.Y, -0.25, 101);
        station.setAngularVelocity(Direction.Axis.X, 0.25, 102);
        closeTo(helper, station.getRotation(Direction.Axis.X, 103, 0), 0.5, "X rotation at 103");
        closeTo(helper, station.getRotation(Direction.Axis.Y, 103, 0), 0.5, "Y rotation at 103");
        closeTo(helper, station.getRotation(Direction.Axis.Y, 103, 0.5f), 0.375, "Y rotation at 103.5");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void anchoringStopsRotationAndKeepsGravity(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel space = requiredLevel(helper, SPACE_A);
        Planet origin = registerPlanet(manager, "anchor_origin");
        Planet other = registerPlanet(manager, "anchor_other");
        SpaceStation station = registerStation(helper, manager, 33, origin);
        BlockPos spawn = station.getSpawnLocation();

        station.setAngularVelocity(Direction.Axis.X, 0.125, 100);
        station.setAngularVelocity(Direction.Axis.Y, -0.25, 100);
        station.setAngularVelocity(Direction.Axis.Z, 0.5, 100);
        station.setOrbitalDistance(6);
        station.setAnchored(true, 100);
        double x = station.getRotation(Direction.Axis.X, 100, 0);
        double y = station.getRotation(Direction.Axis.Y, 100, 0);
        double z = station.getRotation(Direction.Axis.Z, 100, 0);

        station.setAngularVelocity(Direction.Axis.X, 0.25, 101);
        station.setRotation(Direction.Axis.Z, 0.3, 101);
        station.setOrbitalDistance(9);
        station.setTargetOrbitalDistance(20);
        helper.assertTrue(!manager.getStationManager().changeOrbit(station, other),
                "anchored station must reject orbit changes");
        helper.assertTrue(station.getOrbitingBody() == origin, "anchored station must keep its planet");
        closeTo(helper, station.getRotation(Direction.Axis.X, 120, 0), x, "X rotation while anchored");
        closeTo(helper, station.getRotation(Direction.Axis.Y, 120, 0), y, "Y rotation while anchored");
        closeTo(helper, station.getRotation(Direction.Axis.Z, 120, 0), z, "Z rotation while anchored");
        closeTo(helper, station.getOrbitalDistance(), 6, "orbital distance while anchored");
        closeTo(helper, station.getTargetOrbitalDistance(), 4, "target orbital distance while anchored");

        station.setTargetGravity(75);
        station.setGravitationalMultiplier(0.5f);
        helper.assertTrue(station.isAnchored(), "station should remain anchored");
        helper.assertTrue(station.getTargetGravity() == 75, "target gravity should be 75");
        closeTo(helper, station.getGravitationalMultiplier(), 0.5f, "current gravity");
        closeTo(helper, manager.getStationManager().getGravityMultiplier(space, spawn), 0.5f,
                "manager gravity query at station spawn");
        helper.succeed();
    }
}
