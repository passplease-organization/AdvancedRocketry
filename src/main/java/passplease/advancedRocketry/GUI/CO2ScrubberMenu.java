package passplease.advancedRocketry.GUI;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import passplease.advancedRocketry.tile.atmosphere.TileCO2Scrubber;

/** 旧 IModularInventory 的单槽界面；物品同步交给原版菜单。 */
public class CO2ScrubberMenu extends AbstractContainerMenu {
    private final Predicate<Player> validity;

    public CO2ScrubberMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new ItemStackHandler(1) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && TileCO2Scrubber.isCartridge(stack);
            }
        }, player -> true);
    }

    public CO2ScrubberMenu(int containerId, Inventory inventory, TileCO2Scrubber tile) {
        this(containerId, inventory, tile.getItemHandler(), tile::stillValid);
    }

    private CO2ScrubberMenu(int containerId, Inventory inventory, IItemHandler handler,
                                  Predicate<Player> validity) {
        super(GUIRegister.CO2_SCRUBBER.get(), containerId);
        if (handler.getSlots() != 1) throw new IllegalArgumentException("Expected one scrubber slot");
        this.validity = validity;
        addSlot(new SlotItemHandler(handler, 0, 8, 18));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return validity.test(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index == 0
                ? moveItemStackTo(stack, 1, 37, true)
                : moveItemStackTo(stack, 0, 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
