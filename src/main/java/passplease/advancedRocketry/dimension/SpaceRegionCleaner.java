package passplease.advancedRocketry.dimension;

import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.stations.SpaceLayout;

/** 在世界加载前执行。失败应抛出异常，重启可能重复执行同一任务。 */
@FunctionalInterface
public interface SpaceRegionCleaner {
    SpaceRegionCleaner DEFAULT = StationCleanup::cleanRegionFiles;

    void clean(Path dimensionFolder, Task task) throws IOException;

    /** 区块坐标包含两端，始终按注销时的布局确定。 */
    record Task(ResourceKey<Level> level, int id, int minX, int minZ, int maxX, int maxZ) {
        static Task of(ResourceKey<Level> level, int id, SpaceLayout layout) {
            int size = layout.size();
            if (size % 16 != 0)
                throw new IllegalStateException("Space regions must align to chunks for deletion");
            BlockPos center = layout.center(id, 0);
            int x = Math.subtractExact(center.getX(), size / 2) >> 4;
            int z = Math.subtractExact(center.getZ(), size / 2) >> 4;
            return new Task(level, id, x, z, x + size / 16 - 1, z + size / 16 - 1);
        }
    }
}
