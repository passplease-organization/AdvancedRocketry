package passplease.advancedRocketry.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockLathePart;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileCrystallizer;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class CrystallizerGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final Direction FACING = Direction.NORTH;
    private static final BlockPos ITEM_OUTPUT = GameTestSupport.local(CONTROLLER, FACING, -1, 0, 0);
    private static final BlockPos ITEM_INPUT = GameTestSupport.local(CONTROLLER, FACING, 1, 0, 0);
    private static final BlockPos FLUID_OUTPUT = GameTestSupport.local(CONTROLLER, FACING, -1, 0, -1);
    private static final BlockPos ENERGY = GameTestSupport.local(CONTROLLER, FACING, 0, 0, -1);
    private static final BlockPos FLUID_INPUT = GameTestSupport.local(CONTROLLER, FACING, 1, 0, -1);
    private static final BlockPos[] CRUCIBLES = {
            GameTestSupport.local(CONTROLLER, FACING, -1, 1, 0),
            GameTestSupport.local(CONTROLLER, FACING, 0, 1, 0),
            GameTestSupport.local(CONTROLLER, FACING, 1, 1, 0),
            GameTestSupport.local(CONTROLLER, FACING, -1, 1, -1),
            GameTestSupport.local(CONTROLLER, FACING, 0, 1, -1),
            GameTestSupport.local(CONTROLLER, FACING, 1, 1, -1)
    };
    private static final BlockPos[] ALL_POSITIONS = {
            CONTROLLER, ITEM_OUTPUT, ITEM_INPUT, FLUID_OUTPUT, ENERGY, FLUID_INPUT,
            CRUCIBLES[0], CRUCIBLES[1], CRUCIBLES[2], CRUCIBLES[3], CRUCIBLES[4], CRUCIBLES[5]
    };

    private static TileCrystallizer place(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, BlockRegister.CRYSTALLIZER.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, FACING));
        helper.setBlock(ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(FLUID_OUTPUT, BlockRegister.FLUID_OUTPUT_PORT.get());
        helper.setBlock(ENERGY, BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(FLUID_INPUT, BlockRegister.FLUID_INPUT_PORT.get());
        for (BlockPos crucible : CRUCIBLES) helper.setBlock(crucible, BlockRegister.QUARTZ_CRUCIBLE.get());
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileCrystallizer assembled(GameTestHelper helper) {
        TileCrystallizer machine = place(helper);
        helper.assertTrue(MultiBlockController.construct(machine), "crystallizer should assemble");
        return machine;
    }

    private static ServerPlayer rightClick(GameTestHelper helper) {
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        return player;
    }

    private static IFluidHandler fluidAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), null);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void completeStructureAssemblesAndHides(GameTestHelper helper) {
        TileCrystallizer machine = place(helper);
        helper.assertFalse(machine.constructed(), "crystallizer should start unassembled");
        rightClick(helper);
        helper.assertTrue(machine.constructed(), "right click should assemble crystallizer");
        for (BlockPos pos : ALL_POSITIONS) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == machine, "position should bind: " + pos);
            helper.assertTrue(helper.getBlockState(pos).getValue(BlockLathePart.HIDDEN),
                    "assembled position should be hidden: " + pos);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingCrucibleRejectsAssemblyAndMenu(GameTestHelper helper) {
        TileCrystallizer machine = place(helper);
        helper.setBlock(CRUCIBLES[0], Blocks.AIR);
        ServerPlayer player = rightClick(helper);
        helper.assertFalse(machine.constructed(), "missing crucible must reject assembly");
        helper.assertFalse(player.containerMenu instanceof LatheMenu, "failed assembly must not open menu");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void removingEnergyPortRestoresCrucibles(GameTestHelper helper) {
        assembled(helper);
        for (BlockPos crucible : CRUCIBLES)
            helper.assertTrue(helper.getBlockState(crucible).getValue(BlockLathePart.HIDDEN), "crucible should start hidden");
        helper.setBlock(ENERGY, Blocks.AIR);
        helper.runAfterDelay(22, () -> {
            for (BlockPos crucible : CRUCIBLES)
                helper.assertFalse(helper.getBlockState(crucible).getValue(BlockLathePart.HIDDEN),
                        "crucible should become visible: " + crucible);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 360)
    public static void crystallizesDilithiumDustInSecondSlot(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.DILITHIUM_DUST.get()));
        MachineGameTestSupport.charge(machine, 6000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 20, "each work tick should consume 20 FE, got " + consumed);
            if (tick < 299) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(2).isEmpty(), "no output before tick 300");
            } else if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(2);
                h.assertTrue(out.is(ItemRegister.DILITHIUM_GEM.get()) && out.getCount() == 1,
                        "expected one dilithium gem, got " + out);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty()
                        && m.getMenuInventory().getStackInSlot(1).isEmpty(), "inputs should be consumed");
                h.assertTrue(energy == 0, "expected 0 FE remaining, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 360)
    public static void siliconBouleAcceptsUnorderedInputs(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.SILICON_NUGGET.get()));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.SILICON_INGOT.get()));
        MachineGameTestSupport.charge(machine, 6000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 299) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(2).isEmpty(), "no output before tick 300");
            } else if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(2);
                h.assertTrue(out.is(ItemRegister.SILICON_BOULE.get()) && out.getCount() == 1,
                        "expected one silicon boule, got " + out);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty()
                        && m.getMenuInventory().getStackInSlot(1).isEmpty(), "both input slots should be empty");
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 360)
    public static void missingSiliconNuggetDoesNotStart(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.SILICON_INGOT.get()));
        MachineGameTestSupport.charge(machine, 6000);
        helper.runAfterDelay(305, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(ItemRegister.SILICON_INGOT.get()),
                    "silicon ingot should remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 6000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).isEmpty(), "no product should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120)
    public static void breakingControllerMidJobReturnsBothInputs(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.SILICON_NUGGET.get()));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.SILICON_INGOT.get()));
        MachineGameTestSupport.charge(machine, 6000);
        boolean[] broken = {false};
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 50) {
                m.breakController(h.getLevel());
                broken[0] = true;
                h.startSequence().thenExecuteAfter(2, () -> {
                    Map<Item, Integer> counts = droppedItems(h);
                    h.assertTrue(counts.getOrDefault(ItemRegister.SILICON_NUGGET.get(), 0) == 1,
                            "expected one silicon nugget drop, got " + counts);
                    h.assertTrue(counts.getOrDefault(ItemRegister.SILICON_INGOT.get(), 0) == 1,
                            "expected one silicon ingot drop, got " + counts);
                    h.assertTrue(counts.getOrDefault(ItemRegister.SILICON_BOULE.get(), 0) == 0,
                            "no silicon boule should drop");
                    h.succeed();
                });
                return true;
            }
            return false;
        });
        helper.runAfterDelay(100, () -> {
            if (!broken[0]) helper.fail("job did not start within 100 ticks");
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

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidInputIsOneWayAndCapped(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        IFluidHandler input = fluidAt(helper, FLUID_INPUT);
        helper.assertTrue(input != null, "fluid input port should expose fluid capability");
        int filled = input.fill(new FluidStack(Fluids.WATER, 17000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 16000, "expected 16000 mB accepted, got " + filled);
        FluidStack drained = input.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(drained.isEmpty(), "input port must not drain, got " + drained);
        helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 16000,
                "input tank should keep 16000 mB");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidOutputRejectsFilling(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        IFluidHandler output = fluidAt(helper, FLUID_OUTPUT);
        helper.assertTrue(output != null, "fluid output port should expose fluid capability");
        int filled = output.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 0, "output port must reject filling, accepted " + filled);
        helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).isEmpty(), "output tank should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void staleFluidHandlerFailsAfterStructureBreak(GameTestHelper helper) {
        assembled(helper);
        IFluidHandler cached = fluidAt(helper, FLUID_INPUT);
        helper.assertTrue(cached != null, "fluid input should expose capability before removal");
        helper.setBlock(CRUCIBLES[0], Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            int filled = cached.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 0, "stale fluid handler must accept nothing, accepted " + filled);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120)
    public static void fluidRecipeSurvivesSaveAndReload(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.STONE));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 1000));
        MachineGameTestSupport.charge(machine, 800);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 10, "fluid recipe should consume 10 FE per tick, got " + consumed);
            if (tick == 30) {
                GameTestSupport.reloadSame(h, m);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty(),
                        "stone should have been consumed at job start");
            } else if (tick == 80) {
                ItemStack out = m.getMenuInventory().getStackInSlot(2);
                h.assertTrue(out.is(Items.DIAMOND) && out.getCount() == 1,
                        "expected one diamond, got " + out);
                h.assertTrue(m.getFluidHandler().getFluidInTank(0).isEmpty(), "input water should be consumed");
                h.assertTrue(FluidStack.matches(m.getFluidHandler().getFluidInTank(1),
                        new FluidStack(Fluids.LAVA, 500)), "expected 500 mB lava output, got "
                        + m.getFluidHandler().getFluidInTank(1));
                h.assertTrue(energy == 0, "expected 0 FE remaining, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void fullFluidOutputBlocksStart(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        MachineGameTestSupport.setOutputTank(machine, 0, new FluidStack(Fluids.LAVA, 16000));
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.STONE));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 1000));
        MachineGameTestSupport.charge(machine, 800);
        helper.runAfterDelay(82, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.STONE), "stone must remain");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).getAmount() == 1000,
                    "water must remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 800, "energy must not change");
            helper.assertTrue(machine.getFluidHandler().getFluidInTank(1).getAmount() == 16000,
                    "lava output must stay full");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 60, batch = "advancedrocketry.gravityAtOrAboveLimitBlocksProcessing")
    public static void gravityAtOrAboveLimitBlocksProcessing(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.crystalliserMaximumGravity;
        GameTestSupport.onFinish(helper, () -> config.crystalliserMaximumGravity = previous);
        config.crystalliserMaximumGravity = 1.0f;
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.DILITHIUM_DUST.get()));
        MachineGameTestSupport.charge(machine, 6000);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        LatheMenu menu = MachineGameTestSupport.openMachineMenu(helper, CONTROLLER, player);
        helper.assertTrue(menu.status() == 1, "menu should report over-limit gravity status, got " + menu.status());
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).is(ItemRegister.DILITHIUM_DUST.get()),
                    "dust should remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 6000, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).isEmpty(), "no output should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingGravityFileReportsUnknownStatus(GameTestHelper helper) {
        ResourceLocation missing = ResourceLocation.fromNamespaceAndPath("advancedrocketry_test", "unknown_dimension");
        helper.assertTrue(MultiBlockRegister.GRAVITY.status(missing, 1.5f) == 2,
                "dimension without gravity data should report unknown status");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 360, batch = "advancedrocketry.zeroGravityLimitAllowsProcessing")
    public static void zeroGravityLimitAllowsProcessing(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previous = config.crystalliserMaximumGravity;
        GameTestSupport.onFinish(helper, () -> config.crystalliserMaximumGravity = previous);
        config.crystalliserMaximumGravity = 0f;
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.DILITHIUM_DUST.get()));
        MachineGameTestSupport.charge(machine, 6000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(2);
                h.assertTrue(out.is(ItemRegister.DILITHIUM_GEM.get()) && out.getCount() == 1,
                        "expected one dilithium gem, got " + out);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void quickMoveFillsBothInputs(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(player.containerMenu instanceof LatheMenu, "expected crystallizer menu");
        LatheMenu menu = (LatheMenu) player.containerMenu;
        player.getInventory().setItem(0, new ItemStack(ItemRegister.SILICON_NUGGET.get()));
        player.getInventory().setItem(1, new ItemStack(ItemRegister.SILICON_INGOT.get()));
        int firstHotbarSlot = 3 + 27; // 3 machine slots + 27 main inventory slots
        helper.assertFalse(menu.quickMoveStack(player, firstHotbarSlot).isEmpty(), "first quick move should happen");
        helper.assertFalse(menu.quickMoveStack(player, firstHotbarSlot + 1).isEmpty(), "second quick move should happen");
        helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(ItemRegister.SILICON_NUGGET.get()),
                "slot 0 should hold silicon nugget, got " + machine.getMenuInventory().getStackInSlot(0));
        helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).is(ItemRegister.SILICON_INGOT.get()),
                "slot 1 should hold silicon ingot, got " + machine.getMenuInventory().getStackInSlot(1));
        helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).isEmpty(), "output should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 420)
    public static void dualInputJobSurvivesSaveAndReload(GameTestHelper helper) {
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(ItemRegister.SILICON_NUGGET.get()));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.SILICON_INGOT.get()));
        MachineGameTestSupport.charge(machine, 6000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 100) {
                GameTestSupport.reloadSame(h, m);
            } else if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(2);
                h.assertTrue(out.is(ItemRegister.SILICON_BOULE.get()) && out.getCount() == 1,
                        "expected exactly one silicon boule after reload, got " + out);
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty()
                        && m.getMenuInventory().getStackInSlot(1).isEmpty(), "no inputs should remain");
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20)
    public static void crystallizerEmptyHandAssemblyAndSaveReloadRestoreBindings(GameTestHelper helper) {
        TileCrystallizer machine = place(helper);
        net.minecraft.server.level.ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "empty-hand use should assemble crystallizer");
        player.closeContainer();
        TileCrystallizer loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, machine);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(loaded.constructed(), "reloaded crystallizer should restore after validation tick");
            for (BlockPos pos : ALL_POSITIONS) {
                helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos), null) == loaded, "crystallizer position should rebind after reload: " + pos);
            }
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                    helper.absolutePos(FLUID_INPUT), null) != null, "fluid input role should restore after reload");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 120, batch = "advancedrocketry.gravityChangeDuringRunStopsProgress")
    public static void gravityChangeDuringRunStopsProgress(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previousLimit = config.crystalliserMaximumGravity;
        var earth = passplease.advancedRocketry.dimension.DimensionManager.get(helper.getLevel().getServer())
                .getPlanet(net.minecraft.world.level.Level.OVERWORLD).orElseThrow();
        float previousGravity = earth.getGravitationalMultiplier();
        GameTestSupport.onFinish(helper, () -> {
            config.crystalliserMaximumGravity = previousLimit;
            earth.setGravitationalMultiplier(previousGravity);
        });
        config.crystalliserMaximumGravity = 1.5f;
        TileCrystallizer machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(ItemRegister.DILITHIUM_DUST.get()));
        MachineGameTestSupport.charge(machine, 6000);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick != 30) return false;
            earth.setGravitationalMultiplier(2.0f);
            h.assertTrue(m.environmentStatus() == 1, "planet gravity should exceed the limit");
            int progress = m.getProgress();
            int stored = m.getEnergyHandler().getEnergyStored();
            h.startSequence().thenExecuteAfter(20, () -> {
                h.assertTrue(m.getProgress() == progress,
                        "progress must stop after gravity exceeds the limit, was " + progress + " now " + m.getProgress());
                h.assertTrue(m.getEnergyHandler().getEnergyStored() == stored,
                        "energy must not be consumed after gravity exceeds the limit");
                h.assertTrue(m.getMenuInventory().getStackInSlot(1).isEmpty(),
                        "paused job must not return the dust already consumed at startup");
                h.assertTrue(m.getMenuInventory().getStackInSlot(2).isEmpty(),
                        "no output should be produced after processing stops");
                h.succeed();
            });
            return true;
        });
    }
}
