package passplease.advancedRocketry.dimension;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;

/** 主世界保存全部太空维度的记录。未能恢复的对象也保留原始数据和编号。 */
final class StationSavedData extends SavedData {
    static final Factory<StationSavedData> FACTORY = new Factory<>(StationSavedData::new, StationSavedData::load);
    private CompoundTag dimensions = new CompoundTag();

    private static StationSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new StationSavedData();
        data.dimensions = tag.getCompound("dimensions").copy();
        return data;
    }

    CompoundTag snapshot() {
        return dimensions.copy();
    }

    boolean contains(ResourceKey<Level> level, int id) {
        return dimensions.getCompound(level.location().toString()).getCompound("objects").contains(Integer.toString(id));
    }

    void remove(ResourceKey<Level> level, int id) {
        if (!contains(level, id)) return;
        String name = level.location().toString();
        var dimension = dimensions.getCompound(name);
        var objects = dimension.getCompound("objects");
        objects.remove(Integer.toString(id));
        if (objects.isEmpty()) dimension.remove("objects");
        if (dimension.isEmpty()) dimensions.remove(name);
        setDirty();
    }

    void update(ISpaceObject object, ResourceLocation kind, HolderLookup.Provider registries) {
        String level = object.getLevelKey().location().toString();
        String id = Integer.toString(object.getId());
        var entry = new CompoundTag();
        entry.putString("kind", kind.toString());
        entry.putString("orbitingBody", object.getOrbitingBody().getId().toString());
        entry.putLong("spawn", object.getSpawnLocation().asLong());
        entry.put("state", object.serializeNBT(registries).copy());

        var dimension = dimensions.getCompound(level);
        var objects = dimension.getCompound("objects");
        if (entry.equals(objects.get(id))) return;
        objects.put(id, entry);
        dimension.put("objects", objects);
        dimensions.put(level, dimension);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("dimensions", snapshot());
        return tag;
    }
}
