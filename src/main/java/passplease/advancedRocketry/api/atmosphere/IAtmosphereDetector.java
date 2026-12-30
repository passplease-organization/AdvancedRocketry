package passplease.advancedRocketry.api.atmosphere;

import java.util.Objects;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;

/** 大气变化订阅者；Block 是共享实例，因此每个订阅必须携带具体位置。 */
public interface IAtmosphereDetector {
    /** 主动端点参与区域绑定与加载扫描。普通方块只在分批复查时响应。 */
    default boolean requiresAtmosphereSubscription() { return false; }

    /** 仅主动端点接收即时通知。null 表示未知环境，不应在此同步破坏方块。 */
    default void atmosphereChange(AtmospherePosition position, @Nullable IAtmosphere.IAtmosphereHolder previous,
                                  @Nullable IAtmosphere.IAtmosphereHolder target) {}

    /** 服务端分批回调。仅在状态需要改变时更新，破坏请交由 shouldDestroyInAtmosphere。 */
    default void onAtmosphereReview(AtmospherePosition position, BlockState state,
                                    IAtmosphere.IAtmosphereHolder atmosphere) {}

    /** 纯判定。返回 true 后 Handler 至少延迟一刻，按最新状态与大气再次判定。 */
    default boolean shouldDestroyInAtmosphere(AtmospherePosition position, BlockState state,
                                              IAtmosphere.IAtmosphereHolder atmosphere) {
        return false;
    }

    record Entry(AtmospherePosition position, IAtmosphereDetector detector) {
        public Entry {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(detector, "detector");
        }
    }
}
