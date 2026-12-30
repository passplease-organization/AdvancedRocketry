package passplease.advancedRocketry.gametest;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.SPACE_A;
import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.requiredLevel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.stations.SpaceLayout;

/**
 * Server-side tests for station layout math, isolation band writes, entity bounce and piston
 * crossing. Cases requiring restart, isolated save files, client sync, or Sable are omitted.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SpaceStationIsolationGameTests {
    private static final double EPS = 1e-9;

    private static final class ProbeEntity extends Entity {
        private final float width;
        private final float height;
        final List<Vec3> moves = new ArrayList<>();
        int teleports;

        ProbeEntity(ServerLevel level, float width, float height) {
            super(EntityType.ITEM, level);
            this.width = width;
            this.height = height;
            refreshDimensions();
        }

        @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
        @Override protected void readAdditionalSaveData(CompoundTag tag) {}
        @Override protected void addAdditionalSaveData(CompoundTag tag) {}
        @Override public EntityDimensions getDimensions(Pose pose) {
            return EntityDimensions.scalable(width, height);
        }
        @Override public boolean isNoGravity() { return true; }
        @Override public void tick() {}
        @Override public void move(MoverType type, Vec3 pos) {
            moves.add(pos);
            super.move(type, pos);
        }
        @Override public void teleportTo(double x, double y, double z) {
            teleports++;
            super.teleportTo(x, y, z);
        }
    }

    private static void holdChunk(ServerLevel level, ChunkPos chunk) {
        level.getChunkSource().addRegionTicket(TicketType.FORCED, chunk, 3, chunk);
    }

    private static void releaseChunk(ServerLevel level, ChunkPos chunk) {
        level.getChunkSource().removeRegionTicket(TicketType.FORCED, chunk, 3, chunk);
    }

    @GameTest(template = "empty")
    public static void layoutLadderSpacingAndNegativeQuadrantBoundaries(GameTestHelper helper) {
        int[] sizes = {1024, 4096, 4112, 8192, 16384};
        int[] strides = {8192, 8192, 16384, 16384, 32768};
        int[] offsets = {0, 0, 8, 0, 0};
        int y = 128;
        for (int i = 0; i < sizes.length; i++) {
            SpaceLayout layout = new SpaceLayout(sizes[i]);
            helper.assertTrue(layout.stride() == strides[i],
                    "size " + sizes[i] + " stride should be " + strides[i] + ", got " + layout.stride());
            BlockPos center = layout.center(1, y);
            helper.assertTrue(center.getX() == -layout.stride() + offsets[i]
                            && center.getZ() == -layout.stride() + offsets[i],
                    "size " + sizes[i] + " id1 center should be at -stride + offset " + offsets[i]
                            + ", got " + center);
            int half = sizes[i] / 2;
            int minX = center.getX() - half;
            int maxX = center.getX() + half - 1;
            int minZ = center.getZ() - half;
            int maxZ = center.getZ() + half - 1;
            for (int x : new int[]{minX, maxX}) {
                for (int z : new int[]{minZ, maxZ}) {
                    BlockPos corner = new BlockPos(x, y, z);
                    helper.assertTrue(layout.idAt(corner) == 1,
                            "size " + sizes[i] + " corner " + corner + " should belong to station 1, got " + layout.idAt(corner));
                }
            }
            BlockPos insideZ = new BlockPos(center.getX(), y, center.getZ());
            BlockPos[] outside = {
                    new BlockPos(minX - 1, y, insideZ.getZ()),
                    new BlockPos(maxX + 1, y, insideZ.getZ()),
                    new BlockPos(insideZ.getX(), y, minZ - 1),
                    new BlockPos(insideZ.getX(), y, maxZ + 1)
            };
            for (BlockPos pos : outside) {
                helper.assertTrue(layout.idAt(pos) == 0,
                        "size " + sizes[i] + " outside cell " + pos + " should be isolation, got " + layout.idAt(pos));
            }
            BlockPos second = layout.center(2, y);
            helper.assertTrue(second.getX() == center.getX() + layout.stride()
                            && second.getZ() == center.getZ(),
                    "size " + sizes[i] + " id2 center should be one stride east, got " + second);
            helper.assertTrue(layout.idAt(second) == 2,
                    "size " + sizes[i] + " id2 center should belong to station 2, got " + layout.idAt(second));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void entityBounceAtEastBoundary(GameTestHelper helper) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        ServerLevel level = requiredLevel(helper, SPACE_A);
        BlockPos center = SpaceGameTestSupport.center(1);
        double boundary = center.getX() + SpaceGameTestSupport.LAYOUT.size() / 2.0;
        double startX = boundary - 0.5;
        double z = center.getZ() + 0.5;
        BlockPos startBlock = BlockPos.containing(startX, 128, z);
        BlockPos outsideBlock = BlockPos.containing(boundary + 7.5, 128, z);
        ChunkPos outsideChunk = new ChunkPos(outsideBlock);
        SpaceGameTestSupport.loadChunkAt(level, startBlock);
        SpaceGameTestSupport.loadChunkAt(level, outsideBlock);
        holdChunk(level, outsideChunk);

        ProbeEntity probe = new ProbeEntity(level, 0.6f, 0.6f);
        GameTestSupport.onFinish(helper, () -> {
            probe.discard();
            releaseChunk(level, outsideChunk);
        });
        probe.setPos(startX, 128, z);
        probe.setDeltaMovement(0.8, 0, 0.3);
        helper.assertTrue(level.addFreshEntity(probe), "probe entity should join the level");
        probe.setPos(boundary + 7.5, 128, z);

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(probe.moves.size() == 1,
                    "boundary bounce should call move once, got " + probe.moves.size());
            helper.assertTrue(probe.teleports == 0,
                    "boundary bounce must not teleport the entity, got " + probe.teleports);
            AABB box = probe.getBoundingBox();
            helper.assertTrue(box.maxX <= boundary + EPS,
                    "bounding box maxX " + box.maxX + " should not cross east boundary " + boundary);
            helper.assertTrue(Math.abs(box.maxX - (boundary - 0.001)) < 1e-6,
                    "bounding box maxX should snap to boundary - 0.001, got " + box.maxX);
            helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(probe.blockPosition()) == 1,
                    "bounced entity should remain inside station 1 at " + probe.blockPosition());
            Vec3 motion = probe.getDeltaMovement();
            helper.assertTrue(Math.abs(motion.x + 0.8) < EPS,
                    "eastward speed should rebound to -0.8, got " + motion.x);
            helper.assertTrue(Math.abs(motion.z - 0.3) < EPS,
                    "tangential z speed should stay 0.3, got " + motion.z);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void largeEntityCornerBounce(GameTestHelper helper) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        ServerLevel level = requiredLevel(helper, SPACE_A);
        BlockPos center = SpaceGameTestSupport.center(1);
        int min = center.getX() - SpaceGameTestSupport.LAYOUT.size() / 2;
        int startCenter = min + 3;
        BlockPos startBlock = new BlockPos(startCenter, 128, startCenter);
        BlockPos outsideBlock = new BlockPos(min - 4, 128, min - 4);
        ChunkPos outsideChunk = new ChunkPos(outsideBlock);
        SpaceGameTestSupport.loadChunkAt(level, startBlock);
        SpaceGameTestSupport.loadChunkAt(level, outsideBlock);
        holdChunk(level, outsideChunk);

        ProbeEntity probe = new ProbeEntity(level, 6f, 6f);
        GameTestSupport.onFinish(helper, () -> {
            probe.discard();
            releaseChunk(level, outsideChunk);
        });
        probe.setPos(startCenter, 128, startCenter);
        probe.setDeltaMovement(-0.8, 0, -0.5);
        helper.assertTrue(level.addFreshEntity(probe), "wide probe should join the level");
        probe.setPos(min - 4, 128, min - 4);

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(probe.moves.size() == 1,
                    "corner bounce should call move once, got " + probe.moves.size());
            helper.assertTrue(probe.teleports == 0,
                    "corner bounce must not teleport the entity, got " + probe.teleports);
            AABB box = probe.getBoundingBox();
            helper.assertTrue(box.minX >= min - EPS && Math.abs(box.minX - (min + 0.001)) < 1e-6,
                    "wide entity west edge should snap to " + (min + 0.001) + ", got " + box.minX);
            helper.assertTrue(box.minZ >= min - EPS && Math.abs(box.minZ - (min + 0.001)) < 1e-6,
                    "wide entity north edge should snap to " + (min + 0.001) + ", got " + box.minZ);
            Vec3 motion = probe.getDeltaMovement();
            helper.assertTrue(Math.abs(motion.x - 0.8) < EPS,
                    "x speed should rebound to +0.8, got " + motion.x);
            helper.assertTrue(Math.abs(motion.z - 0.5) < EPS,
                    "z speed should rebound to +0.5, got " + motion.z);
            helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(probe.blockPosition()) == 1,
                    "wide entity should remain inside station 1 at " + probe.blockPosition());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void isolationBandRejectsLevelAndChunkBlockWrites(GameTestHelper helper) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        ServerLevel level = requiredLevel(helper, SPACE_A);
        BlockPos center = SpaceGameTestSupport.center(1);
        int y = 160;
        BlockPos inside = new BlockPos(center.getX(), y, center.getZ());
        BlockPos isolation = new BlockPos(center.getX(), y, center.getZ() - SpaceGameTestSupport.LAYOUT.size() / 2 - 1);
        SpaceGameTestSupport.loadChunkAt(level, inside);
        SpaceGameTestSupport.loadChunkAt(level, isolation);
        helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(isolation) == 0,
                "isolation test cell should be outside the station");
        helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(inside) == 1,
                "inside test cell should belong to station 1");
        helper.assertTrue(level.getBlockState(isolation).isAir(), "isolation cell should start as air");

        boolean levelWrite = level.setBlock(isolation, Blocks.STONE.defaultBlockState(), 3);
        helper.assertFalse(levelWrite, "Level.setBlock must reject a non-air block in the isolation band");
        helper.assertTrue(level.getBlockState(isolation).isAir(), "isolation cell must remain air after Level.setBlock");

        LevelChunk isolationChunk = level.getChunkAt(isolation);
        BlockState chunkWrite = isolationChunk.setBlockState(isolation, Blocks.WATER.defaultBlockState(), false);
        helper.assertTrue(chunkWrite == null, "LevelChunk.setBlockState must return null for the isolation band");
        helper.assertTrue(level.getBlockState(isolation).isAir(), "isolation cell must remain air after LevelChunk write");

        helper.assertTrue(level.setBlock(inside, Blocks.STONE.defaultBlockState(), 3),
                "Level.setBlock should succeed inside the station");
        helper.assertTrue(level.getBlockState(inside).is(Blocks.STONE), "inside cell should become stone");
        LevelChunk insideChunk = level.getChunkAt(inside);
        BlockState replaced = insideChunk.setBlockState(inside, Blocks.WATER.defaultBlockState(), false);
        helper.assertTrue(replaced != null && replaced.is(Blocks.STONE),
                "LevelChunk.setBlockState inside station should return the previous stone state, got " + replaced);
        helper.assertTrue(level.getBlockState(inside).is(Blocks.WATER), "inside cell should become water");

        helper.runAfterDelay(1, () -> {
            helper.assertTrue(level.getBlockState(isolation).isAir(),
                    "isolation cell should still be air one tick later");
            helper.assertTrue(level.getBlockState(inside).is(Blocks.WATER),
                    "inside water should remain after one tick");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void pistonCannotExtendIntoIsolationBand(GameTestHelper helper) {
        SpaceGameTestSupport.ensureServerSpace(helper.getLevel().getServer(), SPACE_A);
        ServerLevel level = requiredLevel(helper, SPACE_A);
        BlockPos center = SpaceGameTestSupport.center(1);
        int y = 176;
        BlockPos stonePos = new BlockPos(center.getX() + SpaceGameTestSupport.LAYOUT.size() / 2 - 1, y, center.getZ());
        BlockPos pistonPos = stonePos.west();
        BlockPos redstonePos = pistonPos.west();
        BlockPos bandPos = stonePos.east();
        SpaceGameTestSupport.loadChunkAt(level, pistonPos);
        SpaceGameTestSupport.loadChunkAt(level, bandPos);
        ChunkPos pistonChunk = new ChunkPos(pistonPos);
        holdChunk(level, pistonChunk);
        GameTestSupport.onFinish(helper, () -> {
            releaseChunk(level, pistonChunk);
            level.setBlock(redstonePos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pistonPos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(stonePos, Blocks.AIR.defaultBlockState(), 3);
        });
        helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(stonePos) == 1,
                "stone must start inside station 1");
        helper.assertTrue(SpaceGameTestSupport.LAYOUT.idAt(bandPos) == 0,
                "band position must be isolation");
        level.setBlock(pistonPos, Blocks.PISTON.defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST), 3);
        level.setBlock(stonePos, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(redstonePos, Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);

        helper.runAfterDelay(4, () -> {
            helper.assertTrue(level.getBlockState(stonePos).is(Blocks.STONE),
                    "stone must remain at the last inside cell");
            BlockState piston = level.getBlockState(pistonPos);
            helper.assertTrue(piston.is(Blocks.PISTON), "piston block must remain at " + pistonPos + ", got " + piston);
            helper.assertTrue(piston.is(Blocks.PISTON)
                            && !piston.getValue(BlockStateProperties.EXTENDED),
                    "piston must not extend across the station boundary");
            helper.assertTrue(level.getBlockState(bandPos).isAir(),
                    "isolation band cell must remain air after piston pulse");
            helper.succeed();
        });
    }
}
