package passplease.advancedRocketry.tile.multiblock.machine;

import passplease.advancedRocketry.multiblock.PortRequirements;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.multiblock.MachineFluids;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.block.BlockLathePart;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;

public abstract class ProcessingMachine extends BlockEntity implements MultiBlockController, MenuProvider, PortRequirements {
    public static final int ENERGY_CAPACITY = 100_000;
    protected ItemStack inputStack() { return inventory.getStackInSlot(INPUT_SLOT); }
    protected record Job(ItemStack[] results, int ticks, int energyPerTick, int[] costs,
                         FluidStack[] required, FluidStack[] produced) {
        protected Job(ItemStack result, int ticks, int energyPerTick, int[] costs,
                      FluidStack required, FluidStack... produced) {
            this(result.isEmpty() ? new ItemStack[0] : new ItemStack[]{result}, ticks, energyPerTick, costs,
                    new FluidStack[]{required}, produced);
        }
        protected Job(ItemStack result, int ticks, int energyPerTick) {
            this(result, ticks, energyPerTick, new int[] {1}, FluidStack.EMPTY);
        }
    }

    public abstract LatheMenu.Kind menuKind();
    public int environmentStatus() { return 0; }
    protected final MachineFluids fluids;
    @Override public net.neoforged.neoforge.fluids.capability.IFluidHandler getFluidHandler() { return fluids; }
    protected abstract Job findJob(ServerLevel level);
    protected abstract net.minecraft.sounds.SoundEvent runningSound();
    protected void onRunningTick(ServerLevel level) {}
    private static final int INPUT_SLOT = 0;
    private final int outputSlot;
    private final ItemStackHandler inventory;
    private final EnergyStorage energy = new EnergyStorage(ENERGY_CAPACITY) {
        @Override public int receiveEnergy(int amount, boolean simulate) {
            int received = super.receiveEnergy(amount, simulate);
            if (!simulate && received > 0) setChanged();
            return received;
        }
    };
    private final IItemHandler automation = new IItemHandler() {
        @Override public int getSlots() { return inventory.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(slot).copy(); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot >= 0 && slot < outputSlot ? inventory.insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= outputSlot && slot < inventory.getSlots() ? inventory.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= 0 && slot < outputSlot && inventory.isItemValid(slot, stack);
        }
    };
    private final IEnergyStorage energyInput = new IEnergyStorage() {
        @Override public int receiveEnergy(int amount, boolean simulate) {
            return energy.receiveEnergy(amount, simulate);
        }
        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return energy.getEnergyStored(); }
        @Override public int getMaxEnergyStored() { return energy.getMaxEnergyStored(); }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return energy.canReceive(); }
    };
    private final List<StructureListener> listeners = new ArrayList<>();
    private List<BlockPos> positions = List.of();
    private Layout boundLayout;
    private boolean assembled;
    private boolean enabled = true;
    private boolean processing;
    private final ItemStack[] pending;
    private final ItemStack[] consumed;
    private int remainingTicks;
    private int totalTicks;
    private double timeMultiplier = 1;
    public double timeMultiplier() { return timeMultiplier; }
    private int energyPerTick;
    private int soundCooldown;
    private boolean renderRunning;
    private boolean renderHasWork;
    private int renderRemaining;
    private int renderTotal;
    private long renderSampleTime;

    protected ProcessingMachine(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        this(type, pos, state, 1, -1);
    }

    protected ProcessingMachine(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                                BlockPos pos, BlockState state, int inputs, int fluidOutputs) {
        this(type, pos, state, inputs, inputs == 0 ? 0 : 1, 1, fluidOutputs);
    }

    protected ProcessingMachine(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                                BlockPos pos, BlockState state, int inputs, int outputs, int fluidInputs, int fluidOutputs) {
        super(type, pos, state);
        pending = new ItemStack[outputs];
        java.util.Arrays.fill(pending, ItemStack.EMPTY);
        if (inputs < 0) throw new IllegalArgumentException("Negative input count");
        consumed = new ItemStack[inputs];
        java.util.Arrays.fill(consumed, ItemStack.EMPTY);
        outputSlot = outputs == 0 ? -1 : inputs;
        inventory = new ItemStackHandler(inputs + outputs) {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return slot >= outputSlot || acceptsInput(slot, stack);
            }
            @Override public int getSlotLimit(int slot) {
                return slot >= outputSlot ? super.getSlotLimit(slot) : inputLimit(slot);
            }
            @Override protected void onContentsChanged(int slot) { setChanged(); }
        };
        // -1 disables fluid storage. Zero selects an input-only tank.
        fluids = fluidOutputs >= 0 ? new MachineFluids(this::setChanged, fluidInputs, fluidOutputs) : null;
    }

    protected boolean acceptsInput(int slot, ItemStack stack) { return true; }
    protected int inputLimit(int slot) { return 64; }

    protected List<BlockPos> members() { return positions; }

    public boolean stillValid(Player player) {
        return constructed() && !isRemoved() && Container.stillValidBlockEntity(this, player);
    }

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return stillValid(player) ? new LatheMenu(id, playerInventory, this) : null;
    }

    public boolean isEnabled() { return enabled; }

    public void toggleEnabled() {
        enabled = !enabled;
        setChanged();
    }

    public int getProgress() {
        if (!processing) return 0;
        if (remainingTicks == 0) return 1000;
        return (int) (1000L * (totalTicks - remainingTicks) / totalTicks);
    }

    @Override public BlockEntity getControllerBE() { return this; }
    @Override public boolean constructed() { return boundLayout != null; }
    @Override public IItemHandler getItemHandler() { return outputSlot < 0 ? null : automation; }
    public ItemStackHandler getMenuInventory() { return inventory; }
    @Override public IEnergyStorage getEnergyHandler() { return energyInput; }
    @Override public void addStructListener(StructureListener listener) { listeners.add(listener); }
    @Override @OnlyIn(Dist.CLIENT)
    public BlockEntityRenderer<?> getRenderer() {
        return Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(this);
    }

    protected ItemStack workInput() { return consumed.length == 0 ? ItemStack.EMPTY : consumed[0]; }
    protected ItemStack workOutput() { return pending.length == 0 ? ItemStack.EMPTY : pending[0]; }
    public int renderDuration() { return renderTotal; }

    public boolean isRenderingRunning() { return renderRunning; }
    public boolean hasVisibleWork() { return renderHasWork; }

    public float getRenderProgress(float partialTick) {
        if (!renderHasWork || renderTotal <= 0) return 0;
        float elapsed = renderRunning && level != null
                ? Math.clamp(level.getGameTime() - renderSampleTime + partialTick, 0f, 4f) : 0;
        return Math.clamp((renderTotal - renderRemaining + elapsed) / renderTotal, 0f, 1f);
    }

    private void syncRenderState(ServerLevel level, boolean running) {
        boolean hasWork = processing;
        boolean changed = renderRunning != running || renderHasWork != hasWork
                || (!running || level.getGameTime() - renderSampleTime >= 4) && renderRemaining != remainingTicks;
        if (!changed) return;
        renderRunning = running;
        renderHasWork = hasWork;
        renderRemaining = remainingTicks;
        renderTotal = totalTicks;
        renderSampleTime = level.getGameTime();
        BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("running", renderRunning);
        tag.putBoolean("work", processing);
        tag.putInt("remaining", remainingTicks);
        tag.putInt("total", totalTicks);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        renderRunning = tag.getBoolean("running");
        renderHasWork = tag.getBoolean("work");
        renderRemaining = tag.getInt("remaining");
        renderTotal = tag.getInt("total");
        renderSampleTime = level == null ? 0 : level.getGameTime();
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public Layout boundLayout() { return boundLayout; }

    protected int minimumEnergyInputs() { return 1; }

    @Override public List<ResourceLocation> requiredPorts() {
        var ports = new ArrayList<ResourceLocation>();
        for (int i = 0; i < minimumEnergyInputs(); i++) ports.add(MultiblockPorts.ENERGY_INPUT);
        if (consumed.length > 0) ports.add(MultiblockPorts.ITEM_INPUT);
        if (pending.length > 0) ports.add(MultiblockPorts.ITEM_OUTPUT);
        if (fluids != null) {
            ports.add(MultiblockPorts.FLUID_INPUT);
            if (fluids.inputCount() > 1) ports.add(MultiblockPorts.FLUID_INPUT_2);
            for (int i = 0; i < fluids.outputCount(); i++) ports.add(MultiblockPorts.outputRole(i));
        }
        return ports;
    }

    @Override public Validation validate(ServerLevel level, Layout layout) {
        return hasRequiredPorts(layout) ? Validation.VALID : Validation.INVALID;
    }

    protected boolean hideMember(BlockPos pos) { return true; }

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        List<BlockPos> members = new ArrayList<>();
        members.add(worldPosition);
        for (var member : layout.members()) members.add(member.pos());
        positions = List.copyOf(members);
        timeMultiplier = 1;
        for (var member : layout.members()) {
            if (level.getBlockState(member.pos()).getBlock() instanceof passplease.advancedRocketry.api.ITimeModifier modifier) {
                float factor = modifier.getTimeMult();
                if (Float.isFinite(factor) && factor > 0) timeMultiplier *= factor;
            }
        }
        boundLayout = layout;
        assembled = true;
        for (BlockPos member : positions) {
            if (hideMember(member)) BlockLathePart.updateVisibility(level, member, true);
        }
        setChanged();
    }

    @Override public void suspendBindings(ServerLevel level) {
        if (boundLayout != null) {
            positions.stream().filter(this::hideMember).forEach(member -> BlockLathePart.updateVisibility(level, member, false));
        } else {
            BlockLathePart.updateVisibility(level, worldPosition, false);
        }
        boundLayout = null;
        timeMultiplier = 1;
        MultiBlockController.super.suspendBindings(level);
    }

    @Override public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
        suspendBindings(level);
        assembled = false;
        for (BlockPos member : positions) {
            if (!level.hasChunkAt(member)) continue;
            BlockState memberState = level.getBlockState(member);
            for (var listener : List.copyOf(listeners)) listener.accept(level, member, memberState);
        }
        listeners.clear();
        positions = List.of();
        setChanged();
    }

    @Override public void byChanged(ServerLevel level, BlockPos pos, BlockState previous, BlockState current) {
        if (assembled && MultiBlockController.construct(level, this) == Validation.INVALID) onDeconstruct(level, pos, current);
    }

    @Override public void onChunkUnloaded() {
        if (level instanceof ServerLevel server) suspendBindings(server);
        super.onChunkUnloaded();
    }

    public void tick(ServerLevel level) {
        boolean running = process(level);
        if (running) onRunningTick(level);
        syncRenderState(level, running);
        if (!running) {
            soundCooldown = 0;
        } else if (soundCooldown-- == 0) {
            level.playSound(null, worldPosition, runningSound(), SoundSource.BLOCKS, 1f, 1f);
            soundCooldown = 29;
        }
    }

    private boolean canConsume(int slot, int amount) {
        return amount == 0 || (amount > 0 && slot < outputSlot
                && inventory.extractItem(slot, amount, true).getCount() == amount);
    }

    private boolean process(ServerLevel level) {
        if (!assembled) {
            if (getBlockState().getValue(BlockLathePart.HIDDEN)) {
                BlockLathePart.updateVisibility(level, worldPosition, false);
            }
            return false;
        }
        Validation validation = MultiBlockController.construct(level, this);
        if (validation == Validation.INVALID) onDeconstruct(level, worldPosition, getBlockState());
        if (validation != Validation.VALID || !enabled || environmentStatus() != 0) return false;

        if (!processing && !startJob(findJob(level))) return false;
        return advanceJob();
    }

    // Validate every output and input before committing the batch.
    private boolean startJob(Job recipe) {
        if (recipe == null) return false;
        var results = recipe.results();
        if (results.length > pending.length) return false;
        for (int i = 0; i < results.length; i++) {
            if (!inventory.insertItem(outputSlot + i, results[i], true).isEmpty()) return false;
        }
        if (energy.extractEnergy(recipe.energyPerTick(), true) != recipe.energyPerTick()) return false;
        int[] costs = recipe.costs();
        if (costs.length != consumed.length) return false;
        for (int slot = 0; slot < costs.length; slot++) {
            if (!canConsume(slot, costs[slot])) return false;
        }
        if (fluids != null && !fluids.begin(recipe.required(), recipe.produced())) return false;
        for (int slot = 0; slot < costs.length; slot++) {
            consumed[slot] = costs[slot] == 0 ? ItemStack.EMPTY : inventory.extractItem(slot, costs[slot], false);
        }
        System.arraycopy(results, 0, pending, 0, results.length);
        processing = true;
        totalTicks = (int) Math.clamp(Math.round(recipe.ticks() * timeMultiplier), 1L, Integer.MAX_VALUE);
        remainingTicks = totalTicks;
        energyPerTick = recipe.energyPerTick();
        return true;
    }

    private boolean advanceJob() {
        boolean running = remainingTicks > 0 && energy.extractEnergy(energyPerTick, true) == energyPerTick;
        if (running) {
            energy.extractEnergy(energyPerTick, false);
            remainingTicks--;
            setChanged();
        }
        if (remainingTicks == 0) {
            boolean fluidsDone = fluids == null || fluids.finish();
            java.util.Arrays.fill(consumed, ItemStack.EMPTY);
            processing = !fluidsDone;
            for (int i = 0; i < pending.length; i++) {
                if (pending[i].isEmpty()) continue;
                pending[i] = inventory.insertItem(outputSlot + i, pending[i], false);
                processing |= !pending[i].isEmpty();
            }
            setChanged();
        }
        return running;
    }

    public void breakController(ServerLevel level) {
        onDeconstruct(level, worldPosition, getBlockState());
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.extractItem(slot, Integer.MAX_VALUE, false);
            if (!stack.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
        }
        if (remainingTicks == 0) {
            for (var stack : pending) {
                if (!stack.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
            }
        } else {
            for (var stack : consumed) {
                if (!stack.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
            }
        }
        java.util.Arrays.fill(consumed, ItemStack.EMPTY);
        java.util.Arrays.fill(pending, ItemStack.EMPTY);
    }

    // Preserve the saved input keys used by existing single- and dual-input machines.
    private static String consumedKey(int slot) {
        return switch (slot) {
            case 0 -> "in_progress_input";
            case 1 -> "second_input";
            default -> "in_progress_input_" + slot;
        };
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (fluids != null) fluids.save(tag, registries);
        for (int slot = 0; slot < consumed.length; slot++) {
            if (!consumed[slot].isEmpty()) tag.put(consumedKey(slot), consumed[slot].save(registries));
        }
        tag.putBoolean("processing", processing);
        tag.putBoolean("assembled", assembled);
        tag.putBoolean("enabled", enabled);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.put("energy", energy.serializeNBT(registries));
        for (int i = 0; i < pending.length; i++) {
            if (!pending[i].isEmpty()) tag.put(i == 0 ? "pending" : "pending_" + i, pending[i].save(registries));
        }
        tag.putInt("remaining_ticks", remainingTicks);
        tag.putInt("total_ticks", totalTicks);
        tag.putInt("energy_per_tick", energyPerTick);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (fluids != null) fluids.load(tag, registries);
        for (int slot = 0; slot < consumed.length; slot++) {
            consumed[slot] = ItemStack.parseOptional(registries, tag.getCompound(consumedKey(slot)));
        }
        assembled = tag.getBoolean("assembled");
        enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        if (tag.contains("inventory")) {
            var saved = tag.getCompound("inventory");
            int oldSize = saved.getInt("Size");
            // Adding input slots shifts only the outputs. Keep old jobs and consumed slots intact.
            if ((menuKind() == LatheMenu.Kind.PRECISION_ASSEMBLER && oldSize == 4)
                    || (menuKind() == LatheMenu.Kind.CHEMICAL_REACTOR && oldSize == 3)) {
                var old = new ItemStackHandler(oldSize);
                old.deserializeNBT(registries, saved);
                int inputs = oldSize - pending.length;
                for (int i = 0; i < inventory.getSlots(); i++) inventory.setStackInSlot(i, ItemStack.EMPTY);
                for (int i = 0; i < oldSize; i++)
                    inventory.setStackInSlot(i < inputs ? i : outputSlot + i - inputs, old.getStackInSlot(i));
            } else inventory.deserializeNBT(registries, saved);
        }
        energy.deserializeNBT(registries, net.minecraft.nbt.IntTag.valueOf(Math.clamp(tag.getInt("energy"), 0, ENERGY_CAPACITY)));
        for (int i = 0; i < pending.length; i++) {
            pending[i] = ItemStack.parseOptional(registries, tag.getCompound(i == 0 ? "pending" : "pending_" + i));
        }
        processing = tag.contains("processing") ? tag.getBoolean("processing") : !workOutput().isEmpty();
        remainingTicks = Math.max(0, tag.getInt("remaining_ticks"));
        totalTicks = Math.max(remainingTicks, tag.getInt("total_ticks"));
        energyPerTick = Math.clamp(tag.getInt("energy_per_tick"), 1, ENERGY_CAPACITY);
    }
}
