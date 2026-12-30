package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/**
 * Server-side tests for atmosphere detector subscriptions and delayed listed-block destruction.
 *
 * <p>Listed-block cases use the runtime {@code torchBlocks} configuration list instead of a test
 * data-pack tag; the configuration snapshot is restored on finish. Cases requiring a registered
 * passive test block, a reloadable test tag, a controllable neighbor callback fixture, or chunk
 * tickets are intentionally omitted.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class AtmosphereDetectorGameTests {
    static void isolateQueues(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AtmosphereHandler.clearLevel(level);
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
        AtmosphereRegister.addOxygenRequiredLevel(level.dimension());
    }

    static void addTorchBlock(GameTestHelper helper, Block block) {
        List<Block> blocks = ARConfiguration.getCurrentConfig().torchBlocks;
        if (!blocks.contains(block)) blocks.add(block);
    }

    private static Object pendingDestruction(ServerLevel level, BlockPos pos) {
        try {
            var field = AtmosphereHandler.class.getDeclaredField("destruction");
            field.setAccessible(true);
            return ((java.util.Map<?, ?>) field.get(null)).get(new AtmospherePosition(level, pos));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not inspect pending block destruction", e);
        }
    }

    static List<ItemEntity> dropsNear(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(relative)).inflate(3.0));
    }

    static List<ItemEntity> cobblestoneDrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(new BlockPos(0, 0, 0));
        BlockPos max = helper.absolutePos(new BlockPos(64, 16, 64));
        return level.getEntitiesOfClass(ItemEntity.class,
                new AABB(min.getX(), min.getY(), min.getZ(),
                        max.getX() + 1.0, max.getY() + 1.0, max.getZ() + 1.0),
                entity -> entity.isAlive() && entity.getItem().is(Items.COBBLESTONE));
    }

    static int cobblestoneDropCount(List<ItemEntity> drops) {
        int count = 0;
        for (ItemEntity entity : drops) count += entity.getItem().getCount();
        return count;
    }

    @GameTest(batch = "advancedrocketry.listedBlockSurvivesIfOxygenRestoredBeforeDelayedDestruction", template = "lab", timeoutTicks = 80)
    public static void listedBlockSurvivesIfOxygenRestoredBeforeDelayedDestruction(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        isolateQueues(helper);
        ServerLevel level = helper.getLevel();
        AtmosphereCommitGameTests.buildShell(helper);
        BlockPos blockRel = AtmosphereCommitGameTests.ROOM_COBWEB;
        // 蜘蛛网可被供氧区域覆盖，实心圆石会把自身位置隔在区域外。
        helper.setBlock(blockRel, Blocks.COBWEB);
        AtmosphereCommitGameTests.placeVent(helper, AtmosphereCommitGameTests.ROOM_VENT,
                Direction.EAST, AtmosphereCommitGameTests.ROOM_POWER);
        GameTestSupport.onFinish(helper, () -> helper.setBlock(AtmosphereCommitGameTests.ROOM_VENT, Blocks.AIR));
        addTorchBlock(helper, Blocks.COBWEB);
        BlockPos abs = helper.absolutePos(blockRel);
        AtmosphereHandler.onBlockChanged(level, abs);

        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(level.getBlockState(abs).is(Blocks.COBWEB),
                "listed block must survive its review tick before delayed destruction");
        helper.assertTrue(dropsNear(helper, blockRel).isEmpty(), "no drop before destruction tick");

        TileOxygenVent vent = helper.getBlockEntity(AtmosphereCommitGameTests.ROOM_VENT);
        helper.assertTrue(pendingDestruction(level, abs) == Blocks.COBWEB,
                "vacuum review should queue destruction of this cobweb");
        vent.whenChunkLoaded();
        helper.assertTrue(AtmosphereHandler.getAtmosphere(level, abs).isPresent(),
                "pressurized atmosphere should be restored before destruction tick");

        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(pendingDestruction(level, abs) == null, "destruction task should be consumed");
        helper.assertTrue(level.getBlockState(abs).is(Blocks.COBWEB),
                "restored oxygen must cancel pending destruction");
        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(level.getBlockState(abs).is(Blocks.COBWEB),
                "cancelled destruction must stay cancelled");
        helper.assertTrue(dropsNear(helper, blockRel).isEmpty(),
                "restored oxygen must not drop the block");
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void replacingListedBlockCancelsOldDestructionTask(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        isolateQueues(helper);
        ServerLevel level = helper.getLevel();
        addTorchBlock(helper, Blocks.COBBLESTONE);
        addTorchBlock(helper, Blocks.STONE);
        BlockPos rel = new BlockPos(5, 2, 5);
        helper.setBlock(rel, Blocks.COBBLESTONE);
        BlockPos abs = helper.absolutePos(rel);
        AtmosphereHandler.onBlockChanged(level, abs);

        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(level.getBlockState(abs).is(Blocks.COBBLESTONE),
                "first listed block should still be present after review tick");

        helper.setBlock(rel, Blocks.STONE);
        AtmosphereHandler.onBlockChanged(level, abs);
        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(level.getBlockState(abs).is(Blocks.STONE),
                "old pending destruction must not destroy the replacement block");
        helper.assertTrue(dropsNear(helper, rel).isEmpty(),
                "cancelled old task must not drop the replacement block");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 60)
    public static void listedBlockDestructionRespectsBatchBudget(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        isolateQueues(helper);
        ServerLevel level = helper.getLevel();
        List<BlockPos> positions = new ArrayList<>();
        for (int z = 2; z < 64 && positions.size() < 300; z += 2)
            for (int x = 2; x < 64 && positions.size() < 300; x += 2)
                positions.add(new BlockPos(x, 2, z));
        helper.assertTrue(positions.size() == 300, "fixture should place 300 non-adjacent blocks");
        Set<BlockPos> absolutePositions = new HashSet<>();
        for (BlockPos rel : positions) {
            helper.setBlock(rel, Blocks.COBBLESTONE);
            absolutePositions.add(helper.absolutePos(rel));
        }
        addTorchBlock(helper, Blocks.COBBLESTONE);
        GameTestSupport.onFinish(helper, () -> {
            for (BlockPos abs : absolutePositions)
                if (level.getBlockState(abs).is(Blocks.COBBLESTONE)) level.setBlockAndUpdate(abs, Blocks.AIR.defaultBlockState());
            for (ItemEntity entity : cobblestoneDrops(helper)) entity.discard();
        });
        helper.assertTrue(cobblestoneDrops(helper).isEmpty(), "fixture should start without drops");
        for (BlockPos abs : absolutePositions) {
            AtmosphereHandler.onBlockChanged(level, abs);
            AtmosphereHandler.onBlockChanged(level, abs);
        }

        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(cobblestoneDropCount(cobblestoneDrops(helper)) == 0,
                "first server tick should only queue destruction tasks, drops=" + cobblestoneDropCount(cobblestoneDrops(helper)));
        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertTrue(cobblestoneDropCount(cobblestoneDrops(helper)) == 256,
                "second server tick should destroy 256 blocks, drops=" + cobblestoneDropCount(cobblestoneDrops(helper)));
        AtmosphereCommitGameTests.handlerTick(helper);
        List<ItemEntity> drops = cobblestoneDrops(helper);
        helper.assertTrue(cobblestoneDropCount(drops) == 300,
                "third server tick should finish the remaining 44 blocks, drops=" + cobblestoneDropCount(drops));
        Set<BlockPos> dropPositions = new HashSet<>();
        for (ItemEntity entity : drops) dropPositions.add(BlockPos.containing(entity.position()));
        helper.assertTrue(dropPositions.equals(absolutePositions),
                "each listed block position must drop exactly once, missing="
                        + countMissing(dropPositions, absolutePositions));
        for (BlockPos abs : absolutePositions)
            helper.assertTrue(level.getBlockState(abs).isAir(), "destroyed listed block should be air at " + abs);
        helper.succeed();
    }

    static int countMissing(Set<BlockPos> actual, Set<BlockPos> expected) {
        int missing = 0;
        for (BlockPos pos : expected) if (!actual.contains(pos)) missing++;
        return missing;
    }
}
