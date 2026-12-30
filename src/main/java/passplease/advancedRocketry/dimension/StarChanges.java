package passplease.advancedRocketry.dimension;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.dimension.body.StellarBody;

/** 兼容旧存档中的自建恒星。新增天体统一写入数据包。 */
final class StarChanges {
    static final String KEY = "starChanges";
    private final CompoundTag entries;

    StarChanges(CompoundTag entries) { this.entries = entries.copy(); }

    CompoundTag save() { return entries.copy(); }

    // 旧存档仅保留自建恒星，不再覆盖代码或数据包的温度和坐标。
    CompoundTag snapshot() {
        var copy = entries.copy();
        for (String key : entries.getAllKeys())
            if (!entries.getCompound(key).contains("name", Tag.TAG_STRING)) copy.remove(key);
        return copy;
    }

    static void apply(DimensionManager manager, CompoundTag changes) {
        for (String key : changes.getAllKeys()) {
            var id = ResourceLocation.tryParse(key);
            if (id == null) continue;
            var entry = changes.getCompound(key);
            var star = manager.getStar(id).orElse(null);
            if (entry.contains("name", Tag.TAG_STRING)) {
                // 后续数据包占用了同一 ID 时，不用存档中的自建恒星覆盖它。
                if (manager.getBody(id).isPresent()) continue;
                star = new StellarBody(id, entry.getString("name"));
                manager.registerStar(star);
            }
            if (star == null) continue;
            if (entry.contains("temperature", Tag.TAG_INT)) star.setTemperature(entry.getInt("temperature"));
            if (entry.contains("x", Tag.TAG_INT) && entry.contains("z", Tag.TAG_INT)) {
                star.setPosX(entry.getInt("x"));
                star.setPosZ(entry.getInt("z"));
            }
        }
    }
}
