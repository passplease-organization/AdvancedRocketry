package passplease.advancedRocketry.GUI;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/** 物品走 Slot，同步能源、氧量和两个设置走 DataSlot；操作走 PacketMachine。 */
public class OxygenVentMenu extends AbstractContainerMenu {
    private final Player viewer;
    private final BlockPos machinePos;
    @Nullable private final TileOxygenVent tile;
    private final Predicate<Player> validity;
    private final ContainerData data;

    public OxygenVentMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), null, new ItemStackHandler(2) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && TileOxygenVent.isOxygenContainer(stack);
            }
        }, player -> true, new SimpleContainerData(4));
    }

    public OxygenVentMenu(int id, Inventory inventory, TileOxygenVent tile) {
        this(id, inventory, tile.getBlockPos(), tile, tile.getItemHandler(), tile::stillValid, new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case 0 -> tile.getEnergyStored();
                    case 1 -> tile.getOxygenAmount();
                    case 2 -> tile.getRedstoneMode().ordinal();
                    case 3 -> tile.isTraceAllowed() ? 1 : 0;
                    default -> throw new IndexOutOfBoundsException(index);
                };
            }
            @Override
            public void set(int index, int value) { /* 服务端修改由 PacketMachine 校验后应用。 */ }
            @Override
            public int getCount() { return 4; }
        });
    }

    private OxygenVentMenu(int id, Inventory inventory, BlockPos pos, @Nullable TileOxygenVent tile,
                           IItemHandler handler, Predicate<Player> validity, ContainerData data) {
        super(GUIRegister.OXYGEN_VENT.get(), id);
        if (handler.getSlots() != 2) throw new IllegalArgumentException("Expected two vent slots");
        checkContainerDataCount(data, 4);
        viewer = inventory.player;
        machinePos = pos.immutable();
        this.tile = tile;
        this.validity = validity;
        this.data = data;
        addSlot(new SlotItemHandler(handler, 0, 52, 20));
        addSlot(new SlotItemHandler(handler, 1, 52, 57) {
            @Override
            public boolean mayPlace(ItemStack stack) { return false; }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        addDataSlots(data);
    }

    public BlockPos getMachinePos() { return machinePos; }
    public ResourceKey<Level> getMachineDimension() { return viewer.level().dimension(); }
    public boolean isFor(TileOxygenVent candidate) { return tile == candidate; }
    public int getEnergy() { return data.get(0); }
    public int getOxygen() { return data.get(1); }
    public int getMode() { return data.get(2); }
    public boolean isTraceAllowed() { return data.get(3) != 0; }

    @Override
    public boolean stillValid(Player player) { return validity.test(player); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < 2) moved = moveItemStackTo(stack, 2, 38, true);
        else if (moveItemStackTo(stack, 0, 1, false)) moved = true;
        else moved = index < 29 ? moveItemStackTo(stack, 29, 38, false) : moveItemStackTo(stack, 2, 29, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
