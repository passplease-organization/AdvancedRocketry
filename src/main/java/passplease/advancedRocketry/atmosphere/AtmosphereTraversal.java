package passplease.advancedRocketry.atmosphere;

import java.util.*;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereSpreader;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereDetector;

/** 非递归连通遍历；密封、空间转换和开放边界由调用方提供。 */
public final class AtmosphereTraversal {
    private AtmosphereTraversal() {}

    /** 由航空学兼容模块安装；结构空间必须包含相关子结构的坐标转换和接缝。 */
    public interface AeronauticsAdapter {
        Optional<Space> structureSpace(IAtmosphereSpreader spreader, List<AtmospherePosition> previous);
        Space worldSpace(IAtmosphereSpreader spreader, List<AtmospherePosition> previous);
        default boolean isOnStructure(IAtmosphereSpreader spreader) { return false; }
        default boolean needsMovementUpdate(IAtmosphereSpreader spreader) { return false; }
        default List<AtmospherePosition> collected(IAtmosphereSpreader spreader, List<AtmospherePosition> positions) { return positions; }
        default void forget(IAtmosphereSpreader spreader) {}
        default void blockChanged(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {}
        default void clearLevel(net.minecraft.world.level.Level level) {}
        default void clearAll() {}
    }

    private static AeronauticsAdapter aeronauticsAdapter;

    public static boolean hasAeronauticsAdapter() {
        if (aeronauticsAdapter == null && AtmosphereHandler.AeronauticsLoaded)
            aeronauticsAdapter = new SableAtmosphereAdapter();
        return aeronauticsAdapter != null;
    }

    public static void setAeronauticsAdapter(AeronauticsAdapter adapter) {
        aeronauticsAdapter = Objects.requireNonNull(adapter);
    }

    public static Optional<Space> getAeronauticsSpace(IAtmosphereSpreader spreader,
                                                    List<AtmospherePosition> previous) {
        return Objects.requireNonNull(requireAdapter().structureSpace(spreader, List.copyOf(previous)));
    }

    public static Space getAeronauticsWorldSpace(IAtmosphereSpreader spreader,
                                                List<AtmospherePosition> previous) {
        return Objects.requireNonNull(requireAdapter().worldSpace(spreader, List.copyOf(previous)));
    }

    private static AeronauticsAdapter requireAdapter() {
        if (!hasAeronauticsAdapter())
            throw new IllegalStateException("Aeronautics atmosphere adapter has not been installed");
        return aeronauticsAdapter;
    }

    // 仅观察当前同步搜索；嵌套的航空学搜索也经过此处，不另起扫描或发布部分区域。
    private static final ThreadLocal<java.util.function.Consumer<AtmospherePosition>> observer = new ThreadLocal<>();

    public static <T> T observeSearch(java.util.function.Consumer<AtmospherePosition> listener,
                                     java.util.function.Supplier<T> operation) {
        var previous = observer.get();
        Objects.requireNonNull(listener);
        observer.set(previous == null ? listener : position -> {
            previous.accept(position);
            listener.accept(position);
        });
        try { return operation.get(); }
        finally {
            if (previous == null) observer.remove();
            else observer.set(previous);
        }
    }

    private static void observed(AtmospherePosition position) {
        var listener = observer.get();
        if (listener != null) listener.accept(position);
    }

    public static boolean isOnStructure(IAtmosphereSpreader spreader) {
        return AtmosphereHandler.AeronauticsLoaded && requireAdapter().isOnStructure(spreader);
    }

    public static boolean needsMovementUpdate(IAtmosphereSpreader spreader) {
        // 也要检查刚从物理结构拆回普通世界的源，不能先用 workingOnAeronautics 短路。
        return AtmosphereHandler.AeronauticsLoaded && requireAdapter().needsMovementUpdate(spreader);
    }

    public static List<AtmospherePosition> collected(IAtmosphereSpreader spreader, List<AtmospherePosition> positions) {
        return aeronauticsAdapter == null ? positions : aeronauticsAdapter.collected(spreader, positions);
    }

    public static void forget(IAtmosphereSpreader spreader) {
        if (aeronauticsAdapter != null) aeronauticsAdapter.forget(spreader);
    }

    public static void blockChanged(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
        if (aeronauticsAdapter != null) aeronauticsAdapter.blockChanged(level, pos);
    }

    public static void clearLevel(net.minecraft.world.level.Level level) {
        if (aeronauticsAdapter != null) aeronauticsAdapter.clearLevel(level);
    }

    public static void clearAll() {
        if (aeronauticsAdapter != null) aeronauticsAdapter.clearAll();
    }

    private record Observations(Set<IAtmosphereDetector.Entry> detectors, Set<AtmospherePosition> blocks, Set<AtmospherePosition> torches, Set<AtmospherePosition> pumpkins) {}
    private static final ThreadLocal<Observations> observations = new ThreadLocal<>();

    public record Discovery<T>(T result, Set<IAtmosphereDetector.Entry> detectors, Set<AtmospherePosition> blocks, Set<AtmospherePosition> torches, Set<AtmospherePosition> pumpkins) {}

    public static <T> Discovery<T> discoverDetectors(java.util.function.Supplier<T> operation) {
        var previous = observations.get();
        var found = new Observations(new LinkedHashSet<>(), new LinkedHashSet<>(), new HashSet<>(), new HashSet<>());
        observations.set(found);
        try {
            T result = operation.get();
            return new Discovery<>(result, Set.copyOf(found.detectors), Set.copyOf(found.blocks), Set.copyOf(found.torches), Set.copyOf(found.pumpkins));
        } finally {
            if (previous == null) observations.remove();
            else {
                previous.detectors.addAll(found.detectors);
                previous.blocks.addAll(found.blocks);
                previous.torches.addAll(found.torches);
                previous.pumpkins.addAll(found.pumpkins);
                observations.set(previous);
            }
        }
    }

    /** 密封检查已经读取状态。这里只收集非空气候选，具体方块行为在搜索提交后处理。 */
    public static void observeBlock(AtmospherePosition position, net.minecraft.world.level.block.state.BlockState state) {
        var found = observations.get();
        if (found == null) return;
        if (!state.isAir()) found.blocks.add(position);
        if (Combustion.isTorch(state)) found.torches.add(position);
        if (state.is(net.minecraft.world.level.block.Blocks.JACK_O_LANTERN)) found.pumpkins.add(position);
        if (state.getBlock() instanceof IAtmosphereDetector detector && detector.requiresAtmosphereSubscription())
            found.detectors.add(new IAtmosphereDetector.Entry(position, detector));
    }

    public interface Space {
        Collection<AtmospherePosition> starts();
        Collection<AtmospherePosition> neighbors(AtmospherePosition position);
        boolean isOpenBoundary(AtmospherePosition position);
        int maxPositions();
    }

    public static final class SearchLimitException extends IllegalStateException {
        public SearchLimitException(String message) { super(message); }
    }

    public enum Status { SEALED, OPEN, LIMIT_EXCEEDED }
    public record Result(Status status, Set<AtmospherePosition> positions) {
        public Result { positions = Set.copyOf(positions); }
    }

    /** 搜索全部完成后才返回密闭结果；超限和开放都不发布部分覆盖范围。 */
    public static Result search(Space space) {
        if (space.maxPositions() <= 0) throw new IllegalArgumentException("Positive search limit required");
        Set<AtmospherePosition> visited = new HashSet<>();
        ArrayDeque<AtmospherePosition> pending = new ArrayDeque<>();
        for (var start : space.starts()) {
            if (visited.add(start)) pending.add(start);
        }
        if (visited.size() > space.maxPositions()) return new Result(Status.LIMIT_EXCEEDED, Set.of());
        while (!pending.isEmpty()) {
            var position = pending.removeFirst();
            observed(position);
            // 不把未加载位置误当作墙；适配层必须在 neighbors 读取前处理边界。
            if (space.isOpenBoundary(position)) return new Result(Status.OPEN, Set.of());
            for (var neighbor : space.neighbors(position)) {
                if (!visited.add(neighbor)) continue;
                if (visited.size() > space.maxPositions()) return new Result(Status.LIMIT_EXCEEDED, Set.of());
                pending.addLast(neighbor);
            }
        }
        return new Result(Status.SEALED, visited);
    }
}
