package passplease.advancedRocketry.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import passplease.advancedRocketry.material.Materials;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockSmallPlatePress;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.tile.TileFluidTank;
import passplease.advancedRocketry.tile.atmosphere.TileGasChargePad;
import passplease.advancedRocketry.tile.multiblock.machine.ProcessingMachine;
import passplease.advancedRocketry.tile.multiblock.machine.TileElectricArcFurnace;
import passplease.advancedRocketry.tile.multiblock.machine.TileLathe;
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler;
import passplease.advancedRocketry.tile.multiblock.machine.TileRollingMachine;

/**
 * Server-side GameTests for the remaining legacy machine/crafting-chain items listed in TODO.md
 * "旧版遗漏物品与加工链复核" (lines 1865-1896).
 *
 * <p>Long machine jobs are advanced by synchronously calling the real
 * {@link ProcessingMachine#tick(ServerLevel)} method once per effective work tick; energy is
 * topped up only when the buffer cannot pay the next tick and each tick's exact energy drop is
 * asserted. Vanilla furnace smelting uses {@link AbstractFurnaceBlockEntity#serverTick} in the
 * same synchronous way. Short rejection and interaction tests use real scheduled ticks.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LegacyMachineGameTests {
    private static final BlockPos SIMPLE_POS = new BlockPos(5, 2, 5);
    private static final BlockPos SIMPLE_NORTH = new BlockPos(5, 2, 4);

    // ------------------------------------------------------------ precision assembler layout

    private static final BlockPos PRECISION_CONTROLLER = new BlockPos(8, 2, 8);
    private static final Direction PRECISION_FACING = Direction.NORTH;
    private static final BlockPos PRECISION_ENERGY_INPUT = precisionOffset(-1, 0, 0);
    private static final BlockPos PRECISION_ITEM_INPUT = precisionOffset(-2, 0, 0);
    private static final BlockPos PRECISION_ITEM_OUTPUT = precisionOffset(-3, 0, 0);
    private static final BlockPos PRECISION_WILDCARD_A = precisionOffset(0, 0, -1);
    private static final BlockPos PRECISION_WILDCARD_B = precisionOffset(-3, 0, -1);
    private static final BlockPos PRECISION_WILDCARD_C = precisionOffset(0, 0, -2);
    private static final BlockPos PRECISION_WILDCARD_D = precisionOffset(-3, 0, -2);
    private static final BlockPos PRECISION_COIL_A = precisionOffset(-1, 0, -1);
    private static final BlockPos PRECISION_COIL_B = precisionOffset(-2, 0, -1);
    private static final BlockPos PRECISION_MOTOR_A = precisionOffset(-1, 0, -2);
    private static final BlockPos PRECISION_MOTOR_B = precisionOffset(-2, 0, -2);
    private static final BlockPos PRECISION_GLASS_A = precisionOffset(-1, 1, 0);
    private static final BlockPos PRECISION_GLASS_B = precisionOffset(-2, 1, 0);
    private static final BlockPos PRECISION_AIR_A = precisionOffset(-1, 1, -1);
    private static final BlockPos PRECISION_AIR_B = precisionOffset(-2, 1, -1);
    private static final BlockPos[] PRECISION_ALL_CELLS = buildPrecisionCells();
    private static final BlockPos[] PRECISION_AIR_CELLS = { PRECISION_AIR_A, PRECISION_AIR_B };
    private static final BlockPos[] PRECISION_NON_AIR_MEMBERS = buildPrecisionNonAirMembers();

    // ------------------------------------------------------------ rolling machine layout

    private static final BlockPos ROLLING_CONTROLLER = new BlockPos(8, 2, 8);
    private static final Direction ROLLING_FACING = Direction.NORTH;
    private static final BlockPos ROLLING_ENERGY = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, 1, 0, 0);
    private static final BlockPos ROLLING_ITEM_INPUT = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, -1, 0, 0);
    private static final BlockPos ROLLING_ITEM_OUTPUT = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, -1, 0, -2);
    private static final BlockPos ROLLING_FLUID_INPUT = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, 0, 0, -2);
    private static final BlockPos ROLLING_MOTOR_A = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, 0, 0, -1);
    private static final BlockPos ROLLING_MOTOR_B = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, -1, 0, -1);
    private static final BlockPos ROLLING_STEEL_A = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, -2, 1, -2);
    private static final BlockPos ROLLING_STEEL_B = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, -2, 0, -1);
    private static final BlockPos ROLLING_STEEL_C = GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, -2, 0, -2);
    private static final int[][] ROLLING_STRUCTURE = {
            {1, 1, -1}, {0, 1, -1}, {-1, 1, -1}, {-2, 1, -1}, {-3, 1, -1},
            {1, 1, -2}, {0, 1, -2}, {-1, 1, -2}, {-3, 1, -2},
            {1, 0, -1}, {-3, 0, -1},
            {1, 0, -2}, {-3, 0, -2}
    };

    // ------------------------------------------------------------ electric arc furnace layout

    private static final BlockPos ARC_CONTROLLER = new BlockPos(8, 2, 8);
    private static final BlockPos ARC_ITEM_INPUT_OFFSET = new BlockPos(-1, 0, 0);
    private static final BlockPos ARC_ITEM_OUTPUT_OFFSET = new BlockPos(1, 0, 0);
    private static final BlockPos ARC_FLUID_INPUT_OFFSET = new BlockPos(2, 0, -1);
    private static final BlockPos ARC_FLUID_OUTPUT_OFFSET = new BlockPos(-2, 0, -1);
    private static final BlockPos ARC_COIL_OFFSET = new BlockPos(1, 2, -1);
    private static final BlockPos ARC_FIXED_BRICK_OFFSET = new BlockPos(2, 2, -1);
    private static final BlockPos ARC_CHAMBER_AIR_OFFSET = new BlockPos(0, 2, -2);
    private static final BlockPos[] ARC_ENERGY_OFFSETS = {
            new BlockPos(1, 3, -1), new BlockPos(-1, 3, -1), new BlockPos(0, 3, -3)
    };
    private static final BlockPos[] ARC_TOP_CORNER_OFFSETS = {
            new BlockPos(-2, 3, 0), new BlockPos(2, 3, 0),
            new BlockPos(-2, 3, -4), new BlockPos(2, 3, -4)
    };

    private enum ArcKind { AIR, ENERGY, COIL, BRICK, ANY }

    private record ArcCell(BlockPos offset, ArcKind kind, String tag) {}

    private static final List<ArcCell> ARC_CELLS = loadArcCells();

    // ------------------------------------------------------------ lathe layout

    private static final BlockPos LATHE_CONTROLLER = new BlockPos(8, 2, 8);
    private static final BlockPos LATHE_MOTOR = new BlockPos(7, 2, 8);
    private static final BlockPos LATHE_ITEM_INPUT = new BlockPos(5, 2, 8);
    private static final BlockPos LATHE_ITEM_OUTPUT = new BlockPos(5, 1, 8);
    private static final BlockPos LATHE_ENERGY_INPUT = new BlockPos(8, 1, 8);
    private static final BlockPos LATHE_STRUCTURE_A = new BlockPos(7, 1, 8);
    private static final BlockPos LATHE_STRUCTURE_B = new BlockPos(6, 1, 8);

    // ------------------------------------------------------------ plate press layout

    private static final BlockPos PRESS = new BlockPos(5, 4, 5);
    private static final BlockPos PRESS_INPUT = new BlockPos(5, 3, 5);
    private static final BlockPos PRESS_BASE = new BlockPos(5, 2, 5);

    // ------------------------------------------------------------ fluid tank layout

    private static final BlockPos TANK_SOURCE = new BlockPos(4, 2, 4);
    private static final BlockPos TANK_TARGET = new BlockPos(6, 2, 4);

    // ------------------------------------------------------------ shared lookup helpers

    private static Item tagItem(String tagPath) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", tagPath));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException("required tag c:" + tagPath + " is empty in the current runtime");
        }
        return holders.iterator().next().value();
    }

    private static Item materialItem(String metal, String form) {
        for (ItemRegister.RolledMetal entry : ItemRegister.MATERIAL_ITEMS) {
            if (entry.metal().equals(metal) && entry.form().equals(form)) return entry.item().get();
        }
        throw new IllegalStateException("missing material item " + metal + "_" + form);
    }

    private static Item ingotItem(String metal) {
        return switch (metal) {
            case "iron" -> Items.IRON_INGOT;
            case "gold" -> Items.GOLD_INGOT;
            case "copper" -> Items.COPPER_INGOT;
            case "silicon" -> ItemRegister.SILICON_INGOT.get();
            default -> materialItem(metal, "ingot");
        };
    }

    private static Block materialBlock(String metal) {
        Block block = BlockRegister.MATERIAL_BLOCKS.get(metal + "_block").get();
        return block;
    }

    private static Block materialOre(String name) {
        return BlockRegister.MATERIAL_BLOCKS.get(name + "_ore").get();
    }

    // ------------------------------------------------------------ machine layout helpers

    private static BlockPos precisionOffset(int right, int up, int forward) {
        return GameTestSupport.local(PRECISION_CONTROLLER, PRECISION_FACING, right, up, forward);
    }

    private static BlockPos[] buildPrecisionCells() {
        BlockPos[] result = new BlockPos[35];
        int index = 0;
        for (int up = 0; up <= 2; up++) {
            for (int forward = 0; forward >= -2; forward--) {
                for (int right = 0; right >= -3; right--) {
                    if (up == 0 && forward == 0 && right == 0) continue;
                    result[index++] = precisionOffset(right, up, forward);
                }
            }
        }
        if (index != result.length) throw new IllegalStateException("unexpected precision cell count " + index);
        return result;
    }

    private static BlockPos[] buildPrecisionNonAirMembers() {
        BlockPos[] result = new BlockPos[PRECISION_ALL_CELLS.length - PRECISION_AIR_CELLS.length];
        int index = 0;
        for (BlockPos pos : PRECISION_ALL_CELLS) {
            if (pos.equals(PRECISION_AIR_A) || pos.equals(PRECISION_AIR_B)) continue;
            result[index++] = pos;
        }
        if (index != result.length) throw new IllegalStateException("unexpected precision member count " + index);
        return result;
    }

    private static TilePrecisionAssembler placePrecisionAssembler(GameTestHelper helper) {
        helper.setBlock(PRECISION_CONTROLLER, BlockRegister.PRECISION_ASSEMBLER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, PRECISION_FACING));
        Map<BlockPos, Block> blocks = new LinkedHashMap<>();
        for (BlockPos pos : PRECISION_NON_AIR_MEMBERS) blocks.put(pos, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PRECISION_ENERGY_INPUT, BlockRegister.ENERGY_INPUT_PORT.get());
        blocks.put(PRECISION_ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        blocks.put(PRECISION_ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        blocks.put(PRECISION_COIL_A, BlockRegister.COPPER_COIL.get());
        blocks.put(PRECISION_COIL_B, BlockRegister.COPPER_COIL.get());
        blocks.put(PRECISION_MOTOR_A, BlockRegister.MOTOR.get());
        blocks.put(PRECISION_MOTOR_B, BlockRegister.MOTOR.get());
        blocks.put(PRECISION_GLASS_A, Blocks.GLASS);
        blocks.put(PRECISION_GLASS_B, Blocks.GLASS);
        blocks.put(PRECISION_WILDCARD_A, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PRECISION_WILDCARD_B, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PRECISION_WILDCARD_C, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PRECISION_WILDCARD_D, BlockRegister.STRUCTURE_BLOCK.get());
        blocks.put(PRECISION_AIR_A, Blocks.AIR);
        blocks.put(PRECISION_AIR_B, Blocks.AIR);
        blocks.forEach((pos, block) -> helper.setBlock(pos, block));
        return helper.getBlockEntity(PRECISION_CONTROLLER);
    }

    private static TilePrecisionAssembler assembledPrecisionAssembler(GameTestHelper helper) {
        TilePrecisionAssembler machine = placePrecisionAssembler(helper);
        helper.assertTrue(MultiBlockController.construct(machine), "precision assembler should assemble");
        return machine;
    }

    private static TileRollingMachine placeRollingMachine(GameTestHelper helper) {
        helper.setBlock(ROLLING_CONTROLLER, BlockRegister.ROLLING_MACHINE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, ROLLING_FACING));
        for (int[] offset : ROLLING_STRUCTURE)
            helper.setBlock(GameTestSupport.local(ROLLING_CONTROLLER, ROLLING_FACING, offset[0], offset[1], offset[2]),
                    BlockRegister.STRUCTURE_BLOCK.get());
        helper.setBlock(ROLLING_ENERGY, BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(ROLLING_ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(ROLLING_ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(ROLLING_FLUID_INPUT, BlockRegister.FLUID_INPUT_PORT.get());
        helper.setBlock(ROLLING_MOTOR_A, BlockRegister.MOTOR.get());
        helper.setBlock(ROLLING_MOTOR_B, BlockRegister.MOTOR.get());
        helper.setBlock(ROLLING_STEEL_A, BlockRegister.STEEL_BLOCK.get());
        helper.setBlock(ROLLING_STEEL_B, BlockRegister.STEEL_BLOCK.get());
        helper.setBlock(ROLLING_STEEL_C, BlockRegister.STEEL_BLOCK.get());
        return helper.getBlockEntity(ROLLING_CONTROLLER);
    }

    private static TileRollingMachine assembledRollingMachine(GameTestHelper helper) {
        TileRollingMachine machine = placeRollingMachine(helper);
        helper.assertTrue(MultiBlockController.construct(machine), "rolling machine should assemble");
        return machine;
    }

    private static List<ArcCell> loadArcCells() {
        String resource = "/data/advancedrocketry/multiblock/arcfurnace.json";
        try (InputStreamReader reader = new InputStreamReader(
                LegacyMachineGameTests.class.getResourceAsStream(resource), StandardCharsets.UTF_8)) {
            JsonObject root = GsonHelper.parse(reader);
            JsonArray array = GsonHelper.getAsJsonArray(root, "cells");
            List<ArcCell> cells = new ArrayList<>();
            for (JsonElement element : array) {
                JsonObject obj = element.getAsJsonObject();
                JsonArray offset = GsonHelper.getAsJsonArray(obj, "offset");
                BlockPos pos = new BlockPos(offset.get(0).getAsInt(), offset.get(1).getAsInt(), offset.get(2).getAsInt());
                ArcKind kind;
                String tag = "";
                if (GsonHelper.getAsBoolean(obj, "air", false)) {
                    kind = ArcKind.AIR;
                } else if (obj.has("any_of")) {
                    kind = ArcKind.ANY;
                } else if (obj.has("structure_type")) {
                    kind = ArcKind.ENERGY;
                } else {
                    tag = GsonHelper.getAsString(obj, "tag", "");
                    kind = tag.equals("advancedrocketry:coils") ? ArcKind.COIL : ArcKind.BRICK;
                }
                cells.add(new ArcCell(pos, kind, tag));
            }
            return List.copyOf(cells);
        } catch (IOException | RuntimeException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static BlockPos arcWorldPos(Direction facing, BlockPos offset) {
        return GameTestSupport.local(ARC_CONTROLLER, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    private static TileElectricArcFurnace placeArcFurnace(GameTestHelper helper, Direction facing) {
        helper.setBlock(ARC_CONTROLLER, BlockRegister.ELECTRIC_ARC_FURNACE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        for (ArcCell cell : ARC_CELLS) {
            BlockPos pos = arcWorldPos(facing, cell.offset());
            if (cell.kind() == ArcKind.AIR) {
                helper.setBlock(pos, Blocks.AIR);
                continue;
            }
            Block block = switch (cell.kind()) {
                case ENERGY -> BlockRegister.ENERGY_INPUT_PORT.get();
                case COIL -> BlockRegister.COPPER_COIL.get();
                case BRICK -> BlockRegister.BLAST_BRICK.get();
                case ANY -> cell.offset().equals(ARC_ITEM_INPUT_OFFSET) ? BlockRegister.ITEM_INPUT_PORT.get()
                        : cell.offset().equals(ARC_ITEM_OUTPUT_OFFSET) ? BlockRegister.ITEM_OUTPUT_PORT.get()
                        : BlockRegister.BLAST_BRICK.get();
                default -> throw new IllegalStateException("unexpected arcfurnace cell kind " + cell.kind());
            };
            helper.setBlock(pos, block);
        }
        return helper.getBlockEntity(ARC_CONTROLLER);
    }

    private static TileElectricArcFurnace assembledArcFurnace(GameTestHelper helper) {
        TileElectricArcFurnace machine = placeArcFurnace(helper, Direction.NORTH);
        helper.assertTrue(MultiBlockController.construct(machine), "arc furnace should assemble facing north");
        return machine;
    }

    private static IEnergyStorage arcEnergyAt(GameTestHelper helper, BlockPos offset) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(arcWorldPos(Direction.NORTH, offset)), null);
    }

    private static TileLathe placeLathe(GameTestHelper helper) {
        helper.setBlock(LATHE_CONTROLLER, BlockRegister.LATHE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.setBlock(LATHE_MOTOR, BlockRegister.MOTOR.get());
        helper.setBlock(LATHE_ITEM_INPUT, BlockRegister.ITEM_INPUT_PORT.get());
        helper.setBlock(LATHE_ITEM_OUTPUT, BlockRegister.ITEM_OUTPUT_PORT.get());
        helper.setBlock(LATHE_ENERGY_INPUT, BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(LATHE_STRUCTURE_A, BlockRegister.STRUCTURE_BLOCK.get());
        helper.setBlock(LATHE_STRUCTURE_B, BlockRegister.STRUCTURE_BLOCK.get());
        return helper.getBlockEntity(LATHE_CONTROLLER);
    }

    private static TileLathe assembledLathe(GameTestHelper helper) {
        TileLathe lathe = placeLathe(helper);
        helper.assertTrue(MultiBlockController.construct(lathe), "lathe assembly should succeed");
        return lathe;
    }

    // ------------------------------------------------------------ synchronous work driver

    /**
     * Runs a machine recipe by calling the real machine tick synchronously until the expected
     * number of effective work ticks has elapsed. Each tick must consume exactly energyPerTick FE;
     * energy is replenished only when the buffer cannot pay for the next tick.
     */
    private static void runRecipeSynchronously(GameTestHelper helper, ProcessingMachine machine,
                                               int expectedTicks, int energyPerTick,
                                               Item expectedItem, int expectedCount) {
        var inventory = machine.getMenuInventory();
        int outputSlot = inventory.getSlots() - 1;
        helper.assertTrue(outputSlot > 0, "machine should expose input slots and an output slot");
        helper.assertTrue(inventory.getStackInSlot(outputSlot).isEmpty(), "output slot should start empty");
        for (int tick = 1; tick <= expectedTicks; tick++) {
            IEnergyStorage storage = machine.getEnergyHandler();
            if (storage.getEnergyStored() < energyPerTick) {
                int received = storage.receiveEnergy(energyPerTick, false);
                helper.assertTrue(received == energyPerTick,
                        "could not replenish " + energyPerTick + " FE before tick " + tick + ", received " + received);
            }
            int before = storage.getEnergyStored();
            machine.tick(helper.getLevel());
            int after = storage.getEnergyStored();
            helper.assertTrue(before - after == energyPerTick,
                    "tick " + tick + " should consume exactly " + energyPerTick + " FE, consumed "
                            + (before - after) + " (before=" + before + ", after=" + after + ")");
            if (tick < expectedTicks) {
                helper.assertTrue(inventory.getStackInSlot(outputSlot).isEmpty(),
                        "output must remain empty before work tick " + expectedTicks + ", but appeared at " + tick);
            }
        }
        ItemStack produced = inventory.getStackInSlot(outputSlot);
        helper.assertTrue(produced.is(expectedItem) && produced.getCount() == expectedCount,
                "expected " + expectedItem + " x" + expectedCount + " after " + expectedTicks
                        + " work ticks, got " + produced);
        for (int slot = 0; slot < outputSlot; slot++) {
            helper.assertTrue(inventory.getStackInSlot(slot).isEmpty(),
                    "input slot " + slot + " should be fully consumed after one batch, got "
                            + inventory.getStackInSlot(slot));
        }
    }

    private static void runPrecisionRecipe(GameTestHelper helper, int ticks, int energyPerTick,
                                           Item expected, int outputCount, ItemStack... inputs) {
        TilePrecisionAssembler machine = assembledPrecisionAssembler(helper);
        var inventory = machine.getMenuInventory();
        helper.assertTrue(inventory.getSlots() == 6,
                "precision assembler should have 5 input slots and 1 output slot, got " + inventory.getSlots());
        for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
        for (int slot = 0; slot < inputs.length; slot++) inventory.setStackInSlot(slot, inputs[slot]);
        runRecipeSynchronously(helper, machine, ticks, energyPerTick, expected, outputCount);
    }

    private static void runRollingRecipe(GameTestHelper helper, String sheetMetal, int ticks,
                                         int energyPerTick, Item expectedTank) {
        TileRollingMachine machine = assembledRollingMachine(helper);
        ItemStack sheet = MachineGameTestSupport.rolled(sheetMetal, "sheet");
        helper.assertFalse(sheet.isEmpty(), sheetMetal + " sheet item should exist");
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(sheet.getItem(), 2));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 100));
        runRecipeSynchronously(helper, machine, ticks, energyPerTick, expectedTank, 1);
        helper.assertTrue(machine.getFluidHandler().getFluidInTank(0).isEmpty(),
                "rolling machine should consume exactly 100 mB water, got " + machine.getFluidHandler().getFluidInTank(0));
    }

    private static void runArcRecipe(GameTestHelper helper, int ticks, int energyPerTick,
                                     Item expected, int outputCount, ItemStack first, ItemStack second) {
        TileElectricArcFurnace machine = assembledArcFurnace(helper);
        for (BlockPos offset : ARC_ENERGY_OFFSETS) {
            helper.assertTrue(arcEnergyAt(helper, offset) != null,
                    "arc furnace requires all three energy ports, missing at " + offset);
        }
        var inventory = machine.getMenuInventory();
        helper.assertTrue(inventory.getSlots() == 3,
                "arc furnace should have two input slots and one output slot, got " + inventory.getSlots());
        for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
        inventory.setStackInSlot(0, first);
        inventory.setStackInSlot(1, second);
        runRecipeSynchronously(helper, machine, ticks, energyPerTick, Materials.replacement(expected), outputCount);
    }

    // ============================================================ precisionassembler (TODO 1865-1871)

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerNuclearcore(GameTestHelper helper) {
        runPrecisionRecipe(helper, 2000, 250, BlockRegister.NUCLEAR_CORE.get().asItem(), 1,
                new ItemStack(BlockRegister.ADVANCED_STRUCTURE_BLOCK.get()),
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                new ItemStack(tagItem("plates/steel"), 8),
                new ItemStack(tagItem("gems/dilithium"), 32));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerAtmanalyser(GameTestHelper helper) {
        runPrecisionRecipe(helper, 1000, 1, ItemRegister.ATMOSPHERE_ANALYZER.get(), 1,
                new ItemStack(tagItem("batteries/basic")),
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                new ItemStack(tagItem("user_interfaces")),
                new ItemStack(ItemRegister.LENS.get()),
                new ItemStack(tagItem("plates/tin")));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerBionicLegs(GameTestHelper helper) {
        runPrecisionRecipe(helper, 200, 1, ItemRegister.BIONIC_LEGS.get(), 1,
                new ItemStack(tagItem("motors")),
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerAntiFogVisor(GameTestHelper helper) {
        runPrecisionRecipe(helper, 200, 1, ItemRegister.ANTI_FOG_VISOR.get(), 1,
                new ItemStack(tagItem("batteries/basic")),
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                new ItemStack(ItemRegister.LENS.get()));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerFlightSpeedUpgrade(GameTestHelper helper) {
        runPrecisionRecipe(helper, 200, 1, ItemRegister.FLIGHT_SPEED_UPGRADE.get(), 1,
                new ItemStack(tagItem("gems/diamond")),
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                new ItemStack(Items.FIRE_CHARGE));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerHoverUpgrade(GameTestHelper helper) {
        runPrecisionRecipe(helper, 200, 1, ItemRegister.HOVER_UPGRADE.get(), 1,
                new ItemStack(tagItem("dusts/redstone")),
                new ItemStack(ItemRegister.BASIC_CIRCUIT.get()),
                new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                new ItemStack(Items.REDSTONE_TORCH));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachinePrecisionAssemblerLandingBoots(GameTestHelper helper) {
        runPrecisionRecipe(helper, 200, 1, ItemRegister.LANDING_BOOTS.get(), 1,
                new ItemStack(Items.FEATHER),
                new ItemStack(ItemRegister.ADVANCED_CIRCUIT.get()),
                new ItemStack(ItemRegister.CONTROL_IO_CIRCUIT.get()),
                new ItemStack(Items.LEATHER_BOOTS));
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void legacyMachinePrecisionAssemblerCoreRejectsShortDilithium(GameTestHelper helper) {
        TilePrecisionAssembler machine = assembledPrecisionAssembler(helper);
        var inventory = machine.getMenuInventory();
        Item advancedStructure = BlockRegister.ADVANCED_STRUCTURE_BLOCK.get().asItem();
        Item advancedCircuit = ItemRegister.ADVANCED_CIRCUIT.get();
        Item steelPlate = tagItem("plates/steel");
        Item dilithium = tagItem("gems/dilithium");
        inventory.setStackInSlot(0, new ItemStack(advancedStructure, 1));
        inventory.setStackInSlot(1, new ItemStack(advancedCircuit, 1));
        inventory.setStackInSlot(2, new ItemStack(steelPlate, 8));
        inventory.setStackInSlot(3, new ItemStack(dilithium, 31));
        MachineGameTestSupport.charge(machine, 10000);
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 10000,
                "energy buffer should be preloaded with 10000 FE");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(machine.getProgress() == 0,
                    "short dilithium count must not start processing, progress=" + machine.getProgress());
            helper.assertTrue(inventory.getStackInSlot(5).isEmpty(), "no output should be produced");
            helper.assertTrue(inventory.getStackInSlot(0).is(advancedStructure) && inventory.getStackInSlot(0).getCount() == 1,
                    "advanced structure block should remain, got " + inventory.getStackInSlot(0));
            helper.assertTrue(inventory.getStackInSlot(1).is(advancedCircuit) && inventory.getStackInSlot(1).getCount() == 1,
                    "advanced circuit should remain, got " + inventory.getStackInSlot(1));
            helper.assertTrue(inventory.getStackInSlot(2).is(steelPlate) && inventory.getStackInSlot(2).getCount() == 8,
                    "steel plates should remain 8, got " + inventory.getStackInSlot(2));
            helper.assertTrue(inventory.getStackInSlot(3).is(dilithium) && inventory.getStackInSlot(3).getCount() == 31,
                    "dilithium should remain 31, got " + inventory.getStackInSlot(3));
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 10000,
                    "energy must remain 10000 FE, got " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    // ============================================================ rollingmachine (TODO 1872-1875, 1883)

    @GameTest(template = "lab")
    public static void legacyMachineRollingLowPressureTank(GameTestHelper helper) {
        runRollingRecipe(helper, "iron", 100, 1, ItemRegister.LOW_PRESSURE_TANK.get());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineRollingPressureTank(GameTestHelper helper) {
        runRollingRecipe(helper, "steel", 100, 2, ItemRegister.PRESSURE_TANK.get());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineRollingHighPressureTank(GameTestHelper helper) {
        runRollingRecipe(helper, "aluminum", 100, 4, ItemRegister.HIGH_PRESSURE_TANK.get());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineRollingSuperHighPressureTank(GameTestHelper helper) {
        runRollingRecipe(helper, "titanium", 400, 8, ItemRegister.SUPER_HIGH_PRESSURE_TANK.get());
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void legacyMachineRollingRejectsInsufficientWater(GameTestHelper helper) {
        TileRollingMachine machine = assembledRollingMachine(helper);
        ItemStack sheets = MachineGameTestSupport.rolled("steel", "sheet");
        helper.assertFalse(sheets.isEmpty(), "steel sheet item should exist");
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(sheets.getItem(), 2));
        MachineGameTestSupport.fillInputTank(machine, new FluidStack(Fluids.WATER, 99));
        MachineGameTestSupport.charge(machine, 5000);
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 5000,
                "energy buffer should be preloaded with 5000 FE");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(machine.getProgress() == 0,
                    "insufficient water must not start processing, progress=" + machine.getProgress());
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(1).isEmpty(), "no tank should be produced");
            ItemStack remaining = machine.getMenuInventory().getStackInSlot(0);
            helper.assertTrue(remaining.is(sheets.getItem()) && remaining.getCount() == 2,
                    "steel sheets should remain 2, got " + remaining);
            FluidStack water = machine.getFluidHandler().getFluidInTank(0);
            helper.assertTrue(water.is(Fluids.WATER) && water.getAmount() == 99,
                    "water should remain 99 mB, got " + water);
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 5000,
                    "energy must remain 5000 FE, got " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    // ============================================================ electricarcfurnace (TODO 1876-1880, 1882)

    @GameTest(template = "lab")
    public static void legacyMachineArcFurnaceSteelIngot(GameTestHelper helper) {
        runArcRecipe(helper, 6000, 1, materialItem("steel", "ingot"), 1,
                new ItemStack(Items.CHARCOAL), new ItemStack(tagItem("ingots/iron")));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineArcFurnaceSiliconIngot(GameTestHelper helper) {
        runArcRecipe(helper, 12000, 1, ItemRegister.SILICON_INGOT.get(), 1,
                new ItemStack(Items.SAND), ItemStack.EMPTY);
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineArcFurnaceTitaniumAluminideIngot(GameTestHelper helper) {
        runArcRecipe(helper, 9000, 20, materialItem("titanium_aluminide", "ingot"), 3,
                new ItemStack(tagItem("ingots/aluminum"), 7), new ItemStack(tagItem("ingots/titanium"), 3));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineArcFurnaceTitaniumIridiumIngot(GameTestHelper helper) {
        runArcRecipe(helper, 3000, 20, materialItem("titanium_iridium", "ingot"), 2,
                new ItemStack(tagItem("ingots/iridium")), new ItemStack(tagItem("ingots/titanium")));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineArcFurnaceTitaniumIngot(GameTestHelper helper) {
        runArcRecipe(helper, 100, 10, materialItem("titanium", "ingot"), 1,
                new ItemStack(tagItem("ores/rutile")), ItemStack.EMPTY);
        helper.succeed();
    }

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void legacyMachineArcFurnaceRejectsShortAluminumCount(GameTestHelper helper) {
        TileElectricArcFurnace machine = assembledArcFurnace(helper);
        Item aluminum = tagItem("ingots/aluminum");
        Item titanium = tagItem("ingots/titanium");
        var inventory = machine.getMenuInventory();
        inventory.setStackInSlot(0, new ItemStack(aluminum, 6));
        inventory.setStackInSlot(1, new ItemStack(titanium, 3));
        MachineGameTestSupport.charge(machine, 10000);
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 10000,
                "energy buffer should be preloaded with 10000 FE");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(machine.getProgress() == 0,
                    "6 aluminum must not start the 7+3 recipe, progress=" + machine.getProgress());
            helper.assertTrue(inventory.getStackInSlot(2).isEmpty(), "no output should be produced");
            ItemStack first = inventory.getStackInSlot(0);
            ItemStack second = inventory.getStackInSlot(1);
            helper.assertTrue(first.is(aluminum) && first.getCount() == 6,
                    "aluminum count should remain 6, got " + first);
            helper.assertTrue(second.is(titanium) && second.getCount() == 3,
                    "titanium count should remain 3, got " + second);
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 10000,
                    "energy must remain 10000 FE, got " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    // ============================================================ lathe rods (TODO 1885)

    private static void runLatheRod(GameTestHelper helper, Item ingot, Item expectedRod) {
        TileLathe lathe = assembledLathe(helper);
        lathe.getMenuInventory().setStackInSlot(0, new ItemStack(ingot));
        runRecipeSynchronously(helper, lathe, 300, 20, expectedRod, 2);
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheIronRod(GameTestHelper helper) {
        runLatheRod(helper, Items.IRON_INGOT, ItemRegister.IRON_ROD.get());
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheCopperRod(GameTestHelper helper) {
        runLatheRod(helper, tagItem("ingots/copper"), materialItem("copper", "rod"));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheSteelRod(GameTestHelper helper) {
        runLatheRod(helper, tagItem("ingots/steel"), materialItem("steel", "rod"));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheTitaniumRod(GameTestHelper helper) {
        runLatheRod(helper, tagItem("ingots/titanium"), materialItem("titanium", "rod"));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheIridiumRod(GameTestHelper helper) {
        runLatheRod(helper, tagItem("ingots/iridium"), materialItem("iridium", "rod"));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheTitaniumAluminideRod(GameTestHelper helper) {
        runLatheRod(helper, tagItem("ingots/titanium_aluminide"), materialItem("titanium_aluminide", "rod"));
        helper.succeed();
    }

    @GameTest(template = "lab")
    public static void legacyMachineLatheTitaniumIridiumRod(GameTestHelper helper) {
        runLatheRod(helper, tagItem("ingots/titanium_iridium"), materialItem("titanium_iridium", "rod"));
        helper.succeed();
    }

    // ============================================================ dust smelting (TODO 1888)

    private static void smeltDust(GameTestHelper helper, String metal, Item localIngot) {
        Item expectedIngot = Materials.replacement(localIngot);
        Item dust = materialItem(metal, "dust");
        helper.setBlock(SIMPLE_POS, Blocks.FURNACE);
        AbstractFurnaceBlockEntity furnace = helper.getBlockEntity(SIMPLE_POS);
        helper.assertTrue(furnace != null, "furnace block entity should exist");
        furnace.setItem(0, new ItemStack(dust));
        furnace.setItem(1, new ItemStack(Items.STICK, 3));
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(SIMPLE_POS);
        for (int tick = 0; tick < 199; tick++) {
            BlockState state = level.getBlockState(abs);
            AbstractFurnaceBlockEntity.serverTick(level, abs, state, furnace);
        }
        helper.assertTrue(furnace.getItem(2).isEmpty(), "no ingot should appear before 200 cooking ticks");
        helper.assertTrue(furnace.getItem(0).is(dust) && furnace.getItem(0).getCount() == 1,
                "dust should remain before 200 cooking ticks, got " + furnace.getItem(0));
        AbstractFurnaceBlockEntity.serverTick(level, abs, level.getBlockState(abs), furnace);
        helper.assertTrue(furnace.getItem(0).isEmpty(),
                "dust should be consumed after 200 cooking ticks, got " + furnace.getItem(0));
        ItemStack output = furnace.getItem(2);
        helper.assertTrue(output.is(expectedIngot) && output.getCount() == 1,
                "expected one " + expectedIngot + " from " + metal + " dust, got " + output);
        helper.assertTrue(furnace.getItem(1).getCount() == 1,
                "two of three sticks should be consumed as fuel, got " + furnace.getItem(1));
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingAluminum(GameTestHelper helper) {
        smeltDust(helper, "aluminum", ingotItem("aluminum"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingCopper(GameTestHelper helper) {
        smeltDust(helper, "copper", Items.COPPER_INGOT);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingGold(GameTestHelper helper) {
        smeltDust(helper, "gold", Items.GOLD_INGOT);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingIridium(GameTestHelper helper) {
        smeltDust(helper, "iridium", ingotItem("iridium"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingIron(GameTestHelper helper) {
        smeltDust(helper, "iron", Items.IRON_INGOT);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingSilicon(GameTestHelper helper) {
        smeltDust(helper, "silicon", ItemRegister.SILICON_INGOT.get());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingSteel(GameTestHelper helper) {
        smeltDust(helper, "steel", ingotItem("steel"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingTin(GameTestHelper helper) {
        smeltDust(helper, "tin", ingotItem("tin"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingTitanium(GameTestHelper helper) {
        smeltDust(helper, "titanium", ingotItem("titanium"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingTitaniumAluminide(GameTestHelper helper) {
        smeltDust(helper, "titanium_aluminide", ingotItem("titanium_aluminide"));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void legacyMachineDustSmeltingTitaniumIridium(GameTestHelper helper) {
        smeltDust(helper, "titanium_iridium", ingotItem("titanium_iridium"));
        helper.succeed();
    }

    // ============================================================ plate press material outputs (TODO 1892)

    private static void placePress(GameTestHelper helper, Block input) {
        helper.setBlock(PRESS_BASE, Blocks.OBSIDIAN);
        helper.setBlock(PRESS_INPUT, input);
        helper.setBlock(PRESS, BlockRegister.PLATE_PRESS.get().defaultBlockState()
                .setValue(BlockSmallPlatePress.FACING, Direction.DOWN)
                .setValue(BlockSmallPlatePress.EXTENDED, false));
        helper.setBlock(PRESS.east(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(PRESS.above(), Blocks.REDSTONE_BLOCK);
    }

    private static void pressExpecting(GameTestHelper helper, Block input, Item localItem, int expectedCount) {
        Item expectedItem = Materials.replacement(localItem);
        placePress(helper, input);
        helper.runAfterDelay(5, () -> {
            helper.assertFalse(helper.getBlockState(PRESS_INPUT).is(input),
                    "input block should be consumed by the press at " + PRESS_INPUT);
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(helper.absolutePos(PRESS)).inflate(4));
            helper.assertTrue(drops.size() == 1,
                    "expected exactly one output stack from " + input + ", got " + drops);
            ItemStack stack = drops.get(0).getItem();
            helper.assertTrue(stack.is(expectedItem) && stack.getCount() == expectedCount,
                    "expected " + expectedItem + " x" + expectedCount + ", got " + stack);
            drops.forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressBlockAluminumPreferredPlate(GameTestHelper helper) {
        pressExpecting(helper, materialBlock("aluminum"), MachineGameTestSupport.rolled("aluminum", "plate").getItem(), 4);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressBlockIridiumPreferredPlate(GameTestHelper helper) {
        pressExpecting(helper, materialBlock("iridium"), MachineGameTestSupport.rolled("iridium", "plate").getItem(), 4);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressBlockSteelPreferredPlate(GameTestHelper helper) {
        pressExpecting(helper, BlockRegister.STEEL_BLOCK.get(), MachineGameTestSupport.rolled("steel", "plate").getItem(), 4);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressBlockTinPreferredPlate(GameTestHelper helper) {
        pressExpecting(helper, materialBlock("tin"), MachineGameTestSupport.rolled("tin", "plate").getItem(), 4);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressBlockTitaniumAluminidePreferredPlate(GameTestHelper helper) {
        pressExpecting(helper, materialBlock("titanium_aluminide"),
                MachineGameTestSupport.rolled("titanium_aluminide", "plate").getItem(), 4);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressBlockTitaniumIridiumPreferredPlate(GameTestHelper helper) {
        pressExpecting(helper, materialBlock("titanium_iridium"),
                MachineGameTestSupport.rolled("titanium_iridium", "plate").getItem(), 4);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressOreAluminumPreferredDust(GameTestHelper helper) {
        pressExpecting(helper, materialOre("aluminum"), materialItem("aluminum", "dust"), 2);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressOreDilithiumPreferredDust(GameTestHelper helper) {
        pressExpecting(helper, materialOre("dilithium"), ItemRegister.DILITHIUM_DUST.get(), 2);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressOreIridiumPreferredDust(GameTestHelper helper) {
        pressExpecting(helper, materialOre("iridium"), materialItem("iridium", "dust"), 2);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressOreRutilePreferredTitaniumDust(GameTestHelper helper) {
        pressExpecting(helper, materialOre("rutile"), materialItem("titanium", "dust"), 2);
    }

    @GameTest(template = "lab")
    public static void legacyMachinePlatePressOreTinPreferredDust(GameTestHelper helper) {
        pressExpecting(helper, materialOre("tin"), materialItem("tin", "dust"), 2);
    }

    // ============================================================ ore collection (TODO 1893)

    private static void breakOre(GameTestHelper helper, Block ore) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(SIMPLE_POS);
        helper.setBlock(SIMPLE_POS, ore);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS).set(true, null);
        player.gameMode.destroyBlock(abs);
        helper.assertTrue(level.getBlockState(abs).isAir(), "ore block should be removed");
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4));
            helper.assertTrue(drops.size() == 1, "expected exactly one ore drop, got " + drops);
            ItemStack drop = drops.get(0).getItem();
            Item expected = Materials.replacement(ore.asItem());
            helper.assertTrue(drop.is(expected) && drop.getCount() == 1,
                    "expected one " + expected + ", got " + drop);
            drops.forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void legacyMachineOreCollectionRutile(GameTestHelper helper) {
        breakOre(helper, materialOre("rutile"));
    }

    @GameTest(template = "empty")
    public static void legacyMachineOreCollectionDilithium(GameTestHelper helper) {
        breakOre(helper, materialOre("dilithium"));
    }

    // ============================================================ fluid buckets (TODO 1894)

    private static void fluidBucketRoundTrip(GameTestHelper helper, String fluidName, Fluid fluid) {
        helper.assertTrue(fluid != null, fluidName + " fluid should be registered");
        ItemStack expectedBucket = FluidUtil.getFilledBucket(new FluidStack(fluid, 1000));
        if (expectedBucket.isEmpty())
            expectedBucket = new ItemStack(ItemRegister.FLUID_BUCKETS.get(fluidName).get());
        helper.setBlock(TANK_SOURCE, BlockRegister.FLUID_TANK.get());
        helper.setBlock(TANK_TARGET, BlockRegister.FLUID_TANK.get());
        ServerLevel level = helper.getLevel();
        IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(TANK_SOURCE), null);
        IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(TANK_TARGET), null);
        helper.assertTrue(source != null && target != null, "fluid tanks should expose fluid capabilities");
        int filled = source.fill(new FluidStack(fluid, 1000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 1000, "source tank should accept 1000 mB " + fluidName + ", got " + filled);
        ItemStack emptyBucket = new ItemStack(Items.BUCKET);
        FluidActionResult bucketResult = FluidUtil.tryFillContainer(emptyBucket, source, 1000, null, true);
        helper.assertTrue(bucketResult.isSuccess(), "empty bucket should take 1000 mB " + fluidName + " from tank");
        ItemStack filledBucket = bucketResult.getResult();
        helper.assertTrue(ItemStack.isSameItemSameComponents(filledBucket, expectedBucket) && filledBucket.getCount() == 1,
                "expected filled " + expectedBucket + ", got " + filledBucket);
        FluidStack bucketFluid = FluidUtil.getFluidContained(filledBucket).orElse(FluidStack.EMPTY);
        helper.assertTrue(bucketFluid.is(fluid) && bucketFluid.getAmount() == 1000,
                "bucket should contain 1000 mB " + fluidName + ", got " + bucketFluid);
        helper.assertTrue(source.getFluidInTank(0).isEmpty(),
                "source tank should be empty after bucket fill, got " + source.getFluidInTank(0));
        TileFluidTank targetTank = helper.getBlockEntity(TANK_TARGET);
        helper.assertTrue(targetTank != null, "target tank block entity should exist");
        targetTank.getInventory().setStackInSlot(0, filledBucket);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(source.getFluidInTank(0).isEmpty(), "source tank should stay empty");
            FluidStack targetFluid = target.getFluidInTank(0);
            helper.assertTrue(targetFluid.is(fluid) && targetFluid.getAmount() == 1000,
                    "target tank should contain 1000 mB " + fluidName + ", got " + targetFluid);
            helper.assertTrue(targetTank.getInventory().getStackInSlot(0).isEmpty(),
                    "target input slot should be empty after pouring");
            ItemStack output = targetTank.getInventory().getStackInSlot(1);
            helper.assertTrue(output.is(Items.BUCKET) && output.getCount() == 1,
                    "exactly one empty bucket should remain, got " + output);
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void legacyMachineFluidBucketOxygen(GameTestHelper helper) {
        fluidBucketRoundTrip(helper, "oxygen", FluidsRegister.fluidOxygen);
    }

    @GameTest(template = "empty")
    public static void legacyMachineFluidBucketLiquidOxygen(GameTestHelper helper) {
        fluidBucketRoundTrip(helper, "liquid_oxygen", FluidsRegister.fluidLiquidOxygen);
    }

    @GameTest(template = "empty")
    public static void legacyMachineFluidBucketHydrogen(GameTestHelper helper) {
        fluidBucketRoundTrip(helper, "hydrogen", FluidsRegister.fluidHydrogen);
    }

    @GameTest(template = "empty")
    public static void legacyMachineFluidBucketNitrogen(GameTestHelper helper) {
        fluidBucketRoundTrip(helper, "nitrogen", FluidsRegister.fluidNitrogen);
    }

    @GameTest(template = "empty")
    public static void legacyMachineFluidBucketRocketFuel(GameTestHelper helper) {
        fluidBucketRoundTrip(helper, "rocket_fuel", FluidsRegister.fluidRocketFuel);
    }

    @GameTest(template = "empty")
    public static void legacyMachineFluidBucketEnrichedLava(GameTestHelper helper) {
        fluidBucketRoundTrip(helper, "enriched_lava", FluidsRegister.fluidEnrichedLava);
    }

    // ============================================================ non-placeable fluid bucket (TODO 1895)

    @GameTest(template = "empty")
    public static void legacyMachineNonPlaceableOxygenBucketStaysFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(SIMPLE_POS);
        BlockPos adjacent = helper.absolutePos(SIMPLE_NORTH);
        helper.setBlock(SIMPLE_POS, Blocks.STONE_BRICKS);
        helper.setBlock(SIMPLE_NORTH, Blocks.AIR);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        Item bucketItem = ItemRegister.FLUID_BUCKETS.get("oxygen").get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucketItem));
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        BlockHitResult hit = new BlockHitResult(
                new Vec3(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ()), Direction.NORTH, abs, false);
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(level.getBlockState(abs).is(Blocks.STONE_BRICKS),
                    "stone bricks should remain unchanged after non-placeable bucket use");
            helper.assertTrue(level.getBlockState(adjacent).isAir(),
                    "adjacent air should remain air after non-placeable bucket use");
            ItemStack held = player.getMainHandItem();
            helper.assertTrue(held.is(bucketItem) && held.getCount() == 1,
                    "oxygen bucket should remain in hand, got " + held);
            FluidStack contained = FluidUtil.getFluidContained(held).orElse(FluidStack.EMPTY);
            helper.assertTrue(contained.is(FluidsRegister.fluidOxygen) && contained.getAmount() == 1000,
                    "oxygen bucket should remain full, got " + contained);
            helper.succeed();
        });
    }

    // ============================================================ oxygen charger (TODO 1896)

    @GameTest(template = "empty")
    public static void legacyMachineOxygenChargerAcceptsOxygenBucket(GameTestHelper helper) {
        helper.setBlock(SIMPLE_POS, BlockRegister.OXYGEN_CHARGER.get());
        TileGasChargePad pad = helper.getBlockEntity(SIMPLE_POS);
        helper.assertTrue(pad != null, "oxygen charger block entity should exist");
        ItemStack fullBucket = new ItemStack(ItemRegister.FLUID_BUCKETS.get("oxygen").get());
        FluidStack before = FluidUtil.getFluidContained(fullBucket).orElse(FluidStack.EMPTY);
        helper.assertTrue(before.is(passplease.advancedRocketry.api.FluidsRegister.fluidOxygen)
                        && before.getAmount() == 1000,
                "oxygen bucket should start full, got " + before);
        pad.items().setStackInSlot(0, fullBucket);
        helper.assertTrue(pad.items().getStackInSlot(1).isEmpty(), "output slot should start empty");
        helper.assertTrue(pad.tank.isEmpty(), "charger tank should start empty");
        pad.tick(helper.getLevel());
        helper.assertTrue(pad.tank.getFluidAmount() == 1000,
                "charger tank should hold 1000 mB, got " + pad.tank.getFluidAmount());
        FluidStack stored = pad.tank.getFluid();
        helper.assertTrue(stored.getFluid() == passplease.advancedRocketry.api.FluidsRegister.fluidOxygen,
                "charger tank fluid should be api.FluidsRegister.fluidOxygen, got " + stored.getFluid());
        helper.assertTrue(pad.items().getStackInSlot(0).isEmpty(), "input slot should be empty after tick");
        ItemStack output = pad.items().getStackInSlot(1);
        helper.assertTrue(output.is(Items.BUCKET) && output.getCount() == 1,
                "output slot should hold one ordinary empty bucket, got " + output);
        helper.succeed();
    }
}
