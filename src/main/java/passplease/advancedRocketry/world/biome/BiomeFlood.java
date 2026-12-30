package passplease.advancedRocketry.world.biome;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.dimension.body.Planet;

/** 六面连通的群系改造。搜索和区块票只在服务器运行期间存在。 */
final class BiomeFlood {
    private static final Direction[] FACES = Direction.values();
    private static final TicketType<Long> TICKET = TicketType.create("advancedrocketry:biome", Long::compare);
    private final ServerLevel level;
    private final Planet planet;
    private final long satellite;
    private final Registry<Biome> registry;
    private final Holder<Biome> from, to;
    private final PlanetBiome previous, target;
    private final Predicate<BlockPos> allowed;
    private final BooleanSupplier powered, charge;
    private final BlockPos eye;
    private final LongOpenHashSet chunks = new LongOpenHashSet();
    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final LongArrayFIFOQueue frontier = new LongArrayFIFOQueue();
    private final Set<LevelChunk> changed = new HashSet<>();
    private final LinkedHashMap<Long, GeneratedEnvironment.Columns> columns = new LinkedHashMap<>(128, .75f, true);
    // 只缓存存在生成差异的高度，避免在大片相同岩层或空气中反复重建噪声列。
    private final Long2ObjectOpenHashMap<BitSet> differences = new Long2ObjectOpenHashMap<>();
    private final ArrayDeque<BlockPos> blocks = new ArrayDeque<>();
    private final EnvironmentChange behavior;
    private CompoundTag progress;
    private int remaining;

    BiomeFlood(Planet planet, ServerLevel level, BlockPos eye, long satellite, ResourceKey<Biome> key,
               int budget, BooleanSupplier powered, BooleanSupplier charge, Predicate<BlockPos> allowed) {
        this.planet = planet;
        this.level = level;
        this.eye = eye.immutable();
        this.satellite = satellite;
        this.remaining = budget;
        this.powered = powered;
        this.charge = charge;
        this.allowed = allowed;
        registry = level.registryAccess().registryOrThrow(Registries.BIOME);
        from = level.getBiome(eye);
        to = registry.getHolder(key).orElse(null);
        previous = from.unwrapKey().map(BiomeRegister::getDetails).orElse(null);
        target = BiomeRegister.getDetails(key);
        behavior = planet.environment().behavior(key);
    }

    boolean start() {
        if (remaining <= 0 || !powered.getAsBoolean() || previous == null || target == null || to == null
                || from.is(target.getBiome()) || !planet.allowsBiome(target) || !previous.canTerraformFrom(planet)
                || !target.canTerraformInto(planet) || !allowed.test(eye)) return false;
        var seed = PlanetBiomeChanges.storagePosition(level, eye);
        if (!allowed.test(seed) || !PlanetBiomeChanges.loaded(level, seed)) return false;
        // 六面搜索无法跨过未加载区块。只固定种子所在的已加载连通区，票距 0 保持 FULL。
        var todo = new ArrayDeque<ChunkPos>();
        todo.add(new ChunkPos(seed));
        var cache = level.getChunkSource();
        while (!todo.isEmpty()) {
            var pos = todo.remove();
            if (chunks.contains(pos.toLong()) || cache.getChunkNow(pos.x, pos.z) == null) continue;
            chunks.add(pos.toLong());
            for (var dir : Direction.Plane.HORIZONTAL) todo.add(new ChunkPos(pos.x + dir.getStepX(), pos.z + dir.getStepZ()));
        }
        for (long key : chunks) cache.addRegionTicket(TICKET, new ChunkPos(key), 0, satellite);
        enqueue(seed);
        return true;
    }

    void release() {
        for (long key : chunks) level.getChunkSource().removeRegionTicket(TICKET, new ChunkPos(key), 0, satellite);
    }

    private void enqueue(BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !chunks.contains(ChunkPos.asLong(pos))) return;
        long key = pos.asLong();
        if (!visited.add(key)) return;
        var chunk = level.getChunkAt(pos);
        if (chunk.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2).is(previous.getBiome())
                && allowed.test(pos)) frontier.enqueue(key);
    }

    /** 每批限制单元数和耗时。正常停服时跳过限时，仍遵守电量上限。 */
    boolean advance(boolean finishing) {
        long deadline = System.nanoTime() + 4_000_000L;
        int cells = 0;
        int initial = remaining;
        try {
            do {
                if (remaining == 0 || !powered.getAsBoolean()) return true;
                if (!blocks.isEmpty()) {
                    if (!apply(blocks.getFirst())) return false;
                    blocks.removeFirst();
                } else {
                    if (frontier.isEmpty()) return true;
                    visit(BlockPos.of(frontier.dequeueLong()));
                    cells++;
                }
            } while (cells < 16 && (finishing || System.nanoTime() < deadline));
            return remaining == 0 || (blocks.isEmpty() && frontier.isEmpty());
        } finally {
            if (!changed.isEmpty()) {
                level.getChunkSource().chunkMap.resendBiomesForChunks(new ArrayList<>(changed));
                changed.clear();
            }
            if (initial != remaining) planet.update();
        }
    }

    private void visit(BlockPos cell) {
        var chunk = level.getChunkAt(cell);
        int x = cell.getX() >> 2, y = cell.getY() >> 2, z = cell.getZ() >> 2;
        if (!chunk.getNoiseBiome(x, y, z).is(previous.getBiome()) || !allowed.test(cell)) return;
        for (var dir : FACES) enqueue(cell.relative(dir, 4));
        previous.onExit(planet, level, cell, target);
        // 与 fillbiome 相同的原版写入路径，仅重建命中分段的群系容器，每批合并同步。
        var section = chunk.getSection(level.getSectionIndex(cell.getY()));
        section.fillBiomesFromNoise((a, b, c, sampler) -> a == x && b == y && c == z
                ? to : section.getNoiseBiome(a & 3, b & 3, c & 3),
                level.getChunkSource().randomState().sampler(), x & ~3, y & ~3, z & ~3);
        chunk.setUnsaved(true);
        changed.add(chunk);
        target.onEnter(planet, level, cell, previous);

        // 原版从 (pos - 2) 所在单元和相邻单元中选点。仅处理实际采到本单元的位置。
        var sample = level.getBiomeManager().withDifferentSource((a, b, c) ->
                a == x && c == z && Math.clamp(b, level.getMinBuildHeight() >> 2,
                        (level.getMaxBuildHeight() - 1) >> 2) == y ? to : from);
        var selected = new ArrayList<BlockPos>();
        int min = level.getMinBuildHeight();
        int start = Math.max(min, cell.getY() - 2);
        int end = Math.min(level.getMaxBuildHeight(), cell.getY() + 6);
        var pos = new BlockPos.MutableBlockPos();
        for (int dx = -2; dx <= 5; dx++) {
            for (int dz = -2; dz <= 5; dz++) {
                pos.set(cell.getX() + dx, start, cell.getZ() + dz);
                if (!chunks.contains(ChunkPos.asLong(pos))) continue;
                var heights = behavior == GeneratedEnvironment.INSTANCE ? differences(pos) : null;
                for (int h = start; h < end; h++) {
                    if (heights != null && !heights.get(h - min)) continue;
                    pos.setY(h);
                    if (sample.getBiome(pos) == to && allowed.test(pos)) selected.add(pos.immutable());
                }
            }
        }
        selected.sort(Comparator.comparingDouble(eye::distSqr));
        blocks.addAll(selected);
    }

    private GeneratedEnvironment.Columns columns(BlockPos pos) {
        long key = ChunkPos.asLong(pos.getX(), pos.getZ());
        var pair = columns.computeIfAbsent(key, ignored -> GeneratedEnvironment.columns(level,
                pos.atY(level.getMinBuildHeight()), level.getHeight(), from, to, registry));
        if (columns.size() > 1024) columns.pollFirstEntry();
        return pair;
    }

    private BitSet differences(BlockPos pos) {
        long key = ChunkPos.asLong(pos.getX(), pos.getZ());
        var heights = differences.get(key);
        if (heights != null) return heights;
        heights = new BitSet();
        var pair = columns(pos);
        if (pair != null) {
            int min = level.getMinBuildHeight();
            for (int y = min; y < level.getMaxBuildHeight(); y++)
                if (pair.before().getBlock(y) != pair.after().getBlock(y)) heights.set(y - min);
        }
        differences.put(key, heights);
        return heights;
    }

    private boolean apply(BlockPos pos) {
        if (!level.getBiome(pos).is(target.getBiome()) || !allowed.test(pos)) {
            progress = null;
            return true;
        }
        boolean replaced;
        boolean done = true;
        if (behavior == GeneratedEnvironment.INSTANCE) {
            var pair = columns(pos);
            replaced = pair != null && pair.replace(level, level.getChunkAt(pos), pos);
        } else {
            if (progress == null) progress = new CompoundTag();
            var state = level.getBlockState(pos);
            done = behavior.tick(new EnvironmentChange.Context(planet, level, pos, previous.getBiome(),
                    target.getBiome(), progress, level.random, false));
            replaced = state != level.getBlockState(pos);
            if (done) progress = null;
        }
        if (replaced) {
            if (!charge.getAsBoolean()) throw new IllegalStateException("Satellite energy changed during terrain replacement");
            remaining--;
        }
        return done;
    }
}
