package passplease.advancedRocketry.network;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/** 按连接保存最后发送的状态。重生沿用连接，重新登录从全量包开始。 */
public final class SyncState<C, K> {
    private final Map<C, Map<K, CompoundTag>> sent = new WeakHashMap<>();
    private final Map<K, CompoundTag> received = new HashMap<>();

    /** 编号释放后，下一个同号对象必须重新发送完整身份和状态。 */
    public void forget(K key) {
        received.remove(key);
        sent.values().forEach(snapshots -> snapshots.remove(key));
    }

    public void send(C connection, K key, CompoundTag state, boolean initial,
                     Consumer<CompoundTag> full, Consumer<CompoundTag> delta) {
        var snapshots = sent.computeIfAbsent(connection, ignored -> new HashMap<>());
        var previous = initial ? null : snapshots.get(key);
        if (state.equals(previous)) return;
        var snapshot = state.copy();
        if (previous == null) full.accept(state.copy());
        else delta.accept(diff(previous, state));
        snapshots.put(key, snapshot);
    }

    public CompoundTag receive(K key, CompoundTag data, boolean delta) {
        var state = delta ? received.get(key) : data.copy();
        if (state == null) throw new IllegalStateException("Missing initial state for " + key);
        if (delta) apply(state, data);
        received.put(key, state);
        return state.copy();
    }

    /** 递归比较复合标签。列表按索引更新，增加和删除条目也只传输变化的索引。 */
    public static CompoundTag diff(CompoundTag before, CompoundTag after) {
        var patch = new CompoundTag();
        var set = new CompoundTag();
        var nested = new CompoundTag();
        var removed = new ListTag();
        for (var key : before.getAllKeys())
            if (!after.contains(key)) removed.add(StringTag.valueOf(key));
        for (var key : after.getAllKeys()) {
            var old = before.get(key);
            var value = after.get(key);
            if (value.equals(old)) continue;
            if (old instanceof CompoundTag a && value instanceof CompoundTag b)
                nested.put(key, diff(a, b));
            else if (old instanceof ListTag a && value instanceof ListTag b
                    && a.getElementType() == b.getElementType())
                nested.put(key, diff(indexed(a), indexed(b)));
            else set.put(key, value.copy());
        }
        if (!set.isEmpty()) patch.put("set", set);
        if (!nested.isEmpty()) patch.put("nested", nested);
        if (!removed.isEmpty()) patch.put("remove", removed);
        return patch;
    }

    private static CompoundTag indexed(ListTag list) {
        var entries = new CompoundTag();
        for (int i = 0; i < list.size(); i++) entries.put(Integer.toString(i), list.get(i));
        return entries;
    }

    public static void apply(CompoundTag state, CompoundTag patch) {
        for (var key : patch.getList("remove", Tag.TAG_STRING)) state.remove(key.getAsString());
        var set = patch.getCompound("set");
        for (var key : set.getAllKeys()) state.put(key, set.get(key).copy());
        var nested = patch.getCompound("nested");
        for (var key : nested.getAllKeys()) {
            if (state.get(key) instanceof ListTag list) {
                var entries = indexed(list);
                apply(entries, nested.getCompound(key));
                list.clear();
                for (int i = 0; i < entries.size(); i++) list.add(entries.get(Integer.toString(i)));
            } else apply(state.getCompound(key), nested.getCompound(key));
        }
    }
}
