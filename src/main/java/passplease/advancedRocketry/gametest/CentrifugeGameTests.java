package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockLathePart;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.machine.TileCentrifuge;

/** Server-side structure tests for the centrifuge. Processing cases needing tag reloads are tracked in STATUS.md. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class CentrifugeGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 4, 8);

    private record Cell(BlockPos offset, Kind kind, String tag, String role) {}
    private enum Kind { AIR, STRUCTURE, ADVANCED_STRUCTURE, CASING, ENERGY, FLUID_IN, FLUID_OUT, ITEM_OUT, MOTOR }

    private static List<Cell> cells() {
        List<Cell> cells = new ArrayList<>();
        // 12 casings around a 3x3x3 chamber, 9 structure blocks, 7 fluid outputs, 1 input/output/energy/motor.
        add(cells, 0, 2, 0, Kind.AIR, "", "");
        add(cells, -1, 2, 0, Kind.STRUCTURE, "", "");
        add(cells, -2, 2, 0, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output");
        add(cells, 0, 2, -1, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -1, 2, -1, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -2, 2, -1, Kind.STRUCTURE, "", "");
        add(cells, 0, 2, -2, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -1, 2, -2, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, 0, 1, 0, Kind.AIR, "", "");
        add(cells, -1, 1, 0, Kind.STRUCTURE, "", "");
        add(cells, -2, 1, 0, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output_2");
        add(cells, 0, 1, -1, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -1, 1, -1, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -2, 1, -1, Kind.STRUCTURE, "", "");
        add(cells, 0, 1, -2, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -1, 1, -2, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -2, 1, -2, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output_3");
        add(cells, -1, 0, 0, Kind.STRUCTURE, "", "");
        add(cells, -2, 0, 0, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output_4");
        add(cells, 0, 0, -1, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -1, 0, -1, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -2, 0, -1, Kind.STRUCTURE, "", "");
        add(cells, 0, 0, -2, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -1, 0, -2, Kind.CASING, "advancedrocketry:centrifuge_casings", "");
        add(cells, -2, 0, -2, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output_5");
        add(cells, 0, -1, 0, Kind.ENERGY, "", "advancedrocketry:energy_input");
        add(cells, -1, -1, 0, Kind.FLUID_IN, "", "advancedrocketry:fluid_input");
        add(cells, -2, -1, 0, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output_6");
        add(cells, 0, -1, -1, Kind.MOTOR, "", "");
        add(cells, -1, -1, -1, Kind.ITEM_OUT, "", "advancedrocketry:item_output");
        add(cells, -2, -1, -1, Kind.STRUCTURE, "", "");
        add(cells, 0, -1, -2, Kind.STRUCTURE, "", "");
        add(cells, -1, -1, -2, Kind.STRUCTURE, "", "");
        add(cells, -2, -1, -2, Kind.FLUID_OUT, "", "advancedrocketry:fluid_output_7");
        return cells;
    }

    private static void add(List<Cell> cells, int x, int y, int z, Kind kind, String tag, String role) {
        cells.add(new Cell(new BlockPos(x, y, z), kind, tag, role));
    }

    private static final List<Cell> CELLS = cells();
    private static final BlockPos MOTOR = new BlockPos(0, -1, -1);
    private static final BlockPos FLUID_OUT_7 = new BlockPos(-2, -1, -2);
    private static final BlockPos STRUCTURE_BLOCK = new BlockPos(-1, 2, 0);
    private static final BlockPos CONTROLLER_AIR = new BlockPos(0, 1, 0);
    private static final BlockPos ENERGY = new BlockPos(0, -1, 0);

    private static BlockPos pos(Direction facing, BlockPos offset) {
        return GameTestSupport.local(CONTROLLER, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    private static void clear(GameTestHelper helper, Direction facing) {
        helper.setBlock(CONTROLLER, Blocks.AIR);
        for (Cell cell : CELLS) helper.setBlock(pos(facing, cell.offset()), Blocks.AIR);
    }

    private static TileCentrifuge place(GameTestHelper helper, Direction facing, Map<BlockPos, net.minecraft.world.level.block.Block> overrides) {
        helper.setBlock(CONTROLLER, BlockRegister.CENTRIFUGE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        for (Cell cell : CELLS) {
            var overridden = overrides.get(cell.offset());
            var block = overridden != null ? overridden : switch (cell.kind()) {
                case STRUCTURE -> BlockRegister.STRUCTURE_BLOCK.get();
                case ADVANCED_STRUCTURE, CASING -> BlockRegister.ADVANCED_STRUCTURE_BLOCK.get();
                case ENERGY -> BlockRegister.ENERGY_INPUT_PORT.get();
                case FLUID_IN -> BlockRegister.FLUID_INPUT_PORT.get();
                case FLUID_OUT -> BlockRegister.FLUID_OUTPUT_PORT.get();
                case ITEM_OUT -> BlockRegister.ITEM_OUTPUT_PORT.get();
                case MOTOR -> BlockRegister.MOTOR.get();
                case AIR -> Blocks.AIR;
            };
            helper.setBlock(pos(facing, cell.offset()), block);
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void centrifugeRotationsBindThirtyTwoMembers(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            TileCentrifuge machine = place(helper, facing, Map.of());
            ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
            helper.useBlock(CONTROLLER, player);
            helper.assertTrue(machine.constructed(), "centrifuge should assemble facing " + facing);
            helper.assertTrue(player.containerMenu instanceof LatheMenu,
                    "assembled centrifuge should open LatheMenu, got " + player.containerMenu);
            int nonAir = 0;
            for (Cell cell : CELLS) {
                if (cell.kind() == Kind.AIR) continue;
                nonAir++;
                var bound = helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                        helper.absolutePos(pos(facing, cell.offset())), null);
                helper.assertTrue(bound == machine,
                        "member should bind to controller facing " + facing + ": " + cell.offset());
            }
            helper.assertTrue(nonAir == 32, "expected 32 non-air members, got " + nonAir);
            clear(helper, facing);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void centrifugeRequiresEmptyAirAbove(GameTestHelper helper) {
        TileCentrifuge machine = place(helper, Direction.NORTH,
                Map.of(CONTROLLER_AIR, Blocks.STONE));
        Validation result = MultiBlockController.construct(helper.getLevel(), machine);
        helper.assertTrue(result == Validation.INVALID, "occupied air cell must reject assembly, got " + result);
        helper.assertFalse(machine.constructed(), "centrifuge must remain unassembled");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(Direction.NORTH, ENERGY)), null) == null,
                "failed assembly must not bind ports");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void centrifugeDeconstructRevokesPortCachesAndShowsParts(GameTestHelper helper) {
        TileCentrifuge machine = place(helper, Direction.NORTH, Map.of());
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "centrifuge should assemble");
        IFluidHandler cached = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(pos(Direction.NORTH, FLUID_OUT_7)), null);
        helper.assertTrue(cached != null && cached.getTanks() == 1, "seventh output should expose a tank");
        BlockPos motorPos = pos(Direction.NORTH, MOTOR);
        helper.setBlock(motorPos, Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(machine.constructed(), "removing motor should deconstruct the centrifuge");
            helper.assertTrue(cached.getTanks() == 0,
                    "cached port reference should stop reporting tanks, got " + cached.getTanks());
            BlockPos structurePos = helper.absolutePos(pos(Direction.NORTH, STRUCTURE_BLOCK));
            var state = helper.getLevel().getBlockState(structurePos);
            helper.assertTrue(state.getBlock() instanceof BlockLathePart && !state.getValue(BlockLathePart.HIDDEN),
                    "structure block should become visible again, state " + state);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void centrifugeRejectsMissingSeventhOutputRole(GameTestHelper helper) {
        TileCentrifuge machine = place(helper, Direction.NORTH,
                Map.of(FLUID_OUT_7, BlockRegister.STRUCTURE_BLOCK.get()));
        Validation result = MultiBlockController.construct(helper.getLevel(), machine);
        helper.assertTrue(result == Validation.INVALID,
                "layout matching but missing seventh output role must reject, got " + result);
        helper.assertFalse(machine.constructed(), "centrifuge must stay unassembled");
        helper.succeed();
    }
}
