package passplease.advancedRocketry.GUI;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import passplease.advancedRocketry.tile.multiblock.TileRailgun;

public final class RailgunMenu extends AbstractContainerMenu {
    private final TileRailgun machine;
    private final ContainerData data;

    public RailgunMenu(int id, Inventory inv) { this(id, inv, null); }

    public RailgunMenu(int id, Inventory inv, TileRailgun machine) {
        super(GUIRegister.RAILGUN.get(), id);
        this.machine = machine;
        var cargo = machine == null ? new ItemStackHandler(18) : machine.getItemHandler();
        for (int i = 0; i < 9; ++i) addSlot(new SlotItemHandler(cargo, i, 8 + 18 * i, 71));
        for (int i = 0; i < 9; ++i) addSlot(new SlotItemHandler(cargo, i + 9, 8 + 18 * i, 101) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int i = 0; i < 27; ++i) addSlot(new Slot(inv, 9 + i, 8 + 18 * (i % 9), 134 + 18 * (i / 9)));
        for (int i = 0; i < 9; ++i) addSlot(new Slot(inv, i, 8 + 18 * i, 192));
        data = machine == null ? new SimpleContainerData(6) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.isEnabled() ? 1 : 0;
                    case 1 -> machine.redstone();
                    case 2 -> machine.minimum();
                    case 3 -> machine.destination().isPresent() ? 1 : 0;
                    case 4 -> machine.getEnergyHandler().getEnergyStored() & 0x7fff;
                    case 5 -> machine.getEnergyHandler().getEnergyStored() >>> 15;
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }
            @Override public int getCount() { return 6; }
            @Override public void set(int index, int value) {}
        };
        addDataSlots(data);
    }
    public boolean enabled() { return data.get(0) == 1; }
    public int redstone() { return data.get(1); }
    public int minimum() { return data.get(2); }
    public boolean linked() { return data.get(3) == 1; }
    public int energy() { return data.get(4) | data.get(5) << 15; }

    @Override public boolean stillValid(Player player) { return machine == null || machine.stillValid(player); }
    @Override public boolean clickMenuButton(Player player, int button) {
        return machine != null && stillValid(player) && machine.configure(button);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if (!(index < 18 ? moveItemStackTo(stack, 18, slots.size(), true) : moveItemStackTo(stack, 0, 9, false)))
            return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
