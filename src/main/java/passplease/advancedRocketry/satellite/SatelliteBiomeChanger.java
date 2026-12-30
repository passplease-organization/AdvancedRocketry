package passplease.advancedRocketry.satellite;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.world.biome.BiomeRegister;

public final class SatelliteBiomeChanger extends PoweredSatellite {
    private final Set<ResourceLocation> known = new LinkedHashSet<>();
    private ResourceLocation selected;

    public SatelliteBiomeChanger(long id) { super(BuiltinSatellites.BIOME_CHANGER, id); }
    public List<ResourceLocation> discovered() { return List.copyOf(known); }
    public ResourceLocation selected() { return selected; }

    private Planet orbit(ServerPlayer player) {
        return DimensionManager.getPlanet(player.serverLevel())
                .filter(p -> p.getSatellite(getId()) == this && !isRemoved()).orElse(null);
    }

    public boolean scan(ServerPlayer player) {
        var planet = orbit(player);
        if (planet == null) return false;
        var eye = BlockPos.containing(player.getEyePosition());
        var key = player.serverLevel().getBiome(eye).unwrapKey().orElse(null);
        if (key == null || BiomeRegister.isExcluded(key)) return false;
        if (known.add(key.location())) planet.update();
        return true;
    }

    public boolean select(ServerPlayer player, ResourceLocation id) {
        var planet = orbit(player);
        if (planet == null || !known.contains(id)) return false;
        var key = ResourceKey.create(Registries.BIOME, id);
        if (BiomeRegister.isExcluded(key) || player.registryAccess().registryOrThrow(Registries.BIOME).getHolder(key).isEmpty())
            return false;
        selected = id;
        planet.update();
        return true;
    }

    public boolean change(ServerPlayer player) {
        var planet = orbit(player);
        var level = player.serverLevel();
        var eye = BlockPos.containing(player.getEyePosition());
        if (planet == null || selected == null || !known.contains(selected) || getEnergyStored() < 1
                || !player.mayBuild()) return false;
        var key = ResourceKey.create(Registries.BIOME, selected);
        return !BiomeRegister.isExcluded(key) && planet.environment().flood(planet, level, eye, getId(), key,
                getEnergyStored(), () -> !isRemoved() && planet.getSatellite(getId()) == this && getEnergyStored() > 0,
                () -> consume(1), pos -> level.mayInteract(player, pos));
    }

    @Override public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        var tag = super.serializeNBT(registries);
        var keys = new ListTag();
        for (var id : known) keys.add(StringTag.valueOf(id.toString()));
        tag.put("discovered", keys);
        if (selected != null) tag.putString("selected", selected.toString());
        return tag;
    }

    @Override public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
        super.deserializeNBT(registries, tag);
        known.clear();
        for (var entry : tag.getList("discovered", Tag.TAG_STRING)) {
            var id = ResourceLocation.tryParse(entry.getAsString());
            if (id != null) known.add(id);
        }
        var id = ResourceLocation.tryParse(tag.getString("selected"));
        selected = known.contains(id) ? id : null;
    }
}
