package passplease.advancedRocketry.tile.cables;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import passplease.advancedRocketry.item.BaseDataItem.Research;

/** Each dimension owns its network numbers. Merges also apply to unloaded members. */
public final class ResearchNetworks extends SavedData {
    private static final Factory<ResearchNetworks> FACTORY = new Factory<>(ResearchNetworks::new, ResearchNetworks::load);
    private int last;
    private final Map<Integer, Integer> redirects = new HashMap<>();
    private final List<TileWirelessTransciever> active = new ArrayList<>();

    static ResearchNetworks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "advancedrocketry_research_networks");
    }
    int resolve(int id) {
        int root = id;
        while (redirects.containsKey(root)) root = redirects.get(root);
        if (root != id) redirects.put(id, root);
        return root;
    }
    int join(int first, int second) {
        int a = resolve(first), b = resolve(second);
        if (a == 0 && b == 0) {
            last = Math.incrementExact(last);
            setDirty();
            return last;
        }
        if (a == 0 || b == 0 || a == b) return Math.max(a, b);
        redirects.put(Math.max(a, b), Math.min(a, b));
        setDirty();
        return Math.min(a, b);
    }
    void enqueue(TileWirelessTransciever radio) { active.add(radio); }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world)) return;
        var networks = world.getDataStorage().get(FACTORY, "advancedrocketry_research_networks");
        if (networks == null || networks.active.isEmpty()) return;
        var groups = new HashMap<Integer, List<TileWirelessTransciever>>();
        for (var tile : networks.active) {
            if (!tile.isRemoved() && tile.connected() && world.hasChunkAt(tile.getBlockPos()))
                groups.computeIfAbsent(networks.resolve(tile.network), ignored -> new ArrayList<>()).add(tile);
        }
        networks.active.clear();
        for (var group : groups.values()) route(group, world.getGameTime());
    }

    // Each sender and receiver can move one point per channel per tick.
    static void route(List<TileWirelessTransciever> group, long time) {
        int n = group.size();
        if (n < 2) return;
        for (var type : Research.values()) {
            int next = 0;
            for (int i = 0; i < n; i++) {
                var source = group.get(Math.floorMod(time + i, n));
                if (!source.sending || source.points(type) == 0) continue;
                while (next < n) {
                    var sink = group.get(Math.floorMod(time + next++, n));
                    if (sink.sending || sink.points(type) >= TileWirelessTransciever.CAPACITY) continue;
                    source.adjust(type, -1);
                    sink.adjust(type, 1);
                    break;
                }
            }
        }
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putInt("last", last);
        var links = new CompoundTag();
        redirects.forEach((key, value) -> links.putInt(key.toString(), value));
        tag.put("redirects", links);
        return tag;
    }
    static ResearchNetworks load(CompoundTag tag, HolderLookup.Provider lookup) {
        var data = new ResearchNetworks();
        data.last = Math.max(0, tag.getInt("last"));
        var links = tag.getCompound("redirects");
        for (var key : links.getAllKeys()) {
            try {
                int from = Integer.parseInt(key), to = links.getInt(key);
                if (to > 0 && to < from && from <= data.last) data.redirects.put(from, to);
            } catch (NumberFormatException ignored) { }
        }
        return data;
    }
}
