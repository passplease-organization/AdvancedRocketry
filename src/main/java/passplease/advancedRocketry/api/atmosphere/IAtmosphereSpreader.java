package passplease.advancedRocketry.api.atmosphere;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import passplease.advancedRocketry.atmosphere.*;

/**
 * 大气扩散源。只计算覆盖位置，不修改世界方块或直接写入 Handler。
 * 方块实体自行判断当前是否处于物理结构；航空学类型不泄漏进公共接口。
 */
public interface IAtmosphereSpreader {
    void whenChunkLoaded();

    void whenChunkUnloaded();

    default ArrayList<AtmospherePosition> createAtmosphere() {
        return collectAtmosphere(List.of());
    }

    /**
     * blocks 是上一次的覆盖位置，不是本次变化的方块，也不是 BlockState。
     * 使用只读快照重新验证连通性；不能只过滤旧位置，否则新打开的空间不会被发现。
     * 增量实现可以覆盖本方法；默认实现不会修改调用者的列表。
     */
    default ArrayList<AtmospherePosition> updateAtmosphere(ArrayList<AtmospherePosition> blocks) {
        return collectAtmosphere(List.copyOf(blocks));
    }

    /** 当前源方块实体是否处于物理结构，不能用作兼容功能开关。 */
    boolean workingOnAeronautics();

    /** 第一个通气格已充气且归属当前源，才允许复用；其他源的同种空气不算。 */
    default boolean hasOwnAtmosphere(AtmospherePosition position) {
        return AtmosphereHandler.getAtmosphere(position).isPresent()
                && AtmosphereHandler.getSpreaders(position).contains(this);
    }

    /** 只检查搜索入口，不运行区域遍历，也不读取未加载方块。 */
    default Optional<AtmospherePosition> findFirstAtmosphereBlock(AtmosphereTraversal.Space space) {
        return space.starts().stream().filter(position -> !space.isOpenBoundary(position))
                .filter(position -> position.level().hasChunkAt(position.pos()))
                .filter(position -> !isAtmosphereSealed(position)).findFirst();
    }

    default boolean canReuseAtmosphere(AtmosphereTraversal.Space space) {
        return findFirstAtmosphereBlock(space).filter(this::hasOwnAtmosphere).isPresent();
    }

    /** 位姿/机械关系变化后的轻量检查；不在此销毁区域。 */
    default boolean shouldUpdateAtmosphereForMovement() {
        return AtmosphereTraversal.needsMovementUpdate(this);
    }

    /** 搜索完成后记录坐标系和相交依赖；不是发布部分大气。 */
    default ArrayList<AtmospherePosition> finishAtmosphereCollection(List<AtmospherePosition> positions) {
        return new ArrayList<>(AtmosphereTraversal.collected(this, positions));
    }

    /** 真正卸载/移除源时释放移动跟踪；区域替换不调用它。 */
    default void forgetAtmosphereTracking() {
        AtmosphereTraversal.forget(this);
    }

    /** 周期性工作检查；方块变化触发的失效检测不应等待该周期。 */
    default boolean isAtmosphereWorkTick(long gameTime) {
        return (gameTime & 127L) == 0;
    }

    private ArrayList<AtmospherePosition> collectAtmosphere(List<AtmospherePosition> previous) {
        BlockEntity source = Objects.requireNonNull(getSource(), "Atmosphere source");
        Level level = source.getLevel();
        if (source.isRemoved() || level == null || level.isClientSide) return new ArrayList<>();
        if (!getAtmosphere().atmosphere.supportsLevel(level)) return new ArrayList<>();
        if (workingOnAeronautics() && AtmosphereHandler.AeronauticsLoaded) {
            Optional<AtmosphereTraversal.Space> structure = getAeronauticsSpace(previous);
            if (structure.isPresent()) {
                var result = AtmosphereTraversal.search(structure.get());
                if (result.status() == AtmosphereTraversal.Status.SEALED) {
                    return finishAtmosphereCollection(List.copyOf(result.positions()));
                }
                if (result.status() == AtmosphereTraversal.Status.LIMIT_EXCEEDED)
                    throw new AtmosphereTraversal.SearchLimitException("Structure atmosphere search limit exceeded; seal is unknown");
                // 只有确认结构开放才回退；超限、缺少适配等错误不代表漏气。
            }
        }
        var result = AtmosphereTraversal.search(getWorldSpace(previous));
        if (result.status() == AtmosphereTraversal.Status.LIMIT_EXCEEDED)
            throw new AtmosphereTraversal.SearchLimitException("World atmosphere search limit exceeded; seal is unknown");
        return finishAtmosphereCollection(List.copyOf(result.positions()));
    }

    /**
     * 返回包含全部相关子结构的统一气路空间；空值表示源位于结构外部。
     * 普通实现不引用航空学类，避免未安装航空学时加载其依赖。
     */
    default Optional<AtmosphereTraversal.Space> getAeronauticsSpace(List<AtmospherePosition> previous) {
        return AtmosphereTraversal.getAeronauticsSpace(this, previous);
    }

    /** 普通世界空间；适配航空学时必须覆盖此方法，将种子转换到实际世界坐标。 */
    default AtmosphereTraversal.Space getWorldSpace(List<AtmospherePosition> previous) {
        if (workingOnAeronautics() && AtmosphereHandler.AeronauticsLoaded)
            return AtmosphereTraversal.getAeronauticsWorldSpace(this, previous);
        return getOrdinaryWorldSpace(getAtmosphereStart());
    }

    /** 已完成坐标投影的普通世界搜索，避免航空学回退再次进入适配器。 */
    default AtmosphereTraversal.Space getOrdinaryWorldSpace(AtmospherePosition start) {
        Level level = start.level();
        return new AtmosphereTraversal.Space() {
            @Override
            public List<AtmospherePosition> starts() {
                return isBoundary(start.pos()) || !isAtmosphereSealed(start)
                        ? List.of(start) : List.of();
            }

            private boolean isBoundary(BlockPos pos) {
                return level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)
                        || !level.hasChunkAt(pos);
            }

            @Override
            public boolean isOpenBoundary(AtmospherePosition position) {
                return isBoundary(position.pos());
            }

            @Override
            public List<AtmospherePosition> neighbors(AtmospherePosition position) {
                var result = new ArrayList<AtmospherePosition>(6);
                for (Direction direction : Direction.values()) {
                    BlockPos next = position.pos().relative(direction);
                    var candidate = new AtmospherePosition(level, next);
                    // 未加载/越界格交给边界判断，不主动加载区块、不读取该格状态。
                    if (isBoundary(next) || !isAtmosphereSealed(candidate)) result.add(candidate);
                }
                return result;
            }

            @Override
            public int maxPositions() {
                return getMaxAtmospherePositions();
            }
        };
    }

    /** 默认从源坐标开始；有定向出气口的机器应覆盖此方法。 */
    default AtmospherePosition getAtmosphereStart() {
        BlockEntity source = Objects.requireNonNull(getSource());
        return new AtmospherePosition(Objects.requireNonNull(source.getLevel()), source.getBlockPos());
    }

    /** 默认使用 tag 覆盖与完整碰撞形状判断；扩散源可以覆盖。 */
    default boolean isAtmosphereSealed(AtmospherePosition position) {
        return SealableBlockHandler.isBlockSealed(position);
    }

    /** 搜索预算由扩散源决定，不在接口中擅自指定房间大小。 */
    int getMaxAtmospherePositions();

    BlockEntity getSource();

    IAtmosphere.IAtmosphereHolder getAtmosphere();
}
