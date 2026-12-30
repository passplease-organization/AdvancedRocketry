package passplease.advancedRocketry.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** GUI can retrieve either slot. Automation can only insert into 0 and extract from 1. */
public abstract class TwoSlotFacility extends BlockEntity implements Facility {
    protected TwoSlotFacility(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract boolean accepts(ItemStack stack);
    protected final ItemStackHandler slots = new ItemStackHandler(2) {
        @Override public int getSlotLimit(int slot) { return slot == 0 ? 1 : 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && accepts(stack); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    @Override public ItemStackHandler items() { return slots; }

    public final IItemHandler automation = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Override public ItemStack getStackInSlot(int i) { return slots.getStackInSlot(i); }
        @Override public int getSlotLimit(int i) { return slots.getSlotLimit(i); }
        @Override public boolean isItemValid(int i, ItemStack stack) { return slots.isItemValid(i, stack); }
        @Override public ItemStack insertItem(int i, ItemStack stack, boolean simulate) {
            return i == 0 ? slots.insertItem(i, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int i, int amount, boolean simulate) {
            return i == 1 ? slots.extractItem(i, amount, simulate) : ItemStack.EMPTY;
        }
    };

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("items", slots.serializeNBT(lookup));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        var items = tag.getCompound("items");
        if (items.getInt("Size") == 2) slots.deserializeNBT(lookup, items);
    }
}
