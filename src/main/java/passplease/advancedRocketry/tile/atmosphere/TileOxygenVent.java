package passplease.advancedRocketry.tile.atmosphere;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.OxygenVentMenu;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.AtmosphereTraversal;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockOxygenVent;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.INetworkMachine;
import passplease.advancedRocketry.block.BlockRegister;

/**
 * 原 TileInventoriedRFConsumerTank 的库存/能源/流体改为现代存储组件。
 * 供氧使用新 AtmosphereHandler；航空学按完整包含规则递归接入相关结构。
 */
public class TileOxygenVent extends BlockEntity implements passplease.advancedRocketry.block.BaseBlockEntityHolder.NeighborListener, MenuProvider, AtmosphereHandler.ManagedSpreader, INetworkMachine {
    public static final int ENERGY_CAPACITY = 1000;
    public static final int TANK_CAPACITY = 2000;
    public static final byte PACKET_REDSTONE_ID = 2;
    public static final byte PACKET_TRACE_ID = 3;
    public enum RedstoneMode { ON, OFF, INVERTED }
    private RedstoneMode redstoneMode = RedstoneMode.ON;
    private boolean allowTrace;
    private boolean running;
    private int effectiveScrubbers;
    private long lastScrubberCharge = Long.MIN_VALUE;
    private boolean loading;
    private boolean transferring;
    private boolean traceRefreshRequested;
    private int traceRadius;
    private final java.util.Set<AtmospherePosition> tracePositions = new java.util.LinkedHashSet<>();

    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && isOxygenContainer(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            if (!loading) {
                setChanged();
                if (!transferring) transferContainerFluid();
            }
        }
    };
    private final VentEnergyStorage energy = new VentEnergyStorage();
    private final FluidTank tank = new FluidTank(TANK_CAPACITY, TileOxygenVent::isOxygen) {
        @Override
        protected void onContentsChanged() {
            if (!loading) {
                setChanged();
                if (!transferring) transferContainerFluid();
            }
        }
    };

    public TileOxygenVent(BlockPos pos, BlockState state) {
        super(BlockRegister.OXYGEN_VENT_ENTITY.get(), pos, state);
    }

    private final class VentEnergyStorage extends EnergyStorage {
        private VentEnergyStorage() { super(ENERGY_CAPACITY, ENERGY_CAPACITY, 0); }
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int received = super.receiveEnergy(amount, simulate);
            if (!simulate && received > 0 && !loading) setChanged();
            return received;
        }
        private void consume(int amount) {
            energy = Math.max(0, energy - amount);
            setChanged();
        }
        private void restore(int value) { energy = Math.clamp(value, 0, ENERGY_CAPACITY); }
    }

    public static boolean isOxygen(FluidStack stack) {
        return !stack.isEmpty() && FluidsRegister.fluidOxygen != null
                && stack.getFluid().isSame(FluidsRegister.fluidOxygen);
    }

    public static boolean isOxygenContainer(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).filter(TileOxygenVent::isOxygen).isPresent();
    }

    public IItemHandler getItemHandler() { return inventory; }
    public IEnergyStorage getEnergyStorage() { return energy; }
    public IFluidHandler getFluidHandler() { return tank; }
    public int getEnergyStored() { return energy.getEnergyStored(); }
    public int getOxygenAmount() { return tank.getFluidAmount(); }
    public RedstoneMode getRedstoneMode() { return redstoneMode; }
    public boolean isTraceAllowed() { return allowTrace; }

    public boolean stillValid(Player player) {
        return !isRemoved() && Container.stillValidBlockEntity(this, player);
    }

    /** 保留原 ON=高电平启用、OFF=忽略红石、INVERTED=低电平启用的语义。 */
    public boolean isTurnedOn() {
        if (redstoneMode == RedstoneMode.OFF) return true;
        if (level == null) return false;
        boolean powered = level.hasNeighborSignal(worldPosition);
        return redstoneMode == RedstoneMode.INVERTED ? !powered : powered;
    }

    @Override
    public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new OxygenVentMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putByte("redstoneState", (byte) redstoneMode.ordinal());
        tag.putBoolean("allowtrace", allowTrace);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loading = true;
        try {
            if (tag.contains("inventory", Tag.TAG_COMPOUND)) {
                CompoundTag data = tag.getCompound("inventory");
                if (data.getInt("Size") != 2) throw new IllegalArgumentException("Vent inventory requires two slots");
                inventory.deserializeNBT(registries, data);
            } else {
                inventory.setStackInSlot(0, ItemStack.EMPTY);
                inventory.setStackInSlot(1, ItemStack.EMPTY);
            }
            energy.restore(tag.getInt("energy"));
            if (tag.contains("tank", Tag.TAG_COMPOUND)) tank.readFromNBT(registries, tag.getCompound("tank"));
            else tank.setFluid(FluidStack.EMPTY);
            int mode = tag.getByte("redstoneState");
            redstoneMode = mode >= 0 && mode < RedstoneMode.values().length ? RedstoneMode.values()[mode] : RedstoneMode.ON;
            allowTrace = tag.getBoolean("allowtrace");
        } finally {
            loading = false;
        }
        // 不读取旧库存格式或恢复旧 isSealed；尚未判断的空间不能被当作已密封。
    }

    @Override
    public void writeDataToNetwork(ByteBuf out, byte id) {
        if (id == PACKET_REDSTONE_ID) out.writeByte(redstoneMode.ordinal());
        else if (id == PACKET_TRACE_ID) out.writeBoolean(allowTrace);
    }

    @Override
    public void readDataFromNetwork(ByteBuf in, byte id, CompoundTag tag) {
        if (id == PACKET_REDSTONE_ID) tag.putByte("state", in.readByte());
        else if (id == PACKET_TRACE_ID) tag.putBoolean("trace", in.readBoolean());
    }

    @Override
    public void useNetworkData(Player player, LogicalSide side, byte id, CompoundTag tag) {
        if (side != LogicalSide.SERVER || level == null || level.isClientSide || player.level() != level
                || !stillValid(player) || !(player.containerMenu instanceof OxygenVentMenu menu) || !menu.isFor(this)) return;
        if (id == PACKET_REDSTONE_ID && tag.contains("state", Tag.TAG_BYTE)) {
            int mode = tag.getByte("state");
            if (mode < 0 || mode >= RedstoneMode.values().length) return;
            redstoneMode = RedstoneMode.values()[mode];
        } else if (id == PACKET_TRACE_ID && tag.contains("trace", Tag.TAG_BYTE)) {
            allowTrace = tag.getBoolean("trace");
            tracePositions.clear();
            traceRadius = 0;
            traceRefreshRequested = allowTrace; // 下一次正常机器 tick 重算并观察，不在网络回调扫描。
        } else return;
        setChanged();
        menu.broadcastChanges(); // 能源、罐量与设置由 DataSlot 同步，不另同步 GUI 控件。
    }

    private void transferContainerFluid() {
        if (loading || transferring || level == null || level.isClientSide || isRemoved()) return;
        transferring = true;
        try {
            // 只处理当前输入堆栈，使用能力事件触发，不扫描世界、不增加机器运行 ticker。
            int attempts = Math.min(inventory.getStackInSlot(0).getCount(), 64);
            for (int i = 0; i < attempts; i++) {
                ItemStack input = inventory.getStackInSlot(0);
                if (input.isEmpty()) break;
                // 在副本罐中执行官方工具：先获得确切的流体和容器结果，再统一提交。
                FluidTank stagedTank = new FluidTank(TANK_CAPACITY, TileOxygenVent::isOxygen);
                stagedTank.setFluid(tank.getFluid().copy());
                FluidActionResult result = FluidUtil.tryEmptyContainer(input, stagedTank, TANK_CAPACITY, null, true);
                if (!result.isSuccess()) break;
                ItemStack output = inventory.getStackInSlot(1);
                ItemStack container = result.getResult();
                if (!canStoreContainer(output, container, inventory.getSlotLimit(1))) break;
                ItemStack nextInput = input.copy();
                nextInput.shrink(1);
                ItemStack nextOutput = output.copy();
                if (!container.isEmpty()) {
                    if (nextOutput.isEmpty()) nextOutput = container.copy();
                    else nextOutput.grow(container.getCount());
                }
                inventory.setStackInSlot(0, nextInput);
                inventory.setStackInSlot(1, nextOutput);
                tank.setFluid(stagedTank.getFluid().copy());
                setChanged();
            }
        } finally {
            transferring = false;
        }
    }

    private static boolean canStoreContainer(ItemStack output, ItemStack container, int limit) {
        if (container.isEmpty()) return true;
        if (output.isEmpty()) return container.getCount() <= Math.min(limit, container.getMaxStackSize());
        return ItemStack.isSameItemSameComponents(output, container)
                && output.getCount() + container.getCount() <= Math.min(limit, output.getMaxStackSize());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        transferContainerFluid();
        whenChunkLoaded();
    }

    @Override
    public void whenChunkLoaded() {
        if (level == null || level.isClientSide) return;
        refreshRegion(() -> AtmosphereHandler.createAtmosphere(this));
    }

    /** Handler 强制重算或复用同室结果时仍独立检查每台机器的资源，不重复扣费。 */
    @Override
    public void refreshRegion(Runnable publish) {
        if (level == null || level.isClientSide || isRemoved()) return;
        if (!canPerformFunction() || !isTurnedOn()) {
            notEnoughEnergyForFunction();
            return;
        }
        effectiveScrubbers = countScrubbers(false);
        if (getEnergyStored() < getPowerCost()) {
            notEnoughEnergyForFunction();
            return;
        }
        try {
            // 加载和强制调度只重建区域，资源消耗留给普通机器 tick。
            publish.run();
            int size = AtmosphereHandler.getAtmosphereSize(this);
            if (size == 0 || tank.getFluidAmount() < getOxygenCost(size)) {
                notEnoughEnergyForFunction();
                return;
            }
            setRunning(true);
        } catch (AtmosphereTraversal.SearchLimitException limit) {
            notEnoughEnergyForFunction();
        }
    }

    @Override
    public void whenChunkUnloaded() {
        if (level == null || level.isClientSide) return;
        AtmosphereHandler.unloadAtmosphere(this);
        clearTracking();
    }

    private void clearTracking() {
        forgetAtmosphereTracking();
        running = false;
        effectiveScrubbers = 0;
        lastScrubberCharge = Long.MIN_VALUE;
        tracePositions.clear();
        traceRadius = 0;
    }

    private int getPowerCost() {
        return (int) Math.max(0, (effectiveScrubbers * 10 + 1)
                * ARConfiguration.getCurrentConfig().oxygenVentPowerMultiplier);
    }

    private int getOxygenCost(int size) {
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(size * Math.max(0,
                Math.max(0.01 - effectiveScrubbers * 0.005, 0)
                        * ARConfiguration.getCurrentConfig().oxygenVentConsumptionMult)));
    }

    public boolean canPerformFunction() {
        return level != null && !level.isClientSide && !isRemoved()
                && ARConfiguration.getCurrentConfig().enableOxygen
                && getAtmosphere().atmosphere.supportsLevel(level);
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos,
                                  BlockState state, TileOxygenVent vent) {
        if (!vent.canPerformFunction() || !vent.isTurnedOn()) {
            vent.notEnoughEnergyForFunction();
            return;
        }
        vent.performFunction();
    }

    /** 未密闭时低频重试，普通密闭区域只响应变化。资源每刻维持。 */
    public void performFunction() {
        if (!canPerformFunction()) return;
        if (AtmosphereHandler.getAtmosphereSize(this) > 0) refreshScrubbers();
        int power = getPowerCost();
        if (getEnergyStored() < power || !isTurnedOn()) {
            notEnoughEnergyForFunction();
            return;
        }
        // 航空学适配器延迟安装；普通世界不能误用结构存储坐标。
        if (workingOnAeronautics() && AtmosphereHandler.AeronauticsLoaded
                && !AtmosphereTraversal.hasAeronauticsAdapter()) {
            notEnoughEnergyForFunction();
            return;
        }
        boolean dirty = AtmosphereHandler.takeDirty(this);
        boolean periodic = !AtmosphereHandler.hasSpreader(this) || workingOnAeronautics();
        if (dirty || traceRefreshRequested || shouldUpdateAtmosphereForMovement()
                || (periodic && isAtmosphereWorkTick(level.getGameTime()))) {
            traceRefreshRequested = false;
            try {
                if (AtmosphereHandler.hasSpreader(this)) AtmosphereHandler.updateAtmosphere(this);
                else AtmosphereHandler.createAtmosphere(this);
            } catch (AtmosphereTraversal.SearchLimitException limit) {
                forgetAtmosphereTracking();
                // 超限只代表密封未知；诊断位置不能成为有效大气区域。
                AtmosphereHandler.removeAtmosphere(this);
                setRunning(false);
                emitTrace();
                return;
            }
        }
        emitTrace();
        int size = AtmosphereHandler.getAtmosphereSize(this);
        if (size == 0) { AtmosphereHandler.removeAtmosphere(this); setRunning(false); return; }
        int required = getOxygenCost(size);
        if (tank.getFluidAmount() < required) {
            forgetAtmosphereTracking();
            // 撤销局部供氧区域，使位置查询回落到配置的外部环境。
            AtmosphereHandler.removeAtmosphere(this);
            setRunning(false);
            return;
        }
        if (required > 0) tank.drain(required, IFluidHandler.FluidAction.EXECUTE);
        energy.consume(power);
        setRunning(true);
    }

    private void refreshScrubbers() {
        if (ARConfiguration.getCurrentConfig().scrubberRequiresCartrige
                && level.getGameTime() % 200 != 0) return;
        if (lastScrubberCharge == level.getGameTime()) return;
        lastScrubberCharge = level.getGameTime();
        effectiveScrubbers = countScrubbers(true);
    }

    private int countScrubbers(boolean consumeCharge) {
        int count = 0;
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
            BlockPos adjacent = worldPosition.relative(direction);
            if (!level.hasChunkAt(adjacent)
                    || !level.getBlockState(adjacent).is(BlockRegister.CO2_SCRUBBER.get())) continue;
            BlockEntity entity = level.getBlockEntity(adjacent);
            if (entity instanceof TileCO2Scrubber scrubber
                    && (!ARConfiguration.getCurrentConfig().scrubberRequiresCartrige
                    || (consumeCharge ? scrubber.useCharge() : scrubber.hasCharge())))
                count++;
        }
        return count;
    }

    @Override public void onAdjacentBlockUpdated() {
        if (level == null || level.isClientSide || isRemoved()) return;
        effectiveScrubbers = countScrubbers(false);
        // 舱室墙壁变化由区域订阅入口通知，不能只依靠通风口六面的邻接更新。
    }

    public void notEnoughEnergyForFunction() {
        if (level == null || level.isClientSide) return;
        forgetAtmosphereTracking();
        AtmosphereHandler.removeAtmosphere(this);
        tracePositions.clear();
        traceRadius = 0;
        setRunning(false);
    }

    private void setRunning(boolean value) {
        running = value;
        if (level != null && !level.isClientSide && !isRemoved()) {
            BlockState state = getBlockState();
            if (state.hasProperty(BlockOxygenVent.STATE) && state.getValue(BlockOxygenVent.STATE) != value)
                level.setBlock(worldPosition, state.setValue(BlockOxygenVent.STATE, value), 2);
        }
    }

    @Override
    public boolean workingOnAeronautics() {
        return AtmosphereTraversal.isOnStructure(this);
    }

    @Override
    public BlockEntity getSource() { return this; }

    @Override
    public IAtmosphere.IAtmosphereHolder getAtmosphere() {
        return AtmosphereRegister.pressurizedAir();
    }

    @Override
    public int getMaxAtmospherePositions() {
        int radius = Math.max(1, ARConfiguration.getCurrentConfig().oxygenVentSize);
        // 沿用旧体积模式的球体积预算；以 double 计算，避免整数乘法溢出。
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(4.0 / 3.0 * Math.PI * radius * radius * radius));
    }

    @Override
    public AtmospherePosition getAtmosphereStart() {
        // 通风口本身是完整碰撞方块，从正面的出气格开始。
        return new AtmospherePosition(
                java.util.Objects.requireNonNull(level), worldPosition.relative(
                        getBlockState().getValue(BlockOxygenVent.FACING)));
    }

    public boolean isRunning() { return running; }

    @Override
    public void onChunkUnloaded() {
        whenChunkUnloaded();
        super.onChunkUnloaded();
    }
    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) {
            AtmosphereHandler.removeAtmosphere(this);
            clearTracking();
        }
        super.setRemoved();
    }

    @Override
    public java.util.ArrayList<AtmospherePosition> createAtmosphere() {
        return observeAtmosphere(() -> AtmosphereHandler.ManagedSpreader.super.createAtmosphere());
    }

    @Override
    public java.util.ArrayList<AtmospherePosition> updateAtmosphere(java.util.ArrayList<AtmospherePosition> previous) {
        return observeAtmosphere(() -> AtmosphereHandler.ManagedSpreader.super.updateAtmosphere(previous));
    }

    private java.util.ArrayList<AtmospherePosition> observeAtmosphere(
            java.util.function.Supplier<java.util.ArrayList<AtmospherePosition>> search) {
        tracePositions.clear();
        if (!allowTrace) return search.get();
        int traceBudget = getMaxAtmospherePositions();
        var result = AtmosphereTraversal.observeSearch(position -> {
            // 多结构内部可能重复搜索；诊断快照也遵守机器的总体积预算。
            if (tracePositions.size() < traceBudget) tracePositions.add(position);
        }, search);
        if (!result.isEmpty()) { tracePositions.clear(); traceRadius = 0; }
        return result;
    }

    private void emitTrace() {
        if (!allowTrace || tracePositions.isEmpty() || level.getGameTime() % 10 != 0) return;
        traceRadius = traceRadius >= 128 ? 0 : traceRadius + 1;
        if (traceRadius == 0 || level.getGameTime() % 20 != 0) return;
        net.minecraft.world.phys.Vec3 origin = worldPoint(new AtmospherePosition(level, worldPosition));
        for (var position : tracePositions) {
            var point = worldPoint(position);
            if ((int) point.distanceTo(origin) != traceRadius) continue;
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(
                    (net.minecraft.server.level.ServerLevel) position.level(), null,
                    point.x, point.y, point.z, 128,
                    new passplease.advancedRocketry.network.PacketAirParticle(point));
        }
    }

    private net.minecraft.world.phys.Vec3 worldPoint(AtmospherePosition position) {
        var point = net.minecraft.world.phys.Vec3.atCenterOf(position.pos());
        return AtmosphereHandler.AeronauticsLoaded
                ? passplease.advancedRocketry.atmosphere.SableAtmosphereAdapter.toWorldPosition(position.level(), point)
                : point;
    }
}
