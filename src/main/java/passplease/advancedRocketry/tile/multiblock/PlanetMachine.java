package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.resources.ResourceLocation;
import java.util.List;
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
import passplease.advancedRocketry.GUI.PlanetMachineMenu;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public abstract class PlanetMachine extends PoweredController {
    protected final ItemStackHandler inputs;

    protected PlanetMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        inputs = slots == 0 ? null : new ItemStackHandler(slots) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return accepts(stack); }
            @Override protected void onContentsChanged(int slot) { setChanged(); }
        };
    }

    protected boolean accepts(ItemStack stack) { return false; }
    @Override public ItemStackHandler getItemHandler() { return inputs; }
    @Override protected boolean hideMember(BlockPos pos) { return true; }
    @Override public List<ResourceLocation> requiredPorts() {
        return List.of();
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return stillValid(player) ? new PlanetMachineMenu(id, inventory, this) : null;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (inputs != null) tag.put("inputs", inputs.serializeNBT(registries));
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (inputs != null && tag.contains("inputs")) {
            var saved = tag.getCompound("inputs").copy();
            saved.putInt("Size", inputs.getSlots());
            inputs.deserializeNBT(registries, saved);
        }
    }
}
