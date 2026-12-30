package passplease.advancedRocketry.tile.hatch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.rocket.RocketPayload;
import passplease.advancedRocketry.tile.Facility;

public final class TileSatelliteHatch extends BlockEntity implements Facility {
    private final ItemStackHandler inventory = new ItemStackHandler(1) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return RocketPayload.valid(stack); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    public TileSatelliteHatch(BlockPos pos, BlockState state) {
        super(BlockRegister.SATELLITE_BAY_ENTITY.get(), pos, state);
    }
    @Override public ItemStackHandler items() { return inventory; }
    @Override public Component status() { return Facility.text("bay"); }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("inventory", inventory.serializeNBT(lookup));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        var data = tag.getCompound("inventory");
        if (data.getInt("Size") == 1) inventory.deserializeNBT(lookup, data);
    }
}
