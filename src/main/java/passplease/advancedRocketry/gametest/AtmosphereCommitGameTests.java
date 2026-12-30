package passplease.advancedRocketry.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereSpreader;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereTraversal;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.atmosphere.SealRules;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;
import passplease.advancedRocketry.block.BlockDoor2;
import passplease.advancedRocketry.block.BlockOxygenVent;
import passplease.advancedRocketry.block.BlockRedstoneEmitter;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/**
 * Server-side tests for atmosphere region commits, shared refreshes and block review batching.
 * Tick-sensitive cases advance the real handler and machine entry points synchronously so counts
 * are deterministic; cases requiring chunk unload, restart, Aeronautics or client state are omitted.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class AtmosphereCommitGameTests {
    static final int ROOM_SIZE = 9 * 3 * 7;
    static final int HALF_ROOM_SIZE = 4 * 3 * 7;
    static final int EXPANDED_ROOM_SIZE = HALF_ROOM_SIZE * 2 + 2;

    static final BlockPos ROOM_VENT = new BlockPos(2, 3, 9);
    static final BlockPos ROOM_VENT_EAST = new BlockPos(12, 3, 9);
    static final BlockPos ROOM_POWER = new BlockPos(1, 3, 9);
    static final BlockPos ROOM_POWER_EAST = new BlockPos(13, 3, 9);
    static final BlockPos ROOM_CENTER = new BlockPos(7, 3, 9);
    static final BlockPos ROOM_DETECTOR = new BlockPos(2, 3, 10);
    static final BlockPos ROOM_COBWEB = new BlockPos(7, 3, 9);
    static final BlockPos ROOM_BUTTON = new BlockPos(7, 2, 9);
    static final BlockPos DOOR_LOWER = new BlockPos(7, 2, 9);
    static final BlockPos DOOR_UPPER = new BlockPos(7, 3, 9);
    static final BlockPos LEFT_ROOM_CENTER = new BlockPos(4, 3, 9);
    static final BlockPos RIGHT_ROOM_CENTER = new BlockPos(10, 3, 9);

    private record ConfigSnapshot(boolean oxygen, double consumption, double power, int size,
                                  boolean scrubberCartridge, List<Block> torchBlocks) {
        static ConfigSnapshot capture() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            return new ConfigSnapshot(c.enableOxygen, c.oxygenVentConsumptionMult, c.oxygenVentPowerMultiplier,
                    c.oxygenVentSize, c.scrubberRequiresCartrige, new ArrayList<>(c.torchBlocks));
        }
        void restore() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.enableOxygen = oxygen;
            c.oxygenVentConsumptionMult = consumption;
            c.oxygenVentPowerMultiplier = power;
            c.oxygenVentSize = size;
            c.scrubberRequiresCartrige = scrubberCartridge;
            c.torchBlocks.clear();
            c.torchBlocks.addAll(torchBlocks);
        }
    }

    static void prepareAtmosphere(GameTestHelper helper) {
        ConfigSnapshot config = ConfigSnapshot.capture();
        ServerLevel level = helper.getLevel();
        boolean required = AtmosphereRegister.requiresOxygenSupport(level);
        Optional<IAtmosphere.IAtmosphereHolder> previousAtmosphere = AtmosphereHandler.getDefaultAtmosphere(level);
        GameTestSupport.onFinish(helper, () -> {
            config.restore();
            AtmosphereHandler.clearLevel(level);
            previousAtmosphere.ifPresent(holder -> AtmosphereHandler.setDefaultAtmosphere(level, holder));
            if (!required) AtmosphereRegister.removeOxygenRequiredLevel(level.dimension());
        });
        if (!required) AtmosphereRegister.addOxygenRequiredLevel(level.dimension());
        ARConfiguration c = ARConfiguration.getCurrentConfig();
        c.enableOxygen = true;
        c.oxygenVentConsumptionMult = 1.0;
        c.oxygenVentPowerMultiplier = 1.0;
        c.oxygenVentSize = 32;
        c.scrubberRequiresCartrige = true;
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
        helper.assertTrue(AtmosphereHandler.getDefaultAtmosphere(level).isPresent(),
                "vacuum default atmosphere should be bound to the test level");
    }

    static void buildShell(GameTestHelper helper) {
        GameTestSupport.fill(helper, 2, 1, 5, 12, 5, 13, Blocks.STONE);
        GameTestSupport.fill(helper, 3, 2, 6, 11, 4, 12, Blocks.AIR);
    }

    static void placeVent(GameTestHelper helper, BlockPos ventPos, Direction facing, BlockPos powerPos) {
        helper.setBlock(ventPos, BlockRegister.OXYGEN_VENT.get().defaultBlockState()
                .setValue(BlockOxygenVent.FACING, facing));
        helper.setBlock(powerPos, Blocks.REDSTONE_BLOCK);
        TileOxygenVent vent = helper.getBlockEntity(ventPos);
        fillVent(vent);
    }

    static void fillVent(TileOxygenVent vent) {
        int filled = vent.getFluidHandler().fill(new FluidStack(FluidsRegister.fluidOxygen, TileOxygenVent.TANK_CAPACITY),
                IFluidHandler.FluidAction.EXECUTE);
        if (filled != TileOxygenVent.TANK_CAPACITY)
            throw new IllegalStateException("vent tank rejected oxygen: " + filled);
        GameTestSupport.charge(vent.getEnergyStorage(), TileOxygenVent.ENERGY_CAPACITY);
    }

    static void placeDoor(GameTestHelper helper, BlockPos lower, Direction facing, boolean open) {
        helper.setBlock(lower, BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                .setValue(BlockDoor2.FACING, facing)
                .setValue(BlockDoor2.HALF, DoubleBlockHalf.LOWER)
                .setValue(BlockDoor2.OPEN, open));
        helper.setBlock(lower.above(), BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                .setValue(BlockDoor2.FACING, facing)
                .setValue(BlockDoor2.HALF, DoubleBlockHalf.UPPER)
                .setValue(BlockDoor2.OPEN, open));
    }

    static void placeDetector(GameTestHelper helper, BlockPos pos, int target) {
        helper.setBlock(pos, BlockRegister.ATMOSPHERE_DETECTOR.get().defaultBlockState()
                .setValue(BlockRedstoneEmitter.TARGET, target));
    }

    static void machineTick(GameTestHelper helper, TileOxygenVent vent) {
        BlockPos abs = vent.getBlockPos();
        TileOxygenVent.serverTick(helper.getLevel(), abs, helper.getLevel().getBlockState(abs), vent);
    }

    static void handlerTick(GameTestHelper helper) {
        AtmosphereHandler.onServerTick(new ServerTickEvent.Post(() -> false, helper.getLevel().getServer()));
    }

    static BlockState floorButton(Block button) {
        return button.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH);
    }

    static ServerPlayer commandPlayer(GameTestHelper helper) {
        return GameTestSupport.localPlayer(helper.getLevel());
    }

    static int sealCommand(GameTestHelper helper, ServerPlayer player, String option) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS));
        CommandSourceStack source = player.createCommandSourceStack().withPermission(4);
        var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
        try {
            var parsed = dispatcher.parse("ar addsolidblockoverride " + option, source);
            helper.assertFalse(parsed.getReader().canRead(), "seal command should fully parse");
            return dispatcher.execute(parsed);
        } catch (CommandSyntaxException e) {
            throw new AssertionError("seal command failed", e);
        }
    }

    static void restoreGlassRule(GameTestHelper helper) {
        SealRules rules = SealRules.get(helper.getLevel());
        helper.assertTrue(rules != null, "SealRules are not bound to the test level");
        if (rules == null) return;
        var id = BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        SealRules.Rule previous = rules.rule(id);
        GameTestSupport.onFinish(helper, () -> rules.set(id, previous));
    }

    static List<net.minecraft.world.entity.item.ItemEntity> dropsNear(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(helper.absolutePos(relative)).inflate(3.0));
    }

    static boolean detectorPowered(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.is(BlockRegister.ATMOSPHERE_DETECTOR.get()) && state.getValue(BlockRedstoneEmitter.POWERED);
    }

    static final class SearchRecorder {
        final Map<AtmospherePosition, Integer> visits = new HashMap<>();

        void wrap(Runnable action) {
            AtmosphereTraversal.observeSearch(position -> visits.merge(position, 1, Integer::sum), () -> {
                action.run();
                return Boolean.TRUE;
            });
        }

        int total() {
            int total = 0;
            for (int count : visits.values()) total += count;
            return total;
        }

        int maxVisits() {
            int max = 0;
            for (int count : visits.values()) max = Math.max(max, count);
            return max;
        }

        void clear() {
            visits.clear();
        }
    }

    static final class ReviewRecorder {
        final ServerLevel level;
        final List<AtmosphereHandler.BlockReview> events = new ArrayList<>();

        ReviewRecorder(GameTestHelper helper) {
            this.level = helper.getLevel();
        }

        @SubscribeEvent
        public void onReview(AtmosphereHandler.BlockReview event) {
            if (event.position.level() == level) events.add(event);
        }

        void attach(GameTestHelper helper) {
            NeoForge.EVENT_BUS.register(this);
            GameTestSupport.onFinish(helper, () -> NeoForge.EVENT_BUS.unregister(this));
        }
    }

    static final class NotifyRecorder {
        final ServerLevel level;
        final BlockPos abs;
        int count;

        NotifyRecorder(GameTestHelper helper, BlockPos abs) {
            this.level = helper.getLevel();
            this.abs = abs;
        }

        @SubscribeEvent
        public void onNotify(BlockEvent.NeighborNotifyEvent event) {
            if (event.getLevel() == level && event.getPos().equals(abs)) count++;
        }

        void attach(GameTestHelper helper) {
            NeoForge.EVENT_BUS.register(this);
            GameTestSupport.onFinish(helper, () -> NeoForge.EVENT_BUS.unregister(this));
        }
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void stableRoomKeepsRegionWithoutNewSearch(GameTestHelper helper) {
        prepareAtmosphere(helper);
        buildShell(helper);
        helper.setBlock(new BlockPos(5, 3, 5), Blocks.GLASS);
        placeDoor(helper, new BlockPos(12, 2, 8), Direction.EAST, false);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        TileOxygenVent vent = helper.getBlockEntity(ROOM_VENT);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent should run in the sealed room");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE,
                "expected " + ROOM_SIZE + " sealed room cells, got " + AtmosphereHandler.getAtmosphereSize(vent));
        int energyBefore = vent.getEnergyStored();
        int oxygenBefore = vent.getOxygenAmount();
        SearchRecorder search = new SearchRecorder();
        for (int i = 0; i < 257; i++) {
            search.wrap(() -> machineTick(helper, vent));
            search.wrap(() -> handlerTick(helper));
        }
        helper.assertTrue(search.total() == 0, "stable room must not search again, visited " + search.total());
        helper.assertTrue(vent.isRunning(), "vent should keep running after 257 ticks");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE,
                "stable room region must remain active");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                helper.absolutePos(ROOM_CENTER)).isPresent(), "room center should remain pressurized");
        helper.assertTrue(vent.getEnergyStored() == energyBefore - 257,
                "vent should consume one FE per working tick, before=" + energyBefore
                        + " after=" + vent.getEnergyStored());
        helper.assertTrue(vent.getOxygenAmount() == oxygenBefore - 2 * 257,
                "vent should consume oxygen by room size each working tick, before=" + oxygenBefore
                        + " after=" + vent.getOxygenAmount());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void internalDecorationDoesNotSearchOrNotifyDetector(GameTestHelper helper) {
        prepareAtmosphere(helper);
        buildShell(helper);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        placeDetector(helper, ROOM_DETECTOR, 1);
        TileOxygenVent vent = helper.getBlockEntity(ROOM_VENT);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE, "room should be sealed");
        helper.assertTrue(detectorPowered(helper, ROOM_DETECTOR),
                "detector targeting pressurized air should power in the supplied room");
        NotifyRecorder notify = new NotifyRecorder(helper, helper.absolutePos(ROOM_DETECTOR));
        notify.attach(helper);
        notify.count = 0;
        ServerLevel level = helper.getLevel();
        BlockPos decorAbs = helper.absolutePos(ROOM_CENTER);
        helper.setBlock(ROOM_CENTER, Blocks.STONE);
        AtmosphereHandler.onBlockChanged(level, decorAbs);
        helper.setBlock(ROOM_CENTER, Blocks.AIR);
        AtmosphereHandler.onBlockChanged(level, decorAbs);
        SearchRecorder search = new SearchRecorder();
        for (int i = 0; i < 2; i++) {
            search.wrap(() -> machineTick(helper, vent));
            search.wrap(() -> handlerTick(helper));
        }
        helper.assertTrue(search.total() == 0,
                "internal decoration must not trigger a search, visited " + search.total());
        helper.assertTrue(notify.count == 0,
                "detector must not receive a pressure-loss state change, updates=" + notify.count);
        helper.assertTrue(detectorPowered(helper, ROOM_DETECTOR), "detector should stay powered");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE,
                "room region should stay active after decoration");
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 312)
    public static void openingDoorExpandsRegionWithoutVacuumCallback(GameTestHelper helper) {
        GameTestSupport.retry(helper, 3, 100, AtmosphereCommitGameTests::openingDoorExpandsRegionWithoutVacuumCallbackAttempt);
    }

    private static void openingDoorExpandsRegionWithoutVacuumCallbackAttempt(GameTestHelper helper) {
        prepareAtmosphere(helper);
        buildShell(helper);
        GameTestSupport.fill(helper, 7, 2, 6, 7, 4, 12, Blocks.STONE);
        placeDoor(helper, DOOR_LOWER, Direction.EAST, false);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        placeDetector(helper, ROOM_DETECTOR, 1);
        ServerLevel level = helper.getLevel();
        TileOxygenVent vent = helper.getBlockEntity(ROOM_VENT);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == HALF_ROOM_SIZE,
                "closed door should keep only the source room, got " + AtmosphereHandler.getAtmosphereSize(vent));
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(LEFT_ROOM_CENTER)).isPresent(),
                "source room should be pressurized before opening the door");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(RIGHT_ROOM_CENTER)).isEmpty(),
                "far room should stay at the vacuum default before opening the door");
        helper.assertTrue(detectorPowered(helper, ROOM_DETECTOR), "detector should start powered");
        NotifyRecorder notify = new NotifyRecorder(helper, helper.absolutePos(ROOM_DETECTOR));
        notify.attach(helper);
        notify.count = 0;
        SearchRecorder search = new SearchRecorder();
        placeDoor(helper, DOOR_LOWER, Direction.EAST, true);
        AtmosphereHandler.onBlockChanged(level, helper.absolutePos(DOOR_LOWER));
        AtmosphereHandler.onBlockChanged(level, helper.absolutePos(DOOR_UPPER));
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(LEFT_ROOM_CENTER)).isPresent(),
                "old room should keep its committed atmosphere before the machine runs");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(RIGHT_ROOM_CENTER)).isEmpty(),
                "new room should wait for recomputation");
        search.wrap(() -> machineTick(helper, vent));
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == EXPANDED_ROOM_SIZE,
                "expanded room should cover both rooms and open door cells, got "
                        + AtmosphereHandler.getAtmosphereSize(vent));
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(LEFT_ROOM_CENTER)).isPresent()
                        && AtmosphereHandler.getAtmosphere(level, helper.absolutePos(RIGHT_ROOM_CENTER)).isPresent(),
                "both rooms should be pressurized after commit");
        helper.assertTrue(detectorPowered(helper, ROOM_DETECTOR), "detector should remain powered after expansion");
        search.wrap(() -> handlerTick(helper));
        helper.assertTrue(search.total() == EXPANDED_ROOM_SIZE,
                "door expansion should perform one faithful search, visited " + search.total());
        helper.assertTrue(search.maxVisits() == 1, "expanded search should visit each cell once");
        helper.assertTrue(notify.count == 0,
                "detector must not receive a vacuum callback during expansion, updates=" + notify.count);
        helper.assertTrue(detectorPowered(helper, ROOM_DETECTOR), "detector should stay powered after server tick");
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 312)
    public static void sharedRoomRefreshSearchesOnceAndConservesResources(GameTestHelper helper) {
        GameTestSupport.retry(helper, 3, 100, AtmosphereCommitGameTests::sharedRoomRefreshSearchesOnceAndConservesResourcesAttempt);
    }

    private static void sharedRoomRefreshSearchesOnceAndConservesResourcesAttempt(GameTestHelper helper) {
        prepareAtmosphere(helper);
        buildShell(helper);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        placeVent(helper, ROOM_VENT_EAST, Direction.WEST, ROOM_POWER_EAST);
        TileOxygenVent first = helper.getBlockEntity(ROOM_VENT);
        TileOxygenVent second = helper.getBlockEntity(ROOM_VENT_EAST);
        first.whenChunkLoaded();
        second.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(first) == ROOM_SIZE
                        && AtmosphereHandler.getAtmosphereSize(second) == ROOM_SIZE,
                "both vents should publish the shared sealed room");
        int firstEnergy = first.getEnergyStored();
        int firstOxygen = first.getOxygenAmount();
        int secondEnergy = second.getEnergyStored();
        int secondOxygen = second.getOxygenAmount();
        restoreGlassRule(helper);
        ServerPlayer player = commandPlayer(helper);
        for (String option : new String[]{"allow", "deny", "allow"}) {
            int result = sealCommand(helper, player, option);
            helper.assertTrue(result == 1, "seal command " + option + " should change the glass rule, got " + result);
        }
        SearchRecorder search = new SearchRecorder();
        search.wrap(() -> handlerTick(helper));
        search.wrap(() -> handlerTick(helper));
        helper.assertTrue(search.total() == ROOM_SIZE,
                "shared room refresh should search once, visited " + search.total());
        helper.assertTrue(search.maxVisits() == 1, "shared search should visit each room cell once");
        helper.assertTrue(first.getEnergyStored() == firstEnergy && first.getOxygenAmount() == firstOxygen,
                "forced refresh must not consume first vent resources");
        helper.assertTrue(second.getEnergyStored() == secondEnergy && second.getOxygenAmount() == secondOxygen,
                "forced refresh must not consume second vent resources");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(first) == ROOM_SIZE
                        && AtmosphereHandler.getAtmosphereSize(second) == ROOM_SIZE,
                "both vents should keep the shared region");
        Set<IAtmosphereSpreader> spreaders = AtmosphereHandler.getSpreaders(helper.getLevel(),
                helper.absolutePos(ROOM_CENTER));
        helper.assertTrue(spreaders.contains(first) && spreaders.contains(second),
                "both vents should remain bound to the shared room");
        helper.assertTrue(first.isRunning() && second.isRunning(), "both vents should keep running");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void dividingWallSplitsTwoVentRegions(GameTestHelper helper) {
        prepareAtmosphere(helper);
        buildShell(helper);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        placeVent(helper, ROOM_VENT_EAST, Direction.WEST, ROOM_POWER_EAST);
        TileOxygenVent left = helper.getBlockEntity(ROOM_VENT);
        TileOxygenVent right = helper.getBlockEntity(ROOM_VENT_EAST);
        left.whenChunkLoaded();
        right.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(left) == ROOM_SIZE
                        && AtmosphereHandler.getAtmosphereSize(right) == ROOM_SIZE,
                "connected room should be covered by both vents before division");
        GameTestSupport.fill(helper, 7, 2, 6, 7, 4, 12, Blocks.STONE);
        handlerTick(helper);
        handlerTick(helper);
        restoreGlassRule(helper);
        ServerPlayer player = commandPlayer(helper);
        int result = sealCommand(helper, player, "allow");
        helper.assertTrue(result == 1, "seal command should trigger forced refresh, got " + result);
        SearchRecorder search = new SearchRecorder();
        search.wrap(() -> handlerTick(helper));
        search.wrap(() -> handlerTick(helper));
        helper.assertTrue(search.total() == HALF_ROOM_SIZE * 2,
                "each half should be searched once, visited " + search.total());
        helper.assertTrue(search.maxVisits() == 1, "each half cell should be visited once");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(left) == HALF_ROOM_SIZE
                        && AtmosphereHandler.getAtmosphereSize(right) == HALF_ROOM_SIZE,
                "each vent should cover only its own half, got "
                        + AtmosphereHandler.getAtmosphereSize(left) + "/"
                        + AtmosphereHandler.getAtmosphereSize(right));
        ServerLevel level = helper.getLevel();
        Set<IAtmosphereSpreader> leftAt = AtmosphereHandler.getSpreaders(level,
                helper.absolutePos(LEFT_ROOM_CENTER));
        Set<IAtmosphereSpreader> rightAt = AtmosphereHandler.getSpreaders(level,
                helper.absolutePos(RIGHT_ROOM_CENTER));
        helper.assertTrue(leftAt.contains(left) && !leftAt.contains(right),
                "left half should belong only to the left vent");
        helper.assertTrue(rightAt.contains(right) && !rightAt.contains(left),
                "right half should belong only to the right vent");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, helper.absolutePos(LEFT_ROOM_CENTER)).isPresent()
                        && AtmosphereHandler.getAtmosphere(level, helper.absolutePos(RIGHT_ROOM_CENTER)).isPresent(),
                "each room half should have an active pressurized atmosphere");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 60)
    public static void blockReviewsRespectBatchLimit(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        GameTestSupport.fill(helper, 2, 1, 2, 22, 5, 22, Blocks.STONE);
        GameTestSupport.fill(helper, 3, 2, 3, 21, 4, 21, Blocks.AIR);
        placeVent(helper, new BlockPos(2, 3, 12), Direction.EAST, new BlockPos(1, 3, 12));
        placeVent(helper, new BlockPos(22, 3, 12), Direction.WEST, new BlockPos(23, 3, 12));
        List<BlockPos> cobwebs = new ArrayList<>();
        for (int x = 5; x <= 14; x++)
            for (int y = 2; y <= 4; y++)
                for (int z = 5; z <= 14; z++) {
                    BlockPos rel = new BlockPos(x, y, z);
                    helper.setBlock(rel, Blocks.COBWEB);
                    cobwebs.add(rel);
                }
        helper.assertTrue(cobwebs.size() == 300, "fixture should place 300 non-air ventilated cells");
        TileOxygenVent first = helper.getBlockEntity(new BlockPos(2, 3, 12));
        TileOxygenVent second = helper.getBlockEntity(new BlockPos(22, 3, 12));
        first.whenChunkLoaded();
        second.whenChunkLoaded();
        int roomCells = 19 * 3 * 19;
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(first) == roomCells
                        && AtmosphereHandler.getAtmosphereSize(second) == roomCells,
                "both vents should discover the large sealed room");
        ReviewRecorder reviews = new ReviewRecorder(helper);
        reviews.attach(helper);
        handlerTick(helper);
        handlerTick(helper);
        reviews.events.clear();
        handlerTick(helper);
        helper.assertTrue(reviews.events.isEmpty(), "initial review queue should be drained");
        for (BlockPos rel : cobwebs)
            helper.assertTrue(helper.getBlockState(rel).is(Blocks.COBWEB), "setup must keep cobwebs intact");
        SearchRecorder search = new SearchRecorder();
        search.wrap(() -> AtmosphereHandler.updateAtmosphere(first));
        search.wrap(() -> AtmosphereHandler.updateAtmosphere(second));
        helper.assertTrue(search.total() == roomCells * 2,
                "both vents should search the same room once each, visited " + search.total());
        helper.assertTrue(search.maxVisits() == 2, "each cell should be visited once per source");
        Set<BlockPos> expected = new HashSet<>();
        for (BlockPos rel : cobwebs) expected.add(helper.absolutePos(rel));
        handlerTick(helper);
        List<BlockPos> firstBatch = new ArrayList<>();
        for (AtmosphereHandler.BlockReview event : reviews.events) firstBatch.add(event.position.pos());
        helper.assertTrue(firstBatch.size() == 256,
                "first server tick should review 256 positions, got " + firstBatch.size());
        helper.assertTrue(new HashSet<>(firstBatch).size() == firstBatch.size(),
                "first batch must not repeat positions");
        for (BlockPos pos : firstBatch)
            helper.assertTrue(expected.contains(pos), "unexpected review position " + pos);
        reviews.events.clear();
        handlerTick(helper);
        List<BlockPos> secondBatch = new ArrayList<>();
        for (AtmosphereHandler.BlockReview event : reviews.events) secondBatch.add(event.position.pos());
        helper.assertTrue(secondBatch.size() == 44,
                "second server tick should review the remaining 44 positions, got " + secondBatch.size());
        Set<BlockPos> all = new HashSet<>(firstBatch);
        all.addAll(secondBatch);
        helper.assertTrue(all.size() == 300 && all.equals(expected),
                "two review batches should cover each of the 300 positions exactly once");
        for (BlockPos pos : expected)
            helper.assertTrue(level.getBlockState(pos).is(Blocks.COBWEB),
                    "block review must not mutate inert room blocks at " + pos);
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void reviewReadsFinalAtmosphereAfterSameTickRestore(GameTestHelper helper) {
        prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        buildShell(helper);
        helper.setBlock(ROOM_COBWEB, Blocks.COBWEB);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        TileOxygenVent vent = helper.getBlockEntity(ROOM_VENT);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE, "room should be sealed");
        ReviewRecorder reviews = new ReviewRecorder(helper);
        reviews.attach(helper);
        handlerTick(helper);
        reviews.events.clear();
        handlerTick(helper);
        helper.assertTrue(reviews.events.isEmpty(), "initial review queue should be settled");
        AtmosphereHandler.removeAtmosphere(vent);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE,
                "vent should republish the room in the same tick");
        handlerTick(helper);
        helper.assertTrue(reviews.events.size() == 1,
                "remove and restore in one tick should yield one review, got " + reviews.events.size());
        AtmosphereHandler.BlockReview review = reviews.events.get(0);
        helper.assertTrue(review.position.pos().equals(helper.absolutePos(ROOM_COBWEB)),
                "review should target the non-air cell, got " + review.position.pos());
        helper.assertTrue(review.atmosphere.isPresent(), "review should read the final atmosphere");
        long expected = AtmosphereRegister.pressurizedAir().toLong();
        helper.assertTrue(review.atmosphere.get().toLong() == expected,
                "review should observe pressurized air rather than transient vacuum");
        helper.assertTrue(AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(level,
                        helper.absolutePos(ROOM_COBWEB))).map(IAtmosphere.IAtmosphereHolder::toLong)
                        .orElse(0L) == expected,
                "effective atmosphere at the reviewed cell should be pressurized air");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void powerLossRevokesRegionAndReviewsBlockWithVacuum(GameTestHelper helper) {
        prepareAtmosphere(helper);
        buildShell(helper);
        helper.setBlock(ROOM_COBWEB, Blocks.COBWEB);
        placeVent(helper, ROOM_VENT, Direction.EAST, ROOM_POWER);
        TileOxygenVent vent = helper.getBlockEntity(ROOM_VENT);
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == ROOM_SIZE, "room should start sealed");
        helper.assertTrue(vent.isRunning(), "vent should start running");
        ReviewRecorder reviews = new ReviewRecorder(helper);
        reviews.attach(helper);
        handlerTick(helper);
        reviews.events.clear();
        handlerTick(helper);
        helper.assertTrue(reviews.events.isEmpty(), "initial review queue should be settled");
        long vacuum = AtmosphereHandler.getDefaultAtmosphere(helper.getLevel())
                .orElseThrow(() -> new AssertionError("missing vacuum default")).toLong();
        helper.setBlock(ROOM_POWER, Blocks.AIR);
        machineTick(helper, vent);
        handlerTick(helper);
        helper.assertFalse(vent.isRunning(), "vent without power should stop");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == 0,
                "stopped vent should revoke its region");
        helper.assertTrue(reviews.events.size() == 1,
                "revoked region should review its single non-air cell, got " + reviews.events.size());
        AtmosphereHandler.BlockReview review = reviews.events.get(0);
        helper.assertTrue(review.position.pos().equals(helper.absolutePos(ROOM_COBWEB)),
                "review should target the non-air cell");
        helper.assertTrue(review.atmosphere.isPresent(), "vacuum default should be visible to review");
        helper.assertTrue(review.atmosphere.get().toLong() == vacuum,
                "review should observe the vacuum default after revocation");
        helper.assertTrue(AtmosphereHandler.getAtmosphere(helper.getLevel(),
                        helper.absolutePos(ROOM_COBWEB)).isEmpty(),
                "revoked cell should have no local atmosphere override");
        helper.succeed();
    }
}
