package passplease.advancedRocketry.tile.cables;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.ResearchPort;
import static passplease.advancedRocketry.tile.Facility.text;

public final class TileWirelessTransciever extends BlockEntity implements Facility {
    static final int CAPACITY = 100;
    private final ItemStackHandler empty = new ItemStackHandler(0);
    private final int[] buffer = new int[Research.values().length];
    int network;
    boolean sending;
    private boolean enabled;

    public TileWirelessTransciever(BlockPos pos, BlockState state) {
        super(BlockRegister.WIRELESS_ENTITY.get(), pos, state);
    }
    @Override public ItemStackHandler items() { return empty; }
    boolean connected() { return network > 0 && enabled; }
    int points(Research type) { return buffer[type.ordinal()]; }
    void adjust(Research type, int delta) {
        if (delta == 0) return;
        buffer[type.ordinal()] += delta;
        setChanged();
    }

    public boolean link(TileWirelessTransciever other) {
        if (other == this || !(level instanceof ServerLevel world) || other.level != world || other.isRemoved()) return false;
        network = other.network = ResearchNetworks.get(world).join(network, other.network);
        setChanged();
        other.setChanged();
        return true;
    }
    public void unlink() { network = 0; setChanged(); }

    @Override public void tick(ServerLevel world) {
        if (!connected()) return;
        var groups = ResearchNetworks.get(world);
        groups.enqueue(this);
        var rear = worldPosition.relative(getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        if (!world.hasChunkAt(rear) || !(world.getBlockEntity(rear) instanceof ResearchPort port)) return;
        for (var type : Research.values()) {
            int stored = points(type);
            if (sending && stored < CAPACITY) adjust(type, port.take(type, CAPACITY - stored));
            else if (!sending && stored > 0) adjust(type, -port.put(type, stored));
        }
    }
    @Override public boolean press(ServerPlayer player, int button) {
        if (button == 0) sending = !sending;
        else if (button == 1) enabled = !enabled;
        else return false;
        setChanged();
        return true;
    }
    @Override public Component status() {
        int id = network > 0 && level instanceof ServerLevel world ? ResearchNetworks.get(world).resolve(network) : 0;
        var result = text("radio", id == 0 ? "—" : id, text(sending ? "send" : "receive"), text(enabled ? "on" : "off")).copy();
        for (var type : Research.values()) if (points(type) > 0)
            result.append("  ").append(text("research." + type.getId().getPath())).append(" " + points(type));
        return result;
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putInt("network", network);
        tag.putBoolean("sending", sending);
        tag.putBoolean("enabled", enabled);
        for (var type : Research.values()) tag.putInt(type.name(), points(type));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        network = Math.max(0, tag.getInt("network"));
        sending = tag.getBoolean("sending");
        enabled = tag.getBoolean("enabled");
        for (var type : Research.values()) buffer[type.ordinal()] = Math.clamp(tag.getInt(type.name()), 0, CAPACITY);
    }
}
