package passplease.advancedRocketry.multiblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.*;

/** Inclusive rocket bounds, excluding the floor and tower. */
public record LaunchPad(BlockPos min, BlockPos max) {
    private static final ResourceLocation FLOOR = ResourceLocation.parse("advancedrocketry:pad_floor");
    private static final ResourceLocation TOWER = ResourceLocation.parse("advancedrocketry:pad_tower");

    public static LaunchPad from(Layout layout) {
        var floor = layout.members().stream().filter(m -> m.option().role().filter(FLOOR::equals).isPresent())
                .map(Member::pos).toList();
        var top = layout.members().stream().filter(m -> m.option().role().filter(TOWER::equals).isPresent())
                .mapToInt(m -> m.pos().getY()).max();
        if (floor.isEmpty() || top.isEmpty()) return null;
        var box = BoundingBox.encapsulatingPositions(floor).orElseThrow();
        return new LaunchPad(new BlockPos(box.minX(), box.minY() + 1, box.minZ()),
                new BlockPos(box.maxX(), top.getAsInt(), box.maxZ()));
    }

    private static boolean floor(Block block) {
        return block == BlockRegister.LAUNCHPAD.get() || block == BlockRegister.LANDING_PAD.get();
    }

    public static Member member(BlockPos pos, Block block, ResourceLocation role) {
        return new Member(pos, new Option(Optional.of(BuiltInRegistries.BLOCK.getKey(block)), Optional.empty(),
                false, Optional.of(role), Optional.empty()));
    }

    /** Null reads mean an unavailable chunk. Never infer a shorter pad from missing data. */
    public static Validation scan(BlockPos controller, Direction front, BoundingBox bounds,
                                  Function<BlockPos, Block> read, List<Member> members) {
        Direction inward = front.getOpposite(), right = front.getClockWise();
        BlockPos start = controller.below().relative(inward);
        // The assembler may sit anywhere along the edge. Leave one perimeter cell for towers.
        boolean alongX = inward.getAxis() == Direction.Axis.X;
        int maxWidth = Math.min(16, (alongX ? bounds.getZSpan() : bounds.getXSpan()) / 2);
        int maxDepth = Math.min(16, (alongX ? bounds.getXSpan() : bounds.getZSpan()) - 2);
        if (maxWidth < 3 || maxDepth < 3 || !bounds.isInside(start)) return Validation.INVALID;
        Block anchor = read.apply(start);
        if (anchor == null) return Validation.UNLOADED;
        if (!floor(anchor)) return Validation.INVALID;
        int left = 0, last = 0, depth = 1;
        for (int sign : new int[]{-1, 1}) {
            for (int n = 1; n <= maxWidth; n++) {
                var pos = start.relative(right, sign * n);
                if (!bounds.isInside(pos)) return Validation.INVALID;
                Block block = read.apply(pos);
                if (block == null) return Validation.UNLOADED;
                if (!floor(block)) break;
                if (sign < 0) left--; else last++;
                if (last - left + 1 > maxWidth) return Validation.INVALID;
            }
        }
        if (last - left + 1 < 3) return Validation.INVALID;
        for (; depth <= maxDepth; depth++) {
            var pos = start.relative(inward, depth);
            if (!bounds.isInside(pos)) return Validation.INVALID;
            Block block = read.apply(pos);
            if (block == null) return Validation.UNLOADED;
            if (!floor(block)) break;
        }
        if (depth < 3 || depth > maxDepth) return Validation.INVALID;

        var bases = new ArrayList<BlockPos>();
        for (int x = left; x <= last; x++) {
            var edge = start.relative(right, x);
            bases.add(edge.relative(front));
            bases.add(edge.relative(inward, depth));
            for (int z = 0; z < depth; z++) {
                var pos = edge.relative(inward, z);
                Block block = read.apply(pos);
                if (block == null) return Validation.UNLOADED;
                if (!floor(block)) return Validation.INVALID;
                members.add(member(pos, block, FLOOR));
            }
        }
        for (int z = 0; z < depth; z++) {
            var row = start.relative(inward, z);
            bases.add(row.relative(right, left - 1));
            bases.add(row.relative(right, last + 1));
        }
        Block tower = BlockRegister.STRUCTURE_TOWER.get();
        int tallest = 0;
        for (var base : bases) {
            int height = 0;
            while (height < 64 && bounds.isInside(base.above(height))) {
                var pos = base.above(height);
                Block block = read.apply(pos);
                if (block == null) return Validation.UNLOADED;
                if (block != tower) break;
                height++;
            }
            if (height < 4) continue;
            tallest = Math.max(tallest, height);
            for (int y = 0; y < height; y++) members.add(member(base.above(y), tower, TOWER));
        }
        return tallest >= 4 ? Validation.VALID : Validation.INVALID;
    }
}
