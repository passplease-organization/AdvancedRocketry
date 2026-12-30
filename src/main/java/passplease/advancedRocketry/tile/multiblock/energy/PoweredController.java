package passplease.advancedRocketry.tile.multiblock.energy;

import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.multiblock.PortRequirements;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import passplease.advancedRocketry.client.MachineVisibility;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;

public abstract class PoweredController extends BlockEntity implements MultiBlockController, MenuProvider, PortRequirements {
    public static final int CAPACITY = 100_000;
    private final Buffer storage;
    private boolean enabled;

    private final class Buffer extends EnergyStorage {
        Buffer(int capacity) { super(capacity); }

        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (amount <= 0) return 0;
            int accepted = super.receiveEnergy(amount, simulate);
            if (accepted > 0 && !simulate) setChanged();
            return accepted;
        }

        void restore(int value) { energy = Math.clamp(value, 0, capacity); }

        @Override public int extractEnergy(int amount, boolean simulate) {
            if (amount <= 0) return 0;
            int extracted = super.extractEnergy(amount, simulate);
            if (!simulate && extracted > 0) setChanged();
            return extracted;
        }
    }

    protected PoweredController(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        this(type, pos, state, CAPACITY);
    }

    protected PoweredController(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity) {
        super(type, pos, state);
        storage = new Buffer(capacity);
    }

    @Override public IEnergyStorage getEnergyHandler() { return storage; }
    public boolean isEnabled() { return enabled; }
    public void toggleEnabled() {
        enabled = !enabled;
        setChanged();
    }
    protected boolean isEnergyFull() { return storage.getEnergyStored() == storage.getMaxEnergyStored(); }

    public boolean stillValid(Player player) {
        return constructed() && !isRemoved() && Container.stillValidBlockEntity(this, player);
    }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }


    private final List<StructureListener> listeners = new ArrayList<>();
    private Layout layout;
    private List<BlockPos> members = List.of();
    private long[] hidden = new long[0];
    private boolean active;

    protected boolean hideController() { return true; }
    protected abstract boolean hideMember(BlockPos pos);
    public boolean hasModel() { return hidden.length > 0; }
    public boolean isActive() { return active; }

    protected final void syncModel(ServerLevel level) {
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 2);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLongArray("hidden", hidden);
        tag.putBoolean("active", active);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                                       HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        active = tag.getBoolean("active");
        long[] next = tag.getLongArray("hidden");
        if (java.util.Arrays.equals(hidden, next)) return;
        if (level != null && level.isClientSide) MachineVisibility.update(this, hidden, next);
        hidden = next;
    }
    @Override public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) MachineVisibility.update(this, new long[0], hidden);
    }
    @Override public void setRemoved() {
        if (level != null && level.isClientSide) MachineVisibility.update(this, hidden, new long[0]);
        super.setRemoved();
    }

    private boolean assembled;
    protected final boolean assemblyRequested() { return assembled; }

    @Override public BlockEntity getControllerBE() { return this; }
    @Override public ResourceLocation getMultiType() {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock());
    }

    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ENERGY_INPUT);
    }

    @Override public Validation validate(ServerLevel level, Layout layout) {
        return hasRequiredPorts(layout) ? Validation.VALID : Validation.INVALID;
    }

    @Override public Layout boundLayout() { return layout; }
    @Override public boolean constructed() { return layout != null; }
    @Override public void addStructListener(StructureListener listener) { listeners.add(listener); }
    @Override @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    public net.minecraft.client.renderer.blockentity.BlockEntityRenderer<?> getRenderer() {
        return net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(this);
    }

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        this.layout = layout;
        members = layout.members().stream().map(member -> member.pos()).toList();
        hidden = java.util.stream.Stream.concat(hideController() ? java.util.stream.Stream.of(worldPosition) : java.util.stream.Stream.empty(), members.stream().filter(this::hideMember))
                .mapToLong(BlockPos::asLong).toArray();
        syncModel(level);
        assembled = true;
        setChanged();
    }
    @Override public void suspendBindings(ServerLevel level) {
        if (layout != null) {
            hidden = new long[0];
            active = false;
            syncModel(level);
        }
        layout = null;
        MultiBlockController.super.suspendBindings(level);
    }
    @Override public void onChunkUnloaded() {
        if (level instanceof ServerLevel server) suspendBindings(server);
        if (level != null && level.isClientSide) MachineVisibility.update(this, hidden, new long[0]);
        super.onChunkUnloaded();
    }
    @Override public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
        assembled = false;
        suspendBindings(level);
        for (var member : members) {
            if (!level.hasChunkAt(member)) continue;
            for (var listener : List.copyOf(listeners))
                listener.accept(level, member, level.getBlockState(member));
        }
        members = List.of();
        listeners.clear();
        setChanged();
    }
    @Override public void byChanged(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
        if (assembled && MultiBlockController.construct(level, this) == Validation.INVALID)
            onDeconstruct(level, pos, after);
    }

    protected abstract boolean runMachine(ServerLevel level);
    public void clientTick() {}
    public String incompleteMessage() { return "message.advancedrocketry.power_producer.incomplete"; }

    public final void tick(ServerLevel level) {
        if (!assembled) return;
        var result = MultiBlockController.construct(level, this);
        if (result == Validation.INVALID) onDeconstruct(level, worldPosition, getBlockState());
        if (result != Validation.VALID) return;
        boolean running = runMachine(level);
        if (active != running) {
            active = running;
            syncModel(level);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("assembled", assembled);
        tag.putBoolean("enabled", enabled);
        tag.putInt("energy", storage.getEnergyStored());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        assembled = tag.getBoolean("assembled");
        enabled = tag.getBoolean("enabled");
        storage.restore(tag.getInt("energy"));
        active = false;
    }
}
