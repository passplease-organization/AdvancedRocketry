package passplease.advancedRocketry.tile;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.GuidanceComputerMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.rocket.FlightPlan;

public final class RocketComputer extends BlockEntity implements MenuProvider {
    public final ItemStackHandler chip = new ItemStackHandler(1) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.is(passplease.advancedRocketry.item.ItemRegister.PLANET_CHIP.get()) || FlightPlan.accepts(stack); }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };

    public RocketComputer(BlockPos pos, BlockState state) {
        super(BlockRegister.GUIDANCE_COMPUTER_ENTITY.get(), pos, state);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", chip.serializeNBT(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.getCompound("inventory").getInt("Size") == 1)
            chip.deserializeNBT(registries, tag.getCompound("inventory"));
        else chip.setStackInSlot(0, ItemStack.EMPTY);
    }

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new GuidanceComputerMenu(id, inventory, chip, p -> !isRemoved() && Container.stillValidBlockEntity(this, p)).source(this);
    }
}
