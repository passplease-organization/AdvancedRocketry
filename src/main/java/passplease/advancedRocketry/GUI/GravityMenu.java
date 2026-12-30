package passplease.advancedRocketry.GUI;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.tile.multiblock.TileAreaGravityController;

public final class GravityMenu extends AbstractContainerMenu {
    public static final int TOGGLE = 0, REDSTONE = 1, SIDE = 2, RADIUS = 8, POWER = 31;
    private static final int COUNT = 8;
    private final TileAreaGravityController machine;
    private final ContainerData data;

    public GravityMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public GravityMenu(int id, Inventory inventory, TileAreaGravityController machine) {
        super(GUIRegister.GRAVITY_MACHINE.get(), id);
        this.machine = machine;
        data = machine == null ? new SimpleContainerData(COUNT) : new ContainerData() {
            @Override public int get(int index) {
                return switch (index) {
                    case 0 -> machine.isEnabled() ? 1 : 0;
                    case 1 -> machine.redstone();
                    case 2 -> machine.modes();
                    case 3 -> machine.radius();
                    case 4 -> machine.percent();
                    case 5 -> machine.strength();
                    case 6 -> machine.getEnergyHandler().getEnergyStored() & 0x7fff;
                    case 7 -> machine.getEnergyHandler().getEnergyStored() >>> 15;
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return COUNT; }
        };
        addDataSlots(data);
    }

    public boolean enabled() { return data.get(0) != 0; }
    public int redstone() { return data.get(1); }
    public int mode(int side) { return (data.get(2) >>> (side * 2)) & 3; }
    public int radius() { return data.get(3); }
    public int percent() { return data.get(4); }
    public int strength() { return data.get(5); }
    public int energy() { return data.get(6) | (data.get(7) << 15); }

    @Override public boolean stillValid(Player player) { return machine == null || machine.stillValid(player); }
    @Override public boolean clickMenuButton(Player player, int button) {
        return machine != null && stillValid(player) && machine.configure(button);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
