package passplease.advancedRocketry.ponder.datagen;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** AI 生成 Ponder 场景的开发工具。仅供 runData 使用，不随模组分发。 */
final class PonderStructureBuilder {
    private final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, CompoundTag> entities = new LinkedHashMap<>();

    PonderStructureBuilder basePlate(int side) {
        if (side < 1) throw new IllegalArgumentException("Empty base plate");
        return fill(BlockPos.ZERO, new BlockPos(side - 1, 0, side - 1), Blocks.SMOOTH_STONE);
    }

    PonderStructureBuilder block(int x, int y, int z, Block block) {
        return block(new BlockPos(x, y, z), block.defaultBlockState());
    }

    PonderStructureBuilder block(BlockPos pos, BlockState state) {
        if (pos.getX() < 0 || pos.getY() < 0 || pos.getZ() < 0)
            throw new IllegalArgumentException("Negative scene coordinate " + pos);
        if (blocks.putIfAbsent(pos.immutable(), state) != null)
            throw new IllegalArgumentException("Two blocks at " + pos);
        return this;
    }

    PonderStructureBuilder replace(BlockPos pos, BlockState state) {
        if (blocks.replace(pos, state) == null) throw new IllegalArgumentException("No block at " + pos);
        entities.remove(pos);
        return this;
    }

    PonderStructureBuilder blockEntity(BlockPos pos, CompoundTag data) {
        if (!blocks.containsKey(pos) || !blocks.get(pos).hasBlockEntity())
            throw new IllegalArgumentException("No block entity at " + pos);
        entities.put(pos.immutable(), data.copy());
        return this;
    }

    // Equal coordinates on two axes give a line.
    PonderStructureBuilder fill(BlockPos from, BlockPos to, Block block) {
        for (var pos : BlockPos.betweenClosed(from, to)) block(pos, block.defaultBlockState());
        return this;
    }

    PonderStructureBuilder hollow(BlockPos from, BlockPos to, Block block) {
        for (var pos : BlockPos.betweenClosed(from, to)) {
            if (pos.getX() == from.getX() || pos.getX() == to.getX()
                    || pos.getY() == from.getY() || pos.getY() == to.getY()
                    || pos.getZ() == from.getZ() || pos.getZ() == to.getZ())
                block(pos, block.defaultBlockState());
        }
        return this;
    }

    private static ListTag xyz(int x, int y, int z) {
        var values = new ListTag();
        for (int n : new int[]{x, y, z}) values.add(IntTag.valueOf(n));
        return values;
    }

    Map<BlockPos, BlockState> snapshot() { return new LinkedHashMap<>(blocks); }

    CompoundTag build() {
        if (blocks.isEmpty()) throw new IllegalStateException("Empty Ponder scene");
        var result = new CompoundTag();
        NbtUtils.addCurrentDataVersion(result);
        var indices = new LinkedHashMap<BlockState, Integer>();
        var palette = new ListTag();
        var entries = new ListTag();
        int width = 0, height = 0, depth = 0;
        for (var entry : blocks.entrySet()) {
            var pos = entry.getKey();
            width = Math.max(width, pos.getX() + 1);
            height = Math.max(height, pos.getY() + 1);
            depth = Math.max(depth, pos.getZ() + 1);
            var cell = new CompoundTag();
            cell.put("pos", xyz(pos.getX(), pos.getY(), pos.getZ()));
            cell.putInt("state", indices.computeIfAbsent(entry.getValue(), state -> {
                palette.add(NbtUtils.writeBlockState(state));
                return palette.size() - 1;
            }));
            if (entities.containsKey(pos)) cell.put("nbt", entities.get(pos).copy());
            entries.add(cell);
        }
        result.put("size", xyz(width, height, depth));
        result.put("palette", palette);
        result.put("blocks", entries);
        result.put("entities", new ListTag());
        return result;
    }
}
