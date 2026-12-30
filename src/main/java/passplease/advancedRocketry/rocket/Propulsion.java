package passplease.advancedRocketry.rocket;

import java.util.EnumMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import passplease.advancedRocketry.rocket.RocketStats.Fuel;

/** Dedicated engine fuel. Cargo tanks are never used as a source. */
public final class Propulsion implements IFluidHandler {
    private final EnumMap<Fuel, FluidTank> tanks = new EnumMap<>(Fuel.class);
    private final BooleanSupplier accessible;
    private final RocketStats stats;
    private final Fuel[] kinds;

    public Propulsion(RocketStats stats, BooleanSupplier accessible) {
        this.stats = stats;
        this.accessible = accessible;
        stats.supplies().forEach((kind, supply) -> {
            if (supply.capacity() > 0 && supply.baseRate() > 0) tanks.put(kind, new FluidTank(supply.capacity()));
        });
        kinds = tanks.keySet().toArray(Fuel[]::new);
    }

    public int getTanks() { return kinds.length; }
    public FluidStack getFluidInTank(int index) { return tanks.get(kinds[index]).getFluid().copy(); }
    public int getTankCapacity(int index) { return tanks.get(kinds[index]).getCapacity(); }
    public boolean isFluidValid(int index, FluidStack stack) {
        return !stack.isEmpty() && RocketFuels.rate(kinds[index], 1, stack.getFluid()) > 0;
    }

    public int fill(FluidStack stack, FluidAction action) {
        if (!accessible.getAsBoolean()) return 0;
        for (int i = 0; i < kinds.length; i++)
            if (isFluidValid(i, stack)) return tanks.get(kinds[i]).fill(stack, action);
        return 0;
    }

    public FluidStack drain(FluidStack stack, FluidAction action) {
        if (accessible.getAsBoolean()) for (var tank : tanks.values()) {
            var result = tank.drain(stack, action);
            if (!result.isEmpty()) return result;
        }
        return FluidStack.EMPTY;
    }

    public FluidStack drain(int amount, FluidAction action) {
        if (accessible.getAsBoolean()) for (var tank : tanks.values())
            if (!tank.isEmpty()) return tank.drain(amount, action);
        return FluidStack.EMPTY;
    }

    public int amount(Fuel kind) { return tanks.containsKey(kind) ? tanks.get(kind).getFluidAmount() : 0; }

    /** 多种推进剂都必须可用，仪表取最先耗尽的一路。 */
    public int remainingPercent() {
        int percent = tanks.isEmpty() ? 0 : 100;
        for (var tank : tanks.values())
            percent = Math.min(percent, (int)(100L * tank.getFluidAmount() / tank.getCapacity()));
        return percent;
    }

    /** Check both propellants before deducting either. */
    public boolean burn(int ticks, boolean execute) {
        if (ticks < 1) return false;
        for (var entry : stats.supplies().entrySet()) {
            int base = entry.getValue().baseRate();
            if (base == 0) continue;
            var tank = tanks.get(entry.getKey());
            if (tank == null || tank.isEmpty()) return false;
            int rate = RocketFuels.rate(entry.getKey(), base, tank.getFluid().getFluid());
            if (rate <= 0 || (long)rate * ticks > tank.getFluidAmount()) return false;
        }
        if (execute) tanks.forEach((kind, tank) -> {
            int base = stats.supplies().get(kind).baseRate();
            if (base > 0) tank.drain(ticks * RocketFuels.rate(kind, base, tank.getFluid().getFluid()), FluidAction.EXECUTE);
        });
        return true;
    }

    public void empty() { tanks.values().forEach(tank -> tank.setFluid(FluidStack.EMPTY)); }

    public CompoundTag save(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tanks.forEach((kind, tank) -> tag.put(kind.name(), tank.writeToNBT(registries, new CompoundTag())));
        return tag;
    }

    public void load(HolderLookup.Provider registries, CompoundTag tag) {
        tanks.forEach((kind, tank) -> tank.readFromNBT(registries, tag.getCompound(kind.name())));
    }
}
