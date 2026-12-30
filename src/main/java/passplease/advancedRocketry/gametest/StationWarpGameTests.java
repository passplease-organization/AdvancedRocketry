package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.stations.SpaceStation;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class StationWarpGameTests {
    private static StellarBody star(String path) {
        return new StellarBody(testId("warp_star_" + path), path);
    }

    private static Planet planet(DimensionManager manager, String path, StellarBody star, boolean known) {
        Planet planet = new Planet(testId("warp_planet_" + path), path);
        planet.setInitiallyKnown(known);
        if (star != null) planet.setStar(star);
        manager.registerPlanet(planet);
        return planet;
    }

    private static SpaceStation station(GameTestHelper helper, DimensionManager manager, int id, Planet planet) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        SpaceStation station = new SpaceStation(id, SPACE_A, planet, SpaceGameTestSupport.center(id));
        manager.register(station);
        return station;
    }

    private static void configureWarp(GameTestHelper helper, DimensionManager manager, SpaceStation station,
                                      Planet target, int fuel) {
        if (fuel > 0) helper.assertTrue(station.addFuel(fuel) == Math.min(fuel, station.getMaxFuelAmount()),
                "fuel should be accepted up to capacity");
        helper.assertTrue(station.registerWarpCore(station.getSpawnLocation()), "warp core should register");
        helper.assertTrue(station.setDestination(target), "destination should be accepted");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void fuelCappedAtMaximum(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet origin = planet(manager, "fuel_origin", star("fuel"), true);
        SpaceStation station = station(helper, manager, 40, origin);
        helper.assertTrue(station.getMaxFuelAmount() == 1000, "maximum station fuel should be 1000");
        helper.assertTrue(station.addFuel(Integer.MAX_VALUE) == 1000, "fuel should cap at 1000");
        helper.assertTrue(station.addFuel(1) == 0, "full station should reject more fuel");
        helper.assertTrue(station.getFuelAmount() == 1000, "fuel balance should remain 1000");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void insufficientFuelRejected(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.travelTimeMultiplier;
        config.travelTimeMultiplier = 1f;
        try {
            DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
            Planet origin = planet(manager, "insufficient_origin", star("insufficient_a"), true);
            Planet target = planet(manager, "insufficient_target", star("insufficient_b"), true);
            SpaceStation station = station(helper, manager, 41, origin);
            configureWarp(helper, manager, station, target, 499);
            helper.assertTrue(station.getTravelCost(target) == 500,
                    "different star systems should cost 500, got " + station.getTravelCost(target));
            helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.INSUFFICIENT_FUEL,
                    "warp with 499 fuel should report insufficient fuel");
            helper.assertTrue(station.getFuelAmount() == 499 && !station.isWarping(),
                    "failed warp must not spend fuel or start flight");
            helper.assertTrue(station.getDestination().orElse(null) == target,
                    "failed warp must keep the selected destination");
            helper.succeed();
        } finally {
            config.travelTimeMultiplier = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sameStarSystemCostUsesOrbitalDistance(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        StellarBody shared = star("same_system");
        Planet origin = planet(manager, "same_system_origin", shared, true);
        Planet target = planet(manager, "same_system_target", shared, true);
        SpaceStation station = station(helper, manager, 42, origin);
        helper.assertTrue(station.getTravelCost(origin) == 0, "travel to the same planet should cost 0");
        origin.orbitalDist = 100;
        target.orbitalDist = 140;
        origin.orbitTheta = 0;
        target.orbitTheta = 0;
        helper.assertTrue(station.getTravelCost(target) == 40,
                "same-angle radii 100 and 140 should cost 40, got " + station.getTravelCost(target));
        target.orbitTheta = Math.PI;
        helper.assertTrue(station.getTravelCost(target) == 240,
                "opposite-angle radii 100 and 140 should cost 240, got " + station.getTravelCost(target));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void naturalSatelliteCostsOne(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        StellarBody shared = star("satellite");
        Planet origin = planet(manager, "satellite_origin", shared, true);
        Planet moon = planet(manager, "satellite_moon", null, true);
        moon.setParentPlanet(origin);
        SpaceStation station = station(helper, manager, 43, origin);
        helper.assertTrue(station.getTravelCost(moon) == 1,
                "travel to a natural satellite should cost 1, got " + station.getTravelCost(moon));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void undiscoveredDestinationRequiresDiscovery(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previous = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = true;
        try {
            DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
            Planet origin = planet(manager, "undiscovered_origin", star("undiscovered_a"), true);
            Planet target = planet(manager, "undiscovered_target", star("undiscovered_b"), false);
            SpaceStation station = station(helper, manager, 44, origin);
            helper.assertFalse(target.isKnown(), "target should start undiscovered");
            helper.assertFalse(station.setDestination(target),
                    "undiscovered target must not be selectable");
            helper.assertTrue(station.getDestinationId().isEmpty(), "destination should remain empty");
            helper.assertTrue(station.discoverPlanet(target), "discoverPlanet should record the target");
            helper.assertTrue(station.setDestination(target), "discovered target should be selectable");
            helper.assertTrue(station.getDestination().orElse(null) == target,
                    "selected destination should be the discovered target");
            helper.succeed();
        } finally {
            config.planetsMustBeDiscovered = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void missingRequiredArtifactsRejected(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet origin = planet(manager, "artifact_origin", star("artifact_a"), true);
        Planet target = planet(manager, "artifact_target", star("artifact_b"), true);
        target.requiredArtifacts.add(new ItemStack(Items.DIAMOND, 2));
        SpaceStation station = station(helper, manager, 45, origin);
        configureWarp(helper, manager, station, target, 1000);
        helper.assertTrue(station.beginWarp(List.of(new ItemStack(Items.DIAMOND, 1)))
                        == SpaceStation.WarpResult.MISSING_ARTIFACTS,
                "one diamond should not satisfy a two-diamond requirement");
        helper.assertTrue(station.getFuelAmount() == 1000 && !station.isWarping(),
                "artifact failure must not spend fuel or start flight");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void anchoredStationCannotWarp(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet origin = planet(manager, "anchored_origin", star("anchored_a"), true);
        Planet target = planet(manager, "anchored_target", star("anchored_b"), true);
        SpaceStation station = station(helper, manager, 46, origin);
        configureWarp(helper, manager, station, target, 1000);
        station.setAnchored(true, manager.getGameTime());
        helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.ANCHORED,
                "anchored station should reject warp");
        helper.assertTrue(station.getFuelAmount() == 1000 && !station.isWarping(),
                "anchored rejection must not spend fuel or start flight");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stationWithoutCoreCannotWarp(GameTestHelper helper) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet origin = planet(manager, "no_core_origin", star("no_core_a"), true);
        Planet target = planet(manager, "no_core_target", star("no_core_b"), true);
        SpaceStation station = station(helper, manager, 47, origin);
        helper.assertTrue(station.addFuel(1000) == 1000, "fuel should be accepted");
        helper.assertTrue(station.setDestination(target), "destination should be accepted");
        helper.assertFalse(station.hasWarpCore(), "station should have no warp core");
        helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.NO_WARP_CORE,
                "station without a warp core should reject flight");
        helper.assertTrue(station.getFuelAmount() == 1000 && !station.isWarping(),
                "core rejection must not spend fuel or start flight");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void activeWarpLocksDestinationOrbitAndAnchor(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.travelTimeMultiplier;
        config.travelTimeMultiplier = 1f;
        try {
            DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
            Planet origin = planet(manager, "lock_origin", star("lock_a"), true);
            Planet target = planet(manager, "lock_target", star("lock_b"), true);
            Planet third = planet(manager, "lock_third", star("lock_c"), true);
            SpaceStation station = station(helper, manager, 48, origin);
            configureWarp(helper, manager, station, target, 1000);
            helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS,
                    "valid warp should start");
            helper.assertTrue(station.isWarping(), "station should now be warping");
            helper.assertTrue(station.getFuelAmount() == 500, "warp should spend 500 fuel");
            helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.ALREADY_WARPING,
                    "second warp should be rejected");
            station.clearDestination();
            helper.assertTrue(station.getDestination().orElse(null) == target,
                    "destination must stay locked while warping");
            station.setAnchored(true, manager.getGameTime());
            helper.assertFalse(station.isAnchored(), "anchoring must be rejected while warping");
            helper.assertFalse(manager.getStationManager().changeOrbit(station, third),
                    "external orbit change must be rejected while warping");
            helper.assertTrue(station.getOrbitingBody() == origin, "station should remain around origin during warp");
            helper.assertTrue(station.getFuelAmount() == 500, "rejected actions must not charge again");
            helper.succeed();
        } finally {
            config.travelTimeMultiplier = previous;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void flightBlocksSunlightAndInsolation(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.travelTimeMultiplier;
        config.travelTimeMultiplier = 1f;
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        ServerLevel surface = requiredLevel(helper, SOLAR_SURFACE);
        long previousDayTime = surface.getDayTime();
        try {
            SpaceGameTestSupport.ensureServerSpace(server, SPACE_A);
            Planet solar = SpaceGameTestSupport.solarPlanet(server);
            BlockPos spawn = SpaceGameTestSupport.center(49);
            SpaceGameTestSupport.loadChunkAt(space, spawn);
            SpaceStation station = new SpaceStation(49, SPACE_A, solar, spawn);
            SpaceGameTestSupport.registerSpaceObject(server, station);
            Planet target = planet(manager, "sunlight_target", star("sunlight_target"), true);
            configureWarp(helper, manager, station, target, 1000);
            SpaceGameTestSupport.setPlanetDay(surface, true);
            helper.assertTrue(manager.getStationManager().getInsolationMultiplier(SPACE_A, spawn) > 0,
                    "station should receive insolation during planet day");
            helper.assertTrue(manager.getStationManager().canReceiveSunlight(space, spawn, Direction.UP),
                    "clear upward face should receive sunlight before warp");
            helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS,
                    "warp should start");
            helper.assertTrue(station.isWarping(), "station should be warping");
            helper.assertTrue(manager.getStationManager().getInsolationMultiplier(SPACE_A, spawn) == 0,
                    "warping station insolation should be zero");
            helper.assertFalse(manager.getStationManager().canReceiveSunlight(space, spawn, Direction.UP),
                    "warping station should not receive sunlight");
            helper.succeed();
        } finally {
            config.travelTimeMultiplier = previous;
            SpaceGameTestSupport.setTimeAndSky(surface, previousDayTime);
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 80)
    public static void warpArrivesWhenDurationElapses(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.travelTimeMultiplier;
        config.travelTimeMultiplier = 1f;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet origin = planet(manager, "timed_origin", star("timed"), true);
        Planet moon = planet(manager, "timed_moon", null, true);
        moon.setParentPlanet(origin);
        SpaceStation station = station(helper, manager, 50, origin);
        configureWarp(helper, manager, station, moon, 1000);
        try {
            helper.assertTrue(station.getTravelCost(moon) == 1, "moon travel should cost 1");
            helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS,
                    "valid warp should start");
            helper.assertTrue(station.isWarping() && station.getFuelAmount() == 999,
                    "warp should start and spend 1 fuel");
            helper.runAfterDelay(20, () -> {
                try {
                    helper.assertFalse(station.isWarping(), "warp should finish after its duration");
                    helper.assertTrue(station.getOrbitingBody() == moon,
                            "arrived station should orbit the moon");
                    helper.assertTrue(station.getDestinationId().isEmpty(),
                            "arrival should clear the destination");
                    helper.assertTrue(station.getFuelAmount() == 999, "fuel should remain 999 after arrival");
                    helper.succeed();
                } finally {
                    config.travelTimeMultiplier = previous;
                }
            });
        } catch (RuntimeException | Error failure) {
            config.travelTimeMultiplier = previous;
            throw failure;
        }
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void zeroTimeMultiplierArrivesImmediately(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.travelTimeMultiplier;
        config.travelTimeMultiplier = 0f;
        try {
            DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
            Planet origin = planet(manager, "instant_origin", star("instant_a"), true);
            Planet target = planet(manager, "instant_target", star("instant_b"), true);
            SpaceStation station = station(helper, manager, 51, origin);
            configureWarp(helper, manager, station, target, 1000);
            helper.assertTrue(station.getTravelCost(target) == 500, "different star systems should cost 500");
            helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS,
                    "instant warp should succeed");
            helper.assertTrue(station.getOrbitingBody() == target, "station should immediately orbit target");
            helper.assertFalse(station.isWarping(), "instant warp should not remain in flight");
            helper.assertTrue(station.getDestinationId().isEmpty(), "arrival should clear destination");
            helper.assertTrue(station.getFuelAmount() == 500, "instant warp should spend 500 fuel");
            helper.succeed();
        } finally {
            config.travelTimeMultiplier = previous;
        }
    }
}
