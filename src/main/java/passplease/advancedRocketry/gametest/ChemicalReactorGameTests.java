package passplease.advancedRocketry.gametest;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileChemicalReactor;

/** Server-side structure and processing tests for the chemical reactor. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class ChemicalReactorGameTests {
    // TileChemicalReactor has four item inputs followed by two outputs.
    private static final int FIRST_OUTPUT = 4;
    private static final int SECOND_OUTPUT = 5;
    private static final BlockPos CONTROLLER = new BlockPos(8, 4, 8);
    private static final BlockPos FLUID_IN_1 = new BlockPos(1, 0, -1);
    private static final BlockPos ITEM_IN = new BlockPos(0, 0, -1);
    private static final BlockPos FLUID_IN_2 = new BlockPos(-1, 0, -1);
    private static final BlockPos ENERGY_1 = new BlockPos(1, -1, 0);
    private static final BlockPos MOTOR = new BlockPos(0, -1, 0);
    private static final BlockPos ENERGY_2 = new BlockPos(-1, -1, 0);
    private static final BlockPos FLUID_OUT_1 = new BlockPos(1, -1, -1);
    private static final BlockPos ITEM_OUT = new BlockPos(0, -1, -1);
    private static final BlockPos FLUID_OUT_2 = new BlockPos(-1, -1, -1);

    private static BlockPos pos(Direction facing, BlockPos offset) {
        return GameTestSupport.local(CONTROLLER, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    private static TileChemicalReactor place(GameTestHelper helper, Direction facing, Map<BlockPos, Block> overrides) {
        helper.setBlock(CONTROLLER, BlockRegister.CHEMICAL_REACTOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        Map<BlockPos, Block> defaults = Map.of(
                FLUID_IN_1, BlockRegister.FLUID_INPUT_PORT.get(),
                ITEM_IN, BlockRegister.ITEM_INPUT_PORT.get(),
                FLUID_IN_2, BlockRegister.FLUID_INPUT_PORT.get(),
                ENERGY_1, BlockRegister.ENERGY_INPUT_PORT.get(),
                MOTOR, BlockRegister.MOTOR.get(),
                ENERGY_2, BlockRegister.ENERGY_INPUT_PORT.get(),
                FLUID_OUT_1, BlockRegister.FLUID_OUTPUT_PORT.get(),
                ITEM_OUT, BlockRegister.ITEM_OUTPUT_PORT.get(),
                FLUID_OUT_2, BlockRegister.FLUID_OUTPUT_PORT.get());
        for (var entry : defaults.entrySet()) {
            Block block = overrides.getOrDefault(entry.getKey(), entry.getValue());
            helper.setBlock(pos(facing, entry.getKey()), block);
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileChemicalReactor assembled(GameTestHelper helper, Direction facing) {
        TileChemicalReactor machine = place(helper, facing, Map.of());
        Validation result = MultiBlockController.construct(helper.getLevel(), machine);
        helper.assertTrue(result == Validation.VALID, "chemical reactor should assemble, got " + result);
        return machine;
    }

    private static TileChemicalReactor assembledByPlayer(GameTestHelper helper, Direction facing) {
        TileChemicalReactor machine = place(helper, facing, Map.of());
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "using the controller should assemble the reactor");
        helper.assertTrue(player.containerMenu instanceof LatheMenu,
                "assembled reactor should open LatheMenu, got " + player.containerMenu);
        return machine;
    }

    private static IFluidHandler port(GameTestHelper helper, Direction facing, BlockPos offset) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(pos(facing, offset)), null);
    }

    private static void fill(GameTestHelper helper, Direction facing, BlockPos offset, net.minecraft.world.level.material.Fluid fluid, int amount) {
        IFluidHandler handler = port(helper, facing, offset);
        helper.assertTrue(handler != null, "fluid port should expose handler at " + offset);
        int filled = handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == amount, "expected to fill " + amount + " mB at " + offset + ", got " + filled);
    }

    private static IEnergyStorage energyPort(GameTestHelper helper, Direction facing, BlockPos offset) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(facing, offset)), null);
    }

    private static void assertBound(GameTestHelper helper, Direction facing, BlockPos offset, TileChemicalReactor machine) {
        var bound = helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                helper.absolutePos(pos(facing, offset)), null);
        helper.assertTrue(bound == machine, "position should bind to controller: " + offset);
    }

    private static ItemStack spentCartridge() {
        ItemStack stack = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        stack.setDamageValue(32766);
        return stack;
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalStructuralRotationsBindNinePorts(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            TileChemicalReactor machine = place(helper, facing, Map.of());
            ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
            helper.useBlock(CONTROLLER, player);
            helper.assertTrue(machine.constructed(), "reactor should assemble facing " + facing);
            for (BlockPos offset : new BlockPos[]{FLUID_IN_1, ITEM_IN, FLUID_IN_2, ENERGY_1, MOTOR,
                    ENERGY_2, FLUID_OUT_1, ITEM_OUT, FLUID_OUT_2}) {
                assertBound(helper, facing, offset, machine);
            }
            fill(helper, facing, FLUID_IN_1, FluidsRegister.fluidOxygen, 10);
            fill(helper, facing, FLUID_IN_2, FluidsRegister.fluidHydrogen, 10);
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getFluid() == FluidsRegister.fluidOxygen
                            && machine.getFluidHandler().getFluidInTank(0).getAmount() == 10,
                    "first input tank should hold oxygen");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).getFluid() == FluidsRegister.fluidHydrogen
                            && machine.getFluidHandler().getFluidInTank(1).getAmount() == 10,
                    "second input tank should hold hydrogen");
            // Clear for the next facing in the same test structure.
            helper.setBlock(CONTROLLER, Blocks.AIR);
            for (BlockPos offset : new BlockPos[]{FLUID_IN_1, ITEM_IN, FLUID_IN_2, ENERGY_1, MOTOR,
                    ENERGY_2, FLUID_OUT_1, ITEM_OUT, FLUID_OUT_2}) {
                helper.setBlock(pos(facing, offset), Blocks.AIR);
            }
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 160)
    public static void chemicalFuelSynthesisOxygenFirst(GameTestHelper helper) {
        TileChemicalReactor machine = assembledByPlayer(helper, Direction.NORTH);
        IEnergyStorage port = energyPort(helper, Direction.NORTH, ENERGY_1);
        helper.assertTrue(port != null, "energy port should expose storage");
        GameTestSupport.charge(port, 5000);
        fill(helper, Direction.NORTH, FLUID_IN_1, FluidsRegister.fluidOxygen, 10);
        fill(helper, Direction.NORTH, FLUID_IN_2, FluidsRegister.fluidHydrogen, 10);
        runChemicalJob(helper, machine, 100, () -> {
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).isEmpty()
                    && machine.getFluidHandler().getFluidInTank(1).isEmpty(), "input tanks should be empty");
            FluidStack out0 = machine.getFluidHandler().getFluidInTank(2);
            FluidStack out1 = machine.getFluidHandler().getFluidInTank(3);
            helper.assertTrue(out0.getFluid() == FluidsRegister.fluidRocketFuel && out0.getAmount() == 20,
                    "first output should hold 20 mB rocket fuel, got " + out0);
            helper.assertTrue(out1.isEmpty(), "second output should be empty, got " + out1);
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 4000,
                    "should consume 1000 FE, remaining " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 160)
    public static void chemicalFuelSynthesisHydrogenFirst(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        fill(helper, Direction.NORTH, FLUID_IN_1, FluidsRegister.fluidHydrogen, 10);
        fill(helper, Direction.NORTH, FLUID_IN_2, FluidsRegister.fluidOxygen, 10);
        runChemicalJob(helper, machine, 100, () -> {
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).isEmpty()
                    && machine.getFluidHandler().getFluidInTank(1).isEmpty(), "input tanks should be empty");
            FluidStack out0 = machine.getFluidHandler().getFluidInTank(2);
            helper.assertTrue(out0.getFluid() == FluidsRegister.fluidRocketFuel && out0.getAmount() == 20,
                    "reversed input order should still produce 20 mB rocket fuel, got " + out0);
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 4000,
                    "should consume 1000 FE");
            helper.succeed();
        });
    }

    private static void runChemicalJob(GameTestHelper helper, TileChemicalReactor machine, int expectedTicks, Runnable done) {
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick < expectedTicks) return false;
            done.run();
            return true;
        });
        helper.runAfterDelay(expectedTicks + 20, () -> helper.fail("chemical job did not finish in time"));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalInsufficientFluidDoesNothing(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        fill(helper, Direction.NORTH, FLUID_IN_1, FluidsRegister.fluidOxygen, 10);
        fill(helper, Direction.NORTH, FLUID_IN_2, FluidsRegister.fluidHydrogen, 9);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 10
                            && machine.getFluidHandler().getFluidInTank(1).getAmount() == 9,
                    "insufficient input must not be consumed");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 5000,
                    "insufficient input must not consume energy");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(2).isEmpty()
                            && machine.getFluidHandler().getFluidInTank(3).isEmpty(),
                    "no product should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalFullFirstOutputTankBlocksJob(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        MachineGameTestSupport.setOutputTank(machine, 0, new FluidStack(FluidsRegister.fluidRocketFuel, 16000));
        fill(helper, Direction.NORTH, FLUID_IN_1, FluidsRegister.fluidOxygen, 10);
        fill(helper, Direction.NORTH, FLUID_IN_2, FluidsRegister.fluidHydrogen, 10);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 5000,
                    "blocked output must not consume energy");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 10
                            && machine.getFluidHandler().getFluidInTank(1).getAmount() == 10,
                    "blocked output must not consume fluids");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(3).isEmpty(),
                    "second output must remain empty");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 160)
    public static void chemicalBonemealProcessing(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        fill(helper, Direction.NORTH, FLUID_IN_2, FluidsRegister.fluidNitrogen, 10);
        IItemHandler input = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(pos(Direction.NORTH, ITEM_IN)), null);
        helper.assertTrue(input != null, "item input port should expose handler");
        helper.assertTrue(input.insertItem(0, new ItemStack(Items.BONE), false).isEmpty(),
                "bone should be accepted by input port");
        runChemicalJob(helper, machine, 100, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).isEmpty(), "bone input should be consumed");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).isEmpty(), "nitrogen should be consumed");
            ItemStack output = machine.getMenuInventory().getStackInSlot(FIRST_OUTPUT);
            helper.assertTrue(output.is(Items.BONE_MEAL) && output.getCount() == 8,
                    "expected 8 bone meal, got " + output);
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(SECOND_OUTPUT).isEmpty(), "second output should be empty");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 4900,
                    "should consume 100 FE, remaining " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void chemicalRefreshesSpentCartridge(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        machine.getMenuInventory().setStackInSlot(0, spentCartridge());
        runChemicalJob(helper, machine, 40, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).isEmpty(), "input should be consumed");
            ItemStack cartridge = machine.getMenuInventory().getStackInSlot(FIRST_OUTPUT);
            helper.assertTrue(cartridge.is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get())
                            && cartridge.getDamageValue() == 0 && cartridge.getCount() == 1,
                    "expected undamaged cartridge, got " + cartridge);
            ItemStack charcoal = machine.getMenuInventory().getStackInSlot(SECOND_OUTPUT);
            helper.assertTrue(charcoal.is(Items.CHARCOAL) && charcoal.getCount() == 1,
                    "expected one charcoal, got " + charcoal);
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 4200,
                    "should consume 800 FE, remaining " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalUnspentCartridgeDoesNotRefresh(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        cartridge.setDamageValue(32765);
        machine.getMenuInventory().setStackInSlot(0, cartridge.copy());
        helper.runAfterDelay(40, () -> {
            ItemStack still = machine.getMenuInventory().getStackInSlot(0);
            helper.assertTrue(still.is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get())
                            && still.getDamageValue() == 32765 && still.getCount() == 1,
                    "cartridge should remain unchanged, got " + still);
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(FIRST_OUTPUT).isEmpty()
                            && machine.getMenuInventory().getStackInSlot(SECOND_OUTPUT).isEmpty(), "no output should be made");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 5000, "no energy should be used");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalBlockedSecondOutputKeepsInput(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        machine.getMenuInventory().setStackInSlot(0, spentCartridge());
        machine.getMenuInventory().setStackInSlot(SECOND_OUTPUT, new ItemStack(Items.CHARCOAL, 64));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()),
                    "cartridge must stay in input when second output is full");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(FIRST_OUTPUT).isEmpty(), "first output must stay empty");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 5000, "energy must stay unchanged");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalNoPowerDoesNotStart(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        machine.getMenuInventory().setStackInSlot(0, spentCartridge());
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()),
                    "input must remain without power");
            helper.assertTrue(machine.getProgress() == 0, "progress should be zero without power");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chemicalRejectsSingleEnergyPortEvenWhenLayoutMatches(GameTestHelper helper) {
        TileChemicalReactor machine = place(helper, Direction.NORTH,
                Map.of(ENERGY_2, BlockRegister.STRUCTURE_BLOCK.get()));
        Validation result = MultiBlockController.construct(helper.getLevel(), machine);
        helper.assertTrue(result == Validation.INVALID,
                "controller must reject layout with only one energy input, got " + result);
        helper.assertFalse(machine.constructed(), "reactor must stay unassembled");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 140)
    public static void chemicalProcessingSurvivesSaveReload(GameTestHelper helper) {
        TileChemicalReactor machine = assembled(helper, Direction.NORTH);
        MachineGameTestSupport.charge(machine, 5000);
        machine.getMenuInventory().setStackInSlot(0, spentCartridge());
        boolean[] finished = {false};
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 20) GameTestSupport.reloadSame(h, m);
            if (tick < 40) return false;
            finished[0] = true;
            helper.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty(), "input should be empty");
            helper.assertTrue(m.getMenuInventory().getStackInSlot(FIRST_OUTPUT).is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get())
                    && m.getMenuInventory().getStackInSlot(FIRST_OUTPUT).getDamageValue() == 0, "cartridge should be refreshed");
            helper.assertTrue(m.getMenuInventory().getStackInSlot(SECOND_OUTPUT).is(Items.CHARCOAL)
                    && m.getMenuInventory().getStackInSlot(SECOND_OUTPUT).getCount() == 1, "charcoal should be produced once");
            helper.assertTrue(m.getEnergyHandler().getEnergyStored() == 4200,
                    "total consumption should be 800 FE, remaining " + m.getEnergyHandler().getEnergyStored());
            helper.startSequence().thenExecuteAfter(40, () -> {
                helper.assertTrue(m.getMenuInventory().getStackInSlot(FIRST_OUTPUT).getCount() == 1
                                && m.getMenuInventory().getStackInSlot(SECOND_OUTPUT).getCount() == 1,
                        "reload must not duplicate outputs");
                helper.succeed();
            });
            return true;
        });
        helper.runAfterDelay(120, () -> {
            if (!finished[0]) helper.fail("chemical reload test did not finish");
        });
    }
}
