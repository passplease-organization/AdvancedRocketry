package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.block.BlockForceField;
import passplease.advancedRocketry.block.BlockForceFieldProjector;
import passplease.advancedRocketry.block.BlockRegister;

/**
 * Server-side tests for the force field projector. The {@code long} template is a
 * 40x8x8 air volume, enough for the full 32-block range.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class ForceFieldGameTests {
    private static final BlockPos PROJECTOR = new BlockPos(1, 1, 1);
    private static final BlockPos REDSTONE = new BlockPos(0, 1, 1);

    private static void placeProjector(GameTestHelper helper) {
        helper.setBlock(PROJECTOR, BlockRegister.FORCE_FIELD_PROJECTOR.get().defaultBlockState()
                .setValue(BlockForceFieldProjector.FACING, Direction.EAST));
    }

    private static void power(GameTestHelper helper) {
        helper.setBlock(REDSTONE, Blocks.REDSTONE_BLOCK);
    }

    private static BlockPos fieldPos(int distance) {
        return PROJECTOR.relative(Direction.EAST, distance);
    }

    private static void assertField(GameTestHelper helper, int distance, boolean present) {
        boolean actual = helper.getBlockState(fieldPos(distance)).is(BlockRegister.FORCE_FIELD.get());
        helper.assertTrue(actual == present,
                "force field at distance " + distance + " should " + (present ? "exist" : "be absent"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "long")
    public static void unpoweredDoesNotExtendFurther(GameTestHelper helper) {
        placeProjector(helper);
        power(helper);
        helper.runAfterDelay(1, () -> {
            assertField(helper, 1, true);
            helper.setBlock(REDSTONE, Blocks.AIR);
            helper.startSequence().thenExecuteAfter(10, () -> {
                assertField(helper, 2, false);
                assertField(helper, 1, false);
                helper.succeed();
            });
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "long")
    public static void extendsOneBlockEveryFiveTicks(GameTestHelper helper) {
        placeProjector(helper);
        power(helper);
        helper.assertTrue(helper.getBlockState(fieldPos(1)).is(BlockRegister.FORCE_FIELD.get()),
                "projector should create the first field immediately");
        helper.assertFalse(helper.getBlockState(fieldPos(2)).is(BlockRegister.FORCE_FIELD.get()),
                "second field should wait for the scheduled tick");
        helper.runAfterDelay(6, () -> {
            assertField(helper, 1, true);
            assertField(helper, 2, true);
            assertField(helper, 3, false);
            int distance = helper.getBlockState(fieldPos(2)).getValue(BlockForceField.DISTANCE);
            helper.assertTrue(distance == 2, "expected distance 2, got " + distance);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "long", timeoutTicks = 260)
    public static void extendsAtMostThirtyTwoBlocks(GameTestHelper helper) {
        placeProjector(helper);
        power(helper);
        helper.runAfterDelay(180, () -> {
            for (int i = 1; i <= BlockForceFieldProjector.MAX_RANGE; i++) assertField(helper, i, true);
            assertField(helper, BlockForceFieldProjector.MAX_RANGE + 1, false);
            var state = helper.getBlockState(PROJECTOR);
            helper.assertTrue(state.getValue(BlockForceFieldProjector.RANGE) == BlockForceFieldProjector.MAX_RANGE,
                    "projector should stop at range " + BlockForceFieldProjector.MAX_RANGE
                            + ", got " + state.getValue(BlockForceFieldProjector.RANGE));
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "long")
    public static void obstacleIsNotReplaced(GameTestHelper helper) {
        placeProjector(helper);
        helper.setBlock(fieldPos(4), Blocks.STONE);
        power(helper);
        helper.runAfterDelay(40, () -> {
            assertField(helper, 1, true);
            assertField(helper, 2, true);
            assertField(helper, 3, true);
            assertField(helper, 4, false);
            assertField(helper, 5, false);
            helper.assertBlockPresent(Blocks.STONE, fieldPos(4));
            var range = helper.getBlockState(PROJECTOR).getValue(BlockForceFieldProjector.RANGE);
            helper.assertTrue(range == 3, "projector range should stop before obstacle, got " + range);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "long", timeoutTicks = 160)
    public static void removingPowerRetractsWholeField(GameTestHelper helper) {
        placeProjector(helper);
        power(helper);
        helper.runAfterDelay(40, () -> {
            assertField(helper, 4, true);
            helper.setBlock(REDSTONE, Blocks.AIR);
            helper.startSequence().thenExecuteAfter(50, () -> {
                for (int i = 1; i <= 4; i++) assertField(helper, i, false);
                var range = helper.getBlockState(PROJECTOR).getValue(BlockForceFieldProjector.RANGE);
                helper.assertTrue(range == 0, "range should reset to 0, got " + range);
                helper.succeed();
            });
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "long", timeoutTicks = 160)
    public static void removingProjectorClearsField(GameTestHelper helper) {
        placeProjector(helper);
        power(helper);
        helper.runAfterDelay(40, () -> {
            assertField(helper, 4, true);
            helper.setBlock(PROJECTOR, Blocks.AIR);
            helper.startSequence().thenExecuteAfter(50, () -> {
                for (int i = 1; i <= 4; i++) assertField(helper, i, false);
                helper.succeed();
            });
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "long", timeoutTicks = 160)
    public static void retractionRemovesFarthestFieldFirst(GameTestHelper helper) {
        placeProjector(helper);
        // Keep the chain at four segments so the tip is distance 4.
        helper.setBlock(fieldPos(5), Blocks.STONE);
        power(helper);
        helper.startSequence().thenExecuteAfter(40, () -> {
            assertField(helper, 1, true);
            assertField(helper, 2, true);
            assertField(helper, 3, true);
            assertField(helper, 4, true);
            helper.setBlock(REDSTONE, Blocks.AIR);
            boolean[] checked = {false};
            helper.onEachTick(() -> {
                if (checked[0]) return;
                if (helper.getBlockState(fieldPos(4)).is(BlockRegister.FORCE_FIELD.get())) return;
                checked[0] = true;
                assertField(helper, 1, true);
                assertField(helper, 2, true);
                assertField(helper, 3, true);
                var range = helper.getBlockState(PROJECTOR).getValue(BlockForceFieldProjector.RANGE);
                helper.assertTrue(range == 3, "range should shrink to 3 after first retraction cycle, got " + range);
                helper.succeed();
            });
        });
    }
}
