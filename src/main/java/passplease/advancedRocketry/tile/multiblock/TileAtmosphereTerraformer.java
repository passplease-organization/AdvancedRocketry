package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.resources.ResourceLocation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import passplease.advancedRocketry.client.VentEffects;
import net.minecraft.sounds.SoundSource;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MachineFluids;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;

public final class TileAtmosphereTerraformer extends PlanetMachine {
    private static final int POWER = 1000;
    private static final FluidStack[] NO_OUTPUT = {};
    private final MachineFluids tanks = new MachineFluids(this::setChanged, 2, 0);
    private int progress;
    private boolean decrease;
    public enum Status { OFF, DISABLED, PLANET, CHIP, LIMIT, POWER, FLUID, RUNNING }
    private Status status = Status.OFF;

    public TileAtmosphereTerraformer(BlockPos pos, BlockState state) {
        super(BlockRegister.TERRAFORMER_ENTITY.get(), pos, state, 1);
        tanks.filterInput(0, stack -> stack.getFluid() == FluidsRegister.fluidNitrogen);
        tanks.filterInput(1, stack -> stack.getFluid() == FluidsRegister.fluidOxygen);
    }

    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ENERGY_INPUT, MultiblockPorts.FLUID_INPUT, MultiblockPorts.FLUID_INPUT_2);
    }

    @Override protected boolean accepts(ItemStack stack) {
        return stack.is(ItemRegister.SATELLITE_CHIP.get()) && stack.has(ItemRegister.SATELLITE_ID.get());
    }
    @Override public MachineFluids getFluidHandler() { return tanks; }
    public Status status() { return status; }
    public boolean decreasing() { return decrease; }
    public void reverse() {
        decrease = !decrease;
        if (level instanceof ServerLevel server) syncModel(server);
        setChanged();
    }
    private int duration() {
        return Math.max(1, (int) (18000 * ARConfiguration.getCurrentConfig().terraformSpeed));
    }
    public int percent() { return (int) (100L * progress / duration()); }

    @Override public void toggleEnabled() {
        super.toggleEnabled();
        if (!isEnabled()) progress = 0;
        status = Status.OFF;
    }

    @Override protected boolean runMachine(ServerLevel level) {
        if (!isEnabled()) return false;
        status = work(level);
        if (status == Status.FLUID || status == Status.CHIP) {
            super.toggleEnabled();
            progress = 0;
        }
        return status == Status.RUNNING;
    }

    private Status work(ServerLevel level) {
        var config = ARConfiguration.getCurrentConfig();
        if (!config.enableTerraforming) return Status.DISABLED;
        var planet = DimensionManager.getPlanet(level).orElse(null);
        if (planet == null) return Status.PLANET;
        var satellite = ItemRegister.satelliteOn(planet, inputs.getStackInSlot(0));
        if (satellite == null || !BuiltinSatellites.BIOME_CHANGER.equals(satellite.getType())) return Status.CHIP;
        int pressure = planet.getAtmosphereDensity();
        if (decrease ? pressure <= 0 : pressure >= 1600) return Status.LIMIT;
        if (getEnergyHandler().extractEnergy(POWER, true) < POWER) return Status.POWER;
        int rate = config.terraformliquidRate;
        if (config.terraformRequiresFluid && rate > 0 && !tanks.begin(new FluidStack[]{
                new FluidStack(FluidsRegister.fluidNitrogen, rate),
                new FluidStack(FluidsRegister.fluidOxygen, rate)}, NO_OUTPUT)) return Status.FLUID;
        getEnergyHandler().extractEnergy(POWER, false);
        if (!isActive() || level.getGameTime() % 80 == 0)
            level.playSound(null, worldPosition, MultiBlockRegister.LARGE_MACHINE_SOUND.get(), SoundSource.BLOCKS, 1, 1);
        if (++progress >= duration()) {
            progress = 0;
            planet.setAtmosphereDensity(pressure + (decrease ? -1 : 1));
        }
        setChanged();
        return Status.RUNNING;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putBoolean("decrease", decrease);
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        decrease = tag.getBoolean("decrease");
    }

    @Override public void clientTick() {
        if (!isActive() || level == null || (!decrease && level.getGameTime() % 20 != 0)) return;
        var center = worldPosition.relative(structureFacing().getOpposite());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            level.addParticle((decrease ? VentEffects.INTAKE : VentEffects.EXHAUST).get(), center.getX() + .5 + side.getStepX() * 4.5,
                    center.getY() + (decrease ? 8 : 7), center.getZ() + .5 + side.getStepZ() * 4.5,
                    level.random.nextGaussian() / 40, decrease ? .15 : .02, level.random.nextGaussian() / 40);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tanks.save(tag, registries);
        tag.putInt("progress", progress);
        tag.putBoolean("decrease", decrease);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tanks.load(tag, registries);
        progress = Math.max(0, tag.getInt("progress"));
        decrease = tag.getBoolean("decrease");
    }
}
