package passplease.advancedRocketry.dimension;

import java.util.Arrays;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** 旧小行星带的两层岛场。按世界坐标采样 4×8×4 格点，邻区块共享边缘密度。 */
final class AsteroidTerrain {
    private final ImprovedNoise[] low, high, blend;
    private final SimplexNoise islands;
    private final BlockState rock;
    private final ThreadLocal<Grid> last = new ThreadLocal<>();

    AsteroidTerrain(long seed, BlockState rock) {
        this.rock = rock;
        var random = RandomSource.create(seed);
        low = octaves(random, 16);
        high = octaves(random, 16);
        blend = octaves(random, 8);
        // 旧版在岛场之前还构造了 4、8、10、16 个未参与密度计算的噪声层。
        for (int i = 0; i < 38; i++) new ImprovedNoise(random);
        islands = new SimplexNoise(random);
    }

    private static ImprovedNoise[] octaves(RandomSource random, int count) {
        var result = new ImprovedNoise[count];
        Arrays.setAll(result, i -> new ImprovedNoise(random));
        return result;
    }

    private static double noise(ImprovedNoise[] octaves, double x, double y, double z) {
        double total = 0, scale = 1;
        for (var layer : octaves) {
            total += layer.noise(wrap(x * scale), y * scale, wrap(z * scale)) / scale;
            scale *= .5;
        }
        return total;
    }

    private static double wrap(double v) {
        return v % 16777216.0;
    }

    private double islandHeight(int x, int z) {
        double height = Mth.clamp(100 - Math.hypot(x, z) * 8, -100, 80);
        int cx = Math.floorDiv(x, 2), cz = Math.floorDiv(z, 2);
        for (int i = cx - 12; i <= cx + 12; i++) {
            for (int j = cz - 12; j <= cz + 12; j++) {
                if (islands.getValue(i, j) >= -.94) continue;
                long slope = (Math.abs((long)i) * 3439 + Math.abs((long)j) * 147) % 13 + 9;
                height = Math.max(height, Math.min(80, 100 - Math.hypot(x - 2 * i, z - 2 * j) * slope));
            }
        }
        return height;
    }

    private record Grid(int x, int z, double[][] density) {}

    private Grid grid(int cx, int cz) {
        var values = new double[50][10];
        for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i < 25; i++) {
                int x = (cx + 500 * layer) * 4 + i / 5;
                int z = (cz + 500 * layer) * 4 + i % 5;
                double base = islandHeight(x, z) - 8;
                double u = x * 684.412 * 6, v = z * 684.412 * 6;
                var column = values[layer * 25 + i];
                for (int y = 0; y < column.length; y++) {
                    double t = noise(blend, u / 80, y * 4.277575, v / 80) / 20 + .5;
                    double d = base + Mth.clampedLerp(noise(low, u, y * 684.412, v),
                            noise(high, u, y * 684.412, v), t) / 512;
                    if (y > 6) d = Mth.lerp((y - 6) / 64d, d, -3000);
                    if (y < 8) d = Mth.lerp((8 - y) / 7d, d, -30);
                    column[y] = d;
                }
            }
        }
        return new Grid(cx, cz, values);
    }

    BlockState[] column(int x, int z) {
        var result = new BlockState[PlanetTerrain.DEPTH];
        Arrays.fill(result, Blocks.AIR.defaultBlockState());
        var grid = last.get();
        if (grid == null || grid.x != (x >> 4) || grid.z != (z >> 4)) {
            grid = grid(x >> 4, z >> 4);
            last.set(grid);
        }
        for (int layer = 0; layer < 2; layer++) {
            int index = layer * 25 + ((x & 15) >> 2) * 5 + ((z & 15) >> 2);
            var field = grid.density;
            double previous = 0;
            for (int j = 0; j < field[index].length; j++) {
                double d = Mth.lerp2((x & 3) * .25, (z & 3) * .25, field[index][j], field[index + 5][j],
                        field[index + 1][j], field[index + 6][j]);
                if (j > 0) {
                    for (int k = 0; k < 8; k++)
                        if (Mth.lerp(k / 8d, previous, d) > 10) result[layer * 100 + (j - 1) * 8 + k] = rock;
                }
                previous = d;
            }
        }
        return result;
    }
}
