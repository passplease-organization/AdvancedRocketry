package passplease.advancedRocketry.GUI;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.tile.multiblock.TileSpaceElevator;

public final class SpaceElevatorMenu extends AbstractContainerMenu {
    private final TileSpaceElevator tile;
    private final ContainerData data;

    public SpaceElevatorMenu(int id, Inventory inventory) { this(id, inventory, null); }
    public SpaceElevatorMenu(int id, Inventory inventory, TileSpaceElevator tile) {
        super(GUIRegister.SPACE_ELEVATOR.get(), id);
        this.tile = tile;
        data = tile == null ? new SimpleContainerData(4) : new ContainerData() {
            public int get(int index) {
                return switch (index) {
                    case 0 -> tile.isEnabled() ? 1 : 0;
                    case 1 -> tile.connected() ? 1 : 0;
                    case 2 -> tile.getEnergyHandler().getEnergyStored() & 0x7fff;
                    case 3 -> tile.getEnergyHandler().getEnergyStored() >>> 15;
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }
            public void set(int i, int value) {}
            public int getCount() { return 4; }
        };
        addDataSlots(data);
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, 9 + i, 8 + 18 * (i % 9), 84 + 18 * (i / 9)));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + 18 * i, 142));
    }
    public int energy() { return data.get(2) | data.get(3) << 15; }
    public boolean enabled() { return data.get(0) != 0; }
    public boolean connected() { return data.get(1) != 0; }
    @Override public boolean stillValid(Player player) { return tile == null || tile.stillValid(player); }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (tile == null || !stillValid(player)) return false;
        if (button == 1) return tile.summon();
        if (button != 0) return false;
        tile.toggleEnabled();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        var stack = slot.getItem();
        var copy = stack.copy();
        if (stack.isEmpty() || !moveItemStackTo(stack, index < 27 ? 27 : 0, index < 27 ? 36 : 27, false))
            return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return copy;
    }
}
