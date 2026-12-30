package passplease.advancedRocketry.GUI;

import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.*;
import passplease.advancedRocketry.tile.TileFluidTank;

public class FluidTankMenu extends AbstractContainerMenu {
    private final Predicate<Player> validity;
    private final ContainerData data;
    public FluidTankMenu(int id, Inventory inventory) {
        this(id, inventory, new ItemStackHandler(2) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0 && FluidUtil.getFluidHandler(stack).isPresent(); }
        }, player -> true, new SimpleContainerData(6));
    }
    public FluidTankMenu(int id, Inventory inventory, TileFluidTank tile) {
        this(id, inventory, tile.getInventory(), tile::stillValid, new ContainerData() {
            public int get(int index) {
                int value = switch (index / 2) {
                    case 0 -> tile.getLocalTank().getFluidAmount();
                    case 1 -> tile.getLocalTank().getCapacity();
                    case 2 -> BuiltInRegistries.FLUID.getId(tile.getLocalTank().getFluid().getFluid());
                    default -> throw new IndexOutOfBoundsException(index);
                };
                return (value >>> ((index % 2) * 16)) & 0xffff;
            }
            public void set(int index, int value) { }
            public int getCount() { return 6; }
        });
    }
    private FluidTankMenu(int id, Inventory inventory, IItemHandler handler, Predicate<Player> validity, ContainerData data) {
        super(GUIRegister.FLUID_TANK.get(), id);
        this.validity = validity; this.data = data;
        addSlot(new SlotItemHandler(handler, 0, 45, 18));
        addSlot(new SlotItemHandler(handler, 1, 45, 54) { @Override public boolean mayPlace(ItemStack stack) { return false; } });
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addDataSlots(data);
    }
    private int value(int index) { return (data.get(index * 2) & 0xffff) | ((data.get(index * 2 + 1) & 0xffff) << 16); }
    public int getAmount() { return value(0); }
    public int getCapacity() { return value(1); }
    public FluidStack getFluid() {
        var fluid = BuiltInRegistries.FLUID.byId(value(2));
        return fluid == null || getAmount() <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, getAmount());
    }
    @Override public boolean stillValid(Player player) { return validity.test(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(); ItemStack original = stack.copy();
        boolean moved = index < 2 ? moveItemStackTo(stack, 2, 38, true) : moveItemStackTo(stack, 0, 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return original;
    }
}
