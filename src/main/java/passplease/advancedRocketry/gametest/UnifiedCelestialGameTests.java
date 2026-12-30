package passplease.advancedRocketry.gametest;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.dimension.ICelestialBody;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.MicrowaveSatellite;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.energy.TileBlackHoleGenerator;
import passplease.advancedRocketry.tile.multiblock.energy.TileMicrowaveReciever;
import passplease.advancedRocketry.world.biome.BiomeRegister;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side coverage for the unified celestial registry, orbital costs, stellar light and orbit-driven devices. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class UnifiedCelestialGameTests {
    private static final class PlainBody implements ICelestialBody {
        private final ResourceLocation id;
        PlainBody(ResourceLocation id) { this.id = id; }
        @Override public ResourceLocation getId() { return id; }
        @Override public String getName() { return "Plain"; }
    }

    private static final class FixedInsolationPlanet extends Planet {
        FixedInsolationPlanet(ResourceLocation id) { super(id, "Fixed Insolation"); }
        @Override public double getPeakInsolationMultiplierWithoutAtmosphere() { return 1d; }
    }

    private static StellarBody registerStar(DimensionManager manager, String path, boolean blackHole) {
        StellarBody star = new StellarBody(testId(path), path);
        star.setTemperature(100);
        star.setSize(1);
        star.setBlackHole(blackHole);
        manager.registerStar(star);
        return star;
    }

    private static void saveAndRestore(ARConfiguration config, GameTestHelper helper, Runnable apply) {
        ARConfiguration snapshot = new ARConfiguration();
        // ARConfiguration is a plain mutable holder in tests; copy fields used by these tests explicitly.
        boolean enableTerraforming = config.enableTerraforming;
        double terraformSpeed = config.terraformSpeed;
        boolean terraformRequiresFluid = config.terraformRequiresFluid;
        int terraformliquidRate = config.terraformliquidRate;
        boolean allowTerraformNonAR = config.allowTerraformNonAR;
        float travel = config.travelTimeMultiplier;
        boolean discovery = config.planetsMustBeDiscovered;
        float blackHolePower = config.blackHolePowerMultiplier;
        int blackHoleTime = config.defaultItemTimeBlackHole;
        float microwave = config.microwaveRecieverMulitplier;
        float laserPower = config.spaceLaserPowerMult;
        boolean laserEnabled = config.enableLaserDrill;
        List<ResourceLocation> blackList = config.laserBlackListDims == null ? null : List.copyOf(config.laserBlackListDims);
        apply.run();
        GameTestSupport.onFinish(helper, () -> {
            config.enableTerraforming = enableTerraforming;
            config.terraformSpeed = terraformSpeed;
            config.terraformRequiresFluid = terraformRequiresFluid;
            config.terraformliquidRate = terraformliquidRate;
            config.allowTerraformNonAR = allowTerraformNonAR;
            config.travelTimeMultiplier = travel;
            config.planetsMustBeDiscovered = discovery;
            config.blackHolePowerMultiplier = blackHolePower;
            config.defaultItemTimeBlackHole = blackHoleTime;
            config.microwaveRecieverMulitplier = microwave;
            config.spaceLaserPowerMult = laserPower;
            config.enableLaserDrill = laserEnabled;
            if (blackList != null && config.laserBlackListDims != null) {
                config.laserBlackListDims.clear();
                config.laserBlackListDims.addAll(blackList);
            }
        });
    }

    private static TileBlackHoleGenerator placeBlackHoleGenerator(GameTestHelper helper, ServerLevel level,
                                                                  BlockPos controller) {
        var placed = MultiblockGameTestSupport.placeLevel(level, controller, Direction.NORTH, "blackholegenerator",
                (offset, options) -> {
                    if (offset.equals(new BlockPos(-1, 0, -1))) return BlockRegister.ITEM_INPUT_PORT.get().defaultBlockState();
                    if (offset.equals(new BlockPos(1, 0, -1))) return BlockRegister.ENERGY_INPUT_PORT.get().defaultBlockState();
                    return null;
                });
        TileBlackHoleGenerator generator = blockEntity(level, controller, TileBlackHoleGenerator.class);
        helper.assertTrue(MultiBlockController.construct(level, generator) == MultiBlockController.Validation.VALID,
                "black hole generator should assemble: " + placed.controller());
        return generator;
    }

    private static TileMicrowaveReciever placeMicrowaveReciever(GameTestHelper helper, ServerLevel level,
                                                                 BlockPos controller) {
        var placed = MultiblockGameTestSupport.placeLevel(level, controller, Direction.NORTH, "microwavereciever",
                (offset, options) -> {
                    if (offset.equals(new BlockPos(-2, 0, -1))) return BlockRegister.ITEM_INPUT_PORT.get().defaultBlockState();
                    if (offset.equals(new BlockPos(-2, 0, 0))) return BlockRegister.ENERGY_INPUT_PORT.get().defaultBlockState();
                    return null;
                });
        TileMicrowaveReciever receiver = blockEntity(level, controller, TileMicrowaveReciever.class);
        helper.assertTrue(MultiBlockController.construct(level, receiver) == MultiBlockController.Validation.VALID,
                "microwave receiver should assemble at " + placed.controller());
        return receiver;
    }

    private static void charge(PoweredSatellite satellite, int amount) {
        IEnergyStorage battery = getField(satellite, PoweredSatellite.class, "battery");
        if (battery.receiveEnergy(amount, false) != amount)
            throw new IllegalStateException("battery should accept " + amount + " FE");
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void crossTypeIdConflictRejected(GameTestHelper helper) {
        DimensionManager manager = newManager();
        StellarBody star = registerStar(manager, "uc_conflict_a", false);
        Planet duplicate = new Planet(star.getId(), "Duplicate");
        expectThrows(IllegalArgumentException.class, () -> manager.registerPlanet(duplicate));
        helper.assertTrue(manager.getBody(star.getId()).orElse(null) == star, "original star should stay registered");
        helper.assertTrue(manager.getStar(star.getId()).orElse(null) == star, "star lookup should resolve original");
        helper.assertTrue(manager.getPlanet(star.getId()).isEmpty(), "planet lookup must stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void nonOrbitableBodyRegistered(GameTestHelper helper) {
        DimensionManager manager = newManager();
        PlainBody plain = new PlainBody(testId("uc_plain_body"));
        manager.registerBody(plain);
        helper.assertTrue(manager.getBody(plain.getId()).orElse(null) == plain, "body lookup should find plain body");
        helper.assertTrue(manager.getOrbitable(plain.getId()).isEmpty(), "plain body must not be orbitable");
        helper.assertTrue(manager.getBodies().contains(plain), "body list should contain plain body");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void smallCelestialBodyFilter(GameTestHelper helper) {
        DimensionManager manager = newManager();
        StellarBody a = registerStar(manager, "uc_filter_a", false);
        StellarBody b = registerStar(manager, "uc_filter_b", true);
        Planet p = new Planet(testId("uc_filter_p"), "P");
        manager.registerPlanet(p);
        helper.assertTrue(manager.getBody(p.getId(), ISmallCelestialBody.class).orElse(null) == p,
                "planet should implement small celestial body");
        helper.assertTrue(manager.getBody(b.getId(), ISmallCelestialBody.class).isEmpty(),
                "stellar body must not implement small celestial body");
        helper.assertTrue(manager.getBodies().stream().filter(body -> body == p).count() == 1,
                "planet should appear exactly once in body list");
        helper.assertTrue(manager.getBody(a.getId(), ISmallCelestialBody.class).isEmpty(),
                "primary star must not implement small celestial body");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stationSwitchesOrbitToStar(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        Planet p = unboundPlanet(manager, "uc_orbit_p", null);
        StellarBody star = registerStar(manager, "uc_orbit_star", false);
        SpaceStation station = station(server, 130, p);
        BlockPos pos = station.getSpawnLocation();
        helper.assertTrue(manager.getEffectiveBody(SPACE_A, pos).orElse(null) == p, "station should start at planet");
        helper.assertTrue(manager.getStationManager().changeOrbit(station, star), "orbit switch should succeed");
        helper.assertTrue(station.getOrbitingBody() == star, "station should point at star");
        helper.assertTrue(manager.getEffectiveBody(SPACE_A, pos).orElse(null) == star,
                "effective body lookup should return star");
        helper.assertTrue(manager.getEffectivePlanet(SPACE_A, pos).isEmpty(),
                "effective planet lookup must be empty while orbiting a star");
        helper.assertTrue(manager.getPlanet(SPACE_A).isEmpty(), "space dimension must not have a planet binding");
        helper.assertTrue(manager.getStationManager().getOrbitingPlanet(SPACE_A, pos).isEmpty(),
                "station planet lookup must be empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void sameSystemAndCrossSystemTravelCosts(GameTestHelper helper) {
        StellarBody a = registerStar(newManager(), "uc_cost_a", false);
        StellarBody b = new StellarBody(testId("uc_cost_b"), "B");
        a.addSubStar(b);
        Planet p = new Planet(testId("uc_cost_p"), "P");
        p.setStar(a);
        p.orbitalDist = 100;
        p.orbitTheta = 0;
        SpaceStation station = new SpaceStation(1, SPACE_A, p, new BlockPos(0, 128, 0));
        helper.assertTrue(station.getTravelCost(a) == 100, "primary star cost should be 100, got " + station.getTravelCost(a));
        helper.assertTrue(station.getTravelCost(b) == 100, "companion star cost should be 100, got " + station.getTravelCost(b));
        StellarBody c = new StellarBody(testId("uc_cost_c"), "C");
        SpaceStation around = new SpaceStation(2, SPACE_A, b, new BlockPos(0, 128, 0));
        helper.assertTrue(around.getTravelCost(c) == 500, "cross-system cost should be 500, got " + around.getTravelCost(c));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stellarDiscoveryAndWarpDeductsOnce(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        saveAndRestore(config, helper, () -> {
            config.planetsMustBeDiscovered = true;
            config.travelTimeMultiplier = 1f;
        });
        StellarBody a = registerStar(manager, "uc_warp_a", false);
        StellarBody b = registerStar(manager, "uc_warp_b", true);
        a.addSubStar(b);
        Planet p = unboundPlanet(manager, "uc_warp_p", a);
        p.orbitalDist = 100;
        p.orbitTheta = 0;
        SpaceStation station = station(server, 131, p);
        helper.assertTrue(station.registerWarpCore(station.getSpawnLocation()), "warp core should register");
        helper.assertTrue(station.addFuel(1000) == 1000, "fuel should be accepted");
        helper.assertTrue(station.setDestination(b), "star destination should be accepted despite discovery rule");
        int cost = station.getTravelCost(b);
        helper.assertTrue(cost == 100, "expected antipodal/same-star cost 100, got " + cost);
        helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS,
                "warp to companion star should begin, got " + station.canWarp());
        helper.assertTrue(station.isWarping(), "station should be warping");
        helper.assertTrue(station.getFuelAmount() == 1000 - cost,
                "warp should deduct cost once, fuel=" + station.getFuelAmount());
        helper.assertTrue(station.getRemainingWarpTime(manager.getGameTime()) > 0, "warp should last more than zero ticks");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void stellarOrbitReceivesSunlightAtMidnight(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        StellarBody a = registerStar(manager, "uc_sun_a", false);
        SpaceStation station = station(server, 132, a);
        BlockPos pos = station.getSpawnLocation();
        SpaceGameTestSupport.loadChunkAt(space, pos);
        long previous = server.overworld().getDayTime();
        server.overworld().setDayTime(18000L);
        GameTestSupport.onFinish(helper, () -> server.overworld().setDayTime(previous));
        helper.assertTrue(DimensionManager.canReceiveSunlight(space, pos, Direction.UP),
                "station directly orbiting a star must receive sunlight at overworld midnight");
        helper.assertTrue(DimensionManager.getInsolationMultiplier(space, pos) > 0,
                "insolation around star must be positive");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void orbitalDistanceQuartersInsolation(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        StellarBody a = registerStar(manager, "uc_dist_a", false);
        SpaceStation station = station(server, 133, a);
        BlockPos pos = station.getSpawnLocation();
        station.setOrbitalDistance(10f);
        double near = DimensionManager.getInsolationMultiplier(space, pos);
        station.setOrbitalDistance(20f);
        double far = DimensionManager.getInsolationMultiplier(space, pos);
        helper.assertTrue(near > 0 && far > 0, "insolation should be positive, near=" + near + " far=" + far);
        helper.assertTrue(Math.abs(near / far - 4d) < 1e-6,
                "doubling distance should quarter insolation, near=" + near + " far=" + far);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void blackHoleGeneratorRunsOnDirectBlackHoleOrbit(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        saveAndRestore(config, helper, () -> {
            config.blackHolePowerMultiplier = 1f;
            config.defaultItemTimeBlackHole = 20;
        });
        StellarBody hole = registerStar(manager, "uc_bh_direct", true);
        station(server, 134, hole);
        BlockPos controller = stationControllerPos(134);
        TileBlackHoleGenerator generator = placeBlackHoleGenerator(helper, space, controller);
        if (!generator.isEnabled()) generator.toggleEnabled();
        helper.assertTrue(generator.getItemHandler().insertItem(0, new ItemStack(Items.COAL, 1), false).isEmpty(),
                "generator should accept fuel");
        generator.tick(space);
        helper.assertTrue(generator.getItemHandler().getStackInSlot(0).isEmpty(), "fuel should be consumed");
        helper.assertTrue(generator.getPowerMadeLastTick() == 500,
                "black hole generator should produce 500 FE, got " + generator.getPowerMadeLastTick());
        helper.assertTrue(generator.getEnergyHandler().getEnergyStored() == 500,
                "generated power should enter internal buffer");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void blackHoleGeneratorRejectsIndirectOrbit(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        saveAndRestore(config, helper, () -> {
            config.blackHolePowerMultiplier = 1f;
            config.defaultItemTimeBlackHole = 20;
        });
        StellarBody hole = registerStar(manager, "uc_bh_indirect", true);
        Planet planet = unboundPlanet(manager, "uc_bh_indirect_p", hole);
        station(server, 135, planet);
        BlockPos controller = stationControllerPos(135);
        TileBlackHoleGenerator generator = placeBlackHoleGenerator(helper, space, controller);
        if (!generator.isEnabled()) generator.toggleEnabled();
        helper.assertTrue(generator.getItemHandler().insertItem(0, new ItemStack(Items.COAL, 1), false).isEmpty(),
                "generator should accept fuel");
        for (int i = 0; i < 20; i++) generator.tick(space);
        helper.assertTrue(!generator.getItemHandler().getStackInSlot(0).isEmpty(),
                "indirect black hole orbit must not consume fuel");
        helper.assertTrue(generator.getPowerMadeLastTick() == 0, "indirect orbit must generate no power");
        helper.assertTrue(generator.getEnergyHandler().getEnergyStored() == 0, "no energy should be stored");
        helper.assertTrue(!generator.isProducingPower(), "generator should not be active");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void blackHoleGeneratorSuppressedDuringWarp(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        saveAndRestore(config, helper, () -> {
            config.blackHolePowerMultiplier = 1f;
            config.defaultItemTimeBlackHole = 20;
            config.travelTimeMultiplier = 1f;
        });
        StellarBody hole = registerStar(manager, "uc_bh_warp", true);
        StellarBody other = registerStar(manager, "uc_bh_warp_target", false);
        SpaceStation station = station(server, 136, hole);
        helper.assertTrue(station.registerWarpCore(station.getSpawnLocation()), "warp core should register");
        helper.assertTrue(station.addFuel(1000) == 1000, "fuel should be accepted");
        helper.assertTrue(station.setDestination(other), "warp destination should be accepted");
        helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS,
                "warp from black hole should begin, got " + station.canWarp());
        helper.assertTrue(station.isWarping(), "station should be warping");
        BlockPos controller = stationControllerPos(136);
        TileBlackHoleGenerator generator = placeBlackHoleGenerator(helper, space, controller);
        if (!generator.isEnabled()) generator.toggleEnabled();
        helper.assertTrue(generator.getItemHandler().insertItem(0, new ItemStack(Items.COAL, 1), false).isEmpty(),
                "generator should accept fuel");
        for (int i = 0; i < 10; i++) generator.tick(space);
        helper.assertTrue(!generator.getItemHandler().getStackInSlot(0).isEmpty(),
                "warping station must not consume fuel");
        helper.assertTrue(generator.getPowerMadeLastTick() == 0, "warping orbit must generate no power");
        helper.assertTrue(generator.getEnergyHandler().getEnergyStored() == 0, "no energy should be stored while warping");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void microwaveReceiverRejectsSatelliteOnAnotherPlanet(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        saveAndRestore(config, helper, () -> config.microwaveRecieverMulitplier = 1f);
        Planet receiverPlanet = unboundPlanet(manager, "uc_mw_foreign_p", null);
        Planet satellitePlanet = unboundPlanet(manager, "uc_mw_foreign_q", null);
        MicrowaveSatellite satellite = (MicrowaveSatellite) manager.createSatellite(BuiltinSatellites.SOLAR_ENERGY);
        satellite.configure(0, 1000, 0);
        charge(satellite, 100);
        satellitePlanet.addSatellite(satellite);
        station(server, 137, receiverPlanet);
        BlockPos controller = stationControllerPos(137);
        TileMicrowaveReciever receiver = placeMicrowaveReciever(helper, space, controller);
        ItemStack chip = ItemRegister.satelliteChip(satellite.getId());
        helper.assertTrue(receiver.getItemHandler().insertItem(0, chip, false).isEmpty(),
                "receiver input should accept satellite chip");
        if (!receiver.isEnabled()) receiver.toggleEnabled();
        receiver.tick(space);
        helper.assertTrue(receiver.getPowerMadeLastTick() == 0, "foreign satellite must not feed this receiver");
        helper.assertTrue(satellite.getEnergyStored() == 100, "foreign satellite charge must not be consumed");
        helper.assertTrue(receiver.getEnergyHandler().getEnergyStored() == 0, "receiver should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void microwaveReceiverCountsDuplicateChipsOnce(GameTestHelper helper) {
        ServerLevel space = spaceLevel(helper);
        MinecraftServer server = space.getServer();
        DimensionManager manager = DimensionManager.get(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        saveAndRestore(config, helper, () -> config.microwaveRecieverMulitplier = 1f);
        FixedInsolationPlanet planet = new FixedInsolationPlanet(testId("uc_mw_dup_p"));
        manager.registerPlanet(planet);
        MicrowaveSatellite satellite = (MicrowaveSatellite) manager.createSatellite(BuiltinSatellites.SOLAR_ENERGY);
        satellite.configure(0, 1000, 0);
        charge(satellite, 50);
        planet.addSatellite(satellite);
        station(server, 138, planet);
        BlockPos controller = stationControllerPos(138);
        TileMicrowaveReciever receiver = placeMicrowaveReciever(helper, space, controller);
        ItemStack chip = ItemRegister.satelliteChip(satellite.getId());
        helper.assertTrue(receiver.getItemHandler().insertItem(0, chip, false).isEmpty(), "first chip should insert");
        helper.assertTrue(receiver.getItemHandler().insertItem(1, chip.copy(), false).isEmpty(), "second chip should insert");
        if (!receiver.isEnabled()) receiver.toggleEnabled();
        receiver.tick(space);
        helper.assertTrue(receiver.getPowerMadeLastTick() == 100,
                "one satellite charge with two chips should give 100 FE, got " + receiver.getPowerMadeLastTick());
        helper.assertTrue(satellite.getEnergyStored() == 0, "satellite charge should be drained once");
        helper.assertTrue(receiver.getEnergyHandler().getEnergyStored() == 100, "receiver should store 100 FE");
        helper.succeed();
    }
}
