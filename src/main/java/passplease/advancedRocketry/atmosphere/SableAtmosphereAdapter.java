package passplease.advancedRocketry.atmosphere;

import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereSpreader;

/** 航空学机械父链、相交子结构和移动后的区域复用。 */
public final class SableAtmosphereAdapter implements AtmosphereTraversal.AeronauticsAdapter {
    private static final double EPSILON = 1.0e-8;

    /** 实体通常位于真实世界坐标；也允许调用者处于 Sable 临时本地坐标上下文。 */
    public static Optional<IAtmosphere.IAtmosphereHolder> atmosphereAtEye(Level level, Vec3 eye) {
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(level, BlockPos.containing(eye)), eye.y);
        BlockPos storage = BlockPos.containing(eye);
        var localPlot = container.getPlot(storage.getX() >> 4, storage.getZ() >> 4);
        Vec3 worldEye = localPlot == null ? eye : localPlot.getSubLevel().logicalPose().transformPosition(eye);
        var pointBounds = new dev.ryanhcode.sable.companion.math.BoundingBox3d(
                worldEye.x, worldEye.y, worldEye.z, worldEye.x, worldEye.y, worldEye.z);
        for (SubLevel structure : container.queryIntersecting(pointBounds)) {
            if (structure.isRemoved()) continue;
            Vec3 localEye = structure.logicalPose().transformPositionInverse(worldEye);
            var atmosphere = AtmosphereHandler.getAtmosphere(level, BlockPos.containing(localEye));
            if (atmosphere.isPresent()) return atmosphere;
        }
        return AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(level, BlockPos.containing(worldEye)), worldEye.y);
    }

    /** 将粒子/音效的存储坐标投影到当前实际世界坐标。 */
    public static Vec3 toWorldPosition(Level level, Vec3 position) {
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return position;
        BlockPos pos = BlockPos.containing(position);
        var plot = container.getPlot(pos.getX() >> 4, pos.getZ() >> 4);
        return plot == null ? position : plot.getSubLevel().logicalPose().transformPosition(position);
    }

    private final Map<IAtmosphereSpreader, Tracking> tracking = new WeakHashMap<>();
    private final Map<IAtmosphereSpreader, Pending> pending = new WeakHashMap<>();
    private final Map<Level, GraphTick> graphs = new IdentityHashMap<>();

    /** 只把轴承主体 -> 所生成结构作为机械父子边，不将对接和反向依赖混成父链。 */
    private record Graph(Map<SubLevel, SubLevel> parents) {
        List<SubLevel> ancestors(SubLevel source) {
            List<SubLevel> result = new ArrayList<>();
            Set<SubLevel> visited = new HashSet<>();
            for (SubLevel at = source; at != null; at = parents.get(at)) {
                if (!visited.add(at)) throw new IllegalStateException("Cyclic mechanical atmosphere parent chain");
                result.add(at);
            }
            return result;
        }
        Set<SubLevel> descendants(SubLevel root) {
            Set<SubLevel> result = new LinkedHashSet<>();
            result.add(root);
            boolean changed;
            do {
                changed = false;
                for (var edge : parents.entrySet())
                    if (result.contains(edge.getValue())) changed |= result.add(edge.getKey());
            } while (changed);
            return result;
        }
        Set<SubLevel> group(SubLevel source) {
            var chain = ancestors(source);
            return descendants(chain.getLast());
        }
    }
    private record GraphTick(long tick, Graph graph) {}
    private record Attempt(BlockPos seed, AtmosphereTraversal.Status status) {}

    /** 区域按 section 建索引；移动子结构只查询相交范围，不遍历整个父舱室。 */
    private static final class Region {
        final SubLevel frame; // null = 普通世界坐标
        final Level level;
        final Set<AtmospherePosition> cells;
        final Set<BlockPos> ports;
        final Map<BlockPos, List<AtmospherePosition>> sections = new HashMap<>();
        Region(SubLevel frame, Level level, Collection<AtmospherePosition> cells, Collection<BlockPos> ports) {
            this.frame = frame;
            this.level = level;
            this.cells = Set.copyOf(cells);
            this.ports = Set.copyOf(ports);
            for (var cell : this.cells) {
                BlockPos pos = cell.pos();
                sections.computeIfAbsent(new BlockPos(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4),
                        ignored -> new ArrayList<>()).add(cell);
            }
        }
    }
    private static final class Pending {
        final SubLevel source;
        final Graph graph;
        final Map<SubLevel, Attempt> attempts = new HashMap<>();
        final List<Region> regions = new ArrayList<>();
        SubLevel anchor;
        Pending(SubLevel source, Graph graph) { this.source = source; this.graph = graph; }
    }
    private static final class Tracking {
        final Level level;
        final Pending result;
        final Set<SubLevel> group;
        final Map<SubLevel, SubLevel> parents;
        final Map<SubLevel, List<Vec3>> poses;
        final Map<SubLevel, List<Integer>> bounds;
        boolean invalidated;
        Tracking(Level level, Pending result) {
            this.level = level;
            this.result = result;
            group = result.graph.group(result.source);
            parents = new HashMap<>();
            poses = new HashMap<>();
            bounds = new HashMap<>();
            for (SubLevel node : group) {
                if (result.graph.parents.containsKey(node)) parents.put(node, result.graph.parents.get(node));
                poses.put(node, poseIn(node, result.anchor));
                bounds.put(node, boundsOf(node));
            }
        }
    }

    private Graph graph(Level level) {
        long time = level.getGameTime();
        GraphTick cached = graphs.get(level);
        if (cached != null && cached.tick == time) return cached.graph;
        var container = SubLevelContainer.getContainer(level);
        Map<SubLevel, SubLevel> parents = new HashMap<>();
        if (container != null) for (SubLevel parent : container.getAllSubLevels()) {
            if (parent.isRemoved()) continue;
            for (var actor : parent.getPlot().getBlockEntityActors()) {
                if (!(actor instanceof SwivelBearingBlockEntity bearing)) continue;
                UUID id = bearing.getSubLevelID();
                SubLevel child = id == null ? null : container.getSubLevel(id);
                if (child == null || child == parent || child.isRemoved()) continue;
                SubLevel other = parents.putIfAbsent(child, parent);
                if (other != null && other != parent)
                    throw new IllegalStateException("Atmosphere structure has multiple mechanical parents: " + id);
            }
        }
        Graph result = new Graph(Map.copyOf(parents));
        graphs.put(level, new GraphTick(time, result));
        return result;
    }

    private static SubLevel sourceStructure(IAtmosphereSpreader spreader) {
        var source = spreader.getSource();
        var level = source.getLevel();
        if (level == null) return null;
        var container = SubLevelContainer.getContainer(level);
        BlockPos pos = source.getBlockPos();
        var plot = container == null ? null : container.getPlot(pos.getX() >> 4, pos.getZ() >> 4);
        return plot == null || plot.getSubLevel().isRemoved() ? null : plot.getSubLevel();
    }

    @Override public boolean isOnStructure(IAtmosphereSpreader spreader) {
        return sourceStructure(spreader) != null;
    }

    @Override public boolean needsMovementUpdate(IAtmosphereSpreader spreader) {
        Tracking old = tracking.get(spreader);
        if (old == null) return false; // 初次创建/失败重试仍由扩散源自己的工作周期决定。
        SubLevel source = sourceStructure(spreader);
        if (source != old.result.source || old.level != spreader.getSource().getLevel() || old.invalidated) return true;
        Graph current = graph(old.level);
        Set<SubLevel> group = current.group(source);
        if (!group.equals(old.group)) return true;
        for (SubLevel node : group) {
            if (node.isRemoved() || current.parents.get(node) != old.parents.get(node)
                    || !boundsOf(node).equals(old.bounds.get(node))
                    || !samePose(poseIn(node, old.result.anchor), old.poses.get(node))) return true;
        }
        return false;
    }

    @Override
    public Optional<AtmosphereTraversal.Space> structureSpace(IAtmosphereSpreader spreader,
                                                              List<AtmospherePosition> previous) {
        SubLevel source = sourceStructure(spreader);
        if (source == null) { forget(spreader); return Optional.empty(); }
        AtmospherePosition outlet = spreader.getAtmosphereStart();
        Pending next = new Pending(source, graph(outlet.level()));
        pending.put(spreader, next);
        Tracking old = tracking.get(spreader);
        if (old != null && !old.invalidated) old.result.attempts.forEach((frame, attempt) -> {
            if (reusable(old, frame)) next.attempts.put(frame, attempt);
        });

        // 顺着实际父链，取第一个密封且完整包含排放口的舱室。
        for (SubLevel candidate : next.graph.ancestors(source)) {
            BlockPos seed = BlockPos.containing(convert(source, candidate, Vec3.atCenterOf(outlet.pos())));
            if (!within(candidate, seed)) continue;
            var start = new AtmospherePosition(candidate.getLevel(), seed);
            var space = localSpace(spreader, candidate, start, List.of(), Set.of(), new HashSet<>());
            Region room = null;
            if (reusable(old, candidate) && old.result.anchor == candidate
                    && spreader.canReuseAtmosphere(space)) {
                room = old.result.regions.getFirst();
            } else {
                Attempt known = next.attempts.get(candidate);
                if (known != null && known.seed.equals(seed) && known.status == AtmosphereTraversal.Status.OPEN) continue;
                var found = AtmosphereTraversal.search(space);
                next.attempts.put(candidate, new Attempt(seed, found.status()));
                requireKnown(found, "Mechanical parent atmosphere search");
                if (found.status() != AtmosphereTraversal.Status.SEALED || found.positions().isEmpty()) continue;
                room = new Region(candidate, candidate.getLevel(), found.positions(), Set.of());
            }
            if (!fullyInside(source, outlet.pos(), room)) continue;
            next.anchor = candidate;
            next.regions.add(room);
            fillChildren(spreader, next, old);
            return Optional.of(completedSpace(spreader, next.regions));
        }
        return Optional.of(openSpace(outlet));
    }

    private void fillChildren(IAtmosphereSpreader spreader, Pending next, Tracking old) {
        Set<SubLevel> family = next.anchor == null ? next.graph.group(next.source) : next.graph.descendants(next.anchor);
        Map<SubLevel, Set<AtmospherePosition>> testedOpen = new HashMap<>();
        boolean grew;
        do {
            grew = false;
            for (SubLevel child : family) {
                if (child == next.anchor || child.isRemoved()) continue;
                // 所有已纳入舱室都是有效相交入口，包含兄弟结构间的相对位移。
                Set<BlockPos> candidates = new LinkedHashSet<>();
                for (Region support : List.copyOf(next.regions))
                    candidates.addAll(intersectionCandidates(child, support, spreader.getMaxAtmospherePositions()));
                Set<AtmospherePosition> open = testedOpen.computeIfAbsent(child, ignored -> new HashSet<>());
                for (BlockPos cell : candidates) {
                    var seed = new AtmospherePosition(child.getLevel(), cell);
                    if (open.contains(seed) || coveredInFrame(next.regions, child, seed)
                            || !seed.level().hasChunkAt(cell) || spreader.isAtmosphereSealed(seed)) continue;
                    Region component = null;
                    if (reusable(old, child) && spreader.hasOwnAtmosphere(seed)) {
                        for (Region previous : old.result.regions) {
                            if (previous.frame == child && previous.cells.contains(seed)
                                    && previous.ports.stream().allMatch(port -> supported(spreader, child, port, next.regions))) {
                                component = previous;
                                break;
                            }
                        }
                    }
                    if (component == null) {
                        Set<BlockPos> ports = new HashSet<>();
                        Set<AtmospherePosition> visited = new HashSet<>();
                        var space = localSpace(spreader, child, seed, next.regions, open, ports);
                        var result = AtmosphereTraversal.observeSearch(visited::add, () -> AtmosphereTraversal.search(space));
                        requireKnown(result, "Intersecting child atmosphere search");
                        if (result.status() != AtmosphereTraversal.Status.SEALED) {
                            open.addAll(visited); // 已知开放分量不从每个相交格重复扫一遍。
                            continue;
                        }
                        component = new Region(child, child.getLevel(), result.positions(), ports);
                    }
                    next.regions.add(component);
                    grew = true;
                    if (allPositions(next.regions).size() > spreader.getMaxAtmospherePositions())
                        throw new AtmosphereTraversal.SearchLimitException("Combined structure atmosphere search limit exceeded");
                }
            }
            // 新接入的兄弟空间可能封住先前开放的接缝，下一轮应允许重试。
            if (grew) testedOpen.clear();
        } while (grew);
    }

    private static boolean coveredInFrame(List<Region> regions, SubLevel frame, AtmospherePosition seed) {
        return regions.stream().anyMatch(region -> region.frame == frame && region.cells.contains(seed));
    }

    private static boolean supported(IAtmosphereSpreader spreader, SubLevel child, BlockPos cell, List<Region> supports) {
        for (Region region : supports) {
            if (region.frame == child) continue;
            Vec3[] corners = transformCell(child, region.frame, cell);
            boolean covered = true;
            for (BlockPos pos : BlockPos.betweenClosed(min(corners), max(corners))) {
                if (!intersects(corners, pos)) continue;
                var position = new AtmospherePosition(region.level, pos);
                // 父空气格或父实体墙都可封住接缝；不能越过父结构存储边界读其他 plot。
                if (!region.level.hasChunkAt(pos) || (region.frame != null && !within(region.frame, pos))
                        || (!region.cells.contains(position) && !spreader.isAtmosphereSealed(position))) {
                    covered = false;
                    break;
                }
            }
            if (covered) return true;
        }
        return false;
    }

    private static AtmosphereTraversal.Space localSpace(IAtmosphereSpreader spreader, SubLevel frame,
            AtmospherePosition start, List<Region> supports, Set<AtmospherePosition> knownOpen, Set<BlockPos> ports) {
        return new AtmosphereTraversal.Space() {
            public Collection<AtmospherePosition> starts() {
                return isOpenBoundary(start) || !spreader.isAtmosphereSealed(start) ? List.of(start) : List.of();
            }
            public boolean isOpenBoundary(AtmospherePosition position) {
                return knownOpen.contains(position) || !within(frame, position.pos())
                        || !position.level().hasChunkAt(position.pos());
            }
            public Collection<AtmospherePosition> neighbors(AtmospherePosition position) {
                List<AtmospherePosition> result = new ArrayList<>(6);
                for (Direction direction : Direction.values()) {
                    var candidate = new AtmospherePosition(position.level(), position.pos().relative(direction));
                    if (!within(frame, candidate.pos()) && supported(spreader, frame, candidate.pos(), supports)) {
                        ports.add(candidate.pos()); // 相交接口由父空间包住，不要求子结构独立封闭。
                        continue;
                    }
                    if (isOpenBoundary(candidate) || !spreader.isAtmosphereSealed(candidate)) result.add(candidate);
                }
                return result;
            }
            public int maxPositions() { return spreader.getMaxAtmospherePositions(); }
        };
    }

    private static void requireKnown(AtmosphereTraversal.Result result, String description) {
        if (result.status() == AtmosphereTraversal.Status.LIMIT_EXCEEDED)
            throw new AtmosphereTraversal.SearchLimitException(description + " exceeded limit; seal is unknown");
    }

    private static Set<AtmospherePosition> allPositions(List<Region> regions) {
        Set<AtmospherePosition> result = new HashSet<>();
        regions.forEach(region -> result.addAll(region.cells));
        return result;
    }

    private static AtmosphereTraversal.Space completedSpace(IAtmosphereSpreader spreader, List<Region> regions) {
        Set<AtmospherePosition> positions = allPositions(regions);
        return new AtmosphereTraversal.Space() {
            public Collection<AtmospherePosition> starts() { return positions; }
            public Collection<AtmospherePosition> neighbors(AtmospherePosition position) { return List.of(); }
            public boolean isOpenBoundary(AtmospherePosition position) { return false; }
            public int maxPositions() { return spreader.getMaxAtmospherePositions(); }
        };
    }

    private static AtmosphereTraversal.Space openSpace(AtmospherePosition start) {
        return new AtmosphereTraversal.Space() {
            public Collection<AtmospherePosition> starts() { return List.of(start); }
            public Collection<AtmospherePosition> neighbors(AtmospherePosition p) { return List.of(); }
            public boolean isOpenBoundary(AtmospherePosition p) { return true; }
            public int maxPositions() { return 1; }
        };
    }

    @Override
    public AtmosphereTraversal.Space worldSpace(IAtmosphereSpreader spreader, List<AtmospherePosition> previous) {
        AtmospherePosition local = spreader.getAtmosphereStart();
        SubLevel source = sourceStructure(spreader);
        if (source == null) return spreader.getOrdinaryWorldSpace(local);
        Pending next = pending.computeIfAbsent(spreader, ignored -> new Pending(source, graph(local.level())));
        next.anchor = null;
        var start = new AtmospherePosition(local.level(), BlockPos.containing(
                source.logicalPose().transformPosition(Vec3.atCenterOf(local.pos()))));
        var space = spreader.getOrdinaryWorldSpace(start);
        Tracking old = tracking.get(spreader);
        if (old != null && !old.invalidated && old.result.anchor == null && !old.result.regions.isEmpty()
                && spreader.canReuseAtmosphere(space)) {
            next.regions.clear();
            next.regions.add(old.result.regions.getFirst());
            return completedSpace(spreader, next.regions);
        }
        return space;
    }

    @Override public List<AtmospherePosition> collected(IAtmosphereSpreader spreader, List<AtmospherePosition> positions) {
        Pending next = pending.remove(spreader);
        if (next == null || positions.isEmpty()) { tracking.remove(spreader); return positions; }
        if (next.anchor == null) {
            next.regions.clear();
            next.regions.add(new Region(null, spreader.getSource().getLevel(), positions, Set.of()));
            fillChildren(spreader, next, tracking.get(spreader));
        }
        tracking.put(spreader, new Tracking(spreader.getSource().getLevel(), next));
        return List.copyOf(allPositions(next.regions));
    }

    @Override public void forget(IAtmosphereSpreader spreader) { tracking.remove(spreader); pending.remove(spreader); }
    @Override public void blockChanged(Level level, BlockPos pos) {
        graphs.remove(level);
        var container = SubLevelContainer.getContainer(level);
        var plot = container == null ? null : container.getPlot(pos.getX() >> 4, pos.getZ() >> 4);
        SubLevel frame = plot == null ? null : plot.getSubLevel();
        for (Tracking old : tracking.values())
            if (old.level == level && (frame == null
                    ? old.result.anchor == null && touches(old.result.regions.getFirst(), pos)
                    : old.group.contains(frame))) old.invalidated = true;
    }
    private static boolean touches(Region region, BlockPos pos) {
        if (region.cells.contains(new AtmospherePosition(region.level, pos))) return true;
        for (Direction side : Direction.values())
            if (region.cells.contains(new AtmospherePosition(region.level, pos.relative(side)))) return true;
        return false;
    }
    @Override public void clearLevel(Level level) {
        tracking.values().removeIf(old -> old.level == level);
        pending.values().removeIf(next -> next.source.getLevel() == level);
        graphs.remove(level);
    }
    @Override public void clearAll() { tracking.clear(); pending.clear(); graphs.clear(); }

    private static boolean reusable(Tracking old, SubLevel frame) {
        return old != null && !old.invalidated && !frame.isRemoved()
                && boundsOf(frame).equals(old.bounds.get(frame));
    }
    private static List<Integer> boundsOf(SubLevel frame) {
        var b = frame.getPlot().getBoundingBox();
        return List.of(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }
    private static List<Vec3> poseIn(SubLevel frame, SubLevel anchor) {
        var b = frame.getPlot().getBoundingBox();
        Vec3 origin = new Vec3(b.minX(), b.minY(), b.minZ());
        return List.of(convert(frame, anchor, origin), convert(frame, anchor, origin.add(1, 0, 0)),
                convert(frame, anchor, origin.add(0, 1, 0)), convert(frame, anchor, origin.add(0, 0, 1)));
    }
    private static boolean samePose(List<Vec3> a, List<Vec3> b) {
        if (b == null || a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i).distanceToSqr(b.get(i)) > 1.0e-12) return false;
        return true;
    }
    private static boolean within(SubLevel structure, BlockPos pos) {
        var bounds = structure.getPlot().getBoundingBox();
        return bounds.contains(pos.getX(), pos.getY(), pos.getZ());
    }
    private static Vec3 convert(SubLevel from, SubLevel to, Vec3 point) {
        Vec3 world = from == null ? point : from.logicalPose().transformPosition(point);
        return to == null ? world : to.logicalPose().transformPositionInverse(world);
    }
    private static Vec3[] transformCell(SubLevel from, SubLevel to, BlockPos cell) {
        return transformBox(from, to, cell, cell.offset(1, 1, 1));
    }
    private static Vec3[] transformBox(SubLevel from, SubLevel to, BlockPos low, BlockPos high) {
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) corners[i] = convert(from, to, new Vec3(
                (i & 1) == 0 ? low.getX() : high.getX(), (i & 2) == 0 ? low.getY() : high.getY(),
                (i & 4) == 0 ? low.getZ() : high.getZ()));
        return corners;
    }

    private static Set<BlockPos> intersectionCandidates(SubLevel child, Region parent, int budget) {
        var b = child.getPlot().getBoundingBox();
        Vec3[] childBox = transformBox(child, parent.frame, new BlockPos(b.minX(), b.minY(), b.minZ()),
                new BlockPos(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1));
        BlockPos low = min(childBox), high = max(childBox);
        Set<BlockPos> result = new LinkedHashSet<>();
        for (var section : parent.sections.entrySet()) {
            BlockPos key = section.getKey();
            if (key.getX() < (low.getX() >> 4) || key.getX() > (high.getX() >> 4)
                    || key.getY() < (low.getY() >> 4) || key.getY() > (high.getY() >> 4)
                    || key.getZ() < (low.getZ() >> 4) || key.getZ() > (high.getZ() >> 4)) continue;
            for (AtmospherePosition air : section.getValue()) {
                BlockPos pos = air.pos();
                if (pos.getX() < low.getX() || pos.getX() > high.getX() || pos.getY() < low.getY()
                        || pos.getY() > high.getY() || pos.getZ() < low.getZ() || pos.getZ() > high.getZ()) continue;
                Vec3[] corners = transformCell(parent.frame, child, pos);
                BlockPos a = min(corners), z = max(corners);
                BlockPos from = new BlockPos(Math.max(a.getX(), b.minX()), Math.max(a.getY(), b.minY()), Math.max(a.getZ(), b.minZ()));
                BlockPos to = new BlockPos(Math.min(z.getX(), b.maxX()), Math.min(z.getY(), b.maxY()), Math.min(z.getZ(), b.maxZ()));
                if (from.getX() > to.getX() || from.getY() > to.getY() || from.getZ() > to.getZ()) continue;
                for (BlockPos cell : BlockPos.betweenClosed(from, to)) {
                    if (intersects(corners, cell)) result.add(cell.immutable());
                    if (result.size() > budget)
                        throw new AtmosphereTraversal.SearchLimitException("Structure intersection candidates exceeded limit");
                }
            }
        }
        return result;
    }
    private static boolean fullyInside(SubLevel frame, BlockPos cell, Region support) {
        Vec3[] corners = transformCell(frame, support.frame, cell);
        for (BlockPos pos : BlockPos.betweenClosed(min(corners), max(corners)))
            if (intersects(corners, pos) && !support.cells.contains(new AtmospherePosition(support.level, pos))) return false;
        return true;
    }

    private static BlockPos min(Vec3[] points) {
        double x = Double.POSITIVE_INFINITY, y = x, z = x;
        for (Vec3 point : points) { x = Math.min(x, point.x); y = Math.min(y, point.y); z = Math.min(z, point.z); }
        return BlockPos.containing(x + EPSILON, y + EPSILON, z + EPSILON);
    }
    private static BlockPos max(Vec3[] points) {
        double x = Double.NEGATIVE_INFINITY, y = x, z = x;
        for (Vec3 point : points) { x = Math.max(x, point.x); y = Math.max(y, point.y); z = Math.max(z, point.z); }
        return BlockPos.containing(x - EPSILON, y - EPSILON, z - EPSILON);
    }
    /** SAT 排除仅面/边/点接触的零体积相交。 */
    private static boolean intersects(Vec3[] corners, BlockPos position) {
        Vec3[] axes = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};
        Vec3[] edges = {corners[1].subtract(corners[0]), corners[2].subtract(corners[0]), corners[4].subtract(corners[0])};
        List<Vec3> tests = new ArrayList<>(List.of(axes));
        tests.addAll(List.of(edges));
        for (Vec3 edge : edges) for (Vec3 axis : axes) tests.add(edge.cross(axis));
        Vec3 center = Vec3.atCenterOf(position);
        for (Vec3 axis : tests) {
            if (axis.lengthSqr() < EPSILON * EPSILON) continue;
            axis = axis.normalize();
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
            for (Vec3 point : corners) { double dot = point.dot(axis); lo = Math.min(lo, dot); hi = Math.max(hi, dot); }
            double midpoint = center.dot(axis);
            double extent = (Math.abs(axis.x) + Math.abs(axis.y) + Math.abs(axis.z)) * 0.5;
            if (hi <= midpoint - extent + EPSILON || lo >= midpoint + extent - EPSILON) return false;
        }
        return true;
    }
}
