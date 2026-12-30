package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.AtmosphereDetectorMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;
import passplease.advancedRocketry.atmosphere.SealRules;
import passplease.advancedRocketry.block.BlockDoor2;
import passplease.advancedRocketry.block.BlockForceFieldProjector;
import passplease.advancedRocketry.block.BlockRedstoneEmitter;
import passplease.advancedRocketry.block.BlockRegister;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class AtmosphereGameTests {
    private static void prepareAtmosphere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousOxygen = config.enableOxygen;
        boolean required = AtmosphereRegister.requiresOxygenSupport(level);
        var previousAtmosphere = AtmosphereHandler.getDefaultAtmosphere(level);
        GameTestSupport.onFinish(helper, () -> {
            AtmosphereHandler.clearLevel(level);
            previousAtmosphere.ifPresent(holder -> AtmosphereHandler.setDefaultAtmosphere(level, holder));
            if (!required) AtmosphereRegister.removeOxygenRequiredLevel(level.dimension());
            config.enableOxygen = previousOxygen;
        });
        config.enableOxygen = true;
        if (!required) AtmosphereRegister.addOxygenRequiredLevel(level.dimension());
    }

    private static BlockState doorState(Direction facing, DoubleBlockHalf half, boolean open) {
        return BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                .setValue(BlockDoor2.FACING, facing)
                .setValue(BlockDoor2.HALF, half)
                .setValue(BlockDoor2.OPEN, open);
    }

    private static BlockPos placeDoor(GameTestHelper helper, BlockPos lower, Direction facing, boolean open) {
        helper.setBlock(lower, doorState(facing, DoubleBlockHalf.LOWER, open));
        helper.setBlock(lower.above(), doorState(facing, DoubleBlockHalf.UPPER, open));
        return lower;
    }

    private static boolean doorSealed(GameTestHelper helper, BlockPos pos) {
        return BlockRegister.AIRLOCK_DOOR.get().isBlockSealed(
                new AtmospherePosition(helper.getLevel(), helper.absolutePos(pos)));
    }

    private static void placeWallPair(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos.relative(facing.getCounterClockWise()), Blocks.STONE);
        helper.setBlock(pos.relative(facing.getClockWise()), Blocks.STONE);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void emptyHandCannotOpenAirlock(GameTestHelper helper) {
        BlockPos lower = new BlockPos(5, 3, 5);
        placeDoor(helper, lower, Direction.NORTH, false);
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        BlockPos abs = helper.absolutePos(lower);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(lower, player);
        helper.assertFalse(helper.getBlockState(lower).getValue(BlockDoor2.OPEN), "empty hand must not open airlock");
        helper.assertFalse(helper.getBlockState(lower.above()).getValue(BlockDoor2.OPEN),
                "upper half must stay closed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void redstoneOpensAndClosesAirlock(GameTestHelper helper) {
        BlockPos lower = new BlockPos(5, 3, 5);
        placeDoor(helper, lower, Direction.NORTH, false);
        helper.setBlock(lower.west(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getBlockState(lower).getValue(BlockDoor2.OPEN), "redstone should open airlock");
            helper.assertTrue(helper.getBlockState(lower.above()).getValue(BlockDoor2.OPEN),
                    "upper half should open too");
            helper.setBlock(lower.west(), Blocks.AIR);
            helper.startSequence().thenExecuteAfter(2, () -> {
                helper.assertFalse(helper.getBlockState(lower).getValue(BlockDoor2.OPEN),
                        "removing redstone should close airlock");
                helper.assertFalse(helper.getBlockState(lower.above()).getValue(BlockDoor2.OPEN),
                        "upper half should close too");
                helper.succeed();
            });
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void closedDoorSealsFromAllFourFacingsWhenWedged(GameTestHelper helper) {
        int[] xs = {3, 7, 11, 14};
        Direction[] facings = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int i = 0; i < facings.length; i++) {
            BlockPos lower = new BlockPos(xs[i], 3, 5);
            placeDoor(helper, lower, facings[i], false);
            placeWallPair(helper, lower, facings[i]);
            placeWallPair(helper, lower.above(), facings[i]);
            helper.assertTrue(doorSealed(helper, lower), "closed door should seal for " + facings[i]);
            helper.assertTrue(doorSealed(helper, lower.above()), "upper half should seal for " + facings[i]);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void openDoorRequiresWallsInFrontAndBehind(GameTestHelper helper) {
        BlockPos lower = new BlockPos(5, 3, 5);
        placeDoor(helper, lower, Direction.NORTH, true);
        for (BlockPos pos : new BlockPos[] {lower, lower.above()}) {
            helper.setBlock(pos.north(), Blocks.STONE);
            helper.setBlock(pos.south(), Blocks.STONE);
        }
        helper.assertTrue(doorSealed(helper, lower), "open door with front/back walls should seal");
        helper.setBlock(lower.north(), Blocks.AIR);
        helper.assertFalse(doorSealed(helper, lower), "removing one front wall should break seal");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingDoorHalfIsNotSealed(GameTestHelper helper) {
        BlockPos lower = new BlockPos(5, 3, 5);
        placeDoor(helper, lower, Direction.NORTH, false);
        placeWallPair(helper, lower, Direction.NORTH);
        placeWallPair(helper, lower.above(), Direction.NORTH);
        helper.assertTrue(doorSealed(helper, lower), "complete door should seal");
        helper.setBlock(lower.above(), Blocks.AIR);
        helper.assertFalse(doorSealed(helper, lower), "door without upper half must not seal");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void doorAgainstWallUsesRearWallPair(GameTestHelper helper) {
        BlockPos lower = new BlockPos(5, 3, 5);
        Direction facing = Direction.NORTH;
        placeDoor(helper, lower, facing, false);
        for (BlockPos pos : new BlockPos[] {lower, lower.above()}) {
            helper.setBlock(pos.relative(facing.getCounterClockWise()).relative(facing.getOpposite()), Blocks.STONE);
            helper.setBlock(pos.relative(facing.getClockWise()).relative(facing.getOpposite()), Blocks.STONE);
        }
        helper.assertTrue(doorSealed(helper, lower), "rear-wall mounting pair should seal the door");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pipeFrameSealsInThreePlanes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] xs = {3, 8, 12};
        for (int i = 0; i < xs.length; i++) {
            BlockPos center = new BlockPos(xs[i], 4, 12);
            Direction[] edges = switch (i) {
                case 0 -> new Direction[] {Direction.EAST, Direction.WEST, Direction.NORTH, Direction.SOUTH};
                case 1 -> new Direction[] {Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN};
                default -> new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
            };
            for (Direction edge : edges) helper.setBlock(center.relative(edge), BlockRegister.PIPE_SEAL.get());
            BlockPos abs = helper.absolutePos(center);
            helper.assertTrue(SealableBlockHandler.isPipeSealed(level, abs), "pipe frame should seal center " + center);
            helper.setBlock(center.relative(edges[0]), Blocks.AIR);
            helper.assertFalse(SealableBlockHandler.isPipeSealed(level, abs), "removed pipe edge should break seal");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void unsealableOverrideWinsOverDefaultShape(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos stone = helper.absolutePos(new BlockPos(5, 2, 5));
        helper.setBlock(new BlockPos(5, 2, 5), Blocks.STONE);
        helper.setBlock(new BlockPos(6, 2, 5), Blocks.GLASS);
        helper.assertTrue(SealableBlockHandler.isBlockSealed(level, stone), "stone should normally be sealed");
        BlockPos glass = helper.absolutePos(new BlockPos(6, 2, 5));
        var rules = SealRules.get(level);
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(Blocks.GLASS);
        var previous = rules.rule(id);
        try {
            rules.set(id, SealRules.Rule.DENY);
            helper.assertFalse(SealableBlockHandler.isBlockSealed(level, glass), "explicit unsealable override must ban glass");
        } finally {
            rules.set(id, previous);
        }
        helper.assertTrue(rules.rule(id) == previous, "previous glass rule restored");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.detectorMatchesConfiguredAtmosphere")
    public static void detectorMatchesConfiguredAtmosphere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareAtmosphere(helper);
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, BlockRegister.ATMOSPHERE_DETECTOR.get().defaultBlockState()
                .setValue(BlockRedstoneEmitter.TARGET, 2));
        helper.assertTrue(level.getSignal(helper.absolutePos(pos), Direction.UP) == 15,
                "detector targeting VACUUM should emit 15 in vacuum default atmosphere");
        BlockRegister.ATMOSPHERE_DETECTOR.get().setTarget(level, helper.absolutePos(pos), 0);
        helper.assertTrue(level.getSignal(helper.absolutePos(pos), Direction.UP) == 0,
                "detector targeting AIR should emit 0 in vacuum");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void detectorMenuValidatesButtonIds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        helper.setBlock(pos, BlockRegister.ATMOSPHERE_DETECTOR.get().defaultBlockState());
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(pos);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(pos, player);
        helper.assertTrue(player.containerMenu instanceof AtmosphereDetectorMenu,
                "expected detector menu, got " + player.containerMenu);
        AtmosphereDetectorMenu menu = (AtmosphereDetectorMenu) player.containerMenu;
        helper.assertFalse(menu.clickMenuButton(player, 99), "out-of-range preset id must be rejected");
        helper.assertTrue(helper.getBlockState(pos).getValue(BlockRedstoneEmitter.TARGET) == 0,
                "rejected click must not change target");
        helper.assertTrue(menu.clickMenuButton(player, 2), "valid preset id should be accepted");
        helper.assertTrue(helper.getBlockState(pos).getValue(BlockRedstoneEmitter.TARGET) == 2,
                "accepted click should update detector target");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.vacuumDamagesNonImmuneEntity")
    public static void vacuumDamagesNonImmuneEntity(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareAtmosphere(helper);
        boolean[] done = {false};
        LivingEntity pig = helper.spawn(EntityType.PIG, new BlockPos(5, 2, 5));
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
        helper.onEachTick(() -> {
            if (done[0] || level.getGameTime() % 10 != 0) return;
            var damage = AtmosphereHandler.tickEntity(pig);
            if (damage.isEmpty()) return;
            helper.assertTrue(damage.get(0).type() == AtmosphereRegister.VACUUM,
                    "expected vacuum damage, got " + damage.get(0).type());
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "pig health should drop");
            done[0] = true;
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(done[0], "vacuum should damage non-immune entity within one 10-tick window");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.immuneEntityTakesNoAtmosphereDamage")
    public static void immuneEntityTakesNoAtmosphereDamage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareAtmosphere(helper);
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(5, 2, 5));
        float before = stand.getHealth();
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || level.getGameTime() % 10 != 0) return;
            var damage = AtmosphereHandler.tickEntity(stand);
            helper.assertTrue(damage.isEmpty(), "immune entity should receive no damage, got " + damage);
            helper.assertTrue(stand.getHealth() == before, "immune entity health must stay unchanged");
            done[0] = true;
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(done[0], "immune check did not run");
            helper.succeed();
        });
    }
}
