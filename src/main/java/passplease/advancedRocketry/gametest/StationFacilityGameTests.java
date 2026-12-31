package passplease.advancedRocketry.gametest;

import java.util.LinkedHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.FacilityMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.FluidsRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.item.ItemLinker;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.ItemStationChip;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.rocket.RocketPayload;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.stations.StationModule;
import passplease.advancedRocketry.tile.RocketComputer;
import passplease.advancedRocketry.tile.TileStationAssembler;
import passplease.advancedRocketry.tile.infrastructure.RocketPort;
import passplease.advancedRocketry.tile.multiblock.TileRailgun;
import passplease.advancedRocketry.tile.station.StationControl;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;
import static passplease.advancedRocketry.gametest.RocketGameTestSupport.*;

/** Server-side station controls, station assembly and rocket ground facilities. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class StationFacilityGameTests {
    private static final BlockPos BUILDER = new BlockPos(32, 4, 40);

    private record StationFixture(ServerLevel level, SpaceStation station, Planet origin, StellarBody star, BlockPos pos) {}

    private static StationFixture stationFixture(GameTestHelper helper, String path) {
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        ServerLevel level = requiredLevel(helper, SPACE_A);
        StellarBody star = new StellarBody(testId(path + "_star"), path);
        star.setTemperature(100);
        manager.registerStar(star);
        Planet origin = new Planet(testId(path + "_origin"), path);
        origin.setStar(star);
        origin.setInitiallyKnown(true);
        origin.orbitalDist = 100;
        manager.registerPlanet(origin);
        int id = nextStationId();
        SpaceStation station = stationIn(level.getServer(), SPACE_A, id, origin);
        station.setCreated(true);
        BlockPos pos = stationControllerPos(id);
        SpaceGameTestSupport.loadChunkAt(level, pos);
        GameTestSupport.onFinish(helper, () -> {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            try { manager.getStationManager().unregister(station); } catch (RuntimeException ignored) {}
        });
        return new StationFixture(level, station, origin, star, pos);
    }

    private static ServerPlayer stationPlayer(GameTestHelper helper, StationFixture fixture) {
        return GameTestSupport.localPlayer(fixture.level, fixture.pos);
    }

    private static StationControl placeControl(StationFixture fixture, net.minecraft.world.level.block.Block block) {
        fixture.level.setBlock(fixture.pos, block.defaultBlockState(), 3);
        return (StationControl) fixture.level.getBlockEntity(fixture.pos);
    }

    private static void useLinker(ServerPlayer player, ServerLevel level, BlockPos pos, boolean sneak) {
        player.setShiftKeyDown(sneak);
        ItemStack linker = player.getMainHandItem();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        linker.onItemUseFirst(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void altitudeManualRaisesTarget(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_alt_manual");
        StationControl control = placeControl(fixture, BlockRegister.ALTITUDE_CONTROLLER.get());
        fixture.station.setTargetOrbitalDistance(185);
        float before = fixture.station.getOrbitalDistance();
        ServerPlayer player = stationPlayer(helper, fixture);
        helper.assertTrue(control.press(player, 3), "manual +10 should be accepted");
        helper.assertTrue(fixture.station.getTargetOrbitalDistance() == 190,
                "target should become 190, got " + fixture.station.getTargetOrbitalDistance());
        // Remote station chunks need not be ticking in the GameTest overworld.
        control.tick(fixture.level);
        helper.assertTrue(fixture.station.getOrbitalDistance() > before,
                "current distance should increase toward the target");
        helper.assertTrue(fixture.station.getOrbitalDistance() <= 190.01f,
                "current distance must not pass the target");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void altitudeForwardRedstone(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_alt_fwd");
        restoreSignalOnFinish(helper, fixture);
        StationControl control = placeControl(fixture, BlockRegister.ALTITUDE_CONTROLLER.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        helper.assertTrue(control.press(player, 4), "mode button should enter forward redstone");
        int[] signals = {0, 7, 15};
        int[] targets = {4, 95, 190};
        for (int i = 0; i < signals.length; i++) {
            setSignal(fixture, signals[i]);
            control.tick(fixture.level);
            helper.assertTrue(fixture.station.getTargetOrbitalDistance() == targets[i],
                    "forward signal " + signals[i] + " should set target " + targets[i]
                            + ", got " + fixture.station.getTargetOrbitalDistance());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void altitudeReverseRedstone(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_alt_rev");
        restoreSignalOnFinish(helper, fixture);
        StationControl control = placeControl(fixture, BlockRegister.ALTITUDE_CONTROLLER.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        helper.assertTrue(control.press(player, 4) && control.press(player, 4), "mode should reach reverse");
        int[] signals = {0, 7, 15};
        int[] targets = {190, 108, 4};
        for (int i = 0; i < signals.length; i++) {
            setSignal(fixture, signals[i]);
            control.tick(fixture.level);
            helper.assertTrue(fixture.station.getTargetOrbitalDistance() == targets[i],
                    "reverse signal " + signals[i] + " should set target " + targets[i]
                            + ", got " + fixture.station.getTargetOrbitalDistance());
        }
        helper.succeed();
    }

    private static void restoreSignalOnFinish(GameTestHelper helper, StationFixture fixture) {
        BlockPos side = fixture.pos.east();
        var original = fixture.level.getBlockState(side);
        var below = fixture.level.getBlockState(side.below());
        GameTestSupport.onFinish(helper, () -> {
            fixture.level.setBlock(side.below(), below, 3);
            fixture.level.setBlock(side, original, 3);
        });
    }

    private static void setSignal(StationFixture fixture, int signal) {
        BlockPos side = fixture.pos.east();
        if (signal <= 0) fixture.level.setBlock(side, Blocks.AIR.defaultBlockState(), 3);
        else if (signal >= 15) fixture.level.setBlock(side, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        else {
            // An isolated dust wire immediately recalculates its strength to zero.
            fixture.level.setBlock(side.below(), Blocks.STONE.defaultBlockState(), 3);
            fixture.level.setBlock(side, Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWER, signal), 3);
        }
        if (fixture.level.getBestNeighborSignal(fixture.pos) != signal)
            throw new IllegalStateException("station test could not supply redstone strength " + signal);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void gravityApproachesForwardTarget(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_grav");
        restoreSignalOnFinish(helper, fixture);
        fixture.station.setGravitationalMultiplier(1.0f);
        fixture.station.setTargetGravity(100);
        StationControl control = placeControl(fixture, BlockRegister.GRAVITY_CONTROLLER.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        helper.assertTrue(control.press(player, 4), "gravity controller should enter forward mode");
        setSignal(fixture, 10);
        control.tick(fixture.level);
        helper.assertTrue(fixture.station.getTargetGravity() == 70,
                "signal 10 should set gravity target 70, got " + fixture.station.getTargetGravity());
        helper.assertTrue(Math.abs(fixture.station.getGravitationalMultiplier() - 0.999f) < 0.0002f,
                "one tick should move gravity to about 0.999, got " + fixture.station.getGravitationalMultiplier());
        for (int i = 0; i < 310; i++) control.tick(fixture.level);
        helper.assertTrue(Math.abs(fixture.station.getGravitationalMultiplier() - 0.70f) < 0.0002f,
                "gravity should settle at 0.70, got " + fixture.station.getGravitationalMultiplier());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void orientationYPlusSetsYawRate(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_orient");
        StationControl control = placeControl(fixture, BlockRegister.ORIENTATION_CONTROLLER.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        helper.assertTrue(control.press(player, 3), "Y+ should be accepted");
        control.tick(fixture.level);
        control.tick(fixture.level);
        helper.assertTrue(Math.abs(fixture.station.getRotationState(Direction.Axis.Y).getAngularVelocity() - 1 / 72000d) < 1e-12,
                "Y angular velocity should be 1/72000, got "
                        + fixture.station.getRotationState(Direction.Axis.Y).getAngularVelocity());
        helper.assertTrue(fixture.station.getRotationState(Direction.Axis.X).getAngularVelocity() == 0
                        && fixture.station.getRotationState(Direction.Axis.Z).getAngularVelocity() == 0,
                "X and Z should stay still");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void anchoredStationIgnoresAltitudeAndOrientation(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_anchor");
        fixture.station.setElevatorAnchor(fixture.pos.above(), true, fixture.level.getGameTime());
        helper.assertTrue(fixture.station.isAnchored(), "elevator anchor should lock the station");
        float distance = fixture.station.getOrbitalDistance();
        StationControl altitude = placeControl(fixture, BlockRegister.ALTITUDE_CONTROLLER.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        helper.assertFalse(altitude.press(player, 3), "anchored altitude button should be rejected");
        fixture.level.setBlock(fixture.pos, BlockRegister.ORIENTATION_CONTROLLER.get().defaultBlockState(), 3);
        StationControl orientation = (StationControl) fixture.level.getBlockEntity(fixture.pos);
        helper.assertFalse(orientation.press(player, 3), "anchored orientation button should be rejected");
        for (int i = 0; i < 20; i++) {
            altitude.tick(fixture.level);
            orientation.tick(fixture.level);
        }
        helper.assertTrue(fixture.station.getOrbitalDistance() == distance, "anchored altitude must stay put");
        helper.assertTrue(fixture.station.getRotationState(Direction.Axis.Y).getAngularVelocity() == 0,
                "anchored rotation must stay zero");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void warpMonitorCyclesOnlyKnownBodies(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previous = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = true;
        StationFixture fixture = stationFixture(helper, "sf_warp_list");
        DimensionManager manager = DimensionManager.get(fixture.level.getServer());
        Planet known = new Planet(testId("sf_warp_known"), "known");
        known.setStar(fixture.star);
        known.setInitiallyKnown(false);
        manager.registerPlanet(known);
        Planet unknown = new Planet(testId("sf_warp_unknown"), "unknown");
        unknown.setStar(fixture.star);
        unknown.setInitiallyKnown(false);
        manager.registerPlanet(unknown);
        fixture.station.discoverPlanet(known);
        GameTestSupport.onFinish(helper, () -> config.planetsMustBeDiscovered = previous);
        StationControl control = placeControl(fixture, BlockRegister.WARP_MONITOR.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        var expected = new LinkedHashSet<ResourceLocation>();
        manager.getStars().forEach(star -> expected.add(star.getId()));
        manager.getPlanets().stream().filter(fixture.station::isPlanetKnown)
                .forEach(planet -> expected.add(planet.getId()));
        expected.remove(fixture.origin.getId());

        var seen = new LinkedHashSet<ResourceLocation>();
        for (int i = 0; i <= expected.size(); i++) {
            helper.assertTrue(control.press(player, 1), "next destination rejected at step " + i);
            var id = fixture.station.getDestination().orElseThrow().getId();
            if (i == expected.size()) {
                helper.assertTrue(id.equals(seen.getFirst()), "destination cycle should wrap to the first body");
            } else {
                helper.assertTrue(seen.add(id), "destination repeated before completing the cycle: " + id);
            }
        }
        helper.assertTrue(seen.contains(known.getId()), "known planet B should appear, saw " + seen);
        helper.assertFalse(seen.contains(fixture.origin.getId()), "current planet A must not appear");
        helper.assertFalse(seen.contains(unknown.getId()), "unknown planet C must not appear");
        helper.assertTrue(seen.equals(expected), "destination cycle should include every eligible body, got " + seen);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void warpRejectsMissingRelic(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_relic_miss");
        DimensionManager manager = DimensionManager.get(fixture.level.getServer());
        Planet target = new Planet(testId("sf_relic_target"), "relic");
        target.setStar(fixture.star);
        target.setInitiallyKnown(true);
        target.orbitalDist = 140;
        target.requiredArtifacts.add(new ItemStack(Items.DIAMOND));
        manager.registerPlanet(target);
        fixture.station.registerWarpCore(fixture.station.getSpawnLocation());
        fixture.station.addFuel(1000);
        fixture.station.setDestination(target);
        StationControl control = placeControl(fixture, BlockRegister.WARP_MONITOR.get());
        ServerPlayer player = stationPlayer(helper, fixture);
        int fuel = fixture.station.getFuelAmount();
        helper.assertTrue(control.press(player, 2), "warp button should be handled");
        helper.assertTrue(fixture.station.getFuelAmount() == fuel && !fixture.station.isWarping(),
                "missing relic must not spend fuel or start warp");
        helper.assertTrue(fixture.station.getOrbitingBody() == fixture.origin, "station should still orbit A");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void warpSucceedsWithRelic(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.travelTimeMultiplier;
        config.travelTimeMultiplier = 0f;
        StationFixture fixture = stationFixture(helper, "sf_relic_ok");
        DimensionManager manager = DimensionManager.get(fixture.level.getServer());
        Planet target = new Planet(testId("sf_relic_ok_target"), "relicok");
        target.setStar(fixture.star);
        target.setInitiallyKnown(true);
        target.orbitalDist = 140;
        target.requiredArtifacts.add(new ItemStack(Items.DIAMOND));
        manager.registerPlanet(target);
        fixture.station.registerWarpCore(fixture.station.getSpawnLocation());
        fixture.station.addFuel(1000);
        fixture.station.setDestination(target);
        StationControl control = placeControl(fixture, BlockRegister.WARP_MONITOR.get());
        control.items().setStackInSlot(0, new ItemStack(Items.DIAMOND));
        int cost = fixture.station.getTravelCost(target);
        int fuel = fixture.station.getFuelAmount();
        ServerPlayer player = stationPlayer(helper, fixture);
        GameTestSupport.onFinish(helper, () -> config.travelTimeMultiplier = previous);
        helper.assertTrue(control.press(player, 2), "warp with relic should be handled");
        helper.assertTrue(fixture.station.getFuelAmount() == fuel - cost, "warp should spend the cost once");
        helper.assertTrue(control.items().getStackInSlot(0).is(Items.DIAMOND), "relic must not be consumed");
        helper.assertTrue(fixture.station.getOrbitingBody() == target, "zero-time warp should arrive at B");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void altitudeControllerRejectsGround(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(pos, BlockRegister.ALTITUDE_CONTROLLER.get().defaultBlockState(), 3);
        StationControl control = (StationControl) helper.getLevel().getBlockEntity(pos);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), pos);
        helper.assertFalse(control.press(player, 3), "ground controller should reject +10");
        helper.assertTrue(control.status().getString().contains("no_station")
                        || control.status().equals(passplease.advancedRocketry.tile.Facility.text("no_station")),
                "status should report no station, got " + control.status());
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void stationScanDoesNotChangeChests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        placePad(level, builder, BlockRegister.STATION_BUILDER.get());
        BlockPos chestA = rocketBase(builder);
        BlockPos chestB = chestA.east();
        level.setBlock(chestA, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(chestB, Blocks.CHEST.defaultBlockState(), 3);
        ((ChestBlockEntity) level.getBlockEntity(chestA)).setItem(0, new ItemStack(Items.STONE, 7));
        TileStationAssembler assembler = (TileStationAssembler) level.getBlockEntity(builder);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        SpaceGameTestSupport.ensureServerSpace(level.getServer(), SPACE_A);
        int stations = DimensionManager.get(level.getServer()).getStationManager().getSpaceObjects(SPACE_A).size();
        helper.assertTrue(assembler.press(player, 0), "scan should run");
        helper.assertTrue(level.getBlockState(chestA).is(Blocks.CHEST) && level.getBlockState(chestB).is(Blocks.CHEST),
                "scan must leave both chests");
        helper.assertTrue(((ChestBlockEntity) level.getBlockEntity(chestA)).getItem(0).getCount() == 7,
                "scan must leave the seven stones");
        helper.assertTrue(DimensionManager.get(level.getServer()).getStationManager().getSpaceObjects(SPACE_A).size() == stations,
                "scan must not create a station");
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void stationPackCreatesModuleAndReturnsChip(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        placePad(level, builder, BlockRegister.STATION_BUILDER.get());
        BlockPos chest = rocketBase(builder);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        level.setBlock(chest.east(), BlockRegister.LANDING_PAD.get().defaultBlockState(), 3);
        ((ChestBlockEntity) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.STONE, 3));
        TileStationAssembler assembler = (TileStationAssembler) level.getBlockEntity(builder);
        assembler.items().setStackInSlot(0, new ItemStack(BlockRegister.SATELLITE_BAY.get()));
        assembler.items().setStackInSlot(1, new ItemStack(ItemRegister.STATION_CHIP.get()));
        int next = DimensionManager.get(level.getServer()).getStationManager().nextAvailableId(SPACE_A);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        helper.assertTrue(assembler.press(player, 1), "pack should run");
        helper.assertTrue(level.getBlockState(chest).isAir(), "packed chest should disappear");
        helper.assertTrue(assembler.items().getStackInSlot(1).isEmpty(), "blank chip should be consumed from the input");
        helper.assertTrue(assembler.items().getStackInSlot(3).is(ItemRegister.STATION_CHIP.get()),
                "one blank chip should return to the output");
        ItemStack module = assembler.items().getStackInSlot(2);
        helper.assertTrue(module.is(ItemRegister.STATION_MODULE.get()), "output should hold a station module");
        helper.assertTrue(StationModule.read(module, DimensionManager.SPACE_STATION).orElseThrow().stationId() == 0,
                "new module should have no station address");
        helper.assertTrue(DimensionManager.get(level.getServer()).getStationManager().nextAvailableId(SPACE_A) == next,
                "packing must not consume a station id");
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void stationPackRejectsMissingPort(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel space = requiredLevel(helper, DimensionManager.SPACE_STATION);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = new Planet(testId("sf_pack_planet"), "pack");
        manager.registerPlanet(planet);
        int id = nextStationId();
        SpaceStation station = stationIn(level.getServer(), DimensionManager.SPACE_STATION, id, planet);
        station.setCreated(true);
        GameTestSupport.onFinish(helper, () -> {
            try { manager.getStationManager().unregister(station); } catch (RuntimeException ignored) {}
        });
        BlockPos builder = helper.absolutePos(BUILDER);
        placePad(level, builder, BlockRegister.STATION_BUILDER.get());
        BlockPos stone = rocketBase(builder);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        TileStationAssembler assembler = (TileStationAssembler) level.getBlockEntity(builder);
        ItemStack chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        FlightPlan plan = new FlightPlan(DimensionManager.SPACE_STATION.location(), id, 0, 0);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, chip,
                tag -> tag.put(FlightPlan.KEY, plan.save()));
        assembler.items().setStackInSlot(0, new ItemStack(BlockRegister.SATELLITE_BAY.get()));
        assembler.items().setStackInSlot(1, chip);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        helper.assertTrue(assembler.press(player, 1), "pack attempt should be handled");
        helper.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "stone must remain");
        helper.assertTrue(assembler.items().getStackInSlot(0).is(BlockRegister.SATELLITE_BAY.get().asItem()), "bay must remain");
        helper.assertTrue(assembler.items().getStackInSlot(2).isEmpty(), "no module should be produced");
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void stationPackAddressesExistingStation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = new Planet(testId("sf_ext_planet"), "ext");
        manager.registerPlanet(planet);
        int id = nextStationId();
        SpaceStation station = stationIn(level.getServer(), DimensionManager.SPACE_STATION, id, planet);
        station.setCreated(true);
        GameTestSupport.onFinish(helper, () -> {
            try { manager.getStationManager().unregister(station); } catch (RuntimeException ignored) {}
        });
        BlockPos builder = helper.absolutePos(BUILDER);
        placePad(level, builder, BlockRegister.STATION_BUILDER.get());
        BlockPos port = rocketBase(builder);
        level.setBlock(port, BlockRegister.DOCKING_PORT.get().defaultBlockState(), 3);
        level.setBlock(port.east(), Blocks.STONE.defaultBlockState(), 3);
        TileStationAssembler assembler = (TileStationAssembler) level.getBlockEntity(builder);
        ItemStack chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        FlightPlan plan = new FlightPlan(DimensionManager.SPACE_STATION.location(), id, 0, 0);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, chip,
                tag -> tag.put(FlightPlan.KEY, plan.save()));
        assembler.items().setStackInSlot(0, new ItemStack(BlockRegister.SATELLITE_BAY.get()));
        assembler.items().setStackInSlot(1, chip.copy());
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        helper.assertTrue(assembler.press(player, 1), "extension pack should run");
        ItemStack module = assembler.items().getStackInSlot(2);
        var contents = StationModule.read(module, DimensionManager.SPACE_STATION).orElseThrow();
        helper.assertTrue(contents.stationId() == id, "module should address station " + id + ", got " + contents.stationId());
        helper.assertTrue(ItemStationChip.address(assembler.items().getStackInSlot(3)).orElseThrow().station() == id,
                "returned chip should keep the station address");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stationChipWritesAndClears(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_chip");
        ServerPlayer player = stationPlayer(helper, fixture);
        var saved = fixture.station.serializeNBT(fixture.level.registryAccess());
        saved.putUUID("owner", player.getUUID());
        fixture.station.deserializeNBT(fixture.level.registryAccess(), saved);
        ItemStack chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, chip);
        chip.use(fixture.level, player, InteractionHand.MAIN_HAND);
        var address = ItemStationChip.address(player.getMainHandItem()).orElseThrow();
        helper.assertTrue(address.station() == fixture.station.getId(), "chip should store the station id");
        helper.assertTrue(FlightPlan.accepts(player.getMainHandItem()), "written chip should be accepted by navigation");
        player.setShiftKeyDown(true);
        player.getMainHandItem().use(fixture.level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(ItemStationChip.address(player.getMainHandItem()).isEmpty(), "sneak use should clear the chip");
        helper.assertFalse(FlightPlan.accepts(player.getMainHandItem()), "blank chip should be rejected by navigation");
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void satelliteBayCapturesSingleModule(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        ItemStack module = new ItemStack(ItemRegister.STATION_MODULE.get());
        var template = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
        template.fillFromWorld(level, rocketBase(builder), new BlockPos(1, 1, 1), false, Blocks.AIR);
        StationModule.pack(module, template);
        placeBay(level, builder, module);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        RocketEntity rocket = assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> rocket.discard());
        helper.assertTrue(rocket.hasPayload(), "assembled rocket should hold the module");
        var saved = rocket.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        rocket.discard();
        RocketEntity loaded = new RocketEntity(passplease.advancedRocketry.entity.EntityRegister.ROCKET.get(), level);
        loaded.load(saved);
        helper.assertTrue(level.addFreshEntity(loaded), "reloaded rocket should enter the world");
        helper.assertTrue(loaded.hasPayload(), "reloaded rocket should keep the payload");
        loaded.discard();
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void duplicateBayPayloadRejectsAssembly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        ItemStack payload = RocketPayload.assemble(BuiltinSatellites.OPTICAL, 1, 1000, 100);
        placeBay(level, builder, payload.copy());
        BlockPos second = rocketBase(builder).west(2);
        level.setBlock(second, BlockRegister.SATELLITE_BAY.get().defaultBlockState(), 3);
        ((passplease.advancedRocketry.tile.Facility) level.getBlockEntity(second)).items().setStackInSlot(0, payload.copy());
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        helper.assertTrue(RocketEntity.assemble(player, (passplease.advancedRocketry.tile.multiblock.TileRocketBuilder) level.getBlockEntity(builder)).isEmpty(),
                "two payloads must reject assembly");
        helper.assertTrue(rockets(level, builder).isEmpty(), "no rocket entity should appear");
        helper.assertTrue(((passplease.advancedRocketry.tile.Facility) level.getBlockEntity(rocketBase(builder).east(2))).items().getStackInSlot(0).is(ItemRegister.SATELLITE.get()),
                "first bay should keep its payload");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void fuelingStationRejectsDistantRocket(GameTestHelper helper) {
        RocketEntity rocket = parkedRocket(helper);
        ServerLevel level = helper.getLevel();
        BlockPos station = rocket.blockPosition().offset(11, 0, 0);
        level.setBlock(station, BlockRegister.FUELING_STATION.get().defaultBlockState(), 3);
        RocketPort port = (RocketPort) level.getBlockEntity(station);
        helper.assertFalse(port.bind(rocket), "11 block gap should be outside the fueling range");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void linkerUnbindKeepsLoaderIdle(GameTestHelper helper) {
        RocketEntity rocket = parkedRocket(helper);
        ServerLevel level = helper.getLevel();
        BlockPos loaderPos = rocket.blockPosition().offset(3, 0, 0);
        level.setBlock(loaderPos, BlockRegister.ROCKET_LOADER.get().defaultBlockState(), 3);
        RocketPort loader = (RocketPort) level.getBlockEntity(loaderPos);
        helper.assertTrue(loader.bind(rocket), "loader should bind the nearby rocket");
        ServerPlayer player = GameTestSupport.localPlayer(level, loaderPos);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.LINKER.get()));
        useLinker(player, level, loaderPos, true);
        loader.items().setStackInSlot(0, new ItemStack(Items.STONE, 8));
        loader.tick(level);
        loader.tick(level);
        helper.assertTrue(loader.items().getStackInSlot(0).getCount() == 8, "unbound loader must keep its items");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void fuelBucketEmptiesWithoutPower(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        level.setBlock(pos, BlockRegister.FUELING_STATION.get().defaultBlockState(), 3);
        RocketPort port = (RocketPort) level.getBlockEntity(pos);
        // Use a filled rocket-fuel bucket through the item fluid capability.
        ItemStack filled = filledFuelBucket();
        port.items().setStackInSlot(0, filled);
        int energy = port.energy.getEnergyStored();
        port.tick(level);
        helper.assertTrue(port.tank.getFluidAmount() == 1000, "bucket should fill 1000 mB, got " + port.tank.getFluidAmount());
        helper.assertTrue(port.items().getStackInSlot(1).is(Items.BUCKET), "output should be an empty bucket");
        helper.assertTrue(port.energy.getEnergyStored() == energy, "unbound fueling must not spend energy");
        helper.succeed();
    }

    private static ItemStack filledFuelBucket() {
        ItemStack bucket = new ItemStack(Items.BUCKET);
        var handler = bucket.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
        if (handler == null) throw new IllegalStateException("bucket has no fluid capability");
        handler.fill(new FluidStack(FluidsRegister.fluidRocketFuel, 1000), FluidAction.EXECUTE);
        return handler.getContainer();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void fuelingFillsRemainingSpaceAndSpendsEnergy(GameTestHelper helper) {
        RocketEntity rocket = parkedRocket(helper);
        fillFuel(rocket);
        rocket.propulsion().drain(3, FluidAction.EXECUTE);
        int capacity = rocket.propulsion().getTankCapacity(0);
        // Leave exactly 3 mB free across the propulsion handler by draining until 3 remain? 
        // The TODO wants the adapted tank to have 3 mB free. Drain all but leave capacity-3.
        while (rocket.propulsion().getFluidInTank(0).getAmount() > 0) rocket.propulsion().drain(1000, FluidAction.EXECUTE);
        rocket.propulsion().fill(new FluidStack(FluidsRegister.fluidRocketFuel, rocket.propulsion().getTankCapacity(0) - 3), FluidAction.EXECUTE);
        ServerLevel level = helper.getLevel();
        BlockPos pos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(pos, BlockRegister.FUELING_STATION.get().defaultBlockState(), 3);
        RocketPort port = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(port.bind(rocket), "fueling station should bind");
        port.tank.fill(new FluidStack(FluidsRegister.fluidRocketFuel, 100), FluidAction.EXECUTE);
        port.energy.receiveEnergy(60, false);
        port.tick(level);
        port.tick(level);
        helper.assertTrue(rocket.propulsion().getFluidInTank(0).getAmount() == rocket.propulsion().getTankCapacity(0),
                "rocket tank should be full");
        helper.assertTrue(port.tank.getFluidAmount() == 97, "station should keep 97 mB, got " + port.tank.getFluidAmount());
        helper.assertTrue(port.energy.getEnergyStored() == 30, "station should keep 30 FE, got " + port.energy.getEnergyStored());
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void fuelingStopsWithoutEnoughEnergy(GameTestHelper helper) {
        RocketEntity rocket = parkedRocket(helper);
        ServerLevel level = helper.getLevel();
        BlockPos pos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(pos, BlockRegister.FUELING_STATION.get().defaultBlockState(), 3);
        RocketPort port = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(port.bind(rocket), "fueling station should bind");
        port.tank.fill(new FluidStack(FluidsRegister.fluidRocketFuel, 100), FluidAction.EXECUTE);
        port.energy.receiveEnergy(29, false);
        port.tick(level);
        port.tick(level);
        helper.assertTrue(rocket.propulsion().getFluidInTank(0).isEmpty(), "rocket fuel must stay empty");
        helper.assertTrue(port.tank.getFluidAmount() == 100 && port.energy.getEnergyStored() == 29,
                "low energy must leave fuel and power unchanged");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void itemLoaderFillsPartialSlotOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        placeCargoChest(level, builder, new ItemStack(Items.STONE, 61));
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity)
                level.getBlockEntity(rocketBase(builder).east());
        for (int slot = 1; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        int fullCount = chest.getContainerSize() * 64;
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        RocketEntity rocket = assemble(level, builder, player);
        GameTestSupport.onFinish(helper, rocket::discard);
        BlockPos pos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(pos, BlockRegister.ROCKET_LOADER.get().defaultBlockState(), 3);
        RocketPort loader = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(loader.bind(rocket), "loader should bind");
        loader.items().setStackInSlot(0, new ItemStack(Items.STONE, 32));
        loader.tick(level);
        helper.assertTrue(loader.items().getStackInSlot(0).getCount() == 29, "loader should keep 29 stones");
        helper.assertTrue(chestCount(rocket) == fullCount, "rocket chest slot should be full");
        loader.tick(level);
        helper.assertTrue(loader.items().getStackInSlot(0).getCount() == 29 && chestCount(rocket) == fullCount,
                "a full rocket must not take more stones");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void itemUnloaderEmptiesRocketChest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        placeCargoChest(level, builder, new ItemStack(Items.STONE, 12));
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        BlockPos pos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(pos, BlockRegister.ROCKET_UNLOADER.get().defaultBlockState(), 3);
        RocketPort unloader = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(unloader.bind(rocket), "unloader should bind");
        unloader.tick(level);
        helper.assertTrue(chestCount(rocket) == 0, "rocket chest should be empty");
        helper.assertTrue(unloader.items().getStackInSlot(0).getCount() == 12, "unloader should receive 12 stones");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void fluidLoaderAndUnloaderMoveCargoOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        int capacity = TileCapacity();
        placeCargoTank(level, builder, new FluidStack(net.minecraft.world.level.material.Fluids.WATER, capacity - 250));
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        fillFuel(rocket);
        int fuel = rocket.propulsion().getFluidInTank(0).getAmount();
        BlockPos loaderPos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(loaderPos, BlockRegister.ROCKET_FLUID_LOADER.get().defaultBlockState(), 3);
        RocketPort loader = (RocketPort) level.getBlockEntity(loaderPos);
        helper.assertTrue(loader.bind(rocket), "fluid loader should bind");
        loader.tank.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), FluidAction.EXECUTE);
        loader.tick(level);
        helper.assertTrue(cargoAmount(rocket) == capacity, "cargo tank should be full");
        helper.assertTrue(loader.tank.getFluidAmount() == 750, "loader should keep 750 mB");
        helper.assertTrue(rocket.propulsion().getFluidInTank(0).getAmount() == fuel, "propellant must stay unchanged");

        rocket.tanks().values().iterator().next().drain(capacity - 500, FluidAction.EXECUTE);
        BlockPos unloaderPos = rocket.blockPosition().offset(-2, 0, 0);
        level.setBlock(unloaderPos, BlockRegister.ROCKET_FLUID_UNLOADER.get().defaultBlockState(), 3);
        RocketPort unloader = (RocketPort) level.getBlockEntity(unloaderPos);
        helper.assertTrue(unloader.bind(rocket), "fluid unloader should bind");
        unloader.tick(level);
        helper.assertTrue(cargoAmount(rocket) == 0, "cargo tank should empty");
        helper.assertTrue(unloader.tank.getFluidAmount() == 500, "unloader should receive 500 mB");
        helper.assertTrue(rocket.propulsion().getFluidInTank(0).getAmount() == fuel, "propellant must stay unchanged after unload");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void loaderSideInputGatesTransfer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        placeCargoChest(level, builder, ItemStack.EMPTY);
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        BlockPos pos = rocket.blockPosition().offset(3, 0, 0);
        level.setBlock(pos, BlockRegister.ROCKET_LOADER.get().defaultBlockState(), 3);
        RocketPort loader = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(loader.bind(rocket), "loader should bind");
        ServerPlayer player = GameTestSupport.localPlayer(level, pos);
        // Cycle the north side from disabled through output to input.
        loader.press(player, 2 + Direction.NORTH.ordinal());
        loader.press(player, 2 + Direction.NORTH.ordinal());
        loader.press(player, 0); // input mode 1 = powered
        loader.items().setStackInSlot(0, new ItemStack(Items.STONE, 4));
        level.setBlock(pos.south(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        loader.tick(level);
        helper.assertTrue(loader.items().getStackInSlot(0).getCount() == 4, "south power must not transfer when north is the input");
        level.setBlock(pos.south(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        loader.tick(level);
        helper.assertTrue(chestCount(rocket) == 4, "north power should transfer the stones");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void unloaderEastOutputSignal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        placeCargoChest(level, builder, ItemStack.EMPTY);
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        BlockPos pos = rocket.blockPosition().offset(3, 0, 0);
        level.setBlock(pos, BlockRegister.ROCKET_UNLOADER.get().defaultBlockState(), 3);
        RocketPort unloader = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(unloader.bind(rocket), "unloader should bind");
        ServerPlayer player = GameTestSupport.localPlayer(level, pos);
        unloader.press(player, 2 + Direction.EAST.ordinal());
        unloader.tick(level);
        unloader.tick(level);
        helper.assertTrue(unloader.signal(Direction.EAST) == 15, "east side should emit 15");
        helper.assertTrue(unloader.signal(Direction.WEST) == 0, "west side should emit 0");
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void guidanceHatchWritesChipIntoRocket(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_nav");
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        BlockPos pos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(pos, BlockRegister.GUIDANCE_HATCH.get().defaultBlockState(), 3);
        RocketPort hatch = (RocketPort) level.getBlockEntity(pos);
        helper.assertTrue(hatch.bind(rocket), "hatch should bind");
        ItemStack chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        FlightPlan plan = new FlightPlan(SPACE_A.location(), fixture.station.getId(), 0, 0);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, chip,
                tag -> tag.put(FlightPlan.KEY, plan.save()));
        hatch.items().setStackInSlot(0, chip);
        hatch.tick(level);
        helper.assertTrue(hatch.items().getStackInSlot(0).isEmpty(), "hatch should insert the chip");
        helper.assertTrue(rocket.destination() != null && rocket.destination().station() == fixture.station.getId(),
                "rocket destination should be the station");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void guidanceHatchAutoEjectsStationChip(GameTestHelper helper) {
        StationFixture fixture = stationFixture(helper, "sf_eject");
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        ItemStack chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        FlightPlan plan = new FlightPlan(SPACE_A.location(), fixture.station.getId(), 0, 0);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, chip,
                tag -> tag.put(FlightPlan.KEY, plan.save()));
        placeFlightRocket(level, builder, chip);
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        BlockPos pos = rocket.blockPosition().offset(2, 0, 0);
        level.setBlock(pos, BlockRegister.GUIDANCE_HATCH.get().defaultBlockState(), 3);
        RocketPort hatch = (RocketPort) level.getBlockEntity(pos);
        ServerPlayer player = GameTestSupport.localPlayer(level, pos);
        hatch.press(player, 2); // auto eject bit 1
        hatch.press(player, 4); // station filter bit 4, id = 2 + 2
        helper.assertTrue(hatch.bind(rocket), "hatch should bind");
        hatch.tick(level);
        hatch.tick(level);
        hatch.tick(level);
        helper.assertTrue(hatch.items().getStackInSlot(0).is(ItemRegister.STATION_CHIP.get()), "chip should sit in the hatch");
        helper.assertTrue(rocket.navigation().getStackInSlot(0).isEmpty(), "rocket navigation should stay empty");
        helper.succeed();
    }

    @GameTest(template = "large")
    public static void stationAssemblerRejectsFarButton(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        placePad(level, builder, BlockRegister.STATION_BUILDER.get());
        level.setBlock(rocketBase(builder), Blocks.CHEST.defaultBlockState(), 3);
        TileStationAssembler assembler = (TileStationAssembler) level.getBlockEntity(builder);
        assembler.items().setStackInSlot(0, new ItemStack(BlockRegister.SATELLITE_BAY.get()));
        assembler.items().setStackInSlot(1, new ItemStack(ItemRegister.STATION_CHIP.get()));
        ServerPlayer player = playerNear(helper, level, builder);
        player.openMenu(assembler);
        helper.assertTrue(player.containerMenu instanceof FacilityMenu, "assembler menu should open");
        player.teleportTo(level, builder.getX() + 32, builder.getY(), builder.getZ(), 0, 0);
        helper.assertFalse(player.containerMenu.clickMenuButton(player, 1), "far pack button should be rejected");
        helper.assertTrue(level.getBlockState(rocketBase(builder)).is(Blocks.CHEST), "chest must remain");
        helper.assertTrue(assembler.items().getStackInSlot(0).is(BlockRegister.SATELLITE_BAY.get().asItem()), "bay must remain");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void railgunLinkerBindsReceiverThenSender(GameTestHelper helper) {
        ServerLevel planet = machineLevel(helper);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        Planet launch = resetPlanet(planet.getServer());
        int id = nextStationId();
        stationIn(space.getServer(), SPACE_A, id, launch);
        TileRailgun source = assembleRailgun(helper, planet, nextSpot(planet));
        TileRailgun receiver = assembleRailgun(helper, space, stationControllerPos(id));
        ServerPlayer player = GameTestSupport.localPlayer(planet, source.getBlockPos());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.LINKER.get()));
        // Record the receiver first by using the linker in the station world, then the sender.
        ServerPlayer spacePlayer = GameTestSupport.localPlayer(space, receiver.getBlockPos());
        spacePlayer.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem());
        useLinker(spacePlayer, space, receiver.getBlockPos(), false);
        helper.assertTrue(ItemLinker.origin(spacePlayer.getMainHandItem()).isPresent(), "linker should remember the receiver");
        player.setItemInHand(InteractionHand.MAIN_HAND, spacePlayer.getMainHandItem());
        useLinker(player, planet, source.getBlockPos(), false);
        helper.assertTrue(source.destination().orElse(null) != null
                        && source.destination().get().equals(GlobalPos.of(space.dimension(), receiver.getBlockPos())),
                "sender destination should be the receiver");
        helper.assertTrue(ItemLinker.origin(player.getMainHandItem()).isEmpty(), "successful link should clear the linker");
        helper.succeed();
    }

    private static TileRailgun assembleRailgun(GameTestHelper helper, ServerLevel level, BlockPos controller) {
        placeInWorldAt(level, controller, "railgun", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileRailgun railgun = blockEntity(level, controller, TileRailgun.class);
        helper.assertTrue(MultiBlockControllerConstruct(level, railgun), "railgun should assemble");
        return railgun;
    }

    private static boolean MultiBlockControllerConstruct(ServerLevel level, TileRailgun railgun) {
        return passplease.advancedRocketry.api.multiblock.MultiBlockController.construct(level, railgun)
                == passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation.VALID;
    }

    private static RocketEntity parkedRocket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        RocketGameTestSupport.placeFlightPad(level, builder);
        placeFlightRocket(level, builder, ItemStack.EMPTY);
        RocketEntity rocket = assemble(level, builder, GameTestSupport.localPlayer(level, builder));
        GameTestSupport.onFinish(helper, rocket::discard);
        return rocket;
    }

    private static int chestCount(RocketEntity rocket) {
        int total = 0;
        for (var inventory : rocket.inventories().values()) {
            for (int i = 0; i < inventory.getSlots(); i++) total += inventory.getStackInSlot(i).getCount();
        }
        return total;
    }

    private static int cargoAmount(RocketEntity rocket) {
        int total = 0;
        for (var tank : rocket.tanks().values()) total += tank.getFluidInTank(0).getAmount();
        return total;
    }

    private static int TileCapacity() {
        return passplease.advancedRocketry.tile.TileFluidTank.capacity();
    }
}
