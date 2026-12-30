package passplease.advancedRocketry.multiblock;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** External callers may only fill the input and drain the output. */
public final class MachineFluids implements IFluidHandler {
    public static final int MAX_OUTPUTS = 7;
    public static final int CAPACITY = 16000;
    private final FluidTank[] inputs;
    private final FluidTank[] outputs;
    private final FluidStack[] pending;

    public MachineFluids(Runnable changed) { this(changed, 1); }

    public MachineFluids(Runnable changed, int count) {
        this(changed, 1, count);
    }

    public MachineFluids(Runnable changed, int inputCount, int count) {
        if (inputCount < 1 || inputCount > 2 || count < 0 || count > MAX_OUTPUTS) throw new IllegalArgumentException("Invalid fluid output count");
        inputs = new FluidTank[inputCount];
        for (int i = 0; i < inputCount; i++) inputs[i] = tank(changed);
        outputs = new FluidTank[count];
        pending = new FluidStack[count];
        for (int i = 0; i < count; i++) {
            outputs[i] = tank(changed);
            pending[i] = FluidStack.EMPTY;
        }
    }

    private static FluidTank tank(Runnable changed) {
        return new FluidTank(CAPACITY) {
            @Override protected void onContentsChanged() { changed.run(); }
        };
    }

    public void filterInput(int index, java.util.function.Predicate<FluidStack> filter) {
        inputs[index].setValidator(filter);
    }

    public int inputCount() { return inputs.length; }
    public int outputCount() { return outputs.length; }
    @Override public int getTanks() { return outputs.length + inputs.length; }
    @Override public int getTankCapacity(int tank) { return CAPACITY; }
    @Override public FluidStack getFluidInTank(int tank) { return (tank < inputs.length ? inputs[tank] : outputs[tank - inputs.length]).getFluid().copy(); }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank >= 0 && tank < inputs.length && inputs[tank].isFluidValid(stack); }
    int fillInput(int tank, FluidStack stack, FluidAction action) {
        return inputs[tank].fill(stack, action);
    }

    @Override public int fill(FluidStack stack, FluidAction action) {
        for (var input : inputs) {
            if (!input.isEmpty() && FluidStack.isSameFluidSameComponents(stack, input.getFluid()))
                return input.fill(stack, action);
        }
        for (var input : inputs) if (input.isEmpty() && input.isFluidValid(stack)) return input.fill(stack, action);
        return 0;
    }
    @Override public FluidStack drain(int amount, FluidAction action) {
        for (var output : outputs) if (!output.isEmpty()) return output.drain(amount, action);
        return FluidStack.EMPTY;
    }

    @Override public FluidStack drain(FluidStack stack, FluidAction action) {
        for (var output : outputs) {
            var drained = output.drain(stack, action);
            if (!drained.isEmpty()) return drained;
        }
        return FluidStack.EMPTY;
    }

    FluidStack drainOutput(int tank, int amount, FluidAction action) {
        return outputs[tank - inputs.length].drain(amount, action);
    }

    FluidStack drainOutput(int tank, FluidStack stack, FluidAction action) {
        return outputs[tank - inputs.length].drain(stack, action);
    }

    public boolean begin(FluidStack required, FluidStack... produced) {
        return begin(new FluidStack[]{required}, produced);
    }

    public boolean canBegin(FluidStack[] required, FluidStack[] produced) {
        if (required.length != inputs.length || produced.length != outputs.length) return false;
        for (int i = 0; i < outputs.length; i++) {
            if (!pending[i].isEmpty()) return false;
            var stack = produced[i];
            if (!stack.isEmpty() && outputs[i].fill(stack, FluidAction.SIMULATE) != stack.getAmount()) return false;
        }
        // Validate every tank before committing either drain.
        for (int i = 0; i < inputs.length; i++) {
            var cost = required[i];
            if (!cost.isEmpty() && inputs[i].drain(cost, FluidAction.SIMULATE).getAmount() != cost.getAmount()) return false;
        }
        return true;
    }

    public boolean begin(FluidStack[] required, FluidStack[] produced) {
        if (!canBegin(required, produced)) return false;
        for (int i = 0; i < inputs.length; i++) {
            if (!required[i].isEmpty()) inputs[i].drain(required[i], FluidAction.EXECUTE);
        }
        for (int i = 0; i < outputs.length; i++) pending[i] = produced[i].copy();
        return true;
    }

    public boolean finish() {
        boolean complete = true;
        for (int i = 0; i < outputs.length; i++) {
            if (pending[i].isEmpty()) continue;
            pending[i].shrink(outputs[i].fill(pending[i], FluidAction.EXECUTE));
            complete &= pending[i].isEmpty();
        }
        return complete;
    }

    // Keep the original crystallizer keys for the first output.
    private static String suffix(int i) { return i == 0 ? "" : "_" + (i + 1); }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < inputs.length; i++)
            tag.put("fluid_input" + suffix(i), inputs[i].writeToNBT(registries, new CompoundTag()));
        for (int i = 0; i < outputs.length; i++) {
            tag.put("fluid_output" + suffix(i), outputs[i].writeToNBT(registries, new CompoundTag()));
            tag.put("fluid_pending" + suffix(i), pending[i].saveOptional(registries));
        }
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < inputs.length; i++)
            inputs[i].readFromNBT(registries, tag.getCompound("fluid_input" + suffix(i)));
        for (int i = 0; i < outputs.length; i++) {
            outputs[i].readFromNBT(registries, tag.getCompound("fluid_output" + suffix(i)));
            pending[i] = FluidStack.parseOptional(registries, tag.getCompound("fluid_pending" + suffix(i)));
        }
    }
}
