package passplease.advancedRocketry.stations;

import net.minecraft.core.BlockPos;

/** 方环编号从 1 开始，中心和各区域之间的间隔均保留。负坐标按向下取整分区。 */
public record SpaceLayout(int size) {
    public SpaceLayout {
        if (size <= 0 || size % 16 != 0 || size > 8388608)
            throw new IllegalArgumentException("Station side must be a multiple of 16 in [16, 8388608]");
    }

    public int stride() {
        int stride = 8192;
        while (stride < size * 2) stride *= 2;
        return stride;
    }

    public BlockPos center(int id, int y) {
        if (id <= 0) throw new IllegalArgumentException("Invalid space object ID " + id);
        long radius = ((long) Math.sqrt(id) + 1) / 2;
        long side = 2 * radius + 1;
        long offset = id - (side - 2) * (side - 2);
        long x, z;
        if (offset < 2 * side) {
            x = offset % side - radius;
            z = offset < side ? -radius : radius;
        } else {
            offset -= 2 * side;
            x = offset < side - 2 ? -radius : radius;
            z = offset % (side - 2) - radius + 1;
        }
        return new BlockPos(Math.toIntExact(x * stride() + (size / 2 % 16)), y,
                Math.toIntExact(z * stride() + (size / 2 % 16)));
    }

    /** 0 表示隔离区或超出有效编号范围。 */
    public int idAt(BlockPos pos) {
        long stride = stride();
        long shift = size / 2 & ~15;
        if (Math.floorMod(pos.getX() + shift, stride) >= size || Math.floorMod(pos.getZ() + shift, stride) >= size) return 0;
        long x = Math.floorDiv(pos.getX() + shift, stride);
        long z = Math.floorDiv(pos.getZ() + shift, stride);
        long r = Math.max(Math.abs(x), Math.abs(z));
        if (r == 0) return 0;
        long side = r * 2 + 1;
        long id = (side - 2) * (side - 2);
        if (Math.abs(z) == r) id += x + r + (z > 0 ? side : 0);
        else id += 2 * side + z + r - 1 + (x > 0 ? side - 2 : 0);
        return id <= Integer.MAX_VALUE ? (int) id : 0;
    }
}
