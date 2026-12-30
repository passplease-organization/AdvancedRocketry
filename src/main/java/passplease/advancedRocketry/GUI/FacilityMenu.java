package passplease.advancedRocketry.GUI;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.network.FacilityStatus;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.Facility.Kind;

public final class FacilityMenu extends AbstractContainerMenu {
    public final Kind kind;
    private final Facility machine;
    private final Player viewer;
    public Component status = Component.empty();

    public FacilityMenu(int id, Inventory inv, RegistryFriendlyByteBuf data) {
        this(id, inv, null, data.readEnum(Kind.class));
    }
    public FacilityMenu(int id, Inventory inv, Facility machine, Kind kind) {
        super(GUIRegister.FACILITY.get(), id);
        this.machine = machine;
        this.kind = kind;
        viewer = inv.player;
        var items = machine == null ? new ItemStackHandler(kind.slots) : machine.items();
        for (int i = 0; i < kind.slots; i++) {
            addSlot(new SlotItemHandler(items, i, slotX(kind, i), 94) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return !(kind == Kind.BUILDER && getSlotIndex() >= 2 || kind.outputPair() && getSlotIndex() == 1)
                            && super.mayPlace(stack);
                }
            });
        }
        for (int i = 0; i < 27; ++i) addSlot(new Slot(inv, 9 + i, 29 + 18 * (i % 9), 134 + 18 * (i / 9)));
        for (int i = 0; i < 9; ++i) addSlot(new Slot(inv, i, 29 + 18 * i, 192));
    }
    static int slotX(Kind kind, int i) {
        if (kind == Kind.WARP) return 20 + i * 18 + (i >= 5 ? 10 : 0) + (i == 8 ? 8 : 0);
        return 110 - 9 * kind.slots + 18 * i + (kind == Kind.BUILDER ? (i < 2 ? -18 : 18) : 0);
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (machine == null || !(viewer instanceof ServerPlayer player) || !stillValid(viewer)) return;
        if (!status.equals(Component.empty()) && viewer.tickCount % 4 != 0) return;
        var current = machine.status();
        if (!current.equals(status)) {
            status = current;
            PacketDistributor.sendToPlayer(player, new FacilityStatus(containerId, current));
        }
    }
    @Override public boolean stillValid(Player player) {
        return machine == null || player == viewer && !machine.entity().isRemoved() && Container.stillValidBlockEntity(machine.entity(), player);
    }
    @Override public boolean clickMenuButton(Player player, int button) {
        return machine != null && player instanceof ServerPlayer server && player.containerMenu == this
                && stillValid(player) && player.mayBuild() && machine.press(server, button);
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        var stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var original = stack.copy();
        int n = kind.slots;
        int start = 0;
        int end = kind == Kind.BUILDER ? 2 : kind.outputPair() ? 1 : n;
        if (kind == Kind.WARP) {
            if (stack.is(passplease.advancedRocketry.item.ItemRegister.PLANET_CHIP.get())) start = 8;
            else if (stack.is(passplease.advancedRocketry.item.ItemRegister.DATA_UNIT.get())) { start = 5; end = 8; }
            else end = 5;
        }
        boolean moved = index < n ? moveItemStackTo(stack, n, n + 36, true)
                : n > 0 && moveItemStackTo(stack, start, end, false);
        if (!moved && index >= n) moved = index < n + 27 ? moveItemStackTo(stack, n + 27, n + 36, false)
                : moveItemStackTo(stack, n, n + 27, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
