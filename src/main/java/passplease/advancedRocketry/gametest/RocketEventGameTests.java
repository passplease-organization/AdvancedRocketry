package passplease.advancedRocketry.gametest;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.SPACE_A;
import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.requiredLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.RocketEvent;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.RocketComputer;
import passplease.advancedRocketry.tile.infrastructure.RocketPort;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;
import passplease.advancedRocketry.tile.station.TileLandingPad;

/**
 * Server-side tests for RocketEvent posting, launch cancellation and disassembly semantics.
 * Cross-dimension flights, crash/landing trajectories, unmanned missions, elevators,
 * uninvolved pad docking and reconnect cases require fixtures outside this static suite.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class RocketEventGameTests {
    private static final BlockPos BUILDER = new BlockPos(32, 4, 40);
    private static final int TOWER_HEIGHT = 13;

    private record UnitConfig(float buildSpeedMultiplier, double rocketThrustMultiplier,
                              double fuelCapacityMultiplier, boolean rocketRequireFuel,
                              boolean gravityAffectsFuel, int orbit, int stationClearanceHeight) {
        static UnitConfig capture() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            return new UnitConfig(c.buildSpeedMultiplier, c.rocketThrustMultiplier, c.fuelCapacityMultiplier,
                    c.rocketRequireFuel, c.gravityAffectsFuel, c.orbit, c.stationClearanceHeight);
        }

        void restore() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.buildSpeedMultiplier = buildSpeedMultiplier;
            c.rocketThrustMultiplier = rocketThrustMultiplier;
            c.fuelCapacityMultiplier = fuelCapacityMultiplier;
            c.rocketRequireFuel = rocketRequireFuel;
            c.gravityAffectsFuel = gravityAffectsFuel;
            c.orbit = orbit;
            c.stationClearanceHeight = stationClearanceHeight;
        }
    }

    private static void prepareUnitConfig(GameTestHelper helper) {
        UnitConfig snapshot = UnitConfig.capture();
        GameTestSupport.onFinish(helper, snapshot::restore);
        ARConfiguration c = ARConfiguration.getCurrentConfig();
        c.buildSpeedMultiplier = 1f;
        c.rocketThrustMultiplier = 1.0;
        c.fuelCapacityMultiplier = 1.0;
        c.rocketRequireFuel = true;
        c.gravityAffectsFuel = true;
        c.orbit = 1000;
        c.stationClearanceHeight = 1000;
    }

    private static ServerPlayer spawnPlayer(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().mayBuild = true;
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
        return player;
    }

    /** 5x5 floor, 13-high tower on the north edge and builder on the south edge. */
    private static BlockPos placeTallPad(ServerLevel level, BlockPos builder) {
        RocketGameTestSupport.load(level, builder);
        level.setBlock(builder, BlockRegister.ROCKET_BUILDER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
        BlockPos floorOrigin = builder.below().north();
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < 5; z++) {
                level.setBlock(floorOrigin.offset(x, 0, -z),
                        BlockRegister.LAUNCHPAD.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos tower = floorOrigin.offset(0, 0, -5);
        for (int y = 0; y < TOWER_HEIGHT; y++) {
            level.setBlock(tower.above(y), BlockRegister.STRUCTURE_TOWER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        TileRocketBuilder tile = (TileRocketBuilder) level.getBlockEntity(builder);
        if (tile == null || tile.refresh(level) != MultiBlockController.Validation.VALID) {
            throw new IllegalStateException("tall launch pad failed to assemble at " + builder);
        }
        return floorOrigin.above();
    }

    private static void holdChunk(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        level.getChunkSource().addRegionTicket(TicketType.FORCED, chunk, 3, chunk);
        GameTestSupport.onFinish(helper, () -> level.getChunkSource().removeRegionTicket(TicketType.FORCED, chunk, 3, chunk));
    }

    private static int totalFuel(RocketEntity rocket) {
        int total = 0;
        var propulsion = rocket.propulsion();
        for (int i = 0; i < propulsion.getTanks(); i++) total += propulsion.getFluidInTank(i).getAmount();
        return total;
    }

    private static void assertTallRocketStructure(GameTestHelper helper, ServerLevel level, BlockPos builder) {
        BlockPos base = RocketGameTestSupport.rocketBase(builder);
        helper.assertTrue(level.getBlockState(base).is(BlockRegister.ADVANCED_ROCKET_MOTOR.get()),
                "rocket motor should remain at " + base);
        for (int i = 1; i <= 10; i++) {
            helper.assertTrue(level.getBlockState(base.above(i)).is(BlockRegister.FUEL_TANK.get()),
                    "fuel tank should remain at " + base.above(i));
        }
        BlockPos computer = base.above(11);
        helper.assertTrue(level.getBlockState(computer).is(BlockRegister.GUIDANCE_COMPUTER.get()),
                "guidance computer should remain at " + computer);
        helper.assertTrue(level.getBlockEntity(computer) instanceof RocketComputer,
                "guidance computer block entity should remain at " + computer);
    }

    private static void clearStationPad(ServerLevel level, BlockPos floorOrigin, BlockPos towerBase, BlockPos base) {
        for (int y = 0; y < 12; y++) level.setBlock(base.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (int y = 0; y < TOWER_HEIGHT; y++) level.setBlock(towerBase.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < 5; z++) {
                level.setBlock(floorOrigin.offset(x, 0, -z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    static final class Recorder {
        final ServerLevel level;
        final UUID vehicleId;
        final boolean cancelPreLaunch;
        final boolean blockJoin;
        final List<String> order = new ArrayList<>();
        int assembled, preLaunch, cancelled, launch, inOrbit, reached, deorbiting, landed, crashed, dismantled;
        int missionStarted, missionReturned, blockedJoinCount;
        boolean preLaunchOperatorPresent;
        ServerPlayer preLaunchOperator;
        RocketEvent.LaunchCancelled.Reason cancelReason;
        BlockPos dismantledOrigin;

        Recorder(ServerLevel level, UUID vehicleId, boolean cancelPreLaunch, boolean blockJoin) {
            this.level = level;
            this.vehicleId = vehicleId;
            this.cancelPreLaunch = cancelPreLaunch;
            this.blockJoin = blockJoin;
        }

        boolean matches(RocketEvent event) {
            return event.getLevel() == level && (vehicleId == null || vehicleId.equals(event.getVehicleId()));
        }

        @SubscribeEvent
        public void onAssembled(RocketEvent.Assembled event) {
            if (matches(event)) {
                assembled++;
                order.add("assembled");
            }
        }

        @SubscribeEvent
        public void onPreLaunch(RocketEvent.PreLaunch event) {
            if (!matches(event)) return;
            preLaunch++;
            order.add("prelaunch");
            preLaunchOperatorPresent = true;
            preLaunchOperator = event.getOperator();
            if (cancelPreLaunch) event.setCanceled(true);
        }

        @SubscribeEvent
        public void onLaunchCancelled(RocketEvent.LaunchCancelled event) {
            if (matches(event)) {
                cancelled++;
                order.add("cancelled");
                cancelReason = event.getReason();
            }
        }

        @SubscribeEvent
        public void onLaunch(RocketEvent.Launch event) {
            if (matches(event)) {
                launch++;
                order.add("launch");
            }
        }

        @SubscribeEvent
        public void onInOrbit(RocketEvent.InOrbit event) {
            if (matches(event)) {
                inOrbit++;
                order.add("inorbit");
            }
        }

        @SubscribeEvent
        public void onReached(RocketEvent.Reached event) {
            if (matches(event)) {
                reached++;
                order.add("reached");
            }
        }

        @SubscribeEvent
        public void onDeorbiting(RocketEvent.Deorbiting event) {
            if (matches(event)) {
                deorbiting++;
                order.add("deorbiting");
            }
        }

        @SubscribeEvent
        public void onLanded(RocketEvent.Landed event) {
            if (matches(event)) {
                landed++;
                order.add("landed");
            }
        }

        @SubscribeEvent
        public void onCrashed(RocketEvent.Crashed event) {
            if (matches(event)) {
                crashed++;
                order.add("crashed");
            }
        }

        @SubscribeEvent
        public void onDismantled(RocketEvent.Dismantled event) {
            if (matches(event)) {
                dismantled++;
                order.add("dismantled");
                dismantledOrigin = event.getOrigin();
            }
        }

        @SubscribeEvent
        public void onMissionStarted(RocketEvent.MissionStarted event) {
            if (matches(event)) {
                missionStarted++;
                order.add("missionstarted");
            }
        }

        @SubscribeEvent
        public void onMissionReturned(RocketEvent.MissionReturned event) {
            if (matches(event)) {
                missionReturned++;
                order.add("missionreturned");
            }
        }

        @SubscribeEvent
        public void onJoin(EntityJoinLevelEvent event) {
            if (blockJoin && event.getLevel() == level && event.getEntity() instanceof RocketEntity) {
                blockedJoinCount++;
                event.setCanceled(true);
            }
        }

        void attach(GameTestHelper helper) {
            NeoForge.EVENT_BUS.register(this);
            GameTestSupport.onFinish(helper, () -> NeoForge.EVENT_BUS.unregister(this));
        }
    }

    @GameTest(template = "large")
    public static void assembleRollbackRestoresBlocksWithoutAssembled(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        placeTallPad(level, builder);
        RocketGameTestSupport.placeFlightRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        Recorder recorder = new Recorder(level, null, false, true);
        recorder.attach(helper);
        TileRocketBuilder tile = (TileRocketBuilder) level.getBlockEntity(builder);
        helper.assertTrue(RocketEntity.assemble(player, tile).isEmpty(),
                "blocking the rocket entity join should fail assembly");
        helper.assertTrue(recorder.blockedJoinCount == 1,
                "rocket join should be intercepted once, got " + recorder.blockedJoinCount);
        helper.assertTrue(recorder.assembled == 0,
                "failed assembly must not post Assembled, got " + recorder.assembled);
        assertTallRocketStructure(helper, level, builder);
        helper.assertTrue(RocketGameTestSupport.rockets(level, builder).isEmpty(),
                "rolled-back assembly must not leave a rocket entity");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 240)
    public static void launchCancelledByPreLaunchLeavesRocketParked(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        level.setBlock(base.east(), BlockRegister.SEAT.get().defaultBlockState(), Block.UPDATE_ALL);
        RocketGameTestSupport.placeFlightRocket(level, builder,
                RocketGameTestSupport.planetChip(DimensionManager.EARTH));
        ServerPlayer player = spawnPlayer(helper, level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        helper.assertTrue(rocket.stats() != null && rocket.stats().seats().size() == 1,
                "assembled rocket should expose one seat");
        RocketGameTestSupport.fillFuel(rocket);
        helper.assertTrue(player.startRiding(rocket), "player should board the seated rocket");
        Recorder recorder = new Recorder(level, rocket.getUUID(), true, false);
        recorder.attach(helper);
        double y0 = rocket.getY();
        BlockPos pos0 = rocket.blockPosition().immutable();
        int fuel0 = totalFuel(rocket);
        rocket.command(player);
        helper.assertTrue(recorder.preLaunch == 1, "PreLaunch should be posted once, got " + recorder.preLaunch);
        helper.assertTrue(recorder.preLaunchOperatorPresent && recorder.preLaunchOperator == player,
                "PreLaunch operator should be the boarding player");
        helper.assertTrue(recorder.cancelled == 0 && recorder.launch == 0,
                "cancelled PreLaunch must not emit LaunchCancelled or Launch");
        helper.assertTrue(rocket.parked() && !rocket.airborne(), "rejected launch should stay parked");
        helper.assertTrue(rocket.getY() == y0 && rocket.blockPosition().equals(pos0),
                "rejected launch must not move the rocket");
        helper.assertTrue(totalFuel(rocket) == fuel0, "rejected launch must not consume fuel");
        helper.runAfterDelay(201, () -> {
            helper.assertTrue(recorder.preLaunch == 1, "PreLaunch should not repeat, got " + recorder.preLaunch);
            helper.assertTrue(recorder.cancelled == 0 && recorder.launch == 0,
                    "rejected launch must still have no Launch/LaunchCancelled");
            helper.assertTrue(rocket.parked() && !rocket.airborne(), "rocket should remain parked after 201 ticks");
            helper.assertTrue(rocket.getY() == y0 && rocket.blockPosition().equals(pos0),
                    "parked rocket should stay on the pad");
            helper.assertTrue(totalFuel(rocket) == fuel0, "fuel should remain unchanged after 201 ticks");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 240)
    public static void redstoneMonitorStartsCountdownWithNullOperatorAndLaunches(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        RocketGameTestSupport.placeFlightRocket(level, builder,
                RocketGameTestSupport.planetChip(DimensionManager.EARTH));
        ServerPlayer player = spawnPlayer(helper, level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        helper.assertTrue(rocket.stats() != null && rocket.stats().seats().isEmpty(),
                "unmanned rocket should expose no seats");
        RocketGameTestSupport.fillFuel(rocket);
        BlockPos monitorPos = base.east();
        level.setBlock(monitorPos, BlockRegister.MONITORING_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
        RocketPort port = (RocketPort) level.getBlockEntity(monitorPos);
        helper.assertTrue(port != null, "monitoring station should expose a RocketPort");
        helper.assertTrue(port.bind(rocket), "monitor should bind the parked rocket");
        port.tick(level);
        Recorder recorder = new Recorder(level, rocket.getUUID(), false, false);
        recorder.attach(helper);
        helper.assertTrue(recorder.preLaunch == 0 && recorder.launch == 0,
                "unpowered monitor tick must not launch");
        BlockPos redstonePos = monitorPos.east();
        level.setBlock(redstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        port.tick(level);
        helper.assertTrue(recorder.preLaunch == 1,
                "rising redstone edge should post PreLaunch once, got " + recorder.preLaunch);
        helper.assertTrue(recorder.preLaunchOperatorPresent && recorder.preLaunchOperator == null,
                "redstone PreLaunch operator should be null");
        helper.assertTrue(recorder.launch == 0 && recorder.cancelled == 0,
                "countdown should start without Launch or cancellation yet");
        helper.assertFalse(rocket.parked(), "rocket should leave parked state during countdown");
        helper.runAfterDelay(210, () -> {
            helper.assertTrue(recorder.preLaunch == 1, "PreLaunch should not repeat, got " + recorder.preLaunch);
            helper.assertTrue(recorder.launch == 1, "Launch should be posted once, got " + recorder.launch);
            helper.assertTrue(recorder.cancelled == 0, "redstone countdown must not cancel");
            helper.assertTrue(recorder.order.size() == 2
                            && recorder.order.get(0).equals("prelaunch")
                            && recorder.order.get(1).equals("launch"),
                    "event order should be PreLaunch then Launch, got " + recorder.order);
            helper.assertTrue(rocket.airborne(), "rocket should be airborne after Launch");
            helper.assertTrue(recorder.inOrbit == 0 && recorder.reached == 0,
                    "rocket should not enter orbit in this test window");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 260)
    public static void manualCommandCancelsCountdownOnceWithoutLaunch(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        level.setBlock(base.east(), BlockRegister.SEAT.get().defaultBlockState(), Block.UPDATE_ALL);
        RocketGameTestSupport.placeFlightRocket(level, builder,
                RocketGameTestSupport.planetChip(DimensionManager.EARTH));
        ServerPlayer player = spawnPlayer(helper, level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        helper.assertTrue(rocket.stats() != null && rocket.stats().seats().size() == 1,
                "assembled rocket should expose one seat");
        RocketGameTestSupport.fillFuel(rocket);
        helper.assertTrue(player.startRiding(rocket), "player should board the seated rocket");
        Recorder recorder = new Recorder(level, rocket.getUUID(), false, false);
        recorder.attach(helper);
        rocket.command(player);
        helper.assertTrue(recorder.preLaunch == 1, "manual command should post PreLaunch once");
        helper.assertTrue(recorder.cancelled == 0 && recorder.launch == 0,
                "countdown should start before the second command");
        helper.assertFalse(rocket.parked(), "rocket should leave parked state during countdown");
        double y0 = rocket.getY();
        BlockPos pos0 = rocket.blockPosition().immutable();
        int fuel0 = totalFuel(rocket);
        helper.runAfterDelay(1, () -> rocket.command(player));
        helper.runAfterDelay(220, () -> {
            helper.assertTrue(recorder.preLaunch == 1, "manual cancel must not repeat PreLaunch, got " + recorder.preLaunch);
            helper.assertTrue(recorder.cancelled == 1, "manual cancel should post LaunchCancelled once, got " + recorder.cancelled);
            helper.assertTrue(recorder.cancelReason == RocketEvent.LaunchCancelled.Reason.MANUAL,
                    "cancel reason should be MANUAL, got " + recorder.cancelReason);
            helper.assertTrue(recorder.launch == 0, "manual cancel must not emit Launch");
            helper.assertTrue(rocket.parked() && !rocket.airborne(), "manually cancelled rocket should stay parked");
            helper.assertTrue(rocket.getY() == y0 && rocket.blockPosition().equals(pos0),
                    "manually cancelled rocket must not move");
            helper.assertTrue(totalFuel(rocket) == fuel0, "manual cancel must not consume fuel");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 60)
    public static void pilotLeavingCancelsCountdownOnce(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        level.setBlock(base.east(), BlockRegister.SEAT.get().defaultBlockState(), Block.UPDATE_ALL);
        RocketGameTestSupport.placeFlightRocket(level, builder,
                RocketGameTestSupport.planetChip(DimensionManager.EARTH));
        ServerPlayer player = spawnPlayer(helper, level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        helper.assertTrue(rocket.stats() != null && rocket.stats().seats().size() == 1,
                "assembled rocket should expose one seat");
        RocketGameTestSupport.fillFuel(rocket);
        helper.assertTrue(player.startRiding(rocket), "player should board the seated rocket");
        Recorder recorder = new Recorder(level, rocket.getUUID(), false, false);
        recorder.attach(helper);
        rocket.command(player);
        helper.assertTrue(recorder.preLaunch == 1 && recorder.cancelled == 0 && recorder.launch == 0,
                "countdown should start before the pilot leaves");
        double y0 = rocket.getY();
        int fuel0 = totalFuel(rocket);
        player.stopRiding();
        helper.assertTrue(recorder.cancelled == 1,
                "leaving the seat should post LaunchCancelled once, got " + recorder.cancelled);
        helper.assertTrue(recorder.preLaunch == 1, "pilot leaving must not post another PreLaunch");
        helper.assertTrue(recorder.cancelReason == RocketEvent.LaunchCancelled.Reason.PILOT_LEFT,
                "cancel reason should be PILOT_LEFT, got " + recorder.cancelReason);
        helper.assertTrue(recorder.launch == 0, "pilot leaving must not emit Launch");
        helper.assertTrue(rocket.parked() && !rocket.airborne(), "rocket should be parked after pilot leaves");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(recorder.cancelled == 1, "pilot-leaving cancel should not repeat");
            helper.assertTrue(recorder.launch == 0, "pilot-leaving cancel must stay launch-free");
            helper.assertTrue(rocket.parked() && !rocket.airborne(), "rocket should stay parked");
            helper.assertTrue(rocket.getDeltaMovement().lengthSqr() < 1e-8,
                    "cancelled rocket should have no velocity, got " + rocket.getDeltaMovement());
            helper.assertTrue(rocket.getY() == y0, "cancelled rocket must not move vertically");
            helper.assertTrue(totalFuel(rocket) == fuel0, "pilot-leaving cancel must not consume fuel");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 260)
    public static void targetLossBeforeIgnitionCancelsWithValidationFailed(GameTestHelper helper) {
        prepareUnitConfig(helper);
        MinecraftServer server = helper.getLevel().getServer();
        requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(server);
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        int stationId = RocketGameTestSupport.nextStationId();
        SpaceStation station = PlanetMachineGameTestSupport.stationIn(server, SPACE_A, stationId, earth);
        station.setCreated(true);
        GameTestSupport.onFinish(helper, () -> {
            try {
                manager.getStationManager().unregister(station);
            } catch (RuntimeException ignored) {
            }
        });
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        level.setBlock(base.east(), BlockRegister.SEAT.get().defaultBlockState(), Block.UPDATE_ALL);
        ItemStack chip = new ItemStack(ItemRegister.STATION_CHIP.get());
        CustomData.update(DataComponents.CUSTOM_DATA, chip,
                data -> data.put(FlightPlan.KEY, new FlightPlan(SPACE_A.location(), stationId, 0, 0).save()));
        helper.assertTrue(FlightPlan.accepts(chip), "station chip should hold a valid flight plan");
        RocketGameTestSupport.placeFlightRocket(level, builder, chip);
        ServerPlayer player = spawnPlayer(helper, level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        helper.assertTrue(rocket.stats() != null && rocket.stats().seats().size() == 1,
                "assembled rocket should expose one seat");
        RocketGameTestSupport.fillFuel(rocket);
        helper.assertTrue(player.startRiding(rocket), "player should board the seated rocket");
        Recorder recorder = new Recorder(level, rocket.getUUID(), false, false);
        recorder.attach(helper);
        rocket.command(player);
        helper.assertTrue(recorder.preLaunch == 1, "command should post PreLaunch once");
        helper.assertTrue(recorder.cancelled == 0 && recorder.launch == 0,
                "countdown should start while the station target is reachable");
        helper.assertFalse(rocket.parked(), "rocket should leave parked state during countdown");
        double y0 = rocket.getY();
        BlockPos pos0 = rocket.blockPosition().immutable();
        helper.runAfterDelay(1, () -> station.setCreated(false));
        helper.runAfterDelay(220, () -> {
            helper.assertTrue(recorder.preLaunch == 1,
                    "final validation must not post a second PreLaunch, got " + recorder.preLaunch);
            helper.assertTrue(recorder.cancelled == 1,
                    "target loss should cancel the countdown once, got " + recorder.cancelled);
            helper.assertTrue(recorder.cancelReason == RocketEvent.LaunchCancelled.Reason.VALIDATION_FAILED,
                    "cancel reason should be VALIDATION_FAILED, got " + recorder.cancelReason);
            helper.assertTrue(recorder.launch == 0, "validation failure must not emit Launch");
            helper.assertFalse(station.isCreated(), "test station should remain uncreated");
            helper.assertTrue(rocket.parked() && !rocket.airborne(),
                    "rocket should be parked after final validation fails");
            helper.assertTrue(rocket.getY() == y0 && rocket.blockPosition().equals(pos0),
                    "rocket must remain on the launch pad");
            helper.succeed();
        });
    }

    @GameTest(template = "large")
    public static void disassembleEmitsDismantledWithStructureOrigin(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        RocketGameTestSupport.placeFlightRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        BlockPos expectedOrigin = rocket.stats().origin();
        helper.assertTrue(expectedOrigin.equals(base),
                "rocket stats origin should equal structure min corner " + base + ", got " + expectedOrigin);
        player.teleportTo(level, rocket.getX(), rocket.getY(), rocket.getZ(), 0f, 0f);
        Recorder recorder = new Recorder(level, rocket.getUUID(), false, false);
        recorder.attach(helper);
        helper.assertTrue(rocket.disassemble(player), "empty parked rocket should disassemble");
        helper.assertTrue(recorder.dismantled == 1,
                "Dismantled should be posted once, got " + recorder.dismantled);
        helper.assertTrue(expectedOrigin.equals(recorder.dismantledOrigin),
                "Dismantled origin should be " + expectedOrigin + ", got " + recorder.dismantledOrigin);
        helper.assertTrue(rocket.isRemoved(), "rocket entity should be removed after disassembly");
        assertTallRocketStructure(helper, level, builder);
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void disassembleFailureKeepsEntityWithoutEvent(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        BlockPos base = placeTallPad(level, builder);
        RocketGameTestSupport.placeFlightRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer player = GameTestSupport.localPlayer(level, builder);
        holdChunk(helper, level, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        BlockPos origin = rocket.stats().origin();
        level.setBlock(origin, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        GameTestSupport.onFinish(helper, () -> level.setBlock(origin, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        player.teleportTo(level, rocket.getX(), rocket.getY(), rocket.getZ(), 0f, 0f);
        Recorder recorder = new Recorder(level, rocket.getUUID(), false, false);
        recorder.attach(helper);
        helper.assertFalse(rocket.disassemble(player), "obstructed restoration cell should fail disassembly");
        helper.assertTrue(recorder.dismantled == 0,
                "failed disassembly must not post Dismantled, got " + recorder.dismantled);
        helper.assertFalse(rocket.isRemoved(), "rocket entity should remain after failed disassembly");
        helper.assertTrue(rocket.parked(), "rocket should stay parked after failed disassembly");
        helper.assertTrue(level.getBlockState(origin).is(Blocks.STONE), "obstacle should remain in place");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(recorder.dismantled == 0, "failed disassembly must still have no Dismantled");
            helper.assertFalse(rocket.isRemoved(), "rocket entity should remain after one tick");
            helper.assertTrue(rocket.parked(), "rocket should remain parked after one tick");
            helper.assertTrue(level.getBlockState(origin).is(Blocks.STONE), "obstacle should still remain");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void reservedPadSurvivesForeignDismantle(GameTestHelper helper) {
        prepareUnitConfig(helper);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(server);
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        int stationId = RocketGameTestSupport.nextStationId();
        SpaceStation station = PlanetMachineGameTestSupport.stationIn(server, SPACE_A, stationId, earth);
        station.setCreated(true);
        BlockPos floorOrigin = SpaceGameTestSupport.center(stationId).offset(4, 0, 10);
        BlockPos towerBase = floorOrigin.offset(0, 0, -5);
        BlockPos builder = floorOrigin.south().above();
        BlockPos base = floorOrigin.above();
        SpaceGameTestSupport.loadChunkAt(space, floorOrigin);
        SpaceGameTestSupport.loadChunkAt(space, towerBase);
        SpaceGameTestSupport.loadChunkAt(space, builder);
        GameTestSupport.onFinish(helper, () -> {
            clearStationPad(space, floorOrigin, towerBase, base);
            try {
                manager.getStationManager().unregister(station);
            } catch (RuntimeException ignored) {
            }
        });
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < 5; z++) {
                BlockPos pos = floorOrigin.offset(x, 0, -z);
                BlockState state = pos.equals(floorOrigin)
                        ? BlockRegister.LANDING_PAD.get().defaultBlockState()
                        : BlockRegister.LAUNCHPAD.get().defaultBlockState();
                space.setBlock(pos, state, Block.UPDATE_ALL);
            }
        }
        helper.assertTrue(space.getBlockEntity(floorOrigin) instanceof TileLandingPad,
                "landing pad block entity should exist at " + floorOrigin);
        helper.assertTrue(station.getLandingPad(floorOrigin).isPresent(),
                "station should register the landing pad at " + floorOrigin);
        for (int y = 0; y < TOWER_HEIGHT; y++) {
            space.setBlock(towerBase.above(y), BlockRegister.STRUCTURE_TOWER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        space.setBlock(builder, BlockRegister.ROCKET_BUILDER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
        TileRocketBuilder tile = (TileRocketBuilder) space.getBlockEntity(builder);
        helper.assertTrue(tile != null && tile.refresh(space) == MultiBlockController.Validation.VALID,
                "station pad fixture should form a valid launch pad at " + builder);
        UUID other = UUID.randomUUID();
        helper.assertTrue(station.reserveLandingPad(space, floorOrigin, other, new BlockPos(1, 12, 1)).isPresent(),
                "empty station pad should accept a reservation for another rocket");
        helper.assertTrue(other.equals(station.getLandingPad(floorOrigin).orElseThrow().occupant()),
                "pad reservation should store the booking UUID");
        RocketGameTestSupport.placeFlightRocket(space, builder, ItemStack.EMPTY);
        ServerPlayer player = spawnPlayer(helper, space, builder);
        holdChunk(helper, space, base);
        RocketEntity rocket = RocketGameTestSupport.assemble(space, builder, player);
        GameTestSupport.onFinish(helper, () -> {
            if (!rocket.isRemoved()) rocket.discard();
        });
        helper.assertTrue(base.equals(rocket.stats().origin()),
                "station rocket should start at pad base " + base + ", got " + rocket.stats().origin());
        helper.assertTrue(other.equals(station.getLandingPad(floorOrigin).orElseThrow().occupant()),
                "assembling a foreign rocket must not overwrite the pad reservation");
        player.teleportTo(space, rocket.getX(), rocket.getY(), rocket.getZ(), 0f, 0f);
        Recorder recorder = new Recorder(space, rocket.getUUID(), false, false);
        recorder.attach(helper);
        helper.assertTrue(rocket.disassemble(player), "parked foreign rocket should disassemble");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(recorder.dismantled == 1,
                    "Dismantled should be posted once, got " + recorder.dismantled);
            helper.assertTrue(other.equals(station.getLandingPad(floorOrigin).orElseThrow().occupant()),
                    "dismantling a foreign rocket must not release or replace the reservation, occupant="
                            + station.getLandingPad(floorOrigin).orElseThrow().occupant());
            helper.assertTrue(rocket.isRemoved(), "rocket entity should be removed after disassembly");
            assertTallRocketStructure(helper, space, builder);
            helper.succeed();
        });
    }
}
