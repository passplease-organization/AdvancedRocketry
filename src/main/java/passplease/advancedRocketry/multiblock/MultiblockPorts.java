package passplease.advancedRocketry.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;

public final class MultiblockPorts {
    public static final ResourceLocation ITEM = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "item");
    public static final ResourceLocation ITEM_INPUT = ITEM.withPath("item_input");
    public static final ResourceLocation ITEM_OUTPUT = ITEM.withPath("item_output");
    public static final ResourceLocation ENERGY_OUTPUT = ITEM.withPath("energy_output");
    public static final ResourceLocation ENERGY_INPUT = ITEM.withPath("energy_input");

    public static final ResourceLocation FLUID_INPUT = ITEM.withPath("fluid_input");
    public static final ResourceLocation FLUID_INPUT_2 = ITEM.withPath("fluid_input_2");
    public static final ResourceLocation FLUID_OUTPUT = ITEM.withPath("fluid_output");

    public static final ResourceLocation FLUID_OUTPUT_2 = ITEM.withPath("fluid_output_2");

    private static final ResourceLocation[] OUTPUT_ROLES = java.util.stream.IntStream.range(0, MachineFluids.MAX_OUTPUTS)
            .mapToObj(i -> i == 0 ? FLUID_OUTPUT : ITEM.withPath("fluid_output_" + (i + 1)))
            .toArray(ResourceLocation[]::new);

    public static ResourceLocation outputRole(int index) { return OUTPUT_ROLES[index]; }

    private static int outputTank(ResourceLocation role, int inputs) {
        for (int i = 0; i < OUTPUT_ROLES.length; i++) {
            if (OUTPUT_ROLES[i].equals(role)) return inputs + i;
        }
        return -1;
    }

    private MultiblockPorts() {}

    public static void register(RegisterCapabilitiesEvent event) {
        Block[] blocks = BuiltInRegistries.BLOCK.stream().toArray(Block[]::new);
        event.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, entity, side) -> items(level, pos.immutable()), blocks);
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, entity, side) -> fluids(level, pos.immutable()), blocks);
        event.registerBlock(Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, entity, side) -> energy(level, pos.immutable()), blocks);
    }

    private static MultiBlockController resolve(Level level, BlockPos pos, boolean itemPort) {
        var controller = level.getCapability(MultiBlockRegister.CONTROLLER, pos, null);
        if (controller == null) return null;
        var role = MultiblockBindings.portRole(level, pos, controller);
        boolean matches = itemPort
                ? ITEM.equals(role) || ITEM_INPUT.equals(role) || ITEM_OUTPUT.equals(role)
                : ENERGY_INPUT.equals(role) || ENERGY_OUTPUT.equals(role);
        return matches ? controller : null;
    }

    public interface ItemViews {
        IItemHandler itemsForPort(ResourceLocation role);
    }

    private static IItemHandler items(Level level, BlockPos pos) {
        var controller = resolve(level, pos, true);
        if (controller == null || controller.getItemHandler() == null) return null;
        var role = MultiblockBindings.portRole(level, pos, controller);
        boolean insert = !ITEM_OUTPUT.equals(role);
        boolean extract = !ITEM_INPUT.equals(role);
        return new IItemHandler() {
            private IItemHandler handler() {
                if (resolve(level, pos, true) != controller
                        || !java.util.Objects.equals(role, MultiblockBindings.portRole(level, pos, controller))) return null;
                return controller instanceof ItemViews views ? views.itemsForPort(role) : controller.getItemHandler();
            }
            @Override public int getSlots() {
                var handler = handler();
                return handler == null ? 0 : handler.getSlots();
            }
            @Override public ItemStack getStackInSlot(int slot) {
                var handler = handler();
                return handler == null ? ItemStack.EMPTY : handler.getStackInSlot(slot);
            }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                var handler = handler();
                return !insert || handler == null ? stack : handler.insertItem(slot, stack, simulate);
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                var handler = handler();
                return !extract || handler == null ? ItemStack.EMPTY : handler.extractItem(slot, amount, simulate);
            }
            @Override public int getSlotLimit(int slot) {
                var handler = handler();
                return handler == null ? 0 : handler.getSlotLimit(slot);
            }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                var handler = handler();
                return insert && handler != null && handler.isItemValid(slot, stack);
            }
        };
    }

    // The first output keeps the original crystallizer role. Other outputs must drain by index.
    private static IFluidHandler fluids(Level level, BlockPos pos) {
        var controller = level.getCapability(MultiBlockRegister.CONTROLLER, pos, null);
        if (controller == null || controller.getFluidHandler() == null) return null;
        var role = MultiblockBindings.portRole(level, pos, controller);
        int inputs = controller.getFluidHandler() instanceof MachineFluids tanks ? tanks.inputCount() : 1;
        boolean input = FLUID_INPUT.equals(role) || FLUID_INPUT_2.equals(role);
        int index = FLUID_INPUT.equals(role) ? 0 : FLUID_INPUT_2.equals(role) ? 1
                : outputTank(role, inputs);
        if (index < 0 || index >= controller.getFluidHandler().getTanks() || (input && index >= inputs)) return null;
        if (index > 1 && !(controller.getFluidHandler() instanceof MachineFluids)) return null;
        return new IFluidHandler() {
            private IFluidHandler handler() {
                if (level.getCapability(MultiBlockRegister.CONTROLLER, pos, null) != controller
                        || !role.equals(MultiblockBindings.portRole(level, pos, controller))) return null;
                return controller.getFluidHandler();
            }
            @Override public int getTanks() { return handler() == null ? 0 : 1; }
            @Override public FluidStack getFluidInTank(int tank) {
                var h = handler();
                return h == null || tank != 0 ? FluidStack.EMPTY : h.getFluidInTank(index).copy();
            }
            @Override public int getTankCapacity(int tank) {
                var h = handler();
                return h == null || tank != 0 ? 0 : h.getTankCapacity(index);
            }
            @Override public boolean isFluidValid(int tank, FluidStack stack) {
                var h = handler();
                return input && tank == 0 && h != null && h.isFluidValid(index, stack);
            }
            @Override public int fill(FluidStack stack, FluidAction action) {
                var h = handler();
                if (!input || h == null) return 0;
                return h instanceof MachineFluids tanks ? tanks.fillInput(index, stack, action) : h.fill(stack, action);
            }
            @Override public FluidStack drain(int amount, FluidAction action) {
                var h = handler();
                if (input || h == null) return FluidStack.EMPTY;
                return h instanceof MachineFluids tanks ? tanks.drainOutput(index, amount, action) : h.drain(amount, action);
            }
            @Override public FluidStack drain(FluidStack stack, FluidAction action) {
                var h = handler();
                if (input || h == null) return FluidStack.EMPTY;
                return h instanceof MachineFluids tanks ? tanks.drainOutput(index, stack, action) : h.drain(stack, action);
            }
        };
    }

    private static IEnergyStorage energy(Level level, BlockPos pos) {
        var controller = resolve(level, pos, false);
        if (controller == null || controller.getEnergyHandler() == null) return null;
        var role = MultiblockBindings.portRole(level, pos, controller);
        return energyPort(ENERGY_OUTPUT.equals(role), () -> resolve(level, pos, false) == controller
                && role.equals(MultiblockBindings.portRole(level, pos, controller)) ? controller.getEnergyHandler() : null);
    }

    static IEnergyStorage energyPort(boolean output, java.util.function.Supplier<IEnergyStorage> current) {
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int amount, boolean simulate) {
                var handler = current.get();
                return output || amount <= 0 || handler == null ? 0 : handler.receiveEnergy(amount, simulate);
            }
            @Override public int extractEnergy(int amount, boolean simulate) {
                var handler = current.get();
                return !output || amount <= 0 || handler == null ? 0 : handler.extractEnergy(amount, simulate);
            }
            @Override public int getEnergyStored() {
                var handler = current.get();
                return handler == null ? 0 : handler.getEnergyStored();
            }
            @Override public int getMaxEnergyStored() {
                var handler = current.get();
                return handler == null ? 0 : handler.getMaxEnergyStored();
            }
            @Override public boolean canExtract() {
                var handler = current.get();
                return output && handler != null && handler.canExtract();
            }
            @Override public boolean canReceive() {
                var handler = current.get();
                return !output && handler != null && handler.canReceive();
            }
        };
    }
}
