package passplease.advancedRocketry.atmosphere;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.dimension.StationManager;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereDetector;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereSpreader;

/**
 * Work on server, all data not stored into files, should be generated when the world loaded in, and need to be earlier than player log in
 * */
public final class AtmosphereHandler implements IAtmosphereDetector {
    public static final AtmosphereHandler INSTANCE = new AtmosphereHandler();
    private AtmosphereHandler() {}

    /** 原版邻居更新入口；按已注册位置及通气性变化筛选。 */
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide)
            onBlockChanged(level, event.getPos(), event.getNotifiedSides());
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level && !level.isClientSide)
            clearLevel(level);
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        clearAll();
    }

    public static final boolean AeronauticsLoaded = ModList.get().isLoaded(Constants.AERONAUTICS_MODID);
    static final List<IAtmosphere> registeredAtmospheres = new ArrayList<>();
    public static final List<IAtmosphere> Atmospheres = Collections.unmodifiableList(registeredAtmospheres);
    public static final long EMPTY_ATMOSPHERE_DATA = 0;
    public static final long ID_FILTER = (1L << Byte.SIZE) - 1;

    private static final Map<java.util.UUID, Long> previousPlayerAtmospheres = new HashMap<>();

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        previousPlayerAtmospheres.remove(event.getEntity().getUUID());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        previousPlayerAtmospheres.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new passplease.advancedRocketry.network.AtmosphereExposurePayload(EMPTY_ATMOSPHERE_DATA, false));
    }

    /** 重算期间保留已提交区域，dirty 只请求下一次搜索。 */
    private static final class Environment {
        final long data;
        final Set<AtmospherePosition> positions;
        final Set<IAtmosphereDetector.Entry> detectors;
        final Set<AtmospherePosition> blocks = new HashSet<>();
        final Set<AtmospherePosition> torches = new HashSet<>();
        final Set<AtmospherePosition> pumpkins = new HashSet<>();
        boolean dirty;

        Environment(long data, Set<AtmospherePosition> positions, Set<IAtmosphereDetector.Entry> detectors) {
            this.data = data;
            this.positions = positions;
            this.detectors = detectors;
        }
        Environment withDetectors(Set<IAtmosphereDetector.Entry> detectors) {
            var result = new Environment(data, positions, detectors);
            result.blocks.addAll(blocks);
            result.torches.addAll(torches);
            result.pumpkins.addAll(pumpkins);
            result.dirty = dirty;
            return result;
        }
        boolean contains(AtmospherePosition position) {
            return positions.contains(position) || detectors.stream().anyMatch(entry -> entry.position().equals(position));
        }
    }

    private static final Map<IAtmosphereSpreader, Environment> environments = new HashMap<>();
    private static final Map<Level, IAtmosphere.IAtmosphereHolder> defaultAtmospheres = new HashMap<>();
    // 仅保存尚未归属任何区域的订阅；区域内的同一 Entry 不再在这里重复保存。
    private static final Set<IAtmosphereDetector.Entry> unboundDetectors = new HashSet<>();

    /** 仅普通世界中依靠事件刷新的扩散源加入强制调度。 */
    public interface ManagedSpreader extends IAtmosphereSpreader {
        void refreshRegion(Runnable publish);
    }

    private static final Set<ManagedSpreader> pending = new LinkedHashSet<>();
    private static final Set<AtmospherePosition> reviews = new LinkedHashSet<>();
    private static final int REVIEW_BUDGET = 256;
    private static final int DESTROY_BUDGET = 256;
    static final TagKey<Block> BREAKABLE_TORCHES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere/breakable_torches"));
    private static final LinkedHashMap<AtmospherePosition, Block> destruction = new LinkedHashMap<>();
    private static boolean processingBlocks;

    static void rulesChanged(SealRules rules) {
        for (var source : environments.keySet()) {
            if (!(source instanceof ManagedSpreader managed) || SealRules.get(source.getSource().getLevel()) != rules) continue;
            if (source.workingOnAeronautics()) source.forgetAtmosphereTracking();
            else pending.add(managed);
        }
    }

    static boolean refreshNext(MinecraftServer server) {
        var iterator = pending.iterator();
        while (iterator.hasNext()) {
            var source = iterator.next();
            var be = source.getSource();
            if (be.getLevel() == null) {
                iterator.remove();
                continue;
            }
            if (be.getLevel().getServer() != server) continue;
            iterator.remove();
            if (!be.isRemoved() && !source.workingOnAeronautics() && environments.containsKey(source)) {
                source.forgetAtmosphereTracking();
                source.refreshRegion(() -> updateAtmosphere(source));
            }
            return true;
        }
        return false;
    }

    static void finishRefreshes(MinecraftServer server) {
        while (refreshNext(server)) { /* 正常停服时完成尚未处理的存档规则。 */ }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        refreshNext(event.getServer());
        var rules = TorchRules.get(event.getServer().overworld());
        if (rules != null && reviews.size() < REVIEW_BUDGET * 4) rules.scan();
        processReviews();
    }

    /** 在区域提交后分批分发，消费方只拿到仍加载的坐标和当前环境。 */
    public static final class BlockReview extends net.neoforged.bus.api.Event {
        public final AtmospherePosition position;
        public final Optional<IAtmosphere.IAtmosphereHolder> atmosphere;

        private BlockReview(AtmospherePosition position) {
            this.position = position;
            this.atmosphere = blockAtmosphere(position, position.level().getBlockState(position.pos()));
        }
    }

    /** 每个服务端刻末仅调用一次。先冻结复查批次，再执行上一刻的破坏，最后产生新任务。 */
    static void processReviews() {
        if (processingBlocks || (reviews.isEmpty() && destruction.isEmpty())) return;
        processingBlocks = true;
        try {
            var batch = new ArrayList<AtmospherePosition>(Math.min(REVIEW_BUDGET, reviews.size()));
            var it = reviews.iterator();
            while (it.hasNext() && batch.size() < REVIEW_BUDGET) {
                batch.add(it.next());
                it.remove();
            }
            for (int i = 0; i < DESTROY_BUDGET && !destruction.isEmpty(); i++) {
                var task = destruction.pollFirstEntry();
                destroyIfRequired(task.getKey(), task.getValue());
            }
            for (var position : batch) reviewBlock(position);
        } finally {
            processingBlocks = false;
        }
    }

    private static Optional<IAtmosphere.IAtmosphereHolder> blockAtmosphere(AtmospherePosition position, BlockState state) {
        // 南瓜灯是实心方块，取雕刻面前的环境。
        if (state.is(net.minecraft.world.level.block.Blocks.JACK_O_LANTERN))
            return getEffectiveAtmosphere(new AtmospherePosition(position.level(), position.pos().relative(
                    state.getValue(net.minecraft.world.level.block.CarvedPumpkinBlock.FACING))));
        return getEffectiveAtmosphere(position);
    }

    public static void reviewLight(Level level, BlockPos pos, BlockState state) {
        var point = new AtmospherePosition(level, pos);
        if (!Combustion.isTorch(state) || updatingTorches) {
            reviews.add(point);
            return;
        }
        updatingTorches = true;
        try {
            blockAtmosphere(point, state).ifPresent(air -> Combustion.review(point, state, air));
        } finally {
            updatingTorches = false;
        }
    }

    // 火把转换立即通知红石。邻居回调造成的嵌套请求由普通队列接手。
    private static boolean updatingTorches;
    private static void updateTorches(Set<AtmospherePosition> torches) {
        if (torches.isEmpty()) return;
        if (updatingTorches) {
            reviews.addAll(torches);
            return;
        }
        for (var point : List.copyOf(torches)) {
            if (!point.level().hasChunkAt(point.pos())) continue;
            var state = point.level().getBlockState(point.pos());
            if (Combustion.isTorch(state)) reviewLight(point.level(), point.pos(), state);
        }
    }

    static void queueReview(AtmospherePosition point) { reviews.add(point); }

    private static void reviewBlock(AtmospherePosition position) {
        if (!(position.level() instanceof ServerLevel level) || !level.hasChunkAt(position.pos())) return;
        var state = level.getBlockState(position.pos());
        if (state.isAir()) return;
        var review = new BlockReview(position);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(review);
        if (review.atmosphere.isEmpty() || !level.hasChunkAt(position.pos())
                || level.getBlockState(position.pos()) != state) return;
        var atmosphere = review.atmosphere.get();
        if (shouldDestroy(position, state, atmosphere)) {
            destruction.put(position, state.getBlock());
        } else if (state.getBlock() instanceof IAtmosphereDetector detector) {
            detector.onAtmosphereReview(position, state, atmosphere);
        }
    }

    private static boolean shouldDestroy(AtmospherePosition position, BlockState state,
                                         IAtmosphere.IAtmosphereHolder atmosphere) {
        if (state.getBlock() instanceof IAtmosphereDetector detector)
            return detector.shouldDestroyInAtmosphere(position, state, atmosphere);
        return TorchRules.listed(position.level(), state) && atmosphere instanceof AtmosphereType.Holder holder
                && !holder.allowsCombustion();
    }

    private static void destroyIfRequired(AtmospherePosition position, Block original) {
        if (!(position.level() instanceof ServerLevel level) || !level.hasChunkAt(position.pos())) return;
        var state = level.getBlockState(position.pos());
        if (!state.is(original)) return;
        var atmosphere = getEffectiveAtmosphere(position);
        if (atmosphere.isPresent() && shouldDestroy(position, state, atmosphere.get()))
            level.destroyBlock(position.pos(), true);
    }

    private static Set<IAtmosphereDetector.Entry> subscriptions(Collection<IAtmosphereDetector.Entry> entries) {
        return entries.stream().filter(e -> e.detector().requiresAtmosphereSubscription())
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public static boolean isLevelSupported(Level level) {
        return passplease.advancedRocketry.api.ARConfiguration.getCurrentConfig().enableOxygen
                && Atmospheres.stream().anyMatch(atmosphere -> atmosphere.supportsLevel(level));
    }

    public static IAtmosphere.IAtmosphereHolder createAtmosphere(IAtmosphereSpreader spreader) {
        return create(spreader, null);
    }

    public static IAtmosphere.IAtmosphereHolder createAtmosphere(IAtmosphereSpreader spreader,
            Collection<IAtmosphereDetector.Entry> detectors) {
        return create(spreader, subscriptions(detectors));
    }

    private static IAtmosphere.IAtmosphereHolder create(IAtmosphereSpreader spreader,
            Set<IAtmosphereDetector.Entry> explicit) {
        var holder = Objects.requireNonNull(spreader.getAtmosphere());
        if (!holder.atmosphere.supportsLevel(Objects.requireNonNull(spreader.getSource().getLevel()))) {
            removeAtmosphere(spreader);
            return holder;
        }
        var discovery = AtmosphereTraversal.discoverDetectors(spreader::createAtmosphere);
        replace(spreader, discovery.result(), holder,
                explicit == null ? discoveredGroup(spreader, discovery.result(), discovery.detectors()) : explicit, discovery.blocks(), discovery.torches(), discovery.pumpkins());
        return holder;
    }

    public static void updateAtmosphere(IAtmosphereSpreader spreader) { update(spreader, null); }

    public static void updateAtmosphere(IAtmosphereSpreader spreader, Collection<IAtmosphereDetector.Entry> detectors) {
        update(spreader, subscriptions(detectors));
    }

    private static void update(IAtmosphereSpreader spreader, Set<IAtmosphereDetector.Entry> explicit) {
        var previous = environments.get(spreader);
        if (previous == null) return;
        if (!spreader.getAtmosphere().atmosphere.supportsLevel(Objects.requireNonNull(spreader.getSource().getLevel()))) {
            removeAtmosphere(spreader);
            return;
        }
        var discovery = AtmosphereTraversal.discoverDetectors(() -> spreader.updateAtmosphere(new ArrayList<>(previous.positions)));
        replace(spreader, discovery.result(), spreader.getAtmosphere(),
                explicit == null ? discoveredGroup(spreader, discovery.result(), discovery.detectors()) : explicit, discovery.blocks(), discovery.torches(), discovery.pumpkins());
        // 仅普通通风口共享一次成功搜索。隔墙另一侧和不同搜索预算必须独立验证。
        var current = environments.get(spreader);
        if (current == null || !(spreader instanceof ManagedSpreader) || spreader.workingOnAeronautics()) return;
        for (var peer : List.copyOf(environments.keySet())) {
            if (peer == spreader || !(peer instanceof ManagedSpreader managed) || peer.getClass() != spreader.getClass()) continue;
            var old = environments.get(peer);
            if (old == null || (!old.dirty && !pending.contains(managed)) || peer.getSource().isRemoved()
                    || peer.workingOnAeronautics() || old.data != current.data
                    || peer.getMaxAtmospherePositions() != spreader.getMaxAtmospherePositions()
                    || !current.positions.contains(peer.getAtmosphereStart())) continue;
            managed.refreshRegion(() -> replace(peer, current.positions, peer.getAtmosphere(),
                    discoveredGroup(peer, current.positions, current.detectors), current.blocks, current.torches, current.pumpkins));
        }
    }

    private static Set<IAtmosphereDetector.Entry> discoveredGroup(IAtmosphereSpreader spreader,
            Collection<AtmospherePosition> positions, Collection<IAtmosphereDetector.Entry> found) {
        Set<AtmospherePosition> covered = Set.copyOf(positions);
        Set<IAtmosphereDetector.Entry> candidates = new LinkedHashSet<>(found);
        var old = environments.get(spreader);
        if (old != null) candidates.addAll(old.detectors);
        candidates.addAll(unboundDetectors);
        candidates.removeIf(entry -> !touches(covered, entry.position()));
        return Set.copyOf(candidates);
    }

    private static boolean touches(Set<AtmospherePosition> covered, AtmospherePosition position) {
        if (covered.contains(position)) return true;
        for (var side : net.minecraft.core.Direction.values())
            if (covered.contains(new AtmospherePosition(position.level(), position.pos().relative(side)))) return true;
        return false;
    }

    private static boolean touches(Environment environment, AtmospherePosition position) {
        if (environment.contains(position)) return true;
        for (var side : net.minecraft.core.Direction.values())
            if (environment.contains(new AtmospherePosition(position.level(), position.pos().relative(side)))) return true;
        return false;
    }

    private static void replace(IAtmosphereSpreader spreader, Collection<AtmospherePosition> positions,
            IAtmosphere.IAtmosphereHolder holder, Set<IAtmosphereDetector.Entry> detectors,
            Set<AtmospherePosition> observed, Set<AtmospherePosition> observedTorches,
            Set<AtmospherePosition> observedPumpkins) {
        Set<AtmospherePosition> next = Set.copyOf(positions);
        if (next.isEmpty() || next.stream().map(AtmospherePosition::level).distinct()
                .anyMatch(level -> !holder.atmosphere.supportsLevel(level))) { removeAtmosphere(spreader); return; }
        long data = holder.toLong();
        if (data == EMPTY_ATMOSPHERE_DATA || !validData(data) || getAtmosphere(data) != holder.atmosphere)
            throw new IllegalArgumentException("Invalid atmosphere encoding; zero is reserved for empty atmosphere");
        for (var entry : detectors)
            if (!holder.atmosphere.supportsLevel(entry.position().level()))
                throw new IllegalArgumentException("Detector Level not supported by atmosphere");
        var previous = environments.get(spreader);
        pending.remove(spreader);
        var blocks = new HashSet<>(observed);
        var torches = new HashSet<>(observedTorches);
        var pumpkins = new HashSet<>(observedPumpkins);
        // 航空学复用部分舱室时不会再次触发密封检查。
        if (previous != null && spreader.workingOnAeronautics()) {
            blocks.addAll(previous.blocks);
            torches.addAll(previous.torches);
            pumpkins.addAll(previous.pumpkins);
        }
        blocks.retainAll(next);
        torches.retainAll(next);
        pumpkins.removeIf(p -> !touches(next, p));
        blocks.addAll(pumpkins);
        if (previous != null && previous.data == data
                && previous.positions.equals(next) && previous.detectors.equals(detectors)) {
            previous.dirty = false;
            previous.blocks.clear();
            previous.blocks.addAll(blocks);
            previous.torches.clear();
            previous.torches.addAll(torches);
            previous.pumpkins.clear();
            previous.pumpkins.addAll(pumpkins);
            reviews.addAll(blocks);
            return;
        }
        // 相同环境允许共享；不同环境只对实际相交的覆盖和检测端点检查冲突。
        for (var entry : environments.entrySet()) {
            var other = entry.getValue();
            if (entry.getKey() == spreader || other.data == data) continue;
            boolean conflict = !Collections.disjoint(next, other.positions)
                    || other.detectors.stream().anyMatch(detector -> next.contains(detector.position()))
                    || detectors.stream().anyMatch(detector -> other.contains(detector.position())
                    || (detector.detector() instanceof net.minecraft.world.level.block.Block && touches(other, detector.position())));
            if (conflict) throw new IllegalStateException("Conflicting atmospheres between spreaders");
        }
        Set<AtmospherePosition> affected = detectorPositions(detectors);
        if (previous != null) affected.addAll(detectorPositions(previous.detectors));
        for (var pos : detectorLocations())
            if (next.contains(pos) || (previous != null && previous.positions.contains(pos))) affected.add(pos);
        var before = snapshots(affected);
        var current = new Environment(data, next, detectors);
        current.blocks.addAll(blocks);
        current.torches.addAll(torches);
        current.pumpkins.addAll(pumpkins);
        environments.put(spreader, current);
        if (previous != null) reviews.addAll(previous.blocks);
        reviews.addAll(blocks);
        unboundDetectors.removeAll(detectors);
        if (previous != null) retainUnboundBlocks(previous.detectors, null);
        notifyChanges(before);
        if (previous != null) updateTorches(previous.torches);
        updateTorches(current.torches);
    }

    /** 区域消失后仍在世界中的方块继续接收默认环境通知；不保留失效的 Block 实例。 */
    private static void retainUnboundBlocks(Collection<IAtmosphereDetector.Entry> entries, Level unloading) {
        for (var entry : entries) {
            if (!(entry.detector() instanceof net.minecraft.world.level.block.Block block)
                    || entry.position().level() == unloading || hasBinding(entry)) continue;
            var level = entry.position().level();
            if (level.hasChunkAt(entry.position().pos()) && level.getBlockState(entry.position().pos()).is(block))
                unboundDetectors.add(entry);
        }
    }

    private static boolean hasBinding(IAtmosphereDetector.Entry entry) {
        return environments.values().stream().anyMatch(environment -> environment.detectors.contains(entry));
    }

    private static Set<IAtmosphereDetector.Entry> detectorEntries() {
        Set<IAtmosphereDetector.Entry> result = new LinkedHashSet<>(unboundDetectors);
        environments.values().forEach(environment -> result.addAll(environment.detectors));
        return result;
    }

    private static Set<AtmospherePosition> detectorPositions(Collection<IAtmosphereDetector.Entry> entries) {
        Set<AtmospherePosition> result = new HashSet<>();
        entries.forEach(entry -> result.add(entry.position()));
        return result;
    }

    private static Set<AtmospherePosition> detectorLocations() { return detectorPositions(detectorEntries()); }

    private static Set<IAtmosphereDetector> listenersAt(AtmospherePosition position) {
        Set<IAtmosphereDetector> result = new LinkedHashSet<>();
        for (var entry : unboundDetectors) if (entry.position().equals(position)) result.add(entry.detector());
        for (var environment : environments.values()) for (var entry : environment.detectors)
            if (entry.position().equals(position)) result.add(entry.detector());
        result.remove(INSTANCE);
        return result;
    }

    private record DetectorSnapshot(AtmospherePosition position, IAtmosphere.IAtmosphereHolder atmosphere,
                                    Set<IAtmosphereDetector> listeners) {}
    private record DetectorChange(DetectorSnapshot previous, DetectorSnapshot target) {}

    private static DetectorSnapshot snapshot(AtmospherePosition position) {
        return new DetectorSnapshot(position, getEffectiveAtmosphere(position).orElse(null), listenersAt(position));
    }
    private static List<DetectorSnapshot> snapshots(Collection<AtmospherePosition> positions) {
        return positions.stream().map(AtmosphereHandler::snapshot).toList();
    }
    private static boolean sameAtmosphere(IAtmosphere.IAtmosphereHolder a, IAtmosphere.IAtmosphereHolder b) {
        return a == b || (a != null && b != null && a.atmosphere == b.atmosphere && a.toLong() == b.toLong());
    }
    private static void notifyChanges(List<DetectorSnapshot> before) {
        // 仅在事务期间保留快照；先取得整批最终状态，避免中间空环境脉冲。
        var changes = before.stream().map(old -> new DetectorChange(old, snapshot(old.position))).toList();
        for (var change : changes) {
            var old = change.previous;
            var current = change.target;
            if (!sameAtmosphere(old.atmosphere, current.atmosphere)) {
                INSTANCE.atmosphereChange(old.position, old.atmosphere, current.atmosphere);
                for (var listener : old.listeners) if (!current.listeners.contains(listener))
                    listener.atmosphereChange(old.position, old.atmosphere, current.atmosphere);
            } else {
                for (var listener : current.listeners) if (!old.listeners.contains(listener))
                    listener.atmosphereChange(old.position, old.atmosphere, current.atmosphere);
            }
        }
    }

    @Override public void atmosphereChange(AtmospherePosition position, IAtmosphere.IAtmosphereHolder previous,
                                            IAtmosphere.IAtmosphereHolder target) {
        for (var listener : listenersAt(position)) listener.atmosphereChange(position, previous, target);
    }

    public static void registerDetector(IAtmosphereDetector.Entry entry) {
        if (!entry.detector().requiresAtmosphereSubscription()) return;
        Set<IAtmosphereSpreader> owners = new HashSet<>();
        environments.forEach((spreader, environment) -> {
            if (touches(environment, entry.position())) owners.add(spreader);
        });
        if (owners.stream().map(owner -> environments.get(owner).data).distinct().count() > 1)
            throw new IllegalStateException("Conflicting atmospheres at " + entry.position());
        boolean changed = owners.isEmpty() ? !hasBinding(entry) && !unboundDetectors.contains(entry)
                : unboundDetectors.contains(entry) || owners.stream().anyMatch(owner -> !environments.get(owner).detectors.contains(entry));
        if (!changed) return;
        var before = snapshots(List.of(entry.position()));
        if (owners.isEmpty()) unboundDetectors.add(entry);
        else {
            unboundDetectors.remove(entry);
            for (var owner : owners) {
                var environment = environments.get(owner);
                Set<IAtmosphereDetector.Entry> entries = new HashSet<>(environment.detectors);
                entries.add(entry);
                environments.put(owner, environment.withDetectors(Set.copyOf(entries)));
            }
        }
        notifyChanges(before);
    }

    public static void unregisterDetector(IAtmosphereDetector.Entry entry) {
        unboundDetectors.remove(entry);
        environments.replaceAll((spreader, environment) -> {
            if (!environment.detectors.contains(entry)) return environment;
            Set<IAtmosphereDetector.Entry> entries = new HashSet<>(environment.detectors);
            entries.remove(entry);
            return environment.withDetectors(Set.copyOf(entries));
        });
    }

    public static Optional<IAtmosphere.IAtmosphereHolder> getEffectiveAtmosphere(AtmospherePosition position) {
        return getEffectiveAtmosphere(position, position.pos().getY());
    }

    static Optional<IAtmosphere.IAtmosphereHolder> getEffectiveAtmosphere(AtmospherePosition position, double y) {
        if (!passplease.advancedRocketry.api.ARConfiguration.getCurrentConfig().enableOxygen) return Optional.empty();
        return getAtmosphere(position).or(() -> {
            var level = position.level();
            if (!(level instanceof ServerLevel server)) return getDefaultAtmosphere(level);
            return StationManager.getSpaceObject(server, position.pos())
                    .map(ISpaceObject::getAtmosphere)
                    .filter(holder -> holder.atmosphere.supportsLevel(level))
                    .or(() -> getDefaultAtmosphere(level))
                    .or(() -> {
                        if (level.dimension().equals(passplease.advancedRocketry.dimension.DimensionManager.SPACE_STATION))
                            return Optional.of(AtmosphereType.VACUUM);
                        var planet = passplease.advancedRocketry.dimension.DimensionManager.surfacePlanet(level);
                        return planet == null ? Optional.empty() : Optional.of(planet.getAtmosphereAtHeight(y));
                    });
        });
    }

    public static void onBlockChanged(Level level, BlockPos pos) {
        onBlockChanged(level, pos, EnumSet.allOf(net.minecraft.core.Direction.class));
    }

    public static void onBlockChanged(Level level, BlockPos pos, Set<net.minecraft.core.Direction> notifiedSides) {
        if (level.isClientSide || !isLevelSupported(level)) return;
        // 真空室外没有扩散源，收到方块更新仍需复查声明了环境行为的方块。
        if (level.hasChunkAt(pos)) {
            var state = level.getBlockState(pos);
            if (!state.isAir() && (state.getBlock() instanceof IAtmosphereDetector || TorchRules.listed(level, state)))
                reviews.add(new AtmospherePosition(level, pos));
        }
        onPositionChanged(level, pos, notifiedSides);
        // 框边本身是普通实心方块，变化还会影响相邻中心的通气性。
        for (var direction : net.minecraft.core.Direction.values()) {
            BlockPos center = pos.relative(direction);
            if (SealableBlockHandler.pipeSealFrameAffected(level, center, direction.getOpposite()))
                onPositionChanged(level, center, EnumSet.allOf(net.minecraft.core.Direction.class));
        }
    }

    private static void onPositionChanged(Level level, BlockPos pos, Set<net.minecraft.core.Direction> notifiedSides) {
        AtmosphereTraversal.blockChanged(level, pos);
        Set<IAtmosphereSpreader> affected = new HashSet<>(getSpreaders(level, pos));
        for (var side : notifiedSides) affected.addAll(getSpreaders(level, pos.relative(side)));
        for (var spreader : affected) {
            var environment = environments.get(spreader);
            if (environment == null) continue;
            var position = new AtmospherePosition(level, pos);
            // 内部变动只维护候选坐标，不撤销现有区域，也不触发搜索。
            if (environment.positions.contains(position)) {
                environment.torches.remove(position);
                if (level.hasChunkAt(pos) && !level.getBlockState(pos).isAir()) {
                    if (Combustion.isTorch(level.getBlockState(pos))) environment.torches.add(position);
                    environment.blocks.add(position);
                    reviews.add(position);
                } else environment.blocks.remove(position);
                continue;
            }
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.JACK_O_LANTERN)) {
                environment.pumpkins.add(position);
                environment.blocks.add(position);
            } else if (environment.pumpkins.remove(position)) environment.blocks.remove(position);
            // 检测端点也可能属于 contains，实际边缘必须紧邻覆盖格。
            if (!environment.dirty && touches(environment.positions, position)
                    && level.hasChunkAt(pos) && !spreader.isAtmosphereSealed(position))
                environment.dirty = true;
        }
    }

    public static boolean takeDirty(IAtmosphereSpreader spreader) {
        var environment = environments.get(spreader);
        if (environment == null) return false;
        boolean dirty = environment.dirty;
        environment.dirty = false;
        return dirty;
    }

    public static boolean hasSpreader(IAtmosphereSpreader spreader) { return environments.containsKey(spreader); }

    public static int getAtmosphereSize(IAtmosphereSpreader spreader) {
        var environment = environments.get(spreader);
        return environment == null ? 0 : environment.positions.size();
    }

    public static void removeAtmosphere(IAtmosphereSpreader spreader) {
        removeAtmosphere(spreader, true);
    }

    public static void unloadAtmosphere(IAtmosphereSpreader spreader) {
        removeAtmosphere(spreader, false);
    }

    private static void removeAtmosphere(IAtmosphereSpreader spreader, boolean review) {
        pending.remove(spreader);
        var environment = environments.get(spreader);
        if (environment == null) return;
        Set<AtmospherePosition> points = detectorPositions(environment.detectors);
        for (var pos : detectorLocations()) if (environment.positions.contains(pos)) points.add(pos);
        var before = snapshots(points);
        environments.remove(spreader);
        if (review) reviews.addAll(environment.blocks);
        retainUnboundBlocks(environment.detectors, null);
        notifyChanges(before);
        if (review) updateTorches(environment.torches);
    }

    public static void clearLevel(Level level) {
        Set<IAtmosphereSpreader> removed = new HashSet<>();
        Set<IAtmosphereDetector.Entry> oldEntries = new HashSet<>();
        environments.forEach((spreader, environment) -> {
            if (spreader.getSource().getLevel() == level || environment.positions.stream().anyMatch(pos -> pos.level() == level)
                    || environment.detectors.stream().anyMatch(entry -> entry.position().level() == level)) {
                removed.add(spreader);
                oldEntries.addAll(environment.detectors);
            }
        });
        Set<AtmospherePosition> points = detectorPositions(oldEntries);
        detectorLocations().stream().filter(pos -> pos.level() == level).forEach(points::add);
        var before = snapshots(points);
        removed.forEach(environments::remove);
        pending.removeAll(removed);
        reviews.removeIf(p -> p.level() == level);
        destruction.keySet().removeIf(p -> p.level() == level);
        defaultAtmospheres.remove(level);
        TorchRules.clear(level);
        AtmosphereTraversal.clearLevel(level);
        retainUnboundBlocks(oldEntries, level);
        notifyChanges(before);
        unboundDetectors.removeIf(entry -> entry.position().level() == level);
    }

    /** 加载时按需读取 chunk palette，不保存一份 loading 检测机索引，也不提前读取 Level。 */
    public static void onChunkLoad(net.neoforged.neoforge.event.level.ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || !(event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk)) return;
        var rules = TorchRules.get(level);
        if (rules != null) rules.track(chunk);
        for (var entry : detectorsInChunk(chunk))
            if (entry.detector() instanceof net.minecraft.world.level.block.Block block)
                chunk.getBlockTicks().schedule(new net.minecraft.world.ticks.ScheduledTick<>(block,
                        entry.position().pos(), level.getGameTime() + 1, level.nextSubTickCount()));
    }

    static List<IAtmosphereDetector.Entry> detectorsInChunk(net.minecraft.world.level.chunk.LevelChunk chunk) {
        Level level = chunk.getLevel();
        List<IAtmosphereDetector.Entry> found = new ArrayList<>();
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (!section.getStates().maybeHas(state -> state.getBlock() instanceof IAtmosphereDetector detector
                    && detector.requiresAtmosphereSubscription())) continue;
            int yBase = net.minecraft.core.SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                if (section.getBlockState(x, y, z).getBlock() instanceof IAtmosphereDetector detector
                        && detector.requiresAtmosphereSubscription())
                    found.add(new IAtmosphereDetector.Entry(new AtmospherePosition(level, new BlockPos(
                            chunk.getPos().getMinBlockX() + x, yBase + y, chunk.getPos().getMinBlockZ() + z)), detector));
            }
        }
        return List.copyOf(found);
    }

    public static void onChunkUnload(net.neoforged.neoforge.event.level.ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) return;
        var rules = TorchRules.get(level);
        if (rules != null && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk loaded) rules.forget(loaded);
        var chunk = event.getChunk().getPos();
        java.util.function.Predicate<AtmospherePosition> unloading = p -> p.level() == level
                && (p.pos().getX() >> 4) == chunk.x && (p.pos().getZ() >> 4) == chunk.z;
        reviews.removeIf(unloading);
        destruction.keySet().removeIf(unloading);
        for (var entry : detectorEntries()) {
            var pos = entry.position();
            if (pos.level() == level && (pos.pos().getX() >> 4) == chunk.x && (pos.pos().getZ() >> 4) == chunk.z)
                unregisterDetector(entry);
        }
    }

    public static Set<IAtmosphereSpreader> getSpreaders(AtmospherePosition position) {
        Set<IAtmosphereSpreader> result = new HashSet<>();
        environments.forEach((spreader, environment) -> { if (environment.contains(position)) result.add(spreader); });
        return Set.copyOf(result);
    }

    public static Set<IAtmosphereSpreader> getSpreaders(Level level, BlockPos pos) {
        return getSpreaders(new AtmospherePosition(level, pos));
    }

    public static Optional<IAtmosphere.IAtmosphereHolder> getAtmosphere(Level level, BlockPos pos) {
        return getAtmosphere(new AtmospherePosition(level, pos));
    }

    public static Optional<IAtmosphere.IAtmosphereHolder> getAtmosphere(AtmospherePosition position) {
        for (var environment : environments.values()) {
            if (!environment.contains(position)) continue;
            var holder = getAtmosphereHolder(environment.data);
            if (holder.atmosphere.supportsLevel(position.level())) return Optional.of(holder);
        }
        return Optional.empty();
    }

    public static boolean validData(long data) {
        int id = Byte.toUnsignedInt(getID(data));
        return data == EMPTY_ATMOSPHERE_DATA || (id > 0 && id <= Atmospheres.size());
    }

    public static IAtmosphere getAtmosphere(long data) {
        if (data == EMPTY_ATMOSPHERE_DATA || !validData(data)) throw new IllegalArgumentException("Invalid atmosphere data");
        return Atmospheres.get(Byte.toUnsignedInt(getID(data)) - 1);
    }

    public static IAtmosphere.IAtmosphereHolder getAtmosphereHolder(long data) { return getAtmosphere(data).fromLong(data); }

    public static void clearAll() {
        var before = snapshots(detectorLocations());
        TorchRules.clearAll();
        AtmosphereTraversal.clearAll();
        previousPlayerAtmospheres.clear();
        environments.clear();
        pending.clear();
        reviews.clear();
        destruction.clear();
        defaultAtmospheres.clear();
        notifyChanges(before);
        unboundDetectors.clear();
    }

    /** 行星调压沿用默认环境的通知流程，局部覆盖区域只在实际发生变化时通知。 */
    public static void changePlanetDensity(ServerLevel level, Runnable change) {
        if (!isLevelSupported(level) || defaultAtmospheres.containsKey(level)) {
            change.run();
            return;
        }
        var before = snapshots(detectorLocations().stream().filter(pos -> pos.level() == level).toList());
        change.run();
        var rules = TorchRules.get(level);
        if (rules != null) rules.rescan(level);
        notifyChanges(before);
    }

    public static void setDefaultAtmosphere(Level level, IAtmosphere.IAtmosphereHolder holder) {
        Objects.requireNonNull(level);
        Objects.requireNonNull(holder);
        if (!holder.atmosphere.supportsLevel(level)) throw new IllegalArgumentException("Atmosphere does not support this Level");
        var before = snapshots(detectorLocations().stream().filter(pos -> pos.level() == level).toList());
        var oldDefault = defaultAtmospheres.put(level, holder);
        var rules = TorchRules.get(level);
        if (rules != null && !sameAtmosphere(oldDefault, holder)) rules.rescan(level);
        notifyChanges(before);
    }

    public static Optional<IAtmosphere.IAtmosphereHolder> getDefaultAtmosphere(Level level) {
        return Optional.ofNullable(defaultAtmospheres.get(level)).filter(holder -> holder.atmosphere.supportsLevel(level));
    }

    public static Optional<IAtmosphere.IAtmosphereHolder> getAtmosphere(LivingEntity entity) {
        Level level = entity.level();
        if (level.isClientSide || !isLevelSupported(level)) return Optional.empty();
        net.minecraft.world.phys.Vec3 eye = entity.getEyePosition();
        if (AeronauticsLoaded) return SableAtmosphereAdapter.atmosphereAtEye(level, eye);
        return getEffectiveAtmosphere(new AtmospherePosition(level, BlockPos.containing(eye)), eye.y);
    }

    public static void oxygenTicker(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living) tickEntity(living);
    }

    /**
     * 由 oxygenTicker 在实体更新后调用，只有服务端处理大气效果。
     * 环境方法可能耗氧或产生其他效果，因此只调用一次，并由这里施加返回的伤害。
     * 返回本次评估结果供调用者查看，调用者不要重复施加伤害。
     */
    public static List<IAtmosphere.EntityDamage> tickEntity(LivingEntity entity) {
        if (entity.level().isClientSide || !entity.isAlive() || entity.isRemoved()) return List.of();
        var environment = getAtmosphere(entity);
        if (entity instanceof net.minecraft.server.level.ServerPlayer player) {
            long data = environment.map(IAtmosphere.IAtmosphereHolder::toLong).orElse(EMPTY_ATMOSPHERE_DATA);
            Long previous = data == EMPTY_ATMOSPHERE_DATA
                    ? previousPlayerAtmospheres.remove(player.getUUID())
                    : previousPlayerAtmospheres.put(player.getUUID(), data);
            if (data != (previous == null ? EMPTY_ATMOSPHERE_DATA : previous)) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                        new passplease.advancedRocketry.network.AtmosphereExposurePayload(data, false));
            }
        }
        if (environment.isEmpty()) return List.of();
        var holder = environment.get();
        var damage = List.copyOf(Objects.requireNonNull(holder.atmosphere.affectEntity(entity, holder)));
        damage.forEach(result -> entity.hurt(new net.minecraft.world.damagesource.DamageSource(
                entity.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(result.type())), result.amount()));
        return damage;
    }

    public static byte getID(long data) {
        return (byte) (data & ID_FILTER);
    }
}
