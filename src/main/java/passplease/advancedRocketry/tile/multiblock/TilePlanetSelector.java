package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.Facility;

public final class TilePlanetSelector extends BlockEntity implements Facility {
    private final ItemStackHandler empty = new ItemStackHandler(0);
    private ResourceLocation selection;

    public TilePlanetSelector(BlockPos pos, BlockState state) {
        super(BlockRegister.PLANET_SELECTOR_ENTITY.get(), pos, state);
    }
    @Override public ItemStackHandler items() { return empty; }
    @Override public Component status() { return Component.empty(); }
    public ResourceLocation selection() { return selection; }
    public void select(ResourceLocation id) { selection = id; setChanged(); }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (selection != null) tag.putString("selected", selection.toString());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        selection = tag.contains("selected") ? ResourceLocation.tryParse(tag.getString("selected")) : null;
    }
}
