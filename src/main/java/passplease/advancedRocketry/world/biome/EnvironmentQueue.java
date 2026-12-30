package passplease.advancedRocketry.world.biome;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;

/** 单颗行星的服务端队列。按卫星轮转推进连通改造，普通方块任务按随机刻速度推进。 */
public final class EnvironmentQueue {
    private record Task(ResourceKey<Biome> previous, ResourceKey<Biome> target, CompoundTag progress, boolean legacyCell) {}
    private final Map<ResourceKey<Biome>, EnvironmentChange> overrides = new HashMap<>();
    private final LinkedHashMap<BlockPos, Task> pending = new LinkedHashMap<>();
    private final LinkedHashMap<Long, BiomeFlood> floods = new LinkedHashMap<>();

    public void register(ResourceKey<Biome> key, EnvironmentChange change) {
        if (overrides.putIfAbsent(Objects.requireNonNull(key), Objects.requireNonNull(change)) != null)
            throw new IllegalArgumentException("Duplicate environment change for " + key.location());
    }

    public int size() { return pending.size() + floods.size(); }

    public boolean flood(Planet planet, ServerLevel level, BlockPos eye, long satellite, ResourceKey<Biome> target,
                         int energy, BooleanSupplier powered, BooleanSupplier charge, Predicate<BlockPos> allowed) {
        if (!level.getServer().isSameThread() || DimensionManager.surfacePlanet(level) != planet
                || planet.environment() != this || floods.containsKey(satellite) || level.isOutsideBuildHeight(eye)
                || !PlanetBiomeChanges.loaded(level, eye)) return false;
        var job = new BiomeFlood(planet, level, eye, satellite, target, energy, powered, charge, allowed);
        if (!job.start()) return false;
        floods.put(satellite, job);
        return true;
    }

    private void advanceFlood(boolean finishing) {
        var entry = floods.pollFirstEntry();
        if (entry == null) return;
        var job = entry.getValue();
        boolean done = true;
        try {
            done = job.advance(finishing);
        } finally {
            if (done) job.release();
            else floods.putLast(entry.getKey(), job);
        }
    }

    public void finish(Planet planet, ServerLevel level) {
        while (!floods.isEmpty()) advanceFlood(true);
        while (!pending.isEmpty()) step(planet, level, true);
    }


    public void schedule(BlockPos pos, ResourceKey<Biome> previous, ResourceKey<Biome> target) {
        pending.put(pos.immutable(), new Task(previous, target, new CompoundTag(), false));
    }

    public void cancel(BlockPos pos) {
        pending.remove(pos);
    }

    public void tick(Planet planet, ServerLevel level) {
        if (planet.environment() != this || !level.getServer().isSameThread()
                || DimensionManager.surfacePlanet(level) != planet) return;
        advanceFlood(false);
        int speed = level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING);
        int budget = Math.min(pending.size(), Math.min(64, speed));
        for (int i = 0; i < budget; i++) step(planet, level, false);
    }

    private void step(Planet planet, ServerLevel level, boolean finishing) {
        var entry = pending.pollFirstEntry();
        if (entry == null) return;
        var pos = entry.getKey();
        var task = entry.getValue();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null && finishing) chunk = level.getChunkAt(pos);
        if (chunk == null) {
            pending.putLast(pos, task);
            return;
        }
        if (level.isOutsideBuildHeight(pos)) return;
        if (task.legacyCell()) {
            if (!chunk.getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()),
                    QuartPos.fromBlock(pos.getZ())).is(task.target())) return;
        } else {
            var source = PlanetBiomeChanges.storagePosition(level, pos);
            if (finishing) level.getChunkAt(source);
            else if (!PlanetBiomeChanges.loaded(level, source)) {
                pending.putLast(pos, task);
                return;
            }
            if (!level.getBiome(pos).is(task.target())) return;
        }
        var change = behavior(task.target());
        // 允许回调取消任务或触发同一位置的下一次变化。
        pending.putLast(pos, task);
        var context = new EnvironmentChange.Context(planet, level, pos, task.previous(), task.target(),
                task.progress(), level.random, task.legacyCell());
        if (change.tick(context) && pending.get(pos) == task) pending.remove(pos);
    }

    EnvironmentChange behavior(ResourceKey<Biome> key) {
        var override = overrides.get(key);
        if (override != null) return override;
        var biome = BiomeRegister.getDetails(key);
        return biome instanceof EnvironmentChange custom ? custom : GeneratedEnvironment.INSTANCE;
    }

    /** 仅兼容迁移前的队列，当前版本不写入改造进度。 */
    public void restore(ListTag list) {
        for (int i = 0; i < list.size(); i++) {
            var tag = list.getCompound(i);
            var from = ResourceLocation.tryParse(tag.getString("from"));
            var to = ResourceLocation.tryParse(tag.getString("to"));
            if (from == null || to == null || !tag.contains("pos")) continue;
            pending.put(BlockPos.of(tag.getLong("pos")), new Task(ResourceKey.create(Registries.BIOME, from),
                    ResourceKey.create(Registries.BIOME, to), tag.getCompound("progress").copy(), !tag.getBoolean("singleBlock")));
        }
    }
}
