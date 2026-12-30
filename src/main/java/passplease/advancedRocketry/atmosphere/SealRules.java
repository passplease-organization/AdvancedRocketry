package passplease.advancedRocketry.atmosphere;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import passplease.advancedRocketry.api.Constants;

/** 每份存档只在主世界保存一份。维度引用仅在服务端世界存活期间有效。 */
public final class SealRules extends SavedData {
    private static final Factory<SealRules> FACTORY = new Factory<>(SealRules::new, SealRules::load);
    private static final Map<Level, SealRules> levels = new IdentityHashMap<>();
    private final Set<ResourceLocation> allowed = new HashSet<>();
    private final Set<ResourceLocation> banned = new HashSet<>();
    public enum Rule { ALLOW, DENY, RESET }

    static void onLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var overworld = level.dimension().equals(Level.OVERWORLD) ? level : level.getServer().overworld();
        TorchRules.bind(level, overworld);
        bind(level, overworld.getDataStorage().computeIfAbsent(FACTORY, Constants.MODID + "_seal_rules"));
    }

    static void bind(Level level, SealRules rules) {
        levels.put(level, rules);
    }

    static void onUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        levels.remove(level);
    }

    static void onStopping(ServerStoppingEvent event) {
        AtmosphereHandler.finishRefreshes(event.getServer());
    }

    static void onStopped(ServerStoppedEvent event) {
        levels.keySet().removeIf(level -> level.getServer() == event.getServer());
    }

    public static SealRules get(Level level) {
        return levels.get(level);
    }

    public Rule rule(ResourceLocation id) {
        if (allowed.contains(id)) return Rule.ALLOW;
        return banned.contains(id) ? Rule.DENY : Rule.RESET;
    }

    /** 仅服务端主线程调用。重复修改只保留最新判定，每台机器最多待处理一次。 */
    public boolean set(ResourceLocation id, Rule rule) {
        if (rule(id) == rule) return false;
        allowed.remove(id);
        banned.remove(id);
        if (rule == Rule.ALLOW) allowed.add(id);
        if (rule == Rule.DENY) banned.add(id);
        AtmosphereHandler.rulesChanged(this);
        setDirty();
        return true;
    }

    static SealRules load(CompoundTag tag, HolderLookup.Provider registries) {
        var rules = new SealRules();
        read(tag, "allowed", rules.allowed);
        read(tag, "banned", rules.banned);
        rules.allowed.removeAll(rules.banned);
        return rules;
    }

    private static void read(CompoundTag tag, String key, Set<ResourceLocation> result) {
        for (Tag entry : tag.getList(key, Tag.TAG_STRING)) {
            var id = ResourceLocation.tryParse(entry.getAsString());
            if (id != null) result.add(id);
        }
    }

    private static ListTag write(Set<ResourceLocation> ids) {
        var result = new ListTag();
        ids.stream().sorted().forEach(id -> result.add(StringTag.valueOf(id.toString())));
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("allowed", write(allowed));
        tag.put("banned", write(banned));
        return tag;
    }
}
