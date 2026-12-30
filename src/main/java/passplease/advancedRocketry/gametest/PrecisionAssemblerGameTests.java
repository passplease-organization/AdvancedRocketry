package passplease.advancedRocketry.gametest;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.recipe.PrecisionAssemblerRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler;

/**
 * Server-side GameTest cases for the unified multiblock construction path and the precision assembler.
 *
 * <p>The controller sits at (8, 2, 8) facing north. The default
 * {@code multiblock/precisionassemblingmachine.json} covers every offset in
 * {@code x[-3..0], y[0..2], z[-2..0]} except the controller itself (35 cells, 33 non-air members
 * and 2 air cells). The common layout places the seven wildcard cells in JSON order as energy
 * input, item input, item output and four structure blocks.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PrecisionAssemblerGameTests {
    private static final int OUTPUT_SLOT = PrecisionAssemblerRecipe.INPUTS;
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final Direction FACING = Direction.NORTH;

    private static final BlockPos ENERGY_INPUT = offset(-1, 0, 0);
    private static final BlockPos ITEM_INPUT = offset(-2, 0, 0);
    private static final BlockPos ITEM_OUTPUT = offset(-3, 0, 0);
    private static final BlockPos WILDCARD_A = offset(0, 0, -1);
    private static final BlockPos WILDCARD_B = offset(-3, 0, -1);
    private static final BlockPos WILDCARD_C = offset(0, 0, -2);
    private static final BlockPos WILDCARD_D = offset(-3, 0, -2);
    private static final BlockPos COIL_A = offset(-1, 0, -1);
    private static final BlockPos COIL_B = offset(-2, 0, -1);
    private static final BlockPos MOTOR_A = offset(-1, 0, -2);
    private static final BlockPos MOTOR_B = offset(-2, 0, -2);
    private static final BlockPos GLASS_A = offset(-1, 1, 0);
    private static final BlockPos GLASS_B = offset(-2, 1, 0);
    private static final BlockPos AIR_A = offset(-1, 1, -1);
    private static final BlockPos AIR_B = offset(-2, 1, -1);

    private static final BlockPos[] ALL_CELLS = buildCells();
    private static final BlockPos[] AIR_CELLS = { AIR_A, AIR_B };
    private static final BlockPos[] NON_AIR_MEMBERS = buildNonAirMembers();

    private static BlockPos offset(int right, int up, int forward) {
        return GameTestSupport.local(CONTROLLER, FACING, right, up, forward);
    }

    private static BlockPos[] buildCells() {
        BlockPos[] result = new BlockPos[35];
        int index = 0;
        for (int up = 0; up <= 2; up++) {
            for (int forward = 0; forward >= -2; forward--) {
                for (int right = 0; right >= -3; right--) {
                    if (up == 0 && forward == 0 && right == 0) continue;
                    result[index++] = offset(right, up, forward);
                }
            }
        }
        if (index != result.length) throw new IllegalStateException("unexpected cell count " + index);
        return result;
    }

    private static BlockPos[] buildNonAirMembers() {
        BlockPos[] result = new BlockPos[ALL_CELLS.length - AIR_CELLS.length];
        int index = 0;
        for (BlockPos pos : ALL_CELLS) {
            if (pos.equals(AIR_A) || pos.equals(AIR_B)) continue;
            result[index++] = pos;
        }
        if (index != result.length) throw new IllegalStateException("unexpected member count " + index);
        return result;
    }

    private static TilePrecisionAssembler place(GameTestHelper helper, Map<BlockPos, Block> overrides) {
        helper.setBlock(CONTROLLER, BlockRegister.PRECISION_ASSEMBLER.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, FACING));
        Map<BlockPos, Block> blocks = new LinkedHashMap<>();
        for (BlockPos pos : NON_AIR_MEMBERS) blocks.put(pos, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(ENERGY_INPUT, BlockRegister.ENERGY_INPUT_PORT.get());
        blocks.put(ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        blocks.put(ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        blocks.put(COIL_A, BlockRegister.COPPER_COIL.get());
        blocks.put(COIL_B, BlockRegister.COPPER_COIL.get());
        blocks.put(MOTOR_A, BlockRegister.MOTOR.get());
        blocks.put(MOTOR_B, BlockRegister.MOTOR.get());
        blocks.put(GLASS_A, Blocks.GLASS);
        blocks.put(GLASS_B, Blocks.GLASS);
        blocks.put(WILDCARD_A, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(WILDCARD_B, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(WILDCARD_C, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(WILDCARD_D, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(AIR_A, Blocks.AIR);
        blocks.put(AIR_B, Blocks.AIR);
        blocks.putAll(overrides);
        blocks.forEach((pos, block) -> helper.setBlock(pos, block));
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TilePrecisionAssembler place(GameTestHelper helper) {
        return place(helper, Map.of());
    }

    private static TilePrecisionAssembler assembled(GameTestHelper helper) {
        TilePrecisionAssembler machine = place(helper);
        helper.assertTrue(MultiBlockController.construct(machine), "assembler should assemble");
        return machine;
    }

    private static void assertAllUnbound(GameTestHelper helper) {
        helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                helper.absolutePos(CONTROLLER), null) == null, "controller should not be bound");
        for (BlockPos pos : ALL_CELLS) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == null, "position should not be bound: " + pos);
        }
    }

    private static void setBlockQuietly(GameTestHelper helper, BlockPos pos, BlockState state) {
        helper.getLevel().setBlock(helper.absolutePos(pos), state, Block.UPDATE_NONE);
    }

    /** Wraps the real controller only to count validate() invocations during a manual construct call. */
    private static final class CountingController implements MultiBlockController {
        private final TilePrecisionAssembler delegate;
        private int validateCalls;

        private CountingController(TilePrecisionAssembler delegate) {
            this.delegate = delegate;
        }

        @Override
        public Validation validate(ServerLevel level, Layout layout) {
            validateCalls++;
            return delegate.validate(level, layout);
        }

        @Override
        public void onAssembled(ServerLevel level, Layout layout) {
            delegate.onAssembled(level, layout);
        }

        @Override
        public Layout boundLayout() {
            return delegate.boundLayout();
        }

        @Override
        public ResourceLocation getMultiType() {
            return delegate.getMultiType();
        }

        @Override
        public void addStructListener(StructureListener listener) {
            delegate.addStructListener(listener);
        }

        @Override
        public BlockEntity getControllerBE() {
            return delegate.getControllerBE();
        }

        @Override
        public IItemHandler getItemHandler() {
            return delegate.getItemHandler();
        }

        @Override
        public IFluidHandler getFluidHandler() {
            return delegate.getFluidHandler();
        }

        @Override
        public IEnergyStorage getEnergyHandler() {
            return delegate.getEnergyHandler();
        }

        @Override
        public boolean constructed() {
            return delegate.constructed();
        }

        @Override
        public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
            delegate.onDeconstruct(level, pos, state);
        }

        @Override
        public void byChanged(ServerLevel level, BlockPos pos, BlockState previous, BlockState current) {
            delegate.byChanged(level, pos, previous, current);
        }

        @Override
        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public BlockEntityRenderer<?> getRenderer() {
            return null;
        }
    }

    // ------------------------------------------------------------ shared assembly rules

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void dataPackResolvesBeforeControllerValidate(GameTestHelper helper) {
        TilePrecisionAssembler machine = place(helper);
        helper.setBlock(GLASS_A, Blocks.AIR);
        CountingController counting = new CountingController(machine);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), counting) != MultiBlockController.Validation.VALID,
                "missing glass must fail before controller validate");
        helper.assertTrue(counting.validateCalls == 0,
                "validate must not be called when the data-pack layout does not match, got " + counting.validateCalls);
        assertAllUnbound(helper);
        helper.succeed();
    }

    private static void candidateRoleTest(GameTestHelper helper, Block candidate, ResourceLocation expectedRole) {
        helper.setBlock(CONTROLLER, BlockRegister.PRECISION_ASSEMBLER.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, FACING));
        BlockPos energy = offset(0, 0, 1);
        BlockPos input = offset(0, 1, 0);
        BlockPos output = offset(0, 1, 1);
        BlockPos choice = offset(1, 0, 0);
        helper.setBlock(energy, BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(input, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(output, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(choice, candidate);
        TilePrecisionAssembler machine = helper.getBlockEntity(CONTROLLER);
        helper.assertTrue(MultiBlockController.construct(machine), "candidate layout should assemble");
        Layout layout = machine.boundLayout();
        helper.assertTrue(layout != null, "layout should be bound");
        helper.assertTrue(layout.members().size() == 4, "candidate layout should resolve four members");
        Set<BlockPos> unique = new HashSet<>();
        int choiceCount = 0;
        ResourceLocation actualRole = null;
        for (var member : layout.members()) {
            helper.assertTrue(unique.add(member.pos()), "duplicate member position " + member.pos());
            if (member.pos().equals(helper.absolutePos(choice))) {
                choiceCount++;
                actualRole = member.option().role().orElse(null);
            }
        }
        helper.assertTrue(choiceCount == 1, "candidate position must appear exactly once, got " + choiceCount);
        helper.assertTrue(expectedRole.equals(actualRole),
                "expected candidate role " + expectedRole + ", got " + actualRole);
        for (BlockPos pos : List.of(energy, input, output, choice)) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == machine, "position should bind: " + pos);
        }
        if (expectedRole.equals(MultiblockPorts.ENERGY_INPUT)) {
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(choice), null) != null, "energy role should expose energy capability");
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(choice), null) == null, "energy role must not expose item capability");
        } else if (expectedRole.equals(MultiblockPorts.ITEM_INPUT)) {
            IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(choice), null);
            helper.assertTrue(handler != null, "item_input role should expose item capability");
            helper.assertTrue(handler.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                    "item_input role should accept insertion");
            helper.assertTrue(handler.extractItem(0, 1, false).isEmpty(),
                    "item_input role must not allow extraction");
        } else if (expectedRole.equals(MultiblockPorts.ITEM_OUTPUT)) {
            IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(choice), null);
            helper.assertTrue(handler != null, "item_output role should expose item capability");
            ItemStack rejected = handler.insertItem(0, new ItemStack(Items.IRON_INGOT), false);
            helper.assertTrue(rejected.is(Items.IRON_INGOT) && rejected.getCount() == 1,
                    "item_output role must reject insertion");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void candidateBlockPublishesItsRole(GameTestHelper helper) {
        candidateRoleTest(helper, Blocks.GLASS, MultiblockPorts.ITEM_INPUT);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void candidateTagPublishesItsRole(GameTestHelper helper) {
        candidateRoleTest(helper, Blocks.OAK_PLANKS, MultiblockPorts.ITEM_OUTPUT);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void candidateStructureTypePublishesItsRole(GameTestHelper helper) {
        candidateRoleTest(helper, BlockRegister.STRUCTURE_BLOCK.get(), MultiblockPorts.ENERGY_INPUT);
    }

    private static void rejectsMissingPort(GameTestHelper helper, BlockPos replaced, String label) {
        TilePrecisionAssembler machine = place(helper, Map.of(replaced, BlockRegister.STRUCTURE_BLOCK.get()));
        CountingController counting = new CountingController(machine);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), counting) != MultiBlockController.Validation.VALID,
                label + " missing must reject assembly");
        helper.assertTrue(counting.validateCalls >= 1, "validate should be invoked for a matching layout");
        assertAllUnbound(helper);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rejectsMissingEnergyInput(GameTestHelper helper) {
        rejectsMissingPort(helper, ENERGY_INPUT, "energy input");
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rejectsMissingItemInput(GameTestHelper helper) {
        rejectsMissingPort(helper, ITEM_INPUT, "item input");
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rejectsMissingItemOutput(GameTestHelper helper) {
        rejectsMissingPort(helper, ITEM_OUTPUT, "item output");
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void assemblesWithoutFluidPorts(GameTestHelper helper) {
        TilePrecisionAssembler machine = place(helper);
        helper.assertTrue(MultiBlockController.construct(machine), "default assembler layout should assemble");
        Layout layout = machine.boundLayout();
        helper.assertTrue(layout != null && layout.members().size() == 33,
                "layout should contain 33 non-air members, got " + (layout == null ? -1 : layout.members().size()));
        helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                helper.absolutePos(CONTROLLER), null) == machine, "controller should bind");
        for (BlockPos pos : NON_AIR_MEMBERS) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == machine, "member should bind: " + pos);
        }
        for (BlockPos pos : AIR_CELLS) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == null, "air cell must not bind: " + pos);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void optionalFluidPortsAssembleAndKeepRequiredPorts(GameTestHelper helper) {
        TilePrecisionAssembler machine = place(helper, Map.of(
                WILDCARD_A, BlockRegister.FLUID_INPUT_PORT.get(),
                WILDCARD_B, BlockRegister.FLUID_OUTPUT_PORT.get()));
        helper.assertTrue(MultiBlockController.construct(machine), "fluid ports should remain optional members");
        Layout layout = machine.boundLayout();
        helper.assertTrue(layout != null, "layout should bind");
        ResourceLocation fluidInputRole = null;
        ResourceLocation fluidOutputRole = null;
        for (var member : layout.members()) {
            if (member.pos().equals(helper.absolutePos(WILDCARD_A))) fluidInputRole = member.option().role().orElse(null);
            if (member.pos().equals(helper.absolutePos(WILDCARD_B))) fluidOutputRole = member.option().role().orElse(null);
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    member.pos(), null) == machine, "member should bind: " + member.pos());
        }
        helper.assertTrue(MultiblockPorts.FLUID_INPUT.equals(fluidInputRole),
                "fluid input role missing, got " + fluidInputRole);
        helper.assertTrue(MultiblockPorts.FLUID_OUTPUT.equals(fluidOutputRole),
                "fluid output role missing, got " + fluidOutputRole);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_INPUT), null) != null, "item input should still work");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_OUTPUT), null) != null, "item output should still work");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(ENERGY_INPUT), null) != null, "energy input should still work");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void swappingPortsRebindsRolesAndInvalidatesOldHandlers(GameTestHelper helper) {
        TilePrecisionAssembler machine = assembled(helper);
        IItemHandler oldInput = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_INPUT), null);
        IItemHandler oldOutput = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ITEM_OUTPUT), null);
        helper.assertTrue(oldInput != null && oldOutput != null, "both item ports should initially expose capabilities");
        machine.getMenuInventory().setStackInSlot(OUTPUT_SLOT, new ItemStack(Items.IRON_INGOT, 2));

        // Swap the physical port blocks without neighbour updates; the controller rebinds on its next tick.
        setBlockQuietly(helper, ITEM_INPUT, BlockRegister.ITEM_OUTPUT_PORT.get().defaultBlockState());
        setBlockQuietly(helper, ITEM_OUTPUT, BlockRegister.ITEM_INPUT_PORT.get().defaultBlockState());

        helper.runAfterDelay(2, () -> {
            IItemHandler newOutput = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(ITEM_INPUT), null);
            IItemHandler newInput = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    helper.absolutePos(ITEM_OUTPUT), null);
            helper.assertTrue(newOutput != null && newInput != null,
                    "swapped positions should still expose capabilities");
            helper.assertTrue(newInput.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                    "new input position should accept items");
            helper.assertTrue(newInput.extractItem(0, 1, false).isEmpty(),
                    "new input position must not allow extraction");
            ItemStack extracted = newOutput.extractItem(OUTPUT_SLOT, 1, false);
            helper.assertTrue(extracted.is(Items.IRON_INGOT) && extracted.getCount() == 1,
                    "new output position should extract from the output slot, got " + extracted);
            ItemStack rejected = newOutput.insertItem(0, new ItemStack(Items.STONE), false);
            helper.assertTrue(rejected.is(Items.STONE) && rejected.getCount() == 1,
                    "new output position must reject insertion");
            ItemStack staleInput = oldInput.insertItem(0, new ItemStack(Items.DIRT), false);
            helper.assertTrue(staleInput.is(Items.DIRT) && staleInput.getCount() == 1,
                    "old input handler must not insert under its previous role");
            helper.assertTrue(oldOutput.extractItem(OUTPUT_SLOT, 1, false).isEmpty(),
                    "old output handler must not extract under its previous role");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.IRON_INGOT),
                    "new input inserted into machine input slot");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(OUTPUT_SLOT).is(Items.IRON_INGOT)
                    && machine.getMenuInventory().getStackInSlot(OUTPUT_SLOT).getCount() == 1,
                    "output extraction should leave one iron ingot in the output slot");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void triesDefinitionsInOrderAfterInvalidRole(GameTestHelper helper) {
        TilePrecisionAssembler machine = place(helper);
        CountingController counting = new CountingController(machine);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), counting) == MultiBlockController.Validation.VALID,
                "second matching definition should assemble after first definition fails validation");
        helper.assertTrue(counting.validateCalls == 2,
                "expected two validate calls (first invalid then valid), got " + counting.validateCalls);
        Layout layout = counting.boundLayout();
        helper.assertTrue(layout != null, "second definition should publish bindings");
        helper.assertTrue(layout.definition().controller().isEmpty(),
                "successful layout should come from default definition without explicit controller field");
        helper.assertTrue(layout.members().size() == 33, "expected 33 members, got " + layout.members().size());
        ResourceLocation outputRole = null;
        Set<BlockPos> unique = new HashSet<>();
        for (var member : layout.members()) {
            helper.assertTrue(unique.add(member.pos()), "duplicate member position " + member.pos());
            if (member.pos().equals(helper.absolutePos(ITEM_OUTPUT))) outputRole = member.option().role().orElse(null);
        }
        helper.assertTrue(MultiblockPorts.ITEM_OUTPUT.equals(outputRole),
                "default definition should supply item_output role, got " + outputRole);
        helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                helper.absolutePos(CONTROLLER), null) == counting, "controller should bind to counting wrapper");
        for (BlockPos pos : NON_AIR_MEMBERS) {
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == counting, "member should bind to counting wrapper: " + pos);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------ recipes

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void defaultRecipesLoadWithPrecisionAssemblerSerializer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<RecipeHolder<PrecisionAssemblerRecipe>> recipes = level.getRecipeManager()
                .getAllRecipesFor(RecipeRegister.PRECISION_ASSEMBLER_RECIPE.get());
        Set<ResourceLocation> ids = new HashSet<>();
        for (RecipeHolder<PrecisionAssemblerRecipe> holder : recipes) {
            ids.add(holder.id());
            helper.assertTrue(holder.value().getSerializer() == PrecisionAssemblerRecipe.serializer(),
                    "unexpected serializer for " + holder.id() + ": " + holder.value().getSerializer());
        }
        String[] names = {
                "basic_circuit_plate", "advanced_circuit_plate", "control_io_circuit",
                "item_io_circuit", "liquid_io_circuit", "tracking_circuit", "blocklens"
        };
        for (String name : names) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "precisionassembler/" + name);
            helper.assertTrue(ids.contains(id), "missing precisionassembler recipe " + id + ", loaded=" + ids);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void unmatchedRecipeDoesNotConsumeInputsOrEnergy(GameTestHelper helper) {
        TilePrecisionAssembler machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.GOLD_INGOT));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(Items.REDSTONE));
        machine.getMenuInventory().setStackInSlot(2, new ItemStack(Items.STONE));
        MachineGameTestSupport.charge(machine, 90000);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).is(Items.GOLD_INGOT)
                    && machine.getMenuInventory().getStackInSlot(0).getCount() == 1, "gold ingot should remain");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).is(Items.REDSTONE)
                    && machine.getMenuInventory().getStackInSlot(1).getCount() == 1, "redstone should remain");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).is(Items.STONE)
                    && machine.getMenuInventory().getStackInSlot(2).getCount() == 1, "stone should remain");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(OUTPUT_SLOT).isEmpty(), "no output should be made");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 90000,
                    "energy must not be consumed, got " + machine.getEnergyHandler().getEnergyStored());
            helper.assertTrue(machine.getProgress() == 0, "progress must stay zero");
            helper.succeed();
        });
    }

    private static void recipeTest(GameTestHelper helper, ItemStack slot0, ItemStack slot1, ItemStack slot2,
                                   int ticks, int energyPerTick, ItemStack expected) {
        TilePrecisionAssembler machine = assembled(helper);
        machine.getMenuInventory().setStackInSlot(0, slot0);
        machine.getMenuInventory().setStackInSlot(1, slot1);
        machine.getMenuInventory().setStackInSlot(2, slot2);
        MachineGameTestSupport.charge(machine, ticks * energyPerTick);
        MachineGameTestSupport.trackWork(helper, machine, 0, 0, (h, m, tick, energy, consumed) -> {
            h.assertTrue(consumed == energyPerTick,
                    "each work tick should consume " + energyPerTick + " FE, got " + consumed + " on tick " + tick);
            if (tick < ticks) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(OUTPUT_SLOT).isEmpty(),
                        "no output before tick " + ticks + ", found at " + tick);
                return false;
            }
            if (tick > ticks) {
                throw new IllegalStateException("recipe took longer than " + ticks + " work ticks");
            }
            ItemStack output = m.getMenuInventory().getStackInSlot(OUTPUT_SLOT);
            h.assertTrue(output.is(expected.getItem()) && output.getCount() == expected.getCount(),
                    "expected " + expected + ", got " + output);
            for (int slot = 0; slot < PrecisionAssemblerRecipe.INPUTS; slot++) {
                h.assertTrue(m.getMenuInventory().getStackInSlot(slot).isEmpty(),
                        "input slot " + slot + " should be consumed, got " + m.getMenuInventory().getStackInSlot(slot));
            }
            h.assertTrue(energy == 0, "expected 0 FE remaining, got " + energy);
            h.succeed();
            return true;
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 960)
    public static void assemblesBasicCircuitPlate(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.REDSTONE),
                new ItemStack(ItemRegister.WAFER.get()), 900, 100,
                new ItemStack(ItemRegister.BASIC_CIRCUIT_PLATE.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 960)
    public static void assemblesAdvancedCircuitPlate(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.REDSTONE_BLOCK),
                new ItemStack(ItemRegister.WAFER.get()), 900, 100,
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT_PLATE.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 260)
    public static void assemblesControlCircuit(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(Items.REDSTONE),
                MachineGameTestSupport.rolled("copper", "plate"),
                MachineGameTestSupport.rolled("steel", "plate"), 200, 10,
                new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 260)
    public static void assemblesItemIoCircuit(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(Items.REDSTONE),
                MachineGameTestSupport.rolled("gold", "plate"),
                MachineGameTestSupport.rolled("steel", "plate"), 200, 10,
                new ItemStack(ItemRegister.ITEM_IO_CIRCUIT.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 260)
    public static void assemblesLiquidIoCircuit(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(Items.REDSTONE), new ItemStack(Items.LAPIS_LAZULI),
                MachineGameTestSupport.rolled("steel", "plate"), 200, 10,
                new ItemStack(ItemRegister.LIQUID_IO_CIRCUIT.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 960)
    public static void assemblesTrackingCircuit(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(Items.REDSTONE), new ItemStack(Items.ENDER_EYE),
                new ItemStack(ItemRegister.BASIC_CIRCUIT_PLATE.get()), 900, 50,
                new ItemStack(ItemRegister.TRACKING_CIRCUIT.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 160)
    public static void assemblesLensBlockAndConsumesLenses(GameTestHelper helper) {
        recipeTest(helper, new ItemStack(ItemRegister.IRON_ROD.get()),
                new ItemStack(ItemRegister.LENS.get(), 3), new ItemStack(Items.GLASS, 3),
                100, 1, new ItemStack(BlockRegister.LENS.get()));
    }
}
