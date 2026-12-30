package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileLathe;

/**
 * Server-side GameTest cases for the migrated lathe.
 *
 * <p>All coordinates are relative to the GameTest template. The controller sits at
 * (8, 2, 8) facing north; member coordinates follow the data-pack definition's
 * right/up/forward offsets.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LatheGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final BlockPos MOTOR = new BlockPos(7, 2, 8);
    private static final BlockPos ITEM_INPUT = new BlockPos(5, 2, 8);
    private static final BlockPos ITEM_OUTPUT = new BlockPos(5, 1, 8);
    private static final BlockPos ENERGY_INPUT = new BlockPos(8, 1, 8);
    private static final BlockPos STRUCTURE_A = new BlockPos(7, 1, 8);
    private static final BlockPos STRUCTURE_B = new BlockPos(6, 1, 8);

    private static TileLathe placeLathe(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, BlockRegister.LATHE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(MOTOR, BlockRegister.MOTOR.get());
        helper.setBlock(ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(ENERGY_INPUT, BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(STRUCTURE_A, BlockRegister.STRUCTURE_BLOCK.get());
        helper.setBlock(STRUCTURE_B, BlockRegister.STRUCTURE_BLOCK.get());
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileLathe placeAssembledLathe(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        helper.assertTrue(MultiBlockController.construct(lathe), "lathe assembly should succeed");
        return lathe;
    }

    private static void charge(TileLathe lathe, int amount) {
        int received = lathe.getEnergyHandler().receiveEnergy(amount, false);
        if (received != amount) throw new IllegalStateException("expected to receive " + amount + " FE, got " + received);
    }

    private static TileLathe saveAndReload(GameTestHelper helper, TileLathe lathe) {
        ServerLevel level = helper.getLevel();
        CompoundTag saved = lathe.saveWithFullMetadata(level.registryAccess());
        BlockState state = helper.getBlockState(CONTROLLER);
        helper.setBlock(CONTROLLER, Blocks.AIR);
        helper.setBlock(CONTROLLER, state);
        TileLathe loaded = helper.getBlockEntity(CONTROLLER);
        loaded.loadWithComponents(saved, level.registryAccess());
        return loaded;
    }

    private static ServerPlayer openLatheMenu(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(player.containerMenu instanceof LatheMenu,
                "expected lathe menu, got " + player.containerMenu);
        return player;
    }

    // ---------------------------------------------------------------- assembly

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void completeStructureAssembles(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        helper.assertFalse(lathe.constructed(), "lathe should start unassembled");
        helper.assertTrue(MultiBlockController.construct(lathe), "complete lathe structure should assemble");
        helper.assertTrue(lathe.constructed(), "lathe should report constructed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingMotorRejectsAssembly(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        helper.setBlock(MOTOR, Blocks.AIR);
        helper.assertFalse(MultiBlockController.construct(lathe), "lathe without motor must not assemble");
        helper.assertFalse(lathe.constructed(), "lathe must remain unassembled");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void extraMultiblockDefinitionAssembles(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, BlockRegister.LATHE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        BlockPos extraBlock = new BlockPos(8, 3, 8);
        BlockPos northInput = new BlockPos(8, 2, 7);
        BlockPos southOutput = new BlockPos(8, 2, 9);
        BlockPos energy = new BlockPos(8, 1, 8);
        helper.setBlock(extraBlock, Blocks.IRON_BLOCK);
        helper.setBlock(northInput, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(southOutput, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(energy, BlockRegister.ENERGY_INPUT_PORT.get());
        TileLathe lathe = helper.getBlockEntity(CONTROLLER);
        helper.assertTrue(MultiBlockController.construct(lathe), "extra data-pack definition should assemble");
        helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                helper.absolutePos(extraBlock), null) == lathe, "iron block should bind to the lathe");
        helper.succeed();
    }

    // ---------------------------------------------------------------- ports

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void bothItemPortsInsertIntoInputSlot(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        ServerLevel level = helper.getLevel();
        IItemHandler input = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(ITEM_INPUT), null);
        IItemHandler output = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(ITEM_OUTPUT), null);
        helper.assertTrue(input != null && output != null, "both item ports should expose item capability");
        helper.assertTrue(input.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "input port insert failed");
        helper.assertTrue(output.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "output port insert failed");
        ItemStack stored = lathe.getMenuInventory().getStackInSlot(0);
        helper.assertTrue(stored.is(Items.IRON_INGOT) && stored.getCount() == 2,
                "expected 2 iron ingots in input slot, got " + stored);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void bothItemPortsExtractFromOutputSlot(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.IRON_ROD.get(), 2));
        ServerLevel level = helper.getLevel();
        IItemHandler input = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(ITEM_INPUT), null);
        IItemHandler output = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(ITEM_OUTPUT), null);
        helper.assertTrue(input != null && output != null, "both item ports should expose item capability");
        ItemStack first = input.extractItem(1, 1, false);
        ItemStack second = output.extractItem(1, 1, false);
        helper.assertTrue(first.is(ItemRegister.IRON_ROD.get()) && first.getCount() == 1, "input port extraction failed: " + first);
        helper.assertTrue(second.is(ItemRegister.IRON_ROD.get()) && second.getCount() == 1, "output port extraction failed: " + second);
        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(1).isEmpty(), "output slot should be empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void automationCannotInsertIntoOutputSlot(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        IItemHandler port = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_INPUT), null);
        helper.assertTrue(port != null, "item port should expose item capability");
        ItemStack remainder = port.insertItem(1, new ItemStack(Items.IRON_INGOT), false);
        helper.assertTrue(remainder.is(Items.IRON_INGOT) && remainder.getCount() == 1,
                "output slot should reject insertion, remainder=" + remainder);
        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(1).isEmpty(), "output slot should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void automationCannotExtractFromInputSlot(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        IItemHandler port = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_OUTPUT), null);
        helper.assertTrue(port != null, "item port should expose item capability");
        ItemStack extracted = port.extractItem(0, 1, false);
        helper.assertTrue(extracted.isEmpty(), "input slot should not be extractable, got " + extracted);
        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(0).is(Items.IRON_INGOT), "input slot should keep the ingot");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void energyPortOnlyAcceptsPower(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(ENERGY_INPUT), null);
        helper.assertTrue(energy != null, "energy port should expose energy capability");
        helper.assertTrue(energy.receiveEnergy(100, false) == 100, "energy port should accept 100 FE");
        helper.assertTrue(energy.extractEnergy(100, false) == 0, "energy port must not allow extraction");
        helper.assertTrue(lathe.getEnergyHandler().getEnergyStored() == 100,
                "controller should store 100 FE, got " + lathe.getEnergyHandler().getEnergyStored());
        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(0).isEmpty(), "input slot should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void removingPartRevokesPortCapability(GameTestHelper helper) {
        placeAssembledLathe(helper);
        ServerLevel level = helper.getLevel();
        BlockPos absInput = helper.absolutePos(ITEM_INPUT);
        helper.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, absInput, null) != null,
                "assembled item port should expose capability");
        helper.setBlock(MOTOR, Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, absInput, null) == null,
                    "removed member should revoke port capability");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void stalePortHandlerCannotOperateAfterDeconstruct(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        IItemHandler cached = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_INPUT), null);
        helper.assertTrue(cached != null, "item port should expose capability before removal");
        helper.setBlock(MOTOR, Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            ItemStack remainder = cached.insertItem(0, new ItemStack(Items.IRON_INGOT), false);
            helper.assertTrue(remainder.is(Items.IRON_INGOT) && remainder.getCount() == 1,
                    "stale handler should return the ingot, remainder=" + remainder);
            helper.assertTrue(lathe.getMenuInventory().getStackInSlot(0).isEmpty(),
                    "input slot should stay empty after stale handler use");
            helper.succeed();
        });
    }

    // ---------------------------------------------------------------- processing

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 500)
    public static void recipeProducesOn300thWorkTick(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        charge(lathe, 100000);
        int[] previous = {lathe.getEnergyHandler().getEnergyStored()};
        int[] workTicks = {0};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            int energy = lathe.getEnergyHandler().getEnergyStored();
            if (energy < previous[0]) {
                previous[0] = energy;
                workTicks[0]++;
                if (workTicks[0] == 299) {
                    helper.assertTrue(lathe.getMenuInventory().getStackInSlot(1).isEmpty(),
                            "output must stay empty after 299 work ticks");
                } else if (workTicks[0] == 300) {
                    ItemStack out = lathe.getMenuInventory().getStackInSlot(1);
                    helper.assertTrue(out.is(ItemRegister.IRON_ROD.get()) && out.getCount() == 2,
                            "expected 2 iron rods after 300 work ticks, got " + out);
                    done[0] = true;
                    helper.succeed();
                } else if (workTicks[0] > 300) {
                    done[0] = true;
                    helper.fail("recipe produced extra work ticks");
                }
            } else {
                previous[0] = energy;
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void eachWorkTickConsumes20Fe(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        charge(lathe, 1000);
        int[] previous = {lathe.getEnergyHandler().getEnergyStored()};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            int energy = lathe.getEnergyHandler().getEnergyStored();
            if (energy < previous[0]) {
                int consumed = previous[0] - energy;
                helper.assertTrue(consumed == 20, "expected 20 FE per work tick, consumed " + consumed);
                done[0] = true;
                helper.succeed();
            } else {
                previous[0] = energy;
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void manualPauseKeepsProgress(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        charge(lathe, 100000);
        int[] previous = {lathe.getEnergyHandler().getEnergyStored()};
        int[] workTicks = {0};
        int[] stage = {0};
        int[] pausedProgress = {-1};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            int energy = lathe.getEnergyHandler().getEnergyStored();
            if (energy < previous[0]) {
                previous[0] = energy;
                workTicks[0]++;
                if (stage[0] == 0 && workTicks[0] == 5) {
                    lathe.toggleEnabled();
                    helper.assertFalse(lathe.isEnabled(), "lathe should pause");
                    pausedProgress[0] = lathe.getProgress();
                    helper.assertTrue(pausedProgress[0] > 0, "expected positive progress before pause");
                    stage[0] = 1;
                    helper.startSequence().thenExecuteAfter(5, () -> {
                        helper.assertTrue(lathe.getProgress() == pausedProgress[0],
                                "progress changed while paused: " + lathe.getProgress() + " vs " + pausedProgress[0]);
                        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(1).isEmpty(),
                                "output changed while paused");
                        lathe.toggleEnabled();
                        helper.assertTrue(lathe.isEnabled(), "lathe should resume");
                        stage[0] = 2;
                    });
                } else if (stage[0] == 2) {
                    helper.assertTrue(lathe.getProgress() > pausedProgress[0],
                            "progress should advance after resuming");
                    done[0] = true;
                    helper.succeed();
                }
            } else {
                previous[0] = energy;
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void insufficientPowerStopsProgress(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        charge(lathe, 60);
        int[] previous = {lathe.getEnergyHandler().getEnergyStored()};
        int[] workTicks = {0};
        int[] stage = {0};
        int[] stoppedProgress = {-1};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            int energy = lathe.getEnergyHandler().getEnergyStored();
            if (energy < previous[0]) {
                previous[0] = energy;
                workTicks[0]++;
                if (stage[0] == 0 && workTicks[0] == 3) {
                    helper.assertTrue(energy == 0, "expected empty buffer after 3 work ticks, got " + energy);
                    stoppedProgress[0] = lathe.getProgress();
                    stage[0] = 1;
                    helper.startSequence().thenExecuteAfter(5, () -> {
                        helper.assertTrue(lathe.getProgress() == stoppedProgress[0],
                                "progress changed without power");
                        helper.assertTrue(lathe.getEnergyHandler().getEnergyStored() == 0,
                                "energy should stay empty");
                        lathe.getEnergyHandler().receiveEnergy(20, false);
                        previous[0] = lathe.getEnergyHandler().getEnergyStored();
                        stage[0] = 2;
                    });
                } else if (stage[0] == 2) {
                    helper.assertTrue(lathe.getProgress() > stoppedProgress[0],
                            "progress should advance after power was restored");
                    done[0] = true;
                    helper.succeed();
                }
            } else {
                previous[0] = energy;
            }
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void saveReloadKeepsInventory(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        lathe.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.IRON_ROD.get(), 2));
        TileLathe loaded = saveAndReload(helper, lathe);
        ItemStack input = loaded.getMenuInventory().getStackInSlot(0);
        ItemStack output = loaded.getMenuInventory().getStackInSlot(1);
        helper.assertTrue(input.is(Items.IRON_INGOT) && input.getCount() == 1, "input slot lost: " + input);
        helper.assertTrue(output.is(ItemRegister.IRON_ROD.get()) && output.getCount() == 2, "output slot lost: " + output);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void saveReloadKeepsEnergy(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        charge(lathe, 40000);
        TileLathe loaded = saveAndReload(helper, lathe);
        helper.assertTrue(loaded.getEnergyHandler().getEnergyStored() == 40000,
                "expected 40000 FE after reload, got " + loaded.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 500)
    public static void saveReloadKeepsInProgressJob(GameTestHelper helper) {
        TileLathe[] current = {placeAssembledLathe(helper)};
        current[0].getMenuInventory().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        charge(current[0], 100000);
        int[] previous = {current[0].getEnergyHandler().getEnergyStored()};
        int[] workTicks = {0};
        int[] stage = {0};
        int[] recordedRemaining = {-1};
        int[] resumedTicks = {0};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            TileLathe lathe = current[0];
            int energy = lathe.getEnergyHandler().getEnergyStored();
            if (energy < previous[0]) {
                previous[0] = energy;
                if (stage[0] == 0) {
                    workTicks[0]++;
                    if (workTicks[0] == 10) {
                        lathe.toggleEnabled();
                        helper.assertFalse(lathe.isEnabled(), "lathe should pause before save");
                        CompoundTag snapshot = lathe.saveWithFullMetadata(helper.getLevel().registryAccess());
                        recordedRemaining[0] = snapshot.getInt("remaining_ticks");
                        helper.assertTrue(recordedRemaining[0] > 0, "expected remaining ticks in saved NBT");
                        TileLathe loaded = saveAndReload(helper, lathe);
                        current[0] = loaded;
                        helper.assertFalse(loaded.isEnabled(), "loaded lathe should stay paused");
                        previous[0] = loaded.getEnergyHandler().getEnergyStored();
                        loaded.toggleEnabled();
                        helper.assertTrue(loaded.isEnabled(), "loaded lathe should resume");
                        stage[0] = 1;
                    }
                } else if (stage[0] == 1) {
                    resumedTicks[0]++;
                    if (resumedTicks[0] == recordedRemaining[0]) {
                        ItemStack out = lathe.getMenuInventory().getStackInSlot(1);
                        helper.assertTrue(out.is(ItemRegister.IRON_ROD.get()) && out.getCount() == 2,
                                "in-progress job should finish after " + recordedRemaining[0] + " work ticks, got " + out);
                        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(0).isEmpty(),
                                "input should not require a second ingot");
                        done[0] = true;
                        helper.succeed();
                    }
                }
            } else {
                previous[0] = energy;
            }
        });
    }

    // ---------------------------------------------------------------- menu

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void incompleteStructureRejectsMenu(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        helper.setBlock(MOTOR, Blocks.AIR);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        helper.useBlock(CONTROLLER, player);
        helper.assertFalse(lathe.constructed(), "lathe should stay unassembled");
        helper.assertFalse(player.containerMenu instanceof LatheMenu,
                "incomplete lathe must not open lathe menu, got " + player.containerMenu);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void validStructureOpensMenu(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        helper.assertFalse(lathe.constructed(), "lathe should start unassembled");
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(lathe.constructed(), "valid structure should assemble on use");
        helper.assertTrue(player.containerMenu instanceof LatheMenu,
                "expected lathe menu, got " + player.containerMenu);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void outputSlotRejectsManualPlacement(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        ServerPlayer player = openLatheMenu(helper);
        LatheMenu menu = (LatheMenu) player.containerMenu;
        Slot output = menu.getSlot(1);
        helper.assertFalse(output.mayPlace(new ItemStack(Items.IRON_INGOT)),
                "output slot must reject manual insertion");
        helper.assertTrue(output.getItem().isEmpty(), "output slot should stay empty");
        helper.assertTrue(lathe.getMenuInventory().getStackInSlot(1).isEmpty(), "controller output should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void quickMoveExtractsOutput(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.IRON_ROD.get(), 2));
        ServerPlayer player = openLatheMenu(helper);
        LatheMenu menu = (LatheMenu) player.containerMenu;
        menu.quickMoveStack(player, 1);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "output slot should be emptied by quick move");
        helper.assertTrue(player.getInventory().countItem(ItemRegister.IRON_ROD.get()) == 2,
                "player should receive 2 iron rods");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void pauseButtonRejectedBeyondDistance(GameTestHelper helper) {
        TileLathe lathe = placeAssembledLathe(helper);
        ServerPlayer player = openLatheMenu(helper);
        LatheMenu menu = (LatheMenu) player.containerMenu;
        helper.assertTrue(lathe.isEnabled(), "lathe should start enabled");
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 50.0, abs.getY() + 10.0, abs.getZ() + 50.0);
        helper.assertFalse(menu.clickMenuButton(player, 0), "out-of-range pause click should be rejected");
        helper.assertTrue(lathe.isEnabled(), "lathe enabled state must not change");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20)
    public static void latheEmptyHandAssemblyAndSaveReloadRestoreBindings(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(lathe.constructed(), "empty-hand use should assemble lathe");
        player.closeContainer();
        TileLathe loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, lathe);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(loaded.constructed(), "reloaded lathe should restore after validation tick");
            for (BlockPos pos : new BlockPos[] {CONTROLLER, MOTOR, ITEM_INPUT, ITEM_OUTPUT, ENERGY_INPUT, STRUCTURE_A, STRUCTURE_B}) {
                helper.assertTrue(helper.getLevel().getCapability(passplease.advancedRocketry.multiblock.MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos), null) == loaded, "lathe position should rebind after reload: " + pos);
            }
            helper.assertTrue(helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(ITEM_INPUT), null) != null, "item input role should restore after reload");
            helper.succeed();
        });
    }
}
