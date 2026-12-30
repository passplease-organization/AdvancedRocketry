package passplease.advancedRocketry.tile;

import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import passplease.advancedRocketry.GUI.SolarGeneratorMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockSolarGenerator;
import passplease.advancedRocketry.dimension.DimensionManager;

/** 单方块发电机；内部产生能量，对外只输出现代 FE。 */
public class TileSolarPanel extends BlockEntity implements MenuProvider {
    public static final int CAPACITY = 10000;
    public enum Status { NO_SUNLIGHT, GENERATING, BUFFER_FULL, DISABLED, PENDING_INSOLATION }
    private Status status = Status.NO_SUNLIGHT;
    private int lastGenerated;
    private final GeneratorStorage energy = new GeneratorStorage();

    private final class GeneratorStorage extends EnergyStorage {
        GeneratorStorage() { super(CAPACITY, 0, CAPACITY); }
        @Override public int extractEnergy(int amount, boolean simulate) {
            int extracted = super.extractEnergy(amount, simulate);
            if (!simulate && extracted > 0) setChanged();
            return extracted;
        }
        void generate(int amount) {
            int added = Math.clamp(amount, 0, capacity - energy);
            if (added > 0) { energy += added; setChanged(); }
        }
        void restore(int amount) { energy = Math.clamp(amount, 0, capacity); }
    }

    public TileSolarPanel(BlockPos pos, BlockState state) { super(BlockRegister.SOLAR_GENERATOR_ENTITY.get(), pos, state); }
    public IEnergyStorage getEnergyStorage() { return energy; }
    public int getEnergyStored() { return energy.getEnergyStored(); }
    public int getLastGenerated() { return lastGenerated; }
    public Status getStatus() { return status; }
    public boolean stillValid(Player player) { return !isRemoved() && Container.stillValidBlockEntity(this, player); }
    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new SolarGeneratorMenu(id, inventory, this); }

    protected OptionalDouble getInsolationMultiplier() {
        return level instanceof ServerLevel server
                ? OptionalDouble.of(DimensionManager.getInsolationMultiplier(server, worldPosition))
                : OptionalDouble.empty();
    }

    public boolean canGeneratePower() {
        return level instanceof ServerLevel server
                && DimensionManager.canReceiveSunlight(server, worldPosition, Direction.UP);
    }

    public static int generationRate(double insolation, int multiplier) {
        double result = 1.0005d * 2d * multiplier * insolation;
        return Double.isNaN(result) ? 0 : (int) Math.clamp(result, 0.0, CAPACITY);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TileSolarPanel tile) {
        if (!level.isClientSide && !tile.isRemoved()) tile.tickGenerator();
    }

    private void tickGenerator() {
        lastGenerated = 0;
        if (!canGeneratePower()) status = Status.NO_SUNLIGHT;
        else {
            OptionalDouble insolation = getInsolationMultiplier();
            if (insolation.isEmpty()) status = Status.PENDING_INSOLATION;
            else {
                int rate = generationRate(insolation.getAsDouble(), ARConfiguration.getCurrentConfig().solarGeneratorMult);
                if (rate == 0) status = Status.DISABLED;
                else if (CAPACITY - getEnergyStored() < rate) status = Status.BUFFER_FULL;
                else { energy.generate(rate); lastGenerated = rate; status = Status.GENERATING; }
            }
        }
        BlockState current = level.getBlockState(worldPosition);
        if (current.is(BlockRegister.SOLAR_GENERATOR.get()) && current.getValue(BlockSolarGenerator.STATE) != (lastGenerated > 0))
            level.setBlock(worldPosition, current.setValue(BlockSolarGenerator.STATE, lastGenerated > 0), Block.UPDATE_CLIENTS);
        transmitPower(); // 夜间仍可输出已经存储的能量。
    }

    private void transmitPower() {
        for (Direction direction : Direction.values()) {
            if (getEnergyStored() == 0) break;
            BlockPos targetPos = worldPosition.relative(direction);
            if (level.isOutsideBuildHeight(targetPos) || !level.hasChunkAt(targetPos)) continue;
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, targetPos, direction.getOpposite());
            if (target == null || target == energy || !target.canReceive()) continue;
            int offered = energy.extractEnergy(getEnergyStored(), true);
            int requested = Math.clamp(target.receiveEnergy(offered, true), 0, offered);
            if (requested == 0) continue;
            // 先从自身预留，再提交给邻居；对方实际接收少于模拟值时退回差额。
            int reserved = energy.extractEnergy(requested, false);
            int accepted = Math.clamp(target.receiveEnergy(reserved, false), 0, reserved);
            energy.generate(reserved - accepted);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries); tag.putInt("energy", getEnergyStored());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries); energy.restore(tag.getInt("energy"));
        lastGenerated = 0; status = Status.NO_SUNLIGHT;
    }
}
