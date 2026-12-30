package passplease.advancedRocketry.tile;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.fluids.capability.wrappers.BucketPickupHandlerWrapper;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.block.BlockPump;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.network.PacketFluidParticle;

/** 无 GUI 的世界流体泵；世界搜索和候选坐标均为可重建的临时状态。 */
public class TilePump extends BlockEntity implements IFluidHandler {
    public static final int ENERGY_CAPACITY = 1000;
    public static final int TANK_CAPACITY = 16000;
    public static final int POWER_COST = 100;
    public static final int RANGE = 64;
    private static final int SEARCH_BUDGET = 256;
    private static final Direction[] SEARCH_DIRECTIONS = {Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH,Direction.UP};
    private final ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
    private final ArrayDeque<BlockPos> candidates = new ArrayDeque<>();
    private final Set<BlockPos> visited = new HashSet<>();
    private BlockPos searchOrigin;
    private Fluid searchFluid;
    private boolean loading;
    private boolean ticking;
    private final PumpEnergy energy = new PumpEnergy();
    private final FluidTank tank = new FluidTank(TANK_CAPACITY) {
        @Override protected void onContentsChanged() { if (!loading) setChanged(); }
    };
    private final class PumpEnergy extends EnergyStorage {
        PumpEnergy() { super(ENERGY_CAPACITY, ENERGY_CAPACITY, 0); }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            int accepted = super.receiveEnergy(amount, simulate);
            if (!simulate && accepted > 0 && !loading) setChanged();
            return accepted;
        }
        void consume() { energy -= POWER_COST; setChanged(); }
        void restore(int value) { energy = Math.clamp(value, 0, capacity); }
    }
    public TilePump(BlockPos pos, BlockState state) { super(BlockRegister.PUMP_ENTITY.get(), pos, state); }
    public IEnergyStorage getEnergyStorage() { return energy; }
    public FluidStack getStoredFluid() { return tank.getFluid().copy(); }
    @Override public int getTanks() { return 1; }
    @Override public FluidStack getFluidInTank(int index) { if (index != 0) throw new IndexOutOfBoundsException(index); return getStoredFluid(); }
    @Override public int getTankCapacity(int index) { if (index != 0) throw new IndexOutOfBoundsException(index); return TANK_CAPACITY; }
    @Override public boolean isFluidValid(int index, FluidStack stack) { if (index != 0) throw new IndexOutOfBoundsException(index); return false; }
    @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
    @Override public FluidStack drain(FluidStack resource, FluidAction action) { return tank.drain(resource, action); }
    @Override public FluidStack drain(int amount, FluidAction action) { return amount <= 0 ? FluidStack.EMPTY : tank.drain(amount, action); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TilePump pump) {
        if (level.isClientSide || pump.isRemoved() || pump.ticking) return;
        pump.ticking = true;
        try {
            boolean pumped = false;
            int interval = pump.energy.getEnergyStored() > ENERGY_CAPACITY / 2 ? 1 : 10;
            if (level.getGameTime() % interval == 0 && pump.energy.getEnergyStored() >= POWER_COST
                    && pump.tank.getSpace() >= 1000) pumped = pump.pumpOne();
            BlockState current = level.getBlockState(pos);
            if (current.is(BlockRegister.PUMP.get()) && current.getValue(BlockPump.STATE) != pumped)
                level.setBlock(pos, current.setValue(BlockPump.STATE, pumped), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            pump.outputFluid(); // 无能量时仍可排出内部已有液体。
        } finally { pump.ticking = false; }
    }

    private boolean available(BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos);
    }
    private void clearSearch() { frontier.clear(); candidates.clear(); visited.clear(); searchOrigin = null; searchFluid = null; }
    private boolean beginSearch() {
        clearSearch();
        BlockPos pos = worldPosition.below();
        while (available(pos) && level.getBlockState(pos).isAir()) pos = pos.below();
        if (!available(pos)) return false;
        var state = level.getFluidState(pos);
        if (state.isEmpty() || (!tank.isEmpty() && !tank.getFluid().getFluid().isSame(state.getType()))) return false;
        searchOrigin = pos.immutable(); searchFluid = state.getType();
        frontier.add(searchOrigin); visited.add(searchOrigin);
        return true;
    }
    private void advanceSearch() {
        for (int steps = 0; steps < SEARCH_BUDGET && !frontier.isEmpty(); steps++) {
            BlockPos pos = frontier.removeFirst();
            if (!available(pos)) continue;
            var fluid = level.getFluidState(pos);
            if (fluid.isEmpty() || !searchFluid.isSame(fluid.getType())) continue;
            if (sourceHandler(pos) != null) candidates.addFirst(pos);
            for (Direction direction : SEARCH_DIRECTIONS) {
                BlockPos next = pos.relative(direction);
                long dx = (long) next.getX() - searchOrigin.getX(), dz = (long) next.getZ() - searchOrigin.getZ();
                if (dx * dx + dz * dz <= RANGE * RANGE && available(next) && visited.add(next)) frontier.addLast(next);
            }
        }
        if (frontier.isEmpty()) visited.clear();
    }
    private IFluidHandler sourceHandler(BlockPos pos) {
        if (!available(pos) || level.getFluidState(pos).isEmpty()) return null;
        BlockState state = level.getBlockState(pos);
        // BucketPickup 是排液行为接口，不以具体方块类判断水/岩浆；流动液体只参与连通搜索。
        if (state.getFluidState().isSource() && state.getBlock() instanceof BucketPickup pickup)
            return new BucketPickupHandlerWrapper(null, pickup, level, pos);
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
    }
    private boolean pumpOne() {
        if (frontier.isEmpty() && candidates.isEmpty() && !beginSearch()) return false;
        if (!frontier.isEmpty()) advanceSearch();
        if (!frontier.isEmpty()) return false;
        for (int checked = 0; checked < SEARCH_BUDGET && !candidates.isEmpty(); checked++) {
            BlockPos pos = candidates.removeFirst();
            if (!available(pos)) continue;
            var fluid = level.getFluidState(pos);
            if (fluid.isEmpty() || !searchFluid.isSame(fluid.getType())) continue;
            IFluidHandler source = sourceHandler(pos);
            if (source == null) continue;
            FluidStack planned = source.drain(1000, FluidAction.SIMULATE);
            if (planned.isEmpty() || !searchFluid.isSame(planned.getFluid()) || planned.getAmount() > 1000
                    || tank.fill(planned, FluidAction.SIMULATE) != planned.getAmount()) continue;
            FluidStack actual = source.drain(planned, FluidAction.EXECUTE);
            if (actual.isEmpty()) continue;
            // 外部只能从本罐抽出，无法在回调中灌入；模拟后的空余空间不会减少。
            tank.fill(actual, FluidAction.EXECUTE);
            energy.consume();
            showExtraction(pos, actual);
            return true;
        }
        return false;
    }
    protected void showExtraction(BlockPos source, FluidStack fluid) {
        if (level instanceof ServerLevel server)
            PacketDistributor.sendToPlayersNear(server, null, worldPosition.getX()+.5, worldPosition.getY()+.5,
                    worldPosition.getZ()+.5, 128, new PacketFluidParticle(source, worldPosition, fluid.copy()));
    }
    private void outputFluid() {
        for (Direction direction : Direction.values()) {
            if (tank.isEmpty()) return;
            BlockPos pos = worldPosition.relative(direction);
            if (!available(pos)) continue;
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, direction.getOpposite());
            if (target == null || target == this) continue;
            FluidStack offered = tank.drain(1000, FluidAction.SIMULATE);
            int requested = Math.clamp(target.fill(offered, FluidAction.SIMULATE), 0, offered.getAmount());
            if (requested == 0) continue;
            FluidStack reserved = tank.drain(requested, FluidAction.EXECUTE);
            int accepted = Math.clamp(target.fill(reserved.copy(), FluidAction.EXECUTE), 0, reserved.getAmount());
            if (accepted < reserved.getAmount()) tank.fill(reserved.copyWithAmount(reserved.getAmount()-accepted), FluidAction.EXECUTE);
        }
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries); tag.putInt("energy", energy.getEnergyStored());
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries); loading = true;
        try {
            energy.restore(tag.getInt("energy")); tank.readFromNBT(registries, tag.getCompound("tank"));
        } finally { loading = false; }
        clearSearch();
    }
    @Override public void onChunkUnloaded() { clearSearch(); super.onChunkUnloaded(); }
    @Override public void setRemoved() { clearSearch(); super.setRemoved(); }
}
