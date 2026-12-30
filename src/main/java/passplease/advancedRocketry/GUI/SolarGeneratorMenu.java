package passplease.advancedRocketry.GUI;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.tile.TileSolarPanel;

/** 仅能源与状态显示，没有旧父类未在界面使用的隐藏库存。 */
public class SolarGeneratorMenu extends AbstractContainerMenu {
    private final ContainerData data;
    private final Predicate<Player> validity;
    public SolarGeneratorMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainerData(3), player -> true); }
    public SolarGeneratorMenu(int id, Inventory inventory, TileSolarPanel tile) {
        this(id, inventory, new ContainerData() {
            public int get(int index) { return switch(index) { case 0 -> tile.getEnergyStored(); case 1 -> tile.getLastGenerated(); case 2 -> tile.getStatus().ordinal(); default -> throw new IndexOutOfBoundsException(index); }; }
            public void set(int index, int value) { }
            public int getCount() { return 3; }
        }, tile::stillValid);
    }
    private SolarGeneratorMenu(int id, Inventory inventory, ContainerData data, Predicate<Player> validity) {
        super(GUIRegister.SOLAR_GENERATOR.get(), id); this.data = data; this.validity = validity;
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, row * 9 + col + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addDataSlots(data);
    }
    public int getEnergy() { return data.get(0); }
    public int getRate() { return data.get(1); }
    public TileSolarPanel.Status getStatus() {
        int value = data.get(2);
        return value >= 0 && value < TileSolarPanel.Status.values().length ? TileSolarPanel.Status.values()[value] : TileSolarPanel.Status.NO_SUNLIGHT;
    }
    @Override public boolean stillValid(Player player) { return validity.test(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (!(index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return original;
    }
}
