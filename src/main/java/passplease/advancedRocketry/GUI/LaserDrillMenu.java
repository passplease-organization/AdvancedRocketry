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
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill;

public final class LaserDrillMenu extends AbstractContainerMenu {
    private final TileOrbitalLaserDrill machine;
    private final ContainerData data;

    public LaserDrillMenu(int id, Inventory inv) { this(id, inv, null); }

    public LaserDrillMenu(int id, Inventory inv, TileOrbitalLaserDrill machine) {
        super(GUIRegister.SPACE_LASER.get(), id);
        this.machine = machine;
        var lens = machine == null ? new ItemStackHandler(1) : machine.lens();
        addSlot(new SlotItemHandler(lens, 0, 8, 23) {
            @Override public boolean mayPlace(ItemStack stack) {
                return stack.is(passplease.advancedRocketry.item.ItemRegister.LENS.get());
            }
            @Override public int getMaxStackSize() { return 1; }
            @Override public int getMaxStackSize(ItemStack stack) { return 1; }
        });
        var cargo = machine == null ? new ItemStackHandler(18) : machine.output();
        for (int i = 0; i < 18; ++i) addSlot(new SlotItemHandler(cargo, i, 8 + 18 * (i % 9), 71 + 18 * (i / 9)) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int i = 0; i < 27; ++i) addSlot(new Slot(inv, 9 + i, 8 + 18 * (i % 9), 134 + 18 * (i / 9)));
        for (int i = 0; i < 9; ++i) addSlot(new Slot(inv, i, 8 + 18 * i, 192));
        data = machine == null ? new SimpleContainerData(5) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.jammed() ? 2 : machine.isActive() ? 1 : 0;
                    case 1 -> machine.getEnergyHandler().getEnergyStored() & 0x7fff;
                    case 2 -> machine.getEnergyHandler().getEnergyStored() >>> 15 & 0x7fff;
                    case 3 -> machine.getEnergyHandler().getEnergyStored() >>> 30;
                    case 4 -> (int) (160L * machine.getEnergyHandler().getEnergyStored()
                            / machine.getEnergyHandler().getMaxEnergyStored());
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }
            @Override public int getCount() { return 5; }
            @Override public void set(int index, int value) {}
        };
        addDataSlots(data);
    }
    public int status() { return data.get(0); }
    public int energy() { return data.get(1) | data.get(2) << 15 | data.get(3) << 30; }
    public int energyWidth() { return data.get(4); }

    @Override public boolean stillValid(Player player) { return machine == null || machine.stillValid(player); }
    @Override public boolean clickMenuButton(Player player, int button) {
        return machine != null && stillValid(player) && button == 0 && machine.retry();
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();
        if (!(index < 19 ? moveItemStackTo(stack, 19, slots.size(), true) : moveItemStackTo(stack, 0, 1, false)))
            return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
