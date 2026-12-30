package passplease.advancedRocketry.tile.station;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.LogicalSide;
import passplease.advancedRocketry.GUI.DockingPortMenu;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.api.INetworkMachine;
import passplease.advancedRocketry.block.BlockRegister;

/** 原继承 TileEntity，IModularInventory/IGuiCallback 由 Menu/Screen 接替，无机器库存。 */
public class TileDockingPort extends BlockEntity implements MenuProvider, INetworkMachine {
    public static final int MAX_ID_LENGTH = 9;
    private String myIdStr = "";
    private String targetIdStr = "";

    public TileDockingPort(BlockPos pos, BlockState state) {
        super(BlockRegister.DOCKING_PORT_ENTITY.get(), pos, state);
    }

    public String getMyId() { return myIdStr; }
    public String getTargetId() { return targetIdStr; }

    public boolean stillValid(Player player) {
        return !isRemoved() && Container.stillValidBlockEntity(this, player);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new DockingPortMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("myId", myIdStr);
        tag.putString("targetId", targetIdStr);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        myIdStr = tag.getString("myId");
        targetIdStr = tag.getString("targetId");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) registerTileWithStation(level, worldPosition);
    }

    public void registerTileWithStation(Level level, BlockPos pos) {
        SpaceStation.at(level, pos).ifPresent(station -> station.registerDockingPort(pos, myIdStr));
    }

    public void unregisterTileWithStation(Level level, BlockPos pos) {
        SpaceStation.at(level, pos).ifPresent(station -> station.removeDockingPort(pos));
    }

    @Override
    public void writeDataToNetwork(ByteBuf out, byte id) {
        if (id == 0 || id == 1) {
            new FriendlyByteBuf(out).writeUtf(id == 0 ? myIdStr : targetIdStr, MAX_ID_LENGTH);
        }
    }

    @Override
    public void readDataFromNetwork(ByteBuf in, byte packetId, CompoundTag tag) {
        if (packetId == 0 || packetId == 1) {
            tag.putString("value", new FriendlyByteBuf(in).readUtf(MAX_ID_LENGTH));
        }
    }

    @Override
    public void useNetworkData(Player player, LogicalSide side, byte id, CompoundTag tag) {
        if ((id != 0 && id != 1) || !tag.contains("value", Tag.TAG_STRING)) return;
        String value = tag.getString("value");
        if (value.length() > MAX_ID_LENGTH) return;
        if (side == LogicalSide.CLIENT) {
            if (id == 0) myIdStr = value; else targetIdStr = value;
            if (player.containerMenu instanceof DockingPortMenu menu && menu.getMachinePos().equals(worldPosition)) {
                menu.setSyncedId(id, value);
            }
            return;
        }
        if (side != LogicalSide.SERVER || level == null || level.isClientSide || player.level() != level
                || !stillValid(player) || !(player.containerMenu instanceof DockingPortMenu menu)
                || !menu.isFor(this)) return;
        String previous = id == 0 ? myIdStr : targetIdStr;
        if (!previous.equals(value)) {
            if (id == 0) myIdStr = value; else targetIdStr = value;
            setChanged();
            if (id == 0) registerTileWithStation(level, worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        menu.broadcastChanges();
    }
}
