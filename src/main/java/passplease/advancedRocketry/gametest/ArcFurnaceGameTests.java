package passplease.advancedRocketry.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileElectricArcFurnace;

/**
 * Server-side structure tests for the electric arc furnace.
 *
 * <p>The layout is read from the default {@code multiblock/arcfurnace.json}: 104 cells spanning
 * x[-2..2], y[-1..3], z[-4..0] around the controller, with 15 air cells, 89 non-air members,
 * 3 fixed energy ports, 3 coil cells, 72 fixed blast bricks and 11 wildcard cells.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class ArcFurnaceGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 2, 8);
    private static final BlockPos ITEM_INPUT_OFFSET = new BlockPos(-1, 0, 0);
    private static final BlockPos ITEM_OUTPUT_OFFSET = new BlockPos(1, 0, 0);
    private static final BlockPos FLUID_INPUT_OFFSET = new BlockPos(2, 0, -1);
    private static final BlockPos FLUID_OUTPUT_OFFSET = new BlockPos(-2, 0, -1);
    private static final BlockPos COIL_OFFSET = new BlockPos(1, 2, -1);
    private static final BlockPos FIXED_BRICK_OFFSET = new BlockPos(2, 2, -1);
    private static final BlockPos CHAMBER_AIR_OFFSET = new BlockPos(0, 2, -2);
    private static final BlockPos[] ENERGY_OFFSETS = {
            new BlockPos(1, 3, -1), new BlockPos(-1, 3, -1), new BlockPos(0, 3, -3)
    };
    private static final BlockPos[] TOP_CORNER_OFFSETS = {
            new BlockPos(-2, 3, 0), new BlockPos(2, 3, 0),
            new BlockPos(-2, 3, -4), new BlockPos(2, 3, -4)
    };

    private enum Kind { AIR, ENERGY, COIL, BRICK, ANY }

    private record Cell(BlockPos offset, Kind kind, String tag) {}

    private static final List<Cell> CELLS = loadCells();

    private static List<Cell> loadCells() {
        String resource = "/data/advancedrocketry/multiblock/arcfurnace.json";
        try (InputStreamReader reader = new InputStreamReader(
                ArcFurnaceGameTests.class.getResourceAsStream(resource), StandardCharsets.UTF_8)) {
            JsonObject root = GsonHelper.parse(reader);
            JsonArray array = GsonHelper.getAsJsonArray(root, "cells");
            List<Cell> cells = new ArrayList<>();
            for (JsonElement element : array) {
                JsonObject obj = element.getAsJsonObject();
                JsonArray offset = GsonHelper.getAsJsonArray(obj, "offset");
                BlockPos pos = new BlockPos(offset.get(0).getAsInt(), offset.get(1).getAsInt(), offset.get(2).getAsInt());
                Kind kind;
                String tag = "";
                if (GsonHelper.getAsBoolean(obj, "air", false)) {
                    kind = Kind.AIR;
                } else if (obj.has("any_of")) {
                    kind = Kind.ANY;
                } else if (obj.has("structure_type")) {
                    kind = Kind.ENERGY;
                } else {
                    tag = GsonHelper.getAsString(obj, "tag", "");
                    kind = tag.equals("advancedrocketry:coils") ? Kind.COIL : Kind.BRICK;
                }
                cells.add(new Cell(pos, kind, tag));
            }
            return List.copyOf(cells);
        } catch (IOException | RuntimeException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static BlockPos worldPos(Direction facing, BlockPos offset) {
        return GameTestSupport.local(CONTROLLER, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    private static TileElectricArcFurnace placeStructure(GameTestHelper helper, Direction facing,
                                                         Map<BlockPos, Block> overrides) {
        helper.setBlock(CONTROLLER, BlockRegister.ELECTRIC_ARC_FURNACE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        for (Cell cell : CELLS) {
            BlockPos pos = worldPos(facing, cell.offset());
            if (cell.kind() == Kind.AIR) {
                helper.setBlock(pos, Blocks.AIR);
                continue;
            }
            Block block = overrides.get(cell.offset());
            if (block == null) {
                block = switch (cell.kind()) {
                    case ENERGY -> BlockRegister.ENERGY_INPUT_PORT.get();
                    case COIL -> BlockRegister.COPPER_COIL.get();
                    case BRICK -> BlockRegister.BLAST_BRICK.get();
                    case ANY -> cell.offset().equals(ITEM_INPUT_OFFSET) ? BlockRegister.ITEM_INPUT_PORT.get()
                            : cell.offset().equals(ITEM_OUTPUT_OFFSET) ? BlockRegister.ITEM_OUTPUT_PORT.get()
                            : BlockRegister.BLAST_BRICK.get();
                    default -> throw new IllegalStateException("unexpected arcfurnace cell kind " + cell.kind());
                };
            }
            helper.setBlock(pos, block);
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileElectricArcFurnace assembled(GameTestHelper helper, Direction facing,
                                                    Map<BlockPos, Block> overrides) {
        TileElectricArcFurnace machine = placeStructure(helper, facing, overrides);
        Validation validation = MultiBlockController.construct(helper.getLevel(), machine);
        helper.assertTrue(validation == Validation.VALID,
                "arc furnace should assemble facing " + facing + ", got " + validation);
        return machine;
    }

    private static void assertBound(GameTestHelper helper, BlockPos pos, TileElectricArcFurnace machine) {
        var bound = helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                helper.absolutePos(pos), null);
        helper.assertTrue(bound == machine, "position should bind to controller: " + pos);
    }

    private static void assertAllMembersBound(GameTestHelper helper, Direction facing,
                                              TileElectricArcFurnace machine) {
        helper.assertTrue(CELLS.size() == 104, "expected 104 arcfurnace cells, got " + CELLS.size());
        int nonAir = 0;
        for (Cell cell : CELLS) {
            if (cell.kind() == Kind.AIR) continue;
            nonAir++;
            assertBound(helper, worldPos(facing, cell.offset()), machine);
        }
        helper.assertTrue(nonAir == 89, "expected 89 non-air arcfurnace members, got " + nonAir);
        assertBound(helper, CONTROLLER, machine);
    }

    private static IEnergyStorage energyAt(GameTestHelper helper, Direction facing, BlockPos offset) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(worldPos(facing, offset)), null);
    }

    private static void assertAssemblesInDirection(GameTestHelper helper, Direction facing) {
        TileElectricArcFurnace machine = assembled(helper, facing, Map.of());
        assertAllMembersBound(helper, facing, machine);
        IEnergyStorage first = energyAt(helper, facing, ENERGY_OFFSETS[0]);
        IEnergyStorage second = energyAt(helper, facing, ENERGY_OFFSETS[1]);
        IEnergyStorage third = energyAt(helper, facing, ENERGY_OFFSETS[2]);
        helper.assertTrue(first != null && second != null && third != null,
                "three fixed energy ports should expose energy capability facing " + facing);
        GameTestSupport.charge(first, 100);
        helper.assertTrue(second.getEnergyStored() == 100 && third.getEnergyStored() == 100,
                "all fixed energy ports should share the controller energy storage");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void arcFurnaceAssemblesFacingNorth(GameTestHelper helper) {
        assertAssemblesInDirection(helper, Direction.NORTH);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void arcFurnaceAssemblesFacingEast(GameTestHelper helper) {
        assertAssemblesInDirection(helper, Direction.EAST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void arcFurnaceAssemblesFacingSouth(GameTestHelper helper) {
        assertAssemblesInDirection(helper, Direction.SOUTH);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void arcFurnaceAssemblesFacingWest(GameTestHelper helper) {
        assertAssemblesInDirection(helper, Direction.WEST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void unconstrainedPositionsAreNotBound(GameTestHelper helper) {
        TileElectricArcFurnace machine = placeStructure(helper, Direction.NORTH, Map.of());
        for (BlockPos offset : TOP_CORNER_OFFSETS) {
            helper.setBlock(worldPos(Direction.NORTH, offset), Blocks.STONE);
        }
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "unconstrained top positions must not affect assembly");
        for (BlockPos offset : TOP_CORNER_OFFSETS) {
            BlockPos pos = worldPos(Direction.NORTH, offset);
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos), null) == null, "unconstrained stone must not bind: " + pos);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void chamberAirCellMustStayEmpty(GameTestHelper helper) {
        TileElectricArcFurnace machine = placeStructure(helper, Direction.NORTH, Map.of());
        helper.setBlock(worldPos(Direction.NORTH, CHAMBER_AIR_OFFSET), Blocks.STONE);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) != Validation.VALID,
                "an occupied chamber air cell must reject assembly");
        helper.assertFalse(machine.constructed(), "furnace must stay unassembled");
        helper.assertTrue(energyAt(helper, Direction.NORTH, ENERGY_OFFSETS[0]) == null,
                "failed assembly must not bind energy ports");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void goldCoilSatisfiesCoilsTag(GameTestHelper helper) {
        TileElectricArcFurnace machine = assembled(helper, Direction.NORTH,
                Map.of(COIL_OFFSET, BlockRegister.GOLD_COIL.get()));
        assertBound(helper, worldPos(Direction.NORTH, COIL_OFFSET), machine);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingEnergyPortRejectsAssembly(GameTestHelper helper) {
        TileElectricArcFurnace machine = placeStructure(helper, Direction.NORTH,
                Map.of(ENERGY_OFFSETS[0], BlockRegister.BLAST_BRICK.get()));
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) != Validation.VALID,
                "missing one energy port must reject assembly");
        helper.assertFalse(machine.constructed(), "furnace must stay unassembled");
        for (BlockPos offset : ENERGY_OFFSETS) {
            helper.assertTrue(energyAt(helper, Direction.NORTH, offset) == null,
                    "failed assembly must leave no energy port bound: " + offset);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingItemInputRejectsAssembly(GameTestHelper helper) {
        TileElectricArcFurnace machine = placeStructure(helper, Direction.NORTH,
                Map.of(ITEM_INPUT_OFFSET, BlockRegister.BLAST_BRICK.get()));
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) != Validation.VALID,
                "missing item input role must reject assembly");
        helper.assertFalse(machine.constructed(), "furnace must stay unassembled");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingItemOutputRejectsAssembly(GameTestHelper helper) {
        TileElectricArcFurnace machine = placeStructure(helper, Direction.NORTH,
                Map.of(ITEM_OUTPUT_OFFSET, BlockRegister.BLAST_BRICK.get()));
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) != Validation.VALID,
                "missing item output role must reject assembly");
        helper.assertFalse(machine.constructed(), "furnace must stay unassembled");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fluidPortsAreAcceptedButExposeNoTank(GameTestHelper helper) {
        TileElectricArcFurnace machine = assembled(helper, Direction.NORTH, Map.of(
                FLUID_INPUT_OFFSET, BlockRegister.FLUID_INPUT_PORT.get(),
                FLUID_OUTPUT_OFFSET, BlockRegister.FLUID_OUTPUT_PORT.get()));
        assertBound(helper, worldPos(Direction.NORTH, FLUID_INPUT_OFFSET), machine);
        assertBound(helper, worldPos(Direction.NORTH, FLUID_OUTPUT_OFFSET), machine);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                        helper.absolutePos(worldPos(Direction.NORTH, FLUID_INPUT_OFFSET)), null) == null,
                "arc furnace has no fluid storage, input port must not expose a fluid handler");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                        helper.absolutePos(worldPos(Direction.NORTH, FLUID_OUTPUT_OFFSET)), null) == null,
                "arc furnace has no fluid storage, output port must not expose a fluid handler");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void removingBlastBrickDeconstructsAndRevokesPorts(GameTestHelper helper) {
        TileElectricArcFurnace machine = assembled(helper, Direction.NORTH, Map.of());
        BlockPos brick = worldPos(Direction.NORTH, FIXED_BRICK_OFFSET);
        helper.setBlock(brick, Blocks.AIR);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(machine.constructed(), "breaking a blast brick should deconstruct the furnace");
            helper.assertTrue(energyAt(helper, Direction.NORTH, ENERGY_OFFSETS[0]) == null,
                    "energy port should lose capability after deconstruction");
            helper.assertTrue(helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                            helper.absolutePos(worldPos(Direction.NORTH, ITEM_INPUT_OFFSET)), null) == null,
                    "item input should lose controller binding after deconstruction");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 80)
    public static void steelRecipeStartsAndReservesInputs(GameTestHelper helper) {
        TileElectricArcFurnace machine = assembled(helper, Direction.NORTH, Map.of());
        if (!machine.isEnabled()) machine.toggleEnabled();
        helper.assertTrue(machine.isEnabled(), "furnace should be enabled for the test");
        machine.getMenuInventory().setStackInSlot(0, new ItemStack(Items.CHARCOAL));
        machine.getMenuInventory().setStackInSlot(1, new ItemStack(Items.IRON_INGOT));
        MachineGameTestSupport.charge(machine, 10000);
        helper.runAfterDelay(40, () -> {
            int spent = 10000 - machine.getEnergyHandler().getEnergyStored();
            helper.assertTrue(spent > 0 && spent <= 40, "expected up to 40 work ticks at 1 FE/t, spent " + spent);
            helper.assertTrue(machine.getProgress() == 1000 * spent / 6000,
                    "steel progress must match the energy spent");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(2).isEmpty(),
                    "steel must not be produced before completion");
            helper.assertTrue(machine.getMenuInventory().getStackInSlot(0).isEmpty()
                            && machine.getMenuInventory().getStackInSlot(1).isEmpty(),
                    "the running recipe must reserve both ingredients");
            helper.succeed();
        });
    }
}
