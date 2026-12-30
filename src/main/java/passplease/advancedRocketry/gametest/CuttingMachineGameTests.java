package passplease.advancedRocketry.gametest;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockHorizontalTimeModifier;
import passplease.advancedRocketry.block.BlockLathePart;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.CuttingMachineRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileCuttingMachine;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class CuttingMachineGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final BlockPos INPUT = new BlockPos(7, 2, 8);
    private static final BlockPos OUTPUT = new BlockPos(9, 2, 8);
    private static final BlockPos MOTOR = new BlockPos(7, 2, 9);
    private static final BlockPos SAW = new BlockPos(8, 2, 9);
    private static final BlockPos ENERGY = new BlockPos(9, 2, 9);

    private record Layout(BlockPos controller, BlockPos input, BlockPos output, BlockPos motor,
                          BlockPos saw, BlockPos energy) {}

    private static Layout layout(BlockPos controller, Direction facing) {
        return new Layout(controller,
                GameTestSupport.local(controller, facing, -1, 0, 0),
                GameTestSupport.local(controller, facing, 1, 0, 0),
                GameTestSupport.local(controller, facing, -1, 0, -1),
                GameTestSupport.local(controller, facing, 0, 0, -1),
                GameTestSupport.local(controller, facing, 1, 0, -1));
    }

    private static final Layout DEFAULT = layout(CONTROLLER, Direction.NORTH);

    private static TileCuttingMachine place(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, BlockRegister.CUTTING_MACHINE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(MOTOR, BlockRegister.MOTOR.get());
        helper.setBlock(SAW, BlockRegister.SAW_BLADE.get().defaultBlockState()
                .setValue(BlockHorizontalTimeModifier.FACING, Direction.NORTH));
        helper.setBlock(ENERGY, BlockRegister.ENERGY_INPUT_PORT.get());
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileCuttingMachine assembled(GameTestHelper helper) {
        TileCuttingMachine machine = place(helper);
        MachineGameTestSupport.assemble(helper, machine);
        return machine;
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void completeStructureHidesAndBindsAllSixPositions(GameTestHelper helper) {
        TileCuttingMachine machine = place(helper);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "right click should assemble cutting machine");
        for (BlockPos pos : new BlockPos[] {CONTROLLER, INPUT, OUTPUT, MOTOR, SAW, ENERGY}) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == machine, "position should bind: " + pos);
            helper.assertTrue(helper.getBlockState(pos).getValue(BlockLathePart.HIDDEN),
                    "assembled position should be hidden: " + pos);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingSawbladeRejectsAssemblyAndMenu(GameTestHelper helper) {
        TileCuttingMachine machine = place(helper);
        helper.setBlock(SAW, BlockRegister.STRUCTURE_BLOCK.get());
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertFalse(machine.constructed(), "missing sawblade must reject assembly");
        helper.assertFalse(player.containerMenu instanceof LatheMenu, "failed assembly must not open menu");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void removingMotorRestoresSawbladeVisibility(GameTestHelper helper) {
        assembled(helper);
        helper.assertTrue(helper.getBlockState(SAW).getValue(BlockLathePart.HIDDEN), "sawblade should start hidden");
        helper.setBlock(MOTOR, Blocks.AIR);
        helper.runAfterDelay(22, () -> {
            BlockState saw = helper.getBlockState(SAW);
            helper.assertFalse(saw.getValue(BlockLathePart.HIDDEN), "sawblade should become visible after removal");
            helper.assertTrue(saw.getValue(BlockHorizontalTimeModifier.FACING) == Direction.NORTH,
                    "sawblade facing must be preserved");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 140)
    public static void cutsOakLogOn80thWorkTick(GameTestHelper helper) {
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.OAK_LOG));
        MachineGameTestSupport.charge(machine, 800);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == 10, "each work tick should consume 10 FE, got " + consumed);
            if (tick == 79) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(1).isEmpty(),
                        "output must be empty after 79 work ticks");
                h.assertTrue(energy == 10, "expected 10 FE left at tick 79, got " + energy);
            } else if (tick == 80) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(0).isEmpty(), "input should be consumed");
                ItemStack out = m.getMenuInventory().getStackInSlot(1);
                h.assertTrue(out.is(Items.OAK_PLANKS) && out.getCount() == 6,
                        "expected 6 oak planks, got " + out);
                h.assertTrue(energy == 0, "expected 0 FE at completion, got " + energy);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 130)
    public static void rejectsNonWoodInput(GameTestHelper helper) {
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.STONE));
        MachineGameTestSupport.charge(machine, 800);
        helper.runAfterDelay(81, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.STONE), "stone should remain");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 800, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).isEmpty(), "no product should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", batch = "advancedrocketry.vanillaWoodSwitchDisablesOakCutting")
    public static void vanillaWoodSwitchDisablesOakCutting(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previous = config.allowSawmillVanillaWood;
        GameTestSupport.onFinish(helper, () -> config.allowSawmillVanillaWood = previous);
        config.allowSawmillVanillaWood = false;
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.OAK_LOG));
        MachineGameTestSupport.charge(machine, 800);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.OAK_LOG),
                    "oak log must remain when vanilla wood cutting is disabled");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 800, "energy must not change");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).isEmpty(), "no product should be made");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 130, batch = "advancedrocketry.alienwoodCutsWhenVanillaWoodDisabled")
    public static void alienwoodCutsWhenVanillaWoodDisabled(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previous = config.allowSawmillVanillaWood;
        GameTestSupport.onFinish(helper, () -> config.allowSawmillVanillaWood = previous);
        config.allowSawmillVanillaWood = false;
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(BlockRegister.LIGHTWOOD_LOG.get()));
        MachineGameTestSupport.charge(machine, 800);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            if (tick == 80) {
                ItemStack out = m.getMenuInventory().getStackInSlot(1);
                h.assertTrue(out.is(BlockRegister.LIGHTWOOD_PLANKS.get().asItem()) && out.getCount() == 6,
                        "expected 6 lightwood planks, got " + out);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void runningMachineDamagesLivingEntity(GameTestHelper helper) {
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.OAK_LOG));
        MachineGameTestSupport.charge(machine, 800);
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(CONTROLLER);
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(abs.getX() + 0.5, abs.getY() + 1.2, abs.getZ() + 1.0, 0, 0);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        float initial = pig.getHealth();
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            if (pig.getHealth() < initial) {
                helper.assertTrue(initial - pig.getHealth() == 1f,
                        "running cutter should deal 1 damage, lost " + (initial - pig.getHealth()));
                done[0] = true;
                helper.succeed();
            }
        });
        helper.runAfterDelay(50, () -> {
            if (!done[0]) helper.fail("running cutter did not damage entity within 50 ticks");
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 100)
    public static void pausedMachineDoesNotDamageLivingEntity(GameTestHelper helper) {
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.OAK_LOG));
        MachineGameTestSupport.charge(machine, 800);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        LatheMenu menu = MachineGameTestSupport.openMachineMenu(helper, CONTROLLER, player);
        helper.assertTrue(menu.clickMenuButton(player, 0), "pause button should succeed");
        helper.assertFalse(machine.isEnabled(), "machine should be paused");
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(CONTROLLER);
        Pig pig = EntityType.PIG.create(level);
        pig.moveTo(abs.getX() + 0.5, abs.getY() + 1.2, abs.getZ() + 1.0, 0, 0);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        float initial = pig.getHealth();
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(pig.getHealth() == initial, "paused cutter must not damage entity");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 800, "paused machine must not consume FE");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void cuttingRecipeStreamCodecRoundTrip(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "cuttingmachine/oak");
        var holder = helper.getLevel().getRecipeManager().byKey(id).orElse(null);
        helper.assertTrue(holder != null, "expected cuttingmachine/oak recipe to be loaded");
        CuttingMachineRecipe recipe = (CuttingMachineRecipe) holder.value();
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                helper.getLevel().registryAccess());
        var codec = RecipeRegister.CUTTING_MACHINE_SERIALIZER.get().streamCodec();
        codec.encode(buffer, recipe);
        CuttingMachineRecipe decoded = codec.decode(buffer);
        helper.assertTrue(decoded.ingredient().test(new ItemStack(Items.OAK_LOG)),
                "decoded ingredient should match oak log");
        helper.assertTrue(ItemStack.isSameItemSameComponents(decoded.result(), recipe.result()),
                "decoded result should match original stack");
        helper.assertTrue(decoded.ticks() == recipe.ticks() && decoded.energyPerTick() == recipe.energyPerTick()
                && decoded.vanillaWood() == recipe.vanillaWood(), "decoded recipe metadata should match");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 380)
    public static void cutsWaferOn300thWorkTick(GameTestHelper helper) {
        cutBatch(helper, new ItemStack(ItemRegister.SILICON_BOULE.get()), ItemRegister.WAFER.get(), 30000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 380)
    public static void cutsBasicCircuitPlateOn300thWorkTick(GameTestHelper helper) {
        cutBatch(helper, new ItemStack(ItemRegister.BASIC_CIRCUIT_PLATE.get()),
                ItemRegister.BASIC_CIRCUIT.get(), 30000);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 380)
    public static void cutsAdvancedCircuitPlateOn300thWorkTick(GameTestHelper helper) {
        cutBatch(helper, new ItemStack(ItemRegister.ADVANCED_CIRCUIT_PLATE.get()),
                ItemRegister.ADVANCED_CIRCUIT.get(), 30000);
    }

    private static void cutBatch(GameTestHelper helper, ItemStack input, net.minecraft.world.item.Item product,
                                 int energy) {
        TileCuttingMachine machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, input);
        MachineGameTestSupport.charge(machine, energy);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, stored, consumed) -> {
            h.assertTrue(consumed == 100, "each batch tick should cost 100 FE, got " + consumed);
            if (tick == 299) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(1).isEmpty(), "no output before tick 300");
            } else if (tick == 300) {
                ItemStack out = m.getMenuInventory().getStackInSlot(1);
                h.assertTrue(out.is(product) && out.getCount() == 4, "expected 4 products, got " + out);
                h.assertTrue(stored == 0, "expected zero FE left, got " + stored);
                h.succeed();
                return true;
            }
            return false;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 20)
    public static void cuttingMachineEmptyHandAssemblyAndSaveReloadRestoreBindings(GameTestHelper helper) {
        TileCuttingMachine machine = place(helper);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "empty-hand use should assemble cutting machine");
        player.closeContainer();
        TileCuttingMachine loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, machine);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(loaded.constructed(), "reloaded cutting machine should restore after validation tick");
            for (BlockPos pos : new BlockPos[] {CONTROLLER, INPUT, OUTPUT, MOTOR, SAW, ENERGY}) {
                helper.assertTrue(helper.getLevel().getCapability(passplease.advancedRocketry.multiblock.MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos), null) == loaded, "cutting machine position should rebind after reload: " + pos);
            }
            helper.assertTrue(helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(INPUT), null) != null, "item input role should restore after reload");
            helper.succeed();
        });
    }
}
