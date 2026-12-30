package passplease.advancedRocketry.api;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.EntityEvent;
import org.jetbrains.annotations.Nullable;
import passplease.advancedRocketry.entity.RocketEntity;

/**
 * 逻辑服务端在 NeoForge.EVENT_BUS 上同步发布。订阅具体子类，只有 PreLaunch 可取消。
 * 世界、位置、UUID 在事件构造时记录。跨维度后请使用新事件的实体，勿缓存旧引用。
 * Launch 和 Deorbiting 也用于空间电梯轿厢。
 */
public abstract class RocketEvent extends EntityEvent {
    private final ServerLevel level;
    private final UUID vehicleId;
    private final BlockPos position;

    private RocketEvent(Entity vehicle) {
        super(vehicle);
        level = (ServerLevel)vehicle.level();
        vehicleId = vehicle.getUUID();
        position = vehicle.blockPosition().immutable();
    }

    public final ServerLevel getLevel() { return level; }
    public final UUID getVehicleId() { return vehicleId; }
    public final BlockPos getPosition() { return position; }

    public abstract static class RocketOnly extends RocketEvent {
        private RocketOnly(RocketEntity rocket) { super(rocket); }
        @Override public final RocketEntity getEntity() { return (RocketEntity)super.getEntity(); }
    }

    /** 结构已成功转移到世界中的火箭实体。 */
    public static final class Assembled extends RocketOnly {
        public Assembled(RocketEntity rocket) { super(rocket); }
    }

    /** 首次校验通过、倒计时开始前。红石发射的操作员为空，否决不会产生倒计时取消事件。 */
    public static final class PreLaunch extends RocketOnly implements ICancellableEvent {
        @Nullable private final ServerPlayer operator;
        public PreLaunch(RocketEntity rocket, @Nullable ServerPlayer operator) {
            super(rocket);
            this.operator = operator;
        }
        @Nullable public ServerPlayer getOperator() { return operator; }
    }

    public static final class LaunchCancelled extends RocketOnly {
        public enum Reason { MANUAL, PILOT_LEFT, VALIDATION_FAILED }
        private final Reason reason;
        public LaunchCancelled(RocketEntity rocket, Reason reason) {
            super(rocket);
            this.reason = reason;
        }
        public Reason getReason() { return reason; }
    }

    /** 正式起飞或电梯发车。 */
    public static final class Launch extends RocketEvent {
        public Launch(Entity vehicle) { super(vehicle); }
    }

    /** 到达出发世界的轨道高度，尚未执行轨道任务。 */
    public static final class InOrbit extends RocketOnly {
        public InOrbit(RocketEntity rocket) { super(rocket); }
    }

    /** 目标世界已接收火箭，或无人任务已登记。任务可在同一维度完成交接。 */
    public static final class Reached extends RocketOnly {
        private final ResourceKey<Level> source;
        public Reached(RocketEntity rocket, ResourceKey<Level> source) {
            super(rocket);
            this.source = source;
        }
        public ResourceKey<Level> getSourceDimension() { return source; }
        public ResourceKey<Level> getTargetDimension() { return getLevel().dimension(); }
    }

    /** 开始下降、返航，或电梯成功移交给目标控制器。 */
    public static final class Deorbiting extends RocketEvent {
        public Deorbiting(Entity vehicle) { super(vehicle); }
    }

    public static final class Landed extends RocketOnly {
        public Landed(RocketEntity rocket) { super(rocket); }
    }

    /** 失控下落后触地，不同时发布 Landed。 */
    public static final class Crashed extends RocketOnly {
        public Crashed(RocketEntity rocket) { super(rocket); }
    }

    /** 方块已恢复，实体已移除。 */
    public static final class Dismantled extends RocketOnly {
        private final BlockPos origin;
        public Dismantled(RocketEntity rocket, BlockPos origin) {
            super(rocket);
            this.origin = origin.immutable();
        }
        public BlockPos getOrigin() { return origin; }
    }

    public abstract static class Mission extends RocketOnly {
        private final long missionId;
        private final ResourceLocation missionType;
        private Mission(RocketEntity rocket, long missionId, ResourceLocation missionType) {
            super(rocket);
            this.missionId = missionId;
            this.missionType = missionType;
        }
        public final long getMissionId() { return missionId; }
        public final ResourceLocation getMissionType() { return missionType; }
    }

    /** 任务已接管载具，原火箭实体已移除。 */
    public static final class MissionStarted extends Mission {
        public MissionStarted(RocketEntity rocket, long id, ResourceLocation type) { super(rocket, id, type); }
    }

    /** 返航实体成功加入世界，等待区块或重试期间不发布。 */
    public static final class MissionReturned extends Mission {
        public MissionReturned(RocketEntity rocket, long id, ResourceLocation type) { super(rocket, id, type); }
    }
}
