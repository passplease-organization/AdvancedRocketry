package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.ResearchMenu;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public abstract class ResearchMachine extends PoweredController {
    public static final java.util.List<Research> TYPES = java.util.List.of(
            Research.DISTANCE, Research.COMPOSITION, Research.MASS);
    protected final ItemStackHandler items;
    protected final int output;
    protected int progress;

    protected ResearchMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, int output) {
        super(type, pos, state);
        this.output = output;
        items = new ItemStackHandler(output + 1) {
            @Override public int getSlotLimit(int slot) { return 1; }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return slot < output && accepts(slot, stack);
            }
            @Override protected void onContentsChanged(int slot) {
                inventoryChanged(slot);
                setChanged();
            }
        };
    }

    public int progress() { return progress; }
    protected abstract boolean accepts(int slot, ItemStack stack);
    protected void inventoryChanged(int slot) {}
    @Override public ItemStackHandler getItemHandler() { return items; }
    @Override protected boolean hideMember(BlockPos pos) { return true; }
    protected boolean pay(int amount) {
        var energy = getEnergyHandler();
        return energy.extractEnergy(amount, true) == amount && energy.extractEnergy(amount, false) == amount;
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return stillValid(player) ? new ResearchMenu(id, inventory, this) : null;
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put("inventory", items.serializeNBT(provider));
        tag.putInt("progress", progress);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        var saved = tag.getCompound("inventory").copy();
        saved.putInt("Size", output + 1);
        items.deserializeNBT(provider, saved);
        progress = Math.max(0, tag.getInt("progress"));
    }
}
