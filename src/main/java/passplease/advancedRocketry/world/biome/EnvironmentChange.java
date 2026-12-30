package passplease.advancedRocketry.world.biome;

import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.dimension.body.Planet;

/** 目标 PlanetBiome 可实现此接口，接管指定方块的演化。共享实例不要保存任务状态。 */
@FunctionalInterface
public interface EnvironmentChange {
    /** 每次只执行一步。返回 true 结束，返回 false 时 progress 在本次运行期间保留。 */
    boolean tick(Context context);

    /** origin 为目标方块，legacyCell 仅用于继续旧存档的单元任务。只在服务端主线程、区块已加载时调用。 */
    record Context(Planet planet, ServerLevel level, BlockPos origin, ResourceKey<Biome> previous,
                   ResourceKey<Biome> target, CompoundTag progress, RandomSource random, boolean legacyCell) {
        public OptionalInt surfaceY() {
            return planet.surfaceY(level, origin.getX(), origin.getZ());
        }

        public boolean containsSurface() {
            if (!legacyCell) return surfaceY().orElse(Integer.MIN_VALUE) == origin.getY();
            for (int x = 0; x < 4; x++) {
                for (int z = 0; z < 4; z++) {
                    var height = planet.surfaceY(level, origin.getX() + x, origin.getZ() + z);
                    if (height.isPresent() && height.getAsInt() >= origin.getY()
                            && height.getAsInt() < origin.getY() + 4) return true;
                }
            }
            return false;
        }
    }
}
