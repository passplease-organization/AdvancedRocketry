package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileElectrolyser;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class ElectrolyserGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);

    private record Layout(BlockPos controller, Direction facing, BlockPos energyEast, BlockPos energyWest,
                          BlockPos coil, BlockPos fluidOutEast, BlockPos fluidOutWest,
                          BlockPos structureEast, BlockPos fluidIn, BlockPos structureWest) {}

    private static Layout layout(Direction facing) {
        return new Layout(CONTROLLER, facing,
                GameTestSupport.local(CONTROLLER, facing, 1, 1, -1),
                GameTestSupport.local(CONTROLLER, facing, -1, 1, -1),
                GameTestSupport.local(CONTROLLER, facing, 0, 1, -1),
                GameTestSupport.local(CONTROLLER, facing, 1, 0, 0),
                GameTestSupport.local(CONTROLLER, facing, -1, 0, 0),
                GameTestSupport.local(CONTROLLER, facing, 1, 0, -1),
                GameTestSupport.local(CONTROLLER, facing, 0, 0, -1),
                GameTestSupport.local(CONTROLLER, facing, -1, 0, -1));
    }

    private static final Layout DEFAULT = layout(Direction.NORTH);

    private static TileElectrolyser place(GameTestHelper helper, Layout l, Block coil) {
        helper.setBlock(l.controller(), BlockRegister.ELECTROLYSER.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, l.facing()));
        helper.setBlock(l.energyEast(), BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(l.energyWest(), BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(l.coil(), coil);
        helper.setBlock(l.fluidOutEast(), BlockRegister.FLUID_OUTPUT_PORT.get());
        helper.setBlock(l.fluidOutWest(), BlockRegister.FLUID_OUTPUT_PORT.get());
        helper.setBlock(l.structureEast(), BlockRegister.STRUCTURE_BLOCK.get());
        helper.setBlock(l.fluidIn(), BlockRegister.FLUID_INPUT_PORT.get());
        helper.setBlock(l.structureWest(), BlockRegister.STRUCTURE_BLOCK.get());
        return helper.getBlockEntity(l.controller());
    }

    private static TileElectrolyser placeDefault(GameTestHelper helper, Block coil) {
        return place(helper, DEFAULT, coil);
    }

    private static TileElectrolyser assembled(GameTestHelper helper, Layout l, Block coil) {
        TileElectrolyser machine = place(helper, l, coil);
        helper.assertTrue(MultiBlockController.construct(machine), "electrolyser should assemble");
        return machine;
    }

    private static TileElectrolyser assembled(GameTestHelper helper) {
        return assembled(helper, DEFAULT, BlockRegister.COPPER_COIL.get());
    }

    private static IFluidHandler fluidAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null);
    }

    private static void assertGas(GameTestHelper helper, BlockPos port, net.minecraft.world.level.material.Fluid fluid,
                                  int amount, String message) {
        IFluidHandler handler = fluidAt(helper, port);
        helper.assertTrue(handler != null, "fluid port should expose capability: " + port);
        FluidStack stack = handler.getFluidInTank(0);
        helper.assertTrue(stack.getFluid() == fluid && stack.getAmount() == amount,
                message + ", got " + stack);
    }

    private static void startWater(TileElectrolyser machine, int water, int energy) {
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, water));
        MachineGameTestSupport.charge(machine, energy);
    }

    private static void electrolyseWithCoil(GameTestHelper helper, Block coil, int expectedTicks, int remaining) {
        TileElectrolyser machine = assembled(helper, DEFAULT, coil);
        startWater(machine, 10, 2000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 20, "each work tick should consume 20 FE, got " + consumed);
            if (tick < expectedTicks) {
                h.assertTrue(m.getFluidHandler().getFluidInTank(1).isEmpty()
                        && m.getFluidHandler().getFluidInTank(2).isEmpty(), "no gas before final tick");
            } else if (tick == expectedTicks) {
                assertGas(h, DEFAULT.fluidOutEast(), FluidsRegister.fluidHydrogen, 100, "east port should hold hydrogen");
                assertGas(h, DEFAULT.fluidOutWest(), FluidsRegister.fluidOxygen, 100, "west port should hold oxygen");
                h.assertTrue(m.getFluidHandler().getFluidInTank(0).isEmpty(), "input water should be consumed");
                h.assertTrue(energy == remaining, "expected " + remaining + " FE left, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rowInFrontOfUpperLayerIsNotChecked(GameTestHelper helper) {
        TileElectrolyser machine = placeDefault(helper, BlockRegister.COPPER_COIL.get());
        BlockPos[] stones = {
                GameTestSupport.local(CONTROLLER, DEFAULT.facing(), -1, 1, 1),
                GameTestSupport.local(CONTROLLER, DEFAULT.facing(), 0, 1, 1),
                GameTestSupport.local(CONTROLLER, DEFAULT.facing(), 1, 1, 1)
        };
        for (BlockPos pos : stones) helper.setBlock(pos, Blocks.STONE);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "electrolyser should assemble despite stones in unchecked row");
        for (BlockPos pos : stones) {
            helper.assertTrue(helper.getBlockState(pos).is(Blocks.STONE), "stone should remain: " + pos);
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == null, "stone must not bind: " + pos);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingCoilRejectsAssembly(GameTestHelper helper) {
        TileElectrolyser machine = placeDefault(helper, Blocks.IRON_BLOCK);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertFalse(machine.constructed(), "missing coil must reject assembly");
        helper.assertTrue(fluidAt(helper, DEFAULT.fluidIn()) == null, "failed assembly must not expose fluid capability");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 160)
    public static void copperCoilElectrolysisTakes100Ticks(GameTestHelper helper) {
        electrolyseWithCoil(helper, BlockRegister.COPPER_COIL.get(), 100, 0);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 160)
    public static void goldCoilElectrolysisTakes90Ticks(GameTestHelper helper) {
        electrolyseWithCoil(helper, BlockRegister.GOLD_COIL.get(), 90, 200);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 150)
    public static void aluminumCoilElectrolysisTakes80Ticks(GameTestHelper helper) {
        electrolyseWithCoil(helper, BlockRegister.ALUMINUM_COIL.get(), 80, 400);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 150)
    public static void titaniumCoilElectrolysisTakes75Ticks(GameTestHelper helper) {
        electrolyseWithCoil(helper, BlockRegister.TITANIUM_COIL.get(), 75, 500);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120)
    public static void iridiumCoilElectrolysisTakes50Ticks(GameTestHelper helper) {
        electrolyseWithCoil(helper, BlockRegister.IRIDIUM_COIL.get(), 50, 1000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120)
    public static void lessThanOneBatchDoesNotStart(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        startWater(machine, 9, 2000);
        helper.runAfterDelay(101, () -> {
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 9, "water should remain 9 mB");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "energy must not change");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).isEmpty()
                    && machine.getFluidHandler().getFluidInTank(2).isEmpty(), "outputs should stay empty");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120)
    public static void fullHydrogenTankBlocksStart(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        MachineGameTestSupport.setOutputTank(machine, 0, new FluidStack(FluidsRegister.fluidHydrogen, 16000));
        startWater(machine, 10, 2000);
        helper.runAfterDelay(101, () -> {
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 10, "water must remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "energy must remain");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).getAmount() == 16000, "hydrogen stays full");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(2).isEmpty(), "oxygen must stay empty");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120)
    public static void insufficientOxygenSpaceBlocksStart(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        MachineGameTestSupport.setOutputTank(machine, 1, new FluidStack(FluidsRegister.fluidOxygen, 15901));
        startWater(machine, 10, 2000);
        helper.runAfterDelay(101, () -> {
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 10, "water must remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "energy must remain");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).isEmpty(), "hydrogen must stay empty");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(2).getAmount() == 15901, "oxygen must remain");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 150)
    public static void outputPortsAreIsolatedByGas(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        startWater(machine, 10, 2000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 100) {
                IFluidHandler east = fluidAt(h, DEFAULT.fluidOutEast());
                IFluidHandler west = fluidAt(h, DEFAULT.fluidOutWest());
                h.assertTrue(east != null && west != null, "output ports should expose fluid capability");
                FluidStack wrong = east.drain(new FluidStack(FluidsRegister.fluidOxygen, 100),
                        IFluidHandler.FluidAction.EXECUTE);
                h.assertTrue(wrong.isEmpty(), "east port must not release oxygen, got " + wrong);
                assertGas(h, DEFAULT.fluidOutWest(), FluidsRegister.fluidOxygen, 100, "west port should keep oxygen");
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 150)
    public static void rotatedStructureReassignsOutputs(GameTestHelper helper) {
        Layout l = layout(Direction.EAST);
        TileElectrolyser machine = assembled(helper, l, BlockRegister.COPPER_COIL.get());
        startWater(machine, 10, 2000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 100) {
                assertGas(h, l.fluidOutEast(), FluidsRegister.fluidHydrogen, 100,
                        "south port should hold hydrogen after east rotation");
                assertGas(h, l.fluidOutWest(), FluidsRegister.fluidOxygen, 100,
                        "north port should hold oxygen after east rotation");
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 150)
    public static void fluidJobSurvivesSaveAndReload(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        startWater(machine, 10, 2000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 40) {
                GameTestSupport.reloadSame(h, m);
            } else if (tick == 100) {
                h.startSequence().thenExecuteAfter(2, () -> {
                    assertGas(h, DEFAULT.fluidOutEast(), FluidsRegister.fluidHydrogen, 100, "hydrogen after reload");
                    assertGas(h, DEFAULT.fluidOutWest(), FluidsRegister.fluidOxygen, 100, "oxygen after reload");
                    h.assertTrue(m.getEnergyHandler().getEnergyStored() == 0, "expected zero FE after completion");
                    h.assertTrue(m.getFluidHandler().getFluidInTank(0).isEmpty(), "water should be consumed");
                    h.succeed();
                });
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 200)
    public static void powerLossPausesAndResumesFluidJob(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        startWater(machine, 10, 800);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 40) {
                int progress = m.getProgress();
                h.startSequence().thenExecuteAfter(20, () -> {
                    h.assertTrue(m.getProgress() == progress, "progress must not advance without power");
                    h.assertTrue(m.getEnergyHandler().getEnergyStored() == 0, "energy should stay zero");
                    h.assertTrue(m.getFluidHandler().getFluidInTank(1).isEmpty()
                            && m.getFluidHandler().getFluidInTank(2).isEmpty(), "no output before completion");
                    MachineGameTestSupport.charge(m, 1200);
                    int[] resumed = {0};
                    MachineGameTestSupport.trackWork(h, m, 0, 0, (h2, m2, tick2, energy2, consumed2) -> {
                        if (++resumed[0] == 60) {
                            assertGas(h2, DEFAULT.fluidOutEast(), FluidsRegister.fluidHydrogen, 100, "hydrogen after resume");
                            assertGas(h2, DEFAULT.fluidOutWest(), FluidsRegister.fluidOxygen, 100, "oxygen after resume");
                            h2.assertTrue(m2.getEnergyHandler().getEnergyStored() == 0, "expected zero FE after resume");
                            h2.assertTrue(m2.getFluidHandler().getFluidInTank(0).isEmpty(), "water should be fully consumed");
                            h2.succeed();
                            return true;
                        }
                        return false;
                    });
                });
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void bothEnergyPortsShareStorage(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        IEnergyStorage east = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(DEFAULT.energyEast()), null);
        IEnergyStorage west = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(DEFAULT.energyWest()), null);
        helper.assertTrue(east != null && west != null, "energy ports should expose energy capability");
        helper.assertTrue(east.receiveEnergy(1000, false) == 1000, "east port should accept 1000 FE");
        helper.assertTrue(west.receiveEnergy(1000, false) == 1000, "west port should accept 1000 FE");
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000,
                    "controller should store 2000 FE, got " + machine.getEnergyHandler().getEnergyStored());
            helper.assertTrue(east.getEnergyStored() == 2000 && west.getEnergyStored() == 2000,
                    "both ports should report 2000 FE");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void menuHasNoMachineItemSlots(GameTestHelper helper) {
        TileElectrolyser machine = assembled(helper);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        LatheMenu menu = MachineGameTestSupport.openMachineMenu(helper, CONTROLLER, player);
        helper.assertTrue(menu.slots.size() == 36, "electrolyser menu should have only 36 player slots, got " + menu.slots.size());
        helper.assertTrue(machine.getMenuInventory().getSlots() == 0, "electrolyser machine inventory should have zero slots");
        player.getInventory().setItem(0, new ItemStack(Items.STONE));
        menu.quickMoveStack(player, 27);
        helper.assertTrue(player.getInventory().countItem(Items.STONE) == 1,
                "stone should remain in player inventory after quick move");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void copperCoilRecipeCraftsFromEightIngots(GameTestHelper helper) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            items.add(i == 4 ? ItemStack.EMPTY : new ItemStack(Items.COPPER_INGOT));
        }
        CraftingInput input = CraftingInput.of(3, 3, items);
        var holder = helper.getLevel().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        helper.assertTrue(holder != null, "copper coil recipe should match eight copper ingots");
        ItemStack result = holder.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(BlockRegister.COPPER_COIL.get().asItem()) && result.getCount() == 1,
                "expected one copper coil, got " + result);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20)
    public static void electrolyserEmptyHandAssemblyAndSaveReloadRestoreBindings(GameTestHelper helper) {
        TileElectrolyser machine = placeDefault(helper, BlockRegister.COPPER_COIL.get());
        net.minecraft.server.level.ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "empty-hand use should assemble electrolyser");
        player.closeContainer();
        TileElectrolyser loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, machine);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(loaded.constructed(), "reloaded electrolyser should restore after validation tick");
            Layout l = DEFAULT;
            for (BlockPos pos : new BlockPos[] {CONTROLLER, l.energyEast(), l.energyWest(), l.coil(),
                    l.fluidOutEast(), l.fluidOutWest(), l.structureEast(), l.fluidIn(), l.structureWest()}) {
                helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos), null) == loaded, "electrolyser position should rebind after reload: " + pos);
            }
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(l.energyEast()), null) != null, "energy port role should restore after reload");
            helper.succeed();
        });
    }
}
