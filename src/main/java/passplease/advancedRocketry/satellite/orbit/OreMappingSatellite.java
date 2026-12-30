package passplease.advancedRocketry.satellite.orbit;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.dimension.DimensionManager;

public class OreMappingSatellite extends PoweredSatellite {
    private Scan scan;
    private long scanSequence;
    public long scanSequence() { return scanSequence; }
    private int[][] result;

    public OreMappingSatellite(long id) {
        super(BuiltinSatellites.ORE_SCANNER, id);
    }

    public int getZoomRadius() { return Math.min(getPowerPerTick() / 4, 7); }
    public boolean canFilterOre() { return getDataCapacity() == 3000; }

    public int scanCost(boolean filtered) {
        return 1000 + (filtered ? 375 : 250) * getZoomRadius();
    }

    /** 扫描是临时请求，结果由调用方领取，不进入行星存档和广播。 */
    public boolean beginScan(ServerLevel level, int x, int z, int radius, int blocksPerPixel, ItemStack filter) {
        boolean filtered = !filter.isEmpty();
        int cost = scanCost(filtered);
        if (!level.getServer().isSameThread() || scan != null || result != null || radius < 1 || radius > (1 << getZoomRadius()) / 2
                || blocksPerPixel < 1 || blocksPerPixel > 2 * radius
                || (filtered && !canFilterOre()) || getEnergyStored() < cost) return false;
        var planet = DimensionManager.getPlanet(level).orElse(null);
        if (planet == null || planet.getSatellite(getId()) != this) return false;
        if (Math.abs((long) x) + radius > 30_000_000L || Math.abs((long) z) + radius > 30_000_000L)
            return false;
        int left = x - radius, top = z - radius;
        for (int cx = left >> 4; cx <= (x + radius - 1) >> 4; cx++)
            for (int cz = top >> 4; cz <= (z + radius - 1) >> 4; cz++)
                if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;

        scanSequence++;
        scan = new Scan(level, left, top, 2 * radius, blocksPerPixel, filter.copy());
        consume(cost);
        planet.update();
        return true;
    }

    public boolean isScanning() { return scan != null; }
    public void cancelScan() {
        scan = null;
        result = null;
    }

    public Optional<int[][]> takeResult() {
        var completed = result;
        result = null;
        return Optional.ofNullable(completed);
    }

    @Override
    public void tick(ISmallCelestialBody planet) {
        super.tick(planet);
        if (!isScanning()) return;
        var level = scan.level;
        if (level.getServer().getLevel(level.dimension()) != level
                || DimensionManager.getPlanet(level).orElse(null) != planet || !scan.advance()) {
            cancelScan();
        } else if (scan.finished()) {
            result = scan.ores;
            scan = null;
        }
    }

    /** 只在服务器线程访问世界。每列只读一次，按 [x][z] 聚合至对应像素。 */
    private static class Scan {
        final ServerLevel level;
        final int left, top, size, scale;
        final ItemStack filter;
        final int[][] ores, other;
        int column;

        Scan(ServerLevel level, int left, int top, int size, int scale, ItemStack filter) {
            this.level = level;
            this.left = left;
            this.top = top;
            this.size = size;
            this.scale = scale;
            this.filter = filter;
            int width = Math.ceilDiv(size, scale);
            ores = new int[width][width];
            other = new int[width][width];
        }

        boolean finished() { return column == size * size; }

        boolean advance() {
            var pos = new BlockPos.MutableBlockPos();
            int budget = filter.isEmpty() ? 64 : 4;
            for (; budget > 0 && !finished(); budget--, column++) {
                int dx = column % size, dz = column / size;
                int x = left + dx, z = top + dz;
                var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) return false;
                for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                    pos.set(x, y, z);
                    var state = chunk.getBlockState(pos);
                    if (state.isAir()) continue;
                    boolean match = filter.isEmpty() ? state.is(Tags.Blocks.ORES)
                            : Block.getDrops(state, level, pos, chunk.getBlockEntity(pos)).stream()
                                    .anyMatch(drop -> ItemStack.isSameItemSameComponents(drop, filter));
                    if (match) ores[dx / scale][dz / scale]++;
                    else other[dx / scale][dz / scale]++;
                }
            }
            if (finished()) {
                for (int i = 0; i < ores.length; i++)
                    for (int j = 0; j < ores.length; j++)
                        ores[i][j] = (int) (0xffff * (double) ores[i][j] / Math.max(1, other[i][j]));
            }
            return true;
        }
    }
}
