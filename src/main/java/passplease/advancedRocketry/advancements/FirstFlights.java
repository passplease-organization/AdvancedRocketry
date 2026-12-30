package passplease.advancedRocketry.advancements;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import passplease.advancedRocketry.api.Constants;

/** 两个首次载人事件共用主世界存档，独立于玩家进度的撤销和重置。 */
final class FirstFlights extends SavedData {
    enum Event { MOON, WARP }
    private final java.util.EnumSet<Event> completed = java.util.EnumSet.noneOf(Event.class);
    private static final Factory<FirstFlights> FACTORY = new Factory<>(FirstFlights::new, FirstFlights::load);

    static boolean claim(ServerLevel level, Event event) {
        var data = level.getServer().overworld().getDataStorage()
                .computeIfAbsent(FACTORY, Constants.MODID + "_first_flights");
        if (!data.completed.add(event)) return false;
        data.setDirty();
        return true;
    }

    private static FirstFlights load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FirstFlights();
        for (var event : Event.values()) if (tag.getBoolean(event.name())) data.completed.add(event);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        for (var event : completed) tag.putBoolean(event.name(), true);
        return tag;
    }
}
