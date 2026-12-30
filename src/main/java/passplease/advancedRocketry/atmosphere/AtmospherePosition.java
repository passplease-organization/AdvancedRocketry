package passplease.advancedRocketry.atmosphere;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** 世界实例与不可变存储坐标；航空学坐标转换由空间适配层负责。 */
public record AtmospherePosition(Level level, BlockPos pos) {
    public AtmospherePosition {
        Objects.requireNonNull(level, "level");
        pos = Objects.requireNonNull(pos, "pos").immutable();
    }
}
