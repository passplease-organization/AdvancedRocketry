package passplease.advancedRocketry.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileRollingMachine;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class RollingMachineGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final Direction FACING = Direction.NORTH;
    private static final BlockPos ENERGY = GameTestSupport.local(CONTROLLER, FACING, 1, 0, 0);
    private static final BlockPos ITEM_INPUT = GameTestSupport.local(CONTROLLER, FACING, -1, 0, 0);
    private static final BlockPos ITEM_OUTPUT = GameTestSupport.local(CONTROLLER, FACING, -1, 0, -2);
    private static final BlockPos FLUID_INPUT = GameTestSupport.local(CONTROLLER, FACING, 0, 0, -2);
    private static final BlockPos MOTOR_A = GameTestSupport.local(CONTROLLER, FACING, 0, 0, -1);
    private static final BlockPos MOTOR_B = GameTestSupport.local(CONTROLLER, FACING, -1, 0, -1);
    private static final BlockPos STEEL_A = GameTestSupport.local(CONTROLLER, FACING, -2, 1, -2);
    private static final BlockPos STEEL_B = GameTestSupport.local(CONTROLLER, FACING, -2, 0, -1);
    private static final BlockPos STEEL_C = GameTestSupport.local(CONTROLLER, FACING, -2, 0, -2);

    private static final int[][] STRUCTURE = {
            {1, 1, -1}, {0, 1, -1}, {-1, 1, -1}, {-2, 1, -1}, {-3, 1, -1},
            {1, 1, -2}, {0, 1, -2}, {-1, 1, -2}, {-3, 1, -2},
            {1, 0, -1}, {-3, 0, -1},
            {1, 0, -2}, {-3, 0, -2}
    };

    private static TileRollingMachine place(GameTestHelper helper, Block steel) {
        helper.setBlock(CONTROLLER, BlockRegister.ROLLING_MACHINE.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, FACING));
        for (int[] offset : STRUCTURE)
            helper.setBlock(GameTestSupport.local(CONTROLLER, FACING, offset[0], offset[1], offset[2]),
                    BlockRegister.STRUCTURE_BLOCK.get());
        helper.setBlock(ENERGY, BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(FLUID_INPUT, BlockRegister.FLUID_INPUT_PORT.get());
        helper.setBlock(MOTOR_A, BlockRegister.MOTOR.get());
        helper.setBlock(MOTOR_B, BlockRegister.MOTOR.get());
        helper.setBlock(STEEL_A, steel);
        helper.setBlock(STEEL_B, steel);
        helper.setBlock(STEEL_C, steel);
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileRollingMachine place(GameTestHelper helper) {
        return place(helper, BlockRegister.STEEL_BLOCK.get());
    }

    private static TileRollingMachine assembled(GameTestHelper helper) {
        TileRollingMachine machine = place(helper);
        helper.assertTrue(MultiBlockController.construct(machine), "rolling machine should assemble");
        return machine;
    }

    private static IFluidHandler fluidAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null);
    }

    private static Item firstTagItem(GameTestHelper helper, String tagId, String context) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", tagId));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException(context + ": tag c:" + tagId + " is empty");
        }
        return holders.iterator().next().value();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void nonSteelBlockRejectsAssembly(GameTestHelper helper) {
        TileRollingMachine machine = place(helper, Blocks.IRON_BLOCK);
        helper.assertFalse(MultiBlockController.construct(machine),
                "iron block must not satisfy c:storage_blocks/steel");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void blockAboveControllerMustBeAir(GameTestHelper helper) {
        TileRollingMachine machine = place(helper);
        helper.setBlock(CONTROLLER.above(), Blocks.STONE);
        helper.assertFalse(MultiBlockController.construct(machine),
                "rolling machine requires air above the controller");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 380)
    public static void steelIngotRollsIntoPlateOn300thTick(GameTestHelper helper) {
        Item ingot = firstTagItem(helper, "ingots/steel", "steel ingot rolling");
        TileRollingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ingot));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 100));
        MachineGameTestSupport.charge(machine, 6000);
        ItemStack expected = MachineGameTestSupport.rolled("steel", "plate");
        helper.assertFalse(expected.isEmpty(), "steel plate item should exist");
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 20, "steel plate recipe should cost 20 FE/tick, got " + consumed);
            if (tick < 299) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(1).isEmpty(), "no output before tick 300");
            } else if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(1);
                h.assertTrue(out.is(expected.getItem()) && out.getCount() == 1,
                        "expected one steel plate, got " + out);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty(), "input should be empty");
                h.assertTrue(m.getFluidHandler().getFluidInTank(0).isEmpty(), "water should be empty");
                h.assertTrue(energy == 0, "expected 0 FE left, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 380)
    public static void ironPlateRollsIntoSheet(GameTestHelper helper) {
        Item plate = firstTagItem(helper, "plates/iron", "iron plate rolling");
        TileRollingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(plate));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 100));
        MachineGameTestSupport.charge(machine, 60000);
        ItemStack expected = MachineGameTestSupport.rolled("iron", "sheet");
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 200, "iron sheet recipe should cost 200 FE/tick, got " + consumed);
            if (tick < 299) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(1).isEmpty(), "no output before tick 300");
            } else if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(1);
                h.assertTrue(out.is(expected.getItem()) && out.getCount() == 1,
                        "expected one iron sheet, got " + out);
                h.assertTrue(m.getFluidHandler().getFluidInTank(0).isEmpty(), "water should be empty");
                h.assertTrue(energy == 0, "expected 0 FE left, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 340)
    public static void insufficientWaterDoesNotStart(GameTestHelper helper) {
        TileRollingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 99));
        MachineGameTestSupport.charge(machine, 6000);
        helper.runAfterDelay(301, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.IRON_INGOT), "ingot must remain");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 99, "water must remain 99 mB");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 6000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).isEmpty(), "no output should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void inputTankIsNotDrainableFromPort(GameTestHelper helper) {
        TileRollingMachine machine = assembled(helper);
        IFluidHandler port = fluidAt(helper, FLUID_INPUT);
        helper.assertTrue(port != null, "fluid input port should expose fluid capability");
        helper.assertTrue(port.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE) == 100,
                "fluid input should accept 100 mB water");
        FluidStack drained = port.drain(100, IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(drained.isEmpty(), "rolling machine input tank must not drain, got " + drained);
        helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 100, "water should remain 100 mB");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void stackedIngredientShortageDoesNotStart(GameTestHelper helper) {
        TileRollingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.STONE));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 100));
        MachineGameTestSupport.charge(machine, 1000);
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.STONE)
                    && machine.getMenuInventory().getStackInSlot(0).getCount() == 1, "stone should remain");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 100, "water must remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 1000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).isEmpty(), "no output should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void stackedIngredientConsumesOnlyRecipeCount(GameTestHelper helper) {
        TileRollingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.STONE, 3));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 100));
        MachineGameTestSupport.charge(machine, 1000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 1, "test recipe should consume 1 FE/tick, got " + consumed);
            if (tick == 10) {
                ItemStack remaining = m.getMenuInventory().getStackInSlot(0);
                h.assertTrue(remaining.is(Items.STONE) && remaining.getCount() == 1,
                        "expected one stone remaining, got " + remaining);
                ItemStack out = m.getMenuInventory().getStackInSlot(1);
                h.assertTrue(out.is(Items.BRICK) && out.getCount() == 1, "expected one brick, got " + out);
                h.assertTrue(m.getFluidHandler().getFluidInTank(0).isEmpty(), "water should be consumed");
                h.assertTrue(energy == 990, "expected 990 FE left, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 50)
    public static void breakingMidJobReturnsStackedIngredient(GameTestHelper helper) {
        TileRollingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.STONE, 2));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 100));
        MachineGameTestSupport.charge(machine, 1000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 5) {
                m.breakController(h.getLevel());
                h.startSequence().thenExecuteAfter(2, () -> {
                    Map<Item, Integer> counts = droppedItems(h);
                    h.assertTrue(counts.getOrDefault(Items.STONE, 0) == 2,
                            "expected two stone drops, got " + counts);
                    h.assertTrue(counts.getOrDefault(Items.BRICK, 0) == 0, "no brick should drop");
                    h.succeed();
                });
                return true;
            }
            return false;
        });
    }

    private static Map<Item, Integer> droppedItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(CONTROLLER);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4));
        Map<Item, Integer> counts = new HashMap<>();
        for (ItemEntity entity : drops) {
            ItemStack stack = entity.getItem();
            if (!stack.isEmpty()) counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        return counts;
    }

    private static Block firstExternalSteelBlock() {
        TagKey<Block> tag = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/steel"));
        for (var holder : BuiltInRegistries.BLOCK.getTagOrEmpty(tag)) {
            if (holder.value() != BlockRegister.STEEL_BLOCK.get()) return holder.value();
        }
        throw new IllegalStateException("no external c:storage_blocks/steel block provider is loaded");
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void externalSteelBlocksAssembleWithoutChangingStates(GameTestHelper helper) {
        Block external = firstExternalSteelBlock();
        TileRollingMachine machine = place(helper, external);
        BlockState a = helper.getBlockState(STEEL_A);
        BlockState b = helper.getBlockState(STEEL_B);
        BlockState c = helper.getBlockState(STEEL_C);
        helper.assertTrue(MultiBlockController.construct(machine),
                "external c:storage_blocks/steel blocks should satisfy rolling machine");
        helper.assertTrue(helper.getBlockState(STEEL_A).equals(a)
                        && helper.getBlockState(STEEL_B).equals(b) && helper.getBlockState(STEEL_C).equals(c),
                "external steel blocks and states must stay unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void mixedExternalAndFallbackSteelBlocksAssemble(GameTestHelper helper) {
        Block external = firstExternalSteelBlock();
        TileRollingMachine machine = place(helper, external);
        helper.setBlock(STEEL_A, BlockRegister.STEEL_BLOCK.get());
        helper.assertTrue(MultiBlockController.construct(machine),
                "upper fallback steel block with two external steel blocks should assemble");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20)
    public static void rollingMachineEmptyHandAssemblyAndSaveReloadRestoreBindings(GameTestHelper helper) {
        TileRollingMachine machine = place(helper);
        net.minecraft.server.level.ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "empty-hand use should assemble rolling machine");
        player.closeContainer();
        TileRollingMachine loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, machine);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(loaded.constructed(), "reloaded rolling machine should restore after validation tick");
            java.util.List<BlockPos> positions = new java.util.ArrayList<>();
            positions.add(CONTROLLER);
            positions.add(ENERGY);
            positions.add(ITEM_INPUT);
            positions.add(ITEM_OUTPUT);
            positions.add(FLUID_INPUT);
            positions.add(MOTOR_A);
            positions.add(MOTOR_B);
            positions.add(STEEL_A);
            positions.add(STEEL_B);
            positions.add(STEEL_C);
            for (int[] offset : STRUCTURE)
                positions.add(GameTestSupport.local(CONTROLLER, FACING, offset[0], offset[1], offset[2]));
            for (BlockPos pos : positions) {
                helper.assertTrue(helper.getLevel().getCapability(passplease.advancedRocketry.multiblock.MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos), null) == loaded, "rolling machine position should rebind after reload: " + pos);
            }
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                    helper.absolutePos(FLUID_INPUT), null) != null, "fluid input role should restore after reload");
            helper.succeed();
        });
    }
}
