package passplease.advancedRocketry.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionLaserEtcher;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PrecisionLaserEtcherGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final int[][] STRUCTURE = {
            {1, 0, 0}, {0, 0, -2}, {-1, 0, -2},
            {-1, 1, 0}, {-1, 1, -1}, {-1, 1, -2}
    };
    private static final int[][] SLABS = {
            {1, 2, 0}, {0, 2, 0}, {-1, 2, 0},
            {0, 2, -1}, {1, 2, -2}, {0, 2, -2}, {-1, 2, -2}
    };

    private record Layout(BlockPos controller, Direction facing, BlockPos itemInput, BlockPos itemOutput,
                          BlockPos energyA, BlockPos energyB, BlockPos laser, BlockPos motor,
                          BlockPos[] slabPositions, BlockPos[] memberPositions) {}

    private static Layout layout(BlockPos controller, Direction facing) {
        BlockPos itemInput = GameTestSupport.local(controller, facing, -1, 0, 0);
        BlockPos itemOutput = GameTestSupport.local(controller, facing, -1, 0, -1);
        BlockPos energyA = GameTestSupport.local(controller, facing, 1, 0, -1);
        BlockPos energyB = GameTestSupport.local(controller, facing, 1, 0, -2);
        BlockPos laser = GameTestSupport.local(controller, facing, 0, 1, -1);
        BlockPos motor = GameTestSupport.local(controller, facing, 0, 0, -1);
        BlockPos[] slabs = new BlockPos[SLABS.length];
        for (int i = 0; i < SLABS.length; i++)
            slabs[i] = GameTestSupport.local(controller, facing, SLABS[i][0], SLABS[i][1], SLABS[i][2]);
        BlockPos[] members = new BlockPos[6 + 2 + 2 + 1 + 2 + 1 + SLABS.length];
        int idx = 0;
        for (int[] o : STRUCTURE)
            members[idx++] = GameTestSupport.local(controller, facing, o[0], o[1], o[2]);
        members[idx++] = itemInput;
        members[idx++] = itemOutput;
        members[idx++] = energyA;
        members[idx++] = energyB;
        members[idx++] = GameTestSupport.local(controller, facing, 1, 1, 0);
        members[idx++] = GameTestSupport.local(controller, facing, 1, 1, -2);
        members[idx++] = motor;
        members[idx++] = laser;
        members[idx++] = slabs[0];
        members[idx++] = slabs[1];
        members[idx++] = slabs[2];
        members[idx++] = slabs[3];
        members[idx++] = slabs[4];
        members[idx++] = slabs[5];
        members[idx] = slabs[6];
        return new Layout(controller, facing, itemInput, itemOutput, energyA, energyB, laser, motor, slabs, members);
    }

    private static TilePrecisionLaserEtcher place(GameTestHelper helper, Direction facing, boolean laser, boolean oakSlab) {
        helper.setBlock(CONTROLLER, BlockRegister.PRECISION_LASER_ETCHER.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing));
        for (int[] o : STRUCTURE)
            helper.setBlock(GameTestSupport.local(CONTROLLER, facing, o[0], o[1], o[2]),
                    BlockRegister.STRUCTURE_BLOCK.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, -1, 0, 0), BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, -1, 0, -1), BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, 1, 0, -1), BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, 1, 0, -2), BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, 0, 0, -1), BlockRegister.MOTOR.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, 1, 1, 0), BlockRegister.STRUCTURE_TOWER.get());
        helper.setBlock(GameTestSupport.local(CONTROLLER, facing, 1, 1, -2), BlockRegister.STRUCTURE_TOWER.get());
        if (laser) helper.setBlock(GameTestSupport.local(CONTROLLER, facing, 0, 1, -1), BlockRegister.VACUUM_LASER.get());
        for (int i = 0; i < SLABS.length; i++) {
            BlockPos pos = GameTestSupport.local(CONTROLLER, facing, SLABS[i][0], SLABS[i][1], SLABS[i][2]);
            helper.setBlock(pos, (oakSlab && i == 3) ? Blocks.OAK_SLAB : Blocks.STONE_SLAB);
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TilePrecisionLaserEtcher assembled(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = place(helper, Direction.NORTH, true, false);
        helper.assertTrue(MultiBlockController.construct(machine), "etcher should assemble");
        return machine;
    }

    private static void openFacingTest(GameTestHelper helper, Direction facing) {
        Layout l = layout(CONTROLLER, facing);
        TilePrecisionLaserEtcher machine = place(helper, facing, true, false);
        helper.assertFalse(machine.constructed(), "etcher should start unassembled");
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "etcher should assemble facing " + facing);
        for (BlockPos pos : l.memberPositions()) {
            helper.assertTrue(helper.getLevel().getCapability(passplease.advancedRocketry.multiblock.MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == machine, "member should bind: " + pos);
        }
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(l.energyA()), null) != null, "energy port A should work");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(l.energyB()), null) != null, "energy port B should work");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(l.itemInput()), null) != null, "item input should work");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(l.itemOutput()), null) != null, "item output should work");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void precisionLaserEtcherAssemblesFacingNorth(GameTestHelper helper) { openFacingTest(helper, Direction.NORTH); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void precisionLaserEtcherAssemblesFacingEast(GameTestHelper helper) { openFacingTest(helper, Direction.EAST); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void precisionLaserEtcherAssemblesFacingSouth(GameTestHelper helper) { openFacingTest(helper, Direction.SOUTH); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void precisionLaserEtcherAssemblesFacingWest(GameTestHelper helper) { openFacingTest(helper, Direction.WEST); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void oakSlabSatisfiesSlabTag(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = place(helper, Direction.NORTH, true, true);
        helper.assertTrue(MultiBlockController.construct(machine), "oak slab should satisfy minecraft:slabs tag");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingLaserRejectsAssembly(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = place(helper, Direction.NORTH, false, false);
        helper.assertFalse(MultiBlockController.construct(machine), "missing vacuum laser must reject assembly");
        Layout l = layout(CONTROLLER, Direction.NORTH);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(l.itemInput()), null) == null, "failed assembly must not bind ports");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(l.itemOutput()), null) == null, "failed assembly must not bind ports");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void lensRecipeCraftsFromGlassPanes(GameTestHelper helper) {
        List<ItemStack> items = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) items.add(ItemStack.EMPTY);
        items.set(1, new ItemStack(Items.GLASS_PANE));
        items.set(3, new ItemStack(Items.GLASS_PANE));
        items.set(5, new ItemStack(Items.GLASS_PANE));
        CraftingInput input = CraftingInput.of(3, 3, items);
        var holder = helper.getLevel().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        helper.assertTrue(holder != null, "lens recipe should match three glass panes");
        ItemStack result = holder.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(ItemRegister.LENS.get()) && result.getCount() == 1,
                "expected one lens, got " + result);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void lensSlotAcceptsOnlyOneLens(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        Layout l = layout(CONTROLLER, Direction.NORTH);
        IItemHandler input = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(l.itemInput()), null);
        helper.assertTrue(input != null, "input port should expose item capability");
        ItemStack remainder = input.insertItem(3, new ItemStack(ItemRegister.LENS.get(), 2), false);
        helper.assertTrue(remainder.is(ItemRegister.LENS.get()) && remainder.getCount() == 1,
                "expected one lens returned, got " + remainder);
        helper.assertTrue(machine.getMenuInventory().getStackInSlot(3).getCount() == 1,
                "lens slot should contain one lens");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void missingLensDoesNotStart(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        putBaseBatch(machine, false, false);
        MachineGameTestSupport.charge(machine, 80000);
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 80000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(4).isEmpty(), "no output should be made");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(MachineGameTestSupport.rolled("gold", "plate").getItem()),
                    "gold plate should remain");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).getCount() == 4,
                    "four wafers should remain");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void tooFewWafersDoNotStart(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        putBaseBatch(machine, false, false);
        machine.getMenuInventory().setStackInSlot(2, new ItemStack(ItemRegister.WAFER.get(), 3));
        MachineGameTestSupport.charge(machine, 80000);
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 80000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(4).isEmpty(), "no output should be made");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).getCount() == 3, "wafers must remain");
            helper.succeed();
        });
    }

    private static void putBaseBatch(TilePrecisionLaserEtcher machine, boolean advanced, boolean withLens) {
        machine.getMenuInventory().setStackInSlot(0, MachineGameTestSupport.rolled("gold", "plate"));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(advanced ? Items.REDSTONE_BLOCK : Items.REDSTONE));
        machine.getMenuInventory().setStackInSlot(2, new ItemStack(ItemRegister.WAFER.get(), 4));
        if (withLens) machine.getMenuInventory().setStackInSlot(3, new ItemStack(ItemRegister.LENS.get()));
    }

    private static void runBatch(GameTestHelper helper, boolean advanced, Item product, int energyPerTick,
                                 int totalEnergy) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        putBaseBatch(machine, advanced, true);
        MachineGameTestSupport.charge(machine, 80000);
        int[] total = {0};
        MachineGameTestSupport.trackWork(helper, machine, 20000, 80000, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == energyPerTick, "expected " + energyPerTick + " FE/tick, got " + consumed);
            total[0] += consumed;
            if (tick < 1199) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(4).isEmpty(), "no output before tick 1200");
            } else if (tick == 1200) {
                ItemStack out = m.getMenuInventory().getStackInSlot(4);
                h.assertTrue(out.is(product) && out.getCount() == 2, "expected two products, got " + out);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty()
                        && m.getMenuInventory().getStackInSlot(1).isEmpty()
                        && m.getMenuInventory().getStackInSlot(2).isEmpty(), "all three material slots should be empty");
                ItemStack lens = m.getMenuInventory().getStackInSlot(3);
                h.assertTrue(lens.is(ItemRegister.LENS.get()) && lens.getCount() == 1,
                        "lens should remain one, got " + lens);
                h.assertTrue(total[0] == totalEnergy, "expected total consumption " + totalEnergy + ", got " + total[0]);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 1400)
    public static void basicCircuitPlateBatchConsumes480000Fe(GameTestHelper helper) {
        runBatch(helper, false, ItemRegister.BASIC_CIRCUIT_PLATE.get(), 400, 480000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 1400)
    public static void advancedCircuitPlateBatchConsumes720000Fe(GameTestHelper helper) {
        runBatch(helper, true, ItemRegister.ADVANCED_CIRCUIT_PLATE.get(), 600, 720000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void fullOutputSlotBlocksStart(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(4, new ItemStack(ItemRegister.BASIC_CIRCUIT_PLATE.get(), 63));
        putBaseBatch(machine, false, true);
        MachineGameTestSupport.charge(machine, 80000);
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 80000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(4).getCount() == 63,
                    "output should remain at 63");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(
                    MachineGameTestSupport.rolled("gold", "plate").getItem()), "gold plate should remain");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).getCount() == 4,
                    "wafers should remain");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 1400)
    public static void jobContinuesAfterSaveAndReload(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        putBaseBatch(machine, false, true);
        MachineGameTestSupport.charge(machine, 80000);
        int[] total = {0};
        MachineGameTestSupport.trackWork(helper, machine, 20000, 80000, (h, m, tick, energy, consumed) -> {
            total[0] += consumed;
            if (tick == 300) {
                GameTestSupport.reloadSame(h, m);
            } else if (tick == 1200) {
                ItemStack out = m.getMenuInventory().getStackInSlot(4);
                h.assertTrue(out.is(ItemRegister.BASIC_CIRCUIT_PLATE.get()) && out.getCount() == 2,
                        "expected two basic plates after reload, got " + out);
                ItemStack lens = m.getMenuInventory().getStackInSlot(3);
                h.assertTrue(lens.is(ItemRegister.LENS.get()) && lens.getCount() == 1,
                        "lens should remain one, got " + lens);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty()
                        && m.getMenuInventory().getStackInSlot(1).isEmpty()
                        && m.getMenuInventory().getStackInSlot(2).isEmpty(), "inputs should be empty");
                h.assertTrue(total[0] == 480000, "expected 480000 FE total, got " + total[0]);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 60)
    public static void breakingMidJobDropsMaterialsAndLensOnce(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        putBaseBatch(machine, false, true);
        MachineGameTestSupport.charge(machine, 80000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 1) {
                m.breakController(h.getLevel());
                h.startSequence().thenExecuteAfter(2, () -> {
                    Map<Item, Integer> counts = droppedItems(h);
                    Item goldPlate = MachineGameTestSupport.rolled("gold", "plate").getItem();
                    h.assertTrue(counts.getOrDefault(goldPlate, 0) == 1,
                            "expected one gold plate drop, got " + counts);
                    h.assertTrue(counts.getOrDefault(Items.REDSTONE, 0) == 1,
                            "expected one redstone drop, got " + counts);
                    h.assertTrue(counts.getOrDefault(ItemRegister.WAFER.get(), 0) == 4,
                            "expected four wafer drops, got " + counts);
                    h.assertTrue(counts.getOrDefault(ItemRegister.LENS.get(), 0) == 1,
                            "expected one lens drop, got " + counts);
                    h.assertTrue(counts.getOrDefault(ItemRegister.BASIC_CIRCUIT_PLATE.get(), 0) == 0,
                            "no finished plate should drop");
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

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 60)
    public static void menuTogglePausesProcessing(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = assembled(helper);
        putBaseBatch(machine, false, true);
        MachineGameTestSupport.charge(machine, 80000);
        boolean[] handled = {false};
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 1) {
                handled[0] = true;
                ServerPlayer player = MachineGameTestSupport.playerNear(h, CONTROLLER);
                LatheMenu menu = MachineGameTestSupport.openMachineMenu(h, CONTROLLER, player);
                h.assertTrue(menu.clickMenuButton(player, 0), "pause button should be accepted");
                h.assertFalse(m.isEnabled(), "machine should be disabled");
                int progress = m.getProgress();
                int stored = m.getEnergyHandler().getEnergyStored();
                h.startSequence().thenExecuteAfter(20, () -> {
                    h.assertTrue(m.getProgress() == progress, "progress must not change while paused");
                    h.assertTrue(m.getEnergyHandler().getEnergyStored() == stored, "energy must not change while paused");
                    h.succeed();
                });
                return true;
            }
            return false;
        });
        helper.runAfterDelay(30, () -> {
            if (!handled[0]) helper.fail("etcher job did not start within 30 ticks");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20)
    public static void precisionLaserEtcherEmptyHandAssemblyAndSaveReloadRestoreBindings(GameTestHelper helper) {
        TilePrecisionLaserEtcher machine = place(helper, Direction.NORTH, true, false);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "empty-hand use should assemble precision laser etcher");
        player.closeContainer();
        TilePrecisionLaserEtcher loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, machine);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(loaded.constructed(), "reloaded etcher should restore after validation tick");
            Layout l = layout(CONTROLLER, Direction.NORTH);
            helper.assertTrue(helper.getLevel().getCapability(passplease.advancedRocketry.multiblock.MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(CONTROLLER), null) == loaded, "etcher controller should rebind after reload");
            for (BlockPos pos : l.memberPositions()) {
                helper.assertTrue(helper.getLevel().getCapability(passplease.advancedRocketry.multiblock.MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos), null) == loaded, "etcher position should rebind after reload: " + pos);
            }
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(l.itemInput()), null) != null, "item input role should restore after reload");
            helper.succeed();
        });
    }
}
