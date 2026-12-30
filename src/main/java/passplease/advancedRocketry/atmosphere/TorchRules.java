package passplease.advancedRocketry.atmosphere;

import passplease.advancedRocketry.api.ARConfiguration;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereDetector;

/** 存档覆盖高于公共标签和配置，接口实现优先于名单。区块索引不随规则保存。 */
public final class TorchRules extends SavedData {
    public enum Change { ADD, REMOVE, RESET }
    private static final Factory<TorchRules> FACTORY = new Factory<>(TorchRules::new, TorchRules::load);
    private static final Map<Level, TorchRules> levels = new IdentityHashMap<>();
    private final Set<ResourceLocation> added = new HashSet<>(), removed = new HashSet<>();
    private final Set<LevelChunk> loaded = Collections.newSetFromMap(new IdentityHashMap<>());
    private final LinkedHashMap<LevelChunk, Cursor> pending = new LinkedHashMap<>();

    static void bind(ServerLevel level, ServerLevel overworld) {
        levels.put(level, overworld.getDataStorage().computeIfAbsent(FACTORY, Constants.MODID + "_torch_rules"));
    }

    public static TorchRules get(Level level) { return levels.get(level); }

    static void clear(Level level) {
        var rules = levels.remove(level);
        if (rules == null) return;
        rules.loaded.removeIf(chunk -> chunk.getLevel() == level);
        rules.pending.keySet().removeIf(chunk -> chunk.getLevel() == level);
    }

    static void clearAll() { levels.clear(); }

    public static boolean listed(Level level, BlockState state) {
        var rules = get(level);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (rules != null) {
            if (rules.removed.contains(id)) return false;
            if (rules.added.contains(id)) return true;
        }
        return ARConfiguration.getCurrentConfig().torchBlocks.contains(state.getBlock()) || state.is(AtmosphereHandler.BREAKABLE_TORCHES);
    }

    public boolean change(Collection<ResourceLocation> ids, Change change) {
        boolean changed = false;
        for (var id : ids) {
            changed |= change == Change.ADD ? added.add(id) : added.remove(id);
            changed |= change == Change.REMOVE ? removed.add(id) : removed.remove(id);
        }
        if (changed) {
            setDirty();
            for (var chunk : loaded) pending.put(chunk, new Cursor());
        }
        return changed;
    }

    void rescan(Level level) {
        for (var chunk : loaded) if (chunk.getLevel() == level) pending.put(chunk, new Cursor());
    }

    void track(LevelChunk chunk) {
        if (loaded.add(chunk)) pending.put(chunk, new Cursor());
    }

    void forget(LevelChunk chunk) {
        loaded.remove(chunk);
        pending.remove(chunk);
    }

    private static final class Cursor { int section, cell; }

    /** 空调色板最多检查 64 段。匹配段也分刻，避免在加载回调查询未就绪的世界。 */
    void scan() {
        int sections = 64, cells = 4096;
        while (sections > 0 && cells > 0 && !pending.isEmpty()) {
            sections--;
            var entry = pending.firstEntry();
            var chunk = entry.getKey();
            var cursor = entry.getValue();
            var level = chunk.getLevel();
            if (!AtmosphereHandler.isLevelSupported(level) || cursor.section >= chunk.getSections().length) {
                pending.pollFirstEntry();
                continue;
            }
            var section = chunk.getSections()[cursor.section];
            if (cursor.cell == 0 && (section.hasOnlyAir() || !section.getStates().maybeHas(s -> candidate(level, s)))) {
                cursor.section++;
                continue;
            }
            int yBase = chunk.getSectionYFromSectionIndex(cursor.section) << 4;
            while (cursor.cell < 4096 && cells > 0) {
                int n = cursor.cell++, x = n & 15, z = n >> 4 & 15, y = n >> 8;
                cells--;
                var state = section.getBlockState(x, y, z);
                if (candidate(level, state)) AtmosphereHandler.queueReview(new AtmospherePosition(level,
                        new BlockPos(chunk.getPos().getMinBlockX() + x, yBase + y, chunk.getPos().getMinBlockZ() + z)));
            }
            if (cursor.cell == 4096) { cursor.section++; cursor.cell = 0; }
        }
    }

    private static boolean candidate(Level level, BlockState state) {
        if (state.isAir()) return false;
        if (state.getBlock() instanceof IAtmosphereDetector detector)
            return !detector.requiresAtmosphereSubscription();
        return listed(level, state);
    }

    private static TorchRules load(CompoundTag tag, HolderLookup.Provider provider) {
        var rules = new TorchRules();
        for (String key : tag.getAllKeys()) {
            var id = ResourceLocation.tryParse(key);
            if (id != null) (tag.getBoolean(key) ? rules.added : rules.removed).add(id);
        }
        return rules;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        added.forEach(id -> tag.putBoolean(id.toString(), true));
        removed.forEach(id -> tag.putBoolean(id.toString(), false));
        return tag;
    }
}
