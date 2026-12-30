package passplease.advancedRocketry.dimension;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.dimension.body.Planet;

/** 存放在主世界。保留当前缺少定义的天体数据，以便附属或数据包恢复后继续使用。 */
public class PlanetSavedData extends SavedData {
    static final Factory<PlanetSavedData> FACTORY = new Factory<>(PlanetSavedData::new, PlanetSavedData::load);
    private long lastSatelliteId;
    StarChanges stars = new StarChanges(new CompoundTag());

    long nextSatelliteId() {
        reserveSatelliteId(Math.incrementExact(lastSatelliteId));
        return lastSatelliteId;
    }

    void reserveSatelliteId(long id) {
        if (id <= lastSatelliteId) return;
        lastSatelliteId = id;
        setDirty();
    }

    private ListTag generated = new ListTag();

    ListTag generatedPlanets() { return generated.copy(); }

    void storeGeneratedPlanets(ListTag definitions) {
        generated = definitions.copy();
        setDirty();
    }

    private CompoundTag planets = new CompoundTag();
    // 只读入旧版本遗留任务。新任务由正常停服流程在世界保存前完成。
    private CompoundTag environments = new CompoundTag();

    void bindEnvironment(Planet planet) {
        var id = planet.getId().toString();
        if (!environments.contains(id)) return;
        planet.environment().restore(environments.getList(id, Tag.TAG_COMPOUND));
        environments.remove(id);
        setDirty();
    }

    private static PlanetSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new PlanetSavedData();
        data.stars = new StarChanges(tag.getCompound(StarChanges.KEY));
        data.generated = tag.getList("generatedPlanets", Tag.TAG_COMPOUND).copy();
        data.environments = tag.getCompound("environments").copy();
        data.planets = tag.getCompound("planets").copy();
        data.lastSatelliteId = tag.getLong("lastSatelliteId");
        // 即使附属暂时缺失，也不能复用未加载行星上的卫星编号。
        for (String key : data.planets.getAllKeys()) {
            var entries = data.planets.getCompound(key).getList("satellites", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++)
                data.reserveSatelliteId(entries.getCompound(i).getLong("id"));
        }
        return data;
    }

    void restore(ISmallCelestialBody planet, HolderLookup.Provider registries) {
        String id = planet.getId().toString();
        if (planets.contains(id, Tag.TAG_COMPOUND))
            planet.deserializeNBT(registries, planets.getCompound(id).copy());
    }

    void update(ISmallCelestialBody planet, HolderLookup.Provider registries) {
        String id = planet.getId().toString();
        CompoundTag state = planet.serializeNBT(registries);
        if (state.isEmpty()) {
            if (!planets.contains(id)) return;
            planets.remove(id);
        } else {
            if (state.equals(planets.get(id))) return;
            planets.put(id, state.copy());
        }
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.remove("environments");
        tag.putLong("lastSatelliteId", lastSatelliteId);
        tag.put(StarChanges.KEY, stars.save());
        tag.put("generatedPlanets", generated.copy());
        tag.put("planets", planets.copy());
        return tag;
    }
}
