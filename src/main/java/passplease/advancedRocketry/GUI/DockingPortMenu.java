package passplease.advancedRocketry.GUI;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import passplease.advancedRocketry.network.PacketMachine;
import passplease.advancedRocketry.tile.station.TileDockingPort;

/** 对接端口没有机器槽位；旧 MODULAR GUI 仍显示玩家背包及快捷栏。 */
public class DockingPortMenu extends AbstractContainerMenu {
    private final Player viewer;
    private final BlockPos machinePos;
    @Nullable private final TileDockingPort tile;
    private String myId;
    private String targetId;
    private String lastMyId;
    private String lastTargetId;

    public DockingPortMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        this(id, inventory, data.readBlockPos(), data.readUtf(TileDockingPort.MAX_ID_LENGTH),
                data.readUtf(TileDockingPort.MAX_ID_LENGTH), null);
    }

    public DockingPortMenu(int id, Inventory inventory, TileDockingPort tile) {
        this(id, inventory, tile.getBlockPos(), tile.getMyId(), tile.getTargetId(), tile);
    }

    private DockingPortMenu(int id, Inventory inventory, BlockPos pos, String myId, String targetId,
                            @Nullable TileDockingPort tile) {
        super(GUIRegister.DOCKING_PORT.get(), id);
        viewer = inventory.player;
        machinePos = pos.immutable();
        this.tile = tile;
        this.myId = myId;
        this.targetId = targetId;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 142));
    }

    public BlockPos getMachinePos() { return machinePos; }
    public ResourceKey<Level> getMachineDimension() { return viewer.level().dimension(); }
    public String getMyId() { return myId; }
    public String getTargetId() { return targetId; }
    public boolean isFor(TileDockingPort candidate) { return tile == candidate; }

    public void setSyncedId(byte id, String value) {
        if (value.length() > TileDockingPort.MAX_ID_LENGTH) throw new IllegalArgumentException("Docking id too long");
        if (id == 0) myId = value; else if (id == 1) targetId = value;
    }

    @Override
    public boolean stillValid(Player player) {
        return tile == null || tile.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!(index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false))) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public void sendAllDataToRemote() {
        super.sendAllDataToRemote();
        syncIds(true);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        syncIds(false);
    }

    private void syncIds(boolean force) {
        if (!(viewer instanceof ServerPlayer player) || tile == null || !tile.stillValid(player)) return;
        myId = tile.getMyId();
        targetId = tile.getTargetId();
        if (force || !myId.equals(lastMyId)) {
            lastMyId = myId;
            PacketDistributor.sendToPlayer(player, new PacketMachine(tile, (byte) 0));
        }
        if (force || !targetId.equals(lastTargetId)) {
            lastTargetId = targetId;
            PacketDistributor.sendToPlayer(player, new PacketMachine(tile, (byte) 1));
        }
    }
}
