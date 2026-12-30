package passplease.advancedRocketry.GUI;

import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.tile.multiblock.energy.PowerProducer;

public final class PowerProducerMenu extends AbstractContainerMenu {
    private final PowerProducer controller;
    private final ContainerData data;
    private final int inputs;

    public PowerProducerMenu(int id, Inventory inventory, boolean input) {
        this(id, inventory, null, input ? new ItemStackHandler(9) : null);
    }

    public PowerProducerMenu(int id, Inventory inventory, PowerProducer tile) {
        this(id, inventory, tile, tile.getItemHandler());
    }

    private PowerProducerMenu(int id, Inventory inventory, PowerProducer tile,
                              net.neoforged.neoforge.items.IItemHandler items) {
        super((items == null ? GUIRegister.POWER_PRODUCER : GUIRegister.POWER_PRODUCER_INPUT).get(), id);
        controller = tile;
        inputs = items == null ? 0 : items.getSlots();
        data = tile == null ? new SimpleContainerData(5) : new ContainerData() {
            public int get(int index) {
                if (index == 4) return tile.isEnabled() ? 1 : 0;
                int value = index < 2 ? tile.getEnergyHandler().getEnergyStored() : tile.getPowerMadeLastTick();
                return index % 2 == 0 ? value & 0x7fff : value >>> 15;
            }
            public void set(int index, int value) {}
            public int getCount() { return 5; }
        };
        for (int i = 0; i < inputs; i++) addSlot(new SlotItemHandler(items, i, 8 + i * 18, 53));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, row * 9 + col + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addDataSlots(data);
    }
    public boolean hasInputs() { return inputs > 0; }
    public int getEnergy() { return data.get(0) | data.get(1) << 15; }
    public int getRate() { return data.get(2) | data.get(3) << 15; }
    public boolean enabled() { return data.get(4) != 0; }
    @Override public boolean stillValid(Player player) { return controller == null || controller.stillValid(player); }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (button != 0 || controller == null || !stillValid(player)) return false;
        controller.toggleEnabled();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        boolean moved = inputs > 0
                ? (index < inputs ? moveItemStackTo(stack, inputs, slots.size(), true) : moveItemStackTo(stack, 0, inputs, false))
                : (index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false));
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return original;
    }
}
