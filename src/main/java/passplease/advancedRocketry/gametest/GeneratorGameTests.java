package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.GUI.PowerProducerMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;
import passplease.advancedRocketry.tile.multiblock.energy.TileBlackHoleGenerator;
import passplease.advancedRocketry.tile.multiblock.energy.TileMicrowaveReciever;
import passplease.advancedRocketry.tile.multiblock.energy.TileSolarArray;

/** Server-side tests for the multiblock power producers. Client/unload/satellite cases are tracked in STATUS.md. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class GeneratorGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(32, 5, 32);

    private static final BlockPos SOLAR_OUT_1 = new BlockPos(-1, 0, 0);
    private static final BlockPos SOLAR_OUT_2 = new BlockPos(1, 0, 0);
    private static final BlockPos MICRO_IN = new BlockPos(-2, 0, -1);
    private static final BlockPos MICRO_OUT = new BlockPos(-2, 0, 0);
    private static final BlockPos BLACK_IN = new BlockPos(-1, 0, -1);
    private static final BlockPos BLACK_OUT = new BlockPos(1, 0, -1);
    private static final BlockPos BLACK_OPTIONAL = new BlockPos(0, 0, -2);

    private static BlockPos pos(Direction facing, BlockPos offset) {
        return GameTestSupport.local(CONTROLLER, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    // ------------------------------------------------------------ layout builders

    private static List<BlockPos> solarOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        offsets.add(SOLAR_OUT_1);
        offsets.add(SOLAR_OUT_2);
        for (int z = -1; z >= -21; z--) for (int x = -1; x <= 1; x++) offsets.add(new BlockPos(x, 0, z));
        return offsets;
    }

    private static final List<BlockPos> SOLAR_OFFSETS = solarOffsets();

    private static List<BlockPos> microOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            if (x == 0 && z == 0) continue;
            offsets.add(new BlockPos(x, 0, z));
        }
        return offsets;
    }

    private static final List<BlockPos> MICRO_OFFSETS = microOffsets();
    private static final List<BlockPos> MICRO_ANY = MICRO_OFFSETS.stream()
            .filter(o -> Math.abs(o.getX()) != 2 || Math.abs(o.getZ()) != 2)
            .filter(o -> Math.abs(o.getX()) == 2 || Math.abs(o.getZ()) == 2)
            .toList();

    private static List<BlockPos> blackOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        for (int y = -3; y <= 1; y++) offsets.add(new BlockPos(0, y, -1));
        offsets.add(new BlockPos(0, -1, 0));
        offsets.add(BLACK_IN);
        offsets.add(BLACK_OUT);
        offsets.add(BLACK_OPTIONAL);
        return offsets;
    }

    private static final List<BlockPos> BLACK_OFFSETS = blackOffsets();

    private static void clearSolar(GameTestHelper helper, Direction facing) {
        helper.setBlock(CONTROLLER, Blocks.AIR);
        for (BlockPos offset : SOLAR_OFFSETS) helper.setBlock(pos(facing, offset), Blocks.AIR);
    }

    private static void clearMicro(GameTestHelper helper, Direction facing) {
        helper.setBlock(CONTROLLER, Blocks.AIR);
        for (BlockPos offset : MICRO_OFFSETS) helper.setBlock(pos(facing, offset), Blocks.AIR);
    }

    private static void clearBlack(GameTestHelper helper, Direction facing) {
        helper.setBlock(CONTROLLER, Blocks.AIR);
        for (BlockPos offset : BLACK_OFFSETS) helper.setBlock(pos(facing, offset), Blocks.AIR);
    }

    private static TileSolarArray placeSolar(GameTestHelper helper, Direction facing, int panelCount) {
        helper.setBlock(CONTROLLER, BlockRegister.SOLAR_ARRAY.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        helper.setBlock(pos(facing, SOLAR_OUT_1), BlockRegister.ENERGY_INPUT_PORT.get());
        helper.setBlock(pos(facing, SOLAR_OUT_2), BlockRegister.ENERGY_INPUT_PORT.get());
        int placed = 0;
        for (int z = -1; z >= -21; z--) {
            for (int x = -1; x <= 1; x++) {
                BlockPos offset = new BlockPos(x, 0, z);
                if (placed < panelCount) {
                    helper.setBlock(pos(facing, offset), BlockRegister.SOLAR_ARRAY_PANEL.get());
                    placed++;
                } else {
                    helper.setBlock(pos(facing, offset), Blocks.AIR);
                }
            }
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileMicrowaveReciever placeMicro(GameTestHelper helper, Direction facing,
                                                    BlockPos inputOffset, BlockPos outputOffset) {
        helper.setBlock(CONTROLLER, BlockRegister.MICROWAVE_RECEIVER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        for (BlockPos offset : MICRO_OFFSETS) {
            Block block;
            if (offset.equals(inputOffset)) block = BlockRegister.ITEM_INPUT_PORT.get();
            else if (offset.equals(outputOffset)) block = BlockRegister.ENERGY_INPUT_PORT.get();
            else if (MICRO_ANY.contains(offset) && !offset.equals(outputOffset) && !offset.equals(inputOffset))
                block = BlockRegister.SOLAR_PANEL.get();
            else if (Math.abs(offset.getX()) != 2 || Math.abs(offset.getZ()) != 2)
                block = BlockRegister.SOLAR_PANEL.get();
            else block = BlockRegister.SOLAR_PANEL.get();
            helper.setBlock(pos(facing, offset), block);
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    private static TileBlackHoleGenerator placeBlack(GameTestHelper helper, Direction facing,
                                                     BlockPos inputOffset, BlockPos outputOffset, BlockPos optionalBlockOffset) {
        helper.setBlock(CONTROLLER, BlockRegister.BLACK_HOLE_GENERATOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        for (BlockPos offset : BLACK_OFFSETS) {
            Block block;
            if (offset.equals(inputOffset)) block = BlockRegister.ITEM_INPUT_PORT.get();
            else if (offset.equals(outputOffset)) block = BlockRegister.ENERGY_INPUT_PORT.get();
            else if (offset.equals(optionalBlockOffset)) block = BlockRegister.ADVANCED_STRUCTURE_BLOCK.get();
            else block = BlockRegister.ADVANCED_STRUCTURE_BLOCK.get();
            helper.setBlock(pos(facing, offset), block);
        }
        return helper.getBlockEntity(CONTROLLER);
    }

    private static void assertAllBound(GameTestHelper helper, Direction facing, List<BlockPos> offsets,
                                       PoweredController controller) {
        for (BlockPos offset : offsets) {
            var bound = helper.getLevel().getCapability(MultiBlockRegister.CONTROLLER,
                    helper.absolutePos(pos(facing, offset)), null);
            helper.assertTrue(bound == controller,
                    "member should bind to controller at " + offset + " facing " + facing);
        }
    }

    // ------------------------------------------------------------ placement / structure

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void generatorControllersPlaceOppositePlayer(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            for (Block block : List.of(BlockRegister.SOLAR_ARRAY.get(), BlockRegister.MICROWAVE_RECEIVER.get(),
                    BlockRegister.BLACK_HOLE_GENERATOR.get())) {
                var player = helper.makeMockPlayer(GameType.CREATIVE);
                BlockPos abs = helper.absolutePos(CONTROLLER);
                float yaw = switch (facing) {
                    case SOUTH -> 0f;
                    case WEST -> 90f;
                    case NORTH -> 180f;
                    case EAST -> 270f;
                    default -> throw new IllegalStateException("horizontal only");
                };
                player.setYRot(yaw);
                player.setPos(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
                ItemStack stack = new ItemStack(block.asItem());
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
                BlockState state = block.getStateForPlacement(
                        new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
                helper.assertTrue(state != null, "placement state should exist");
                helper.assertTrue(state.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing.getOpposite(),
                        "facing should oppose player for " + block);
                helper.setBlock(CONTROLLER, state);
                var be = helper.getBlockEntity(CONTROLLER);
                helper.assertTrue(be instanceof PoweredController, "placed block should create controller BE");
                helper.setBlock(CONTROLLER, Blocks.AIR);
            }
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void solarArrayStructureAssemblesInFourDirections(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            TileSolarArray machine = placeSolar(helper, facing, 63);
            ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
            helper.useBlock(CONTROLLER, player);
            helper.assertTrue(machine.constructed(), "solar array should assemble facing " + facing);
            helper.assertTrue(player.containerMenu instanceof PowerProducerMenu,
                    "assembled solar array should open PowerProducerMenu, got " + player.containerMenu);
            assertAllBound(helper, facing, SOLAR_OFFSETS, machine);
            clearSolar(helper, facing);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void microwaveStructureAssemblesInFourDirections(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            TileMicrowaveReciever machine = placeMicro(helper, facing, MICRO_IN, MICRO_OUT);
            ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
            helper.useBlock(CONTROLLER, player);
            helper.assertTrue(machine.constructed(), "microwave receiver should assemble facing " + facing);
            helper.assertTrue(player.containerMenu instanceof PowerProducerMenu,
                    "assembled receiver should open PowerProducerMenu");
            assertAllBound(helper, facing, MICRO_OFFSETS, machine);
            clearMicro(helper, facing);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void blackHoleStructureAssemblesInFourDirections(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            TileBlackHoleGenerator machine = placeBlack(helper, facing, BLACK_IN, BLACK_OUT, BLACK_OPTIONAL);
            ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
            helper.useBlock(CONTROLLER, player);
            helper.assertTrue(machine.constructed(), "black hole generator should assemble facing " + facing);
            helper.assertTrue(player.containerMenu instanceof PowerProducerMenu,
                    "assembled generator should open PowerProducerMenu");
            assertAllBound(helper, facing, BLACK_OFFSETS, machine);
            clearBlack(helper, facing);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void generatorsRejectMissingOutputPort(GameTestHelper helper) {
        // Solar array: outputs replaced with air.
        helper.setBlock(CONTROLLER, BlockRegister.SOLAR_ARRAY.get());
        helper.setBlock(pos(Direction.NORTH, SOLAR_OUT_1), Blocks.AIR);
        helper.setBlock(pos(Direction.NORTH, SOLAR_OUT_2), Blocks.AIR);
        for (int z = -1; z >= -21; z--) for (int x = -1; x <= 1; x++)
            helper.setBlock(pos(Direction.NORTH, new BlockPos(x, 0, z)), BlockRegister.SOLAR_ARRAY_PANEL.get());
        ServerPlayer p1 = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, p1);
        helper.assertFalse(helper.<TileSolarArray>getBlockEntity(CONTROLLER).constructed(),
                "solar array without output must not assemble");
        helper.assertFalse(p1.containerMenu instanceof PowerProducerMenu, "solar array must not open menu");
        clearSolar(helper, Direction.NORTH);

        // Microwave receiver: output replaced with allowed solar panel.
        TileMicrowaveReciever micro = placeMicro(helper, Direction.NORTH, MICRO_IN, new BlockPos(99, 99, 99));
        helper.setBlock(pos(Direction.NORTH, MICRO_OUT), BlockRegister.SOLAR_PANEL.get());
        ServerPlayer p2 = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, p2);
        helper.assertFalse(micro.constructed(), "microwave without output must not assemble");
        helper.assertFalse(p2.containerMenu instanceof PowerProducerMenu, "microwave must not open menu");
        clearMicro(helper, Direction.NORTH);

        // Black hole generator: output replaced with allowed advanced structure block.
        TileBlackHoleGenerator black = placeBlack(helper, Direction.NORTH, BLACK_IN, BLACK_OUT, BLACK_OPTIONAL);
        helper.setBlock(pos(Direction.NORTH, BLACK_OUT), BlockRegister.ADVANCED_STRUCTURE_BLOCK.get());
        ServerPlayer p3 = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, p3);
        helper.assertFalse(black.constructed(), "black hole generator without output must not assemble");
        helper.assertFalse(p3.containerMenu instanceof PowerProducerMenu, "black hole generator must not open menu");
        helper.succeed();
    }

    // ------------------------------------------------------------ energy capability and unbind

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void solarArrayOutputPortOnlyExtracts(GameTestHelper helper) {
        TileSolarArray machine = placeSolar(helper, Direction.NORTH, 63);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "solar array should assemble");
        helper.assertTrue(machine.getEnergyHandler().receiveEnergy(500, false) == 500, "initial charge failed");
        IEnergyStorage port = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(Direction.NORTH, SOLAR_OUT_1)), null);
        helper.assertTrue(port != null, "output port should expose energy storage");
        helper.assertFalse(port.canReceive(), "output port must reject input");
        helper.assertTrue(port.canExtract(), "output port must allow extraction");
        helper.assertTrue(port.receiveEnergy(10, false) == 0, "actual insert must be rejected");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 500, "stored energy must remain 500");
        helper.assertTrue(port.extractEnergy(30, true) == 30, "simulated extraction should report 30");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 500, "simulation must not change storage");
        helper.assertTrue(port.extractEnergy(30, false) == 30, "actual extraction should return 30");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 470,
                "final storage should be 470, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large", timeoutTicks = 40)
    public static void generatorCachedPortHandlerStopsWorkingAfterDeconstruct(GameTestHelper helper) {
        TileSolarArray machine = placeSolar(helper, Direction.NORTH, 63);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "solar array should assemble");
        machine.getEnergyHandler().receiveEnergy(500, false);
        IEnergyStorage cached = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(Direction.NORTH, SOLAR_OUT_1)), null);
        helper.assertTrue(cached != null && cached.extractEnergy(10, true) == 10,
                "cached port should work before removal");
        helper.setBlock(pos(Direction.NORTH, SOLAR_OUT_2), Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(machine.constructed(), "removing other port should deconstruct array");
            helper.assertTrue(cached.extractEnergy(10, false) == 0,
                    "stale port reference must return 0 after unbind");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void generatorMenuRejectsFarAwayToggle(GameTestHelper helper) {
        TileSolarArray machine = placeSolar(helper, Direction.NORTH, 63);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(player.containerMenu instanceof PowerProducerMenu, "menu should open");
        PowerProducerMenu menu = (PowerProducerMenu) player.containerMenu;
        helper.assertFalse(machine.isEnabled(), "generator should start disabled");
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 20, abs.getY(), abs.getZ() + 20);
        helper.assertFalse(menu.clickMenuButton(player, 0), "far away toggle must be rejected");
        helper.assertFalse(machine.isEnabled(), "state must remain disabled");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void microwaveInputQuickMovePreservesChipComponents(GameTestHelper helper) {
        TileMicrowaveReciever machine = placeMicro(helper, Direction.NORTH, MICRO_IN, MICRO_OUT);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        PowerProducerMenu menu = (PowerProducerMenu) player.containerMenu;
        ItemStack chip = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        ItemRegister.ASTEROID_CHIP.get().setUUID(chip, 42L);
        ItemRegister.ASTEROID_CHIP.get().setMaxData(chip, 1000);
        player.getInventory().setItem(9, chip.copy());
        ItemStack returned = menu.quickMoveStack(player, 9);
        helper.assertTrue(!returned.isEmpty(), "quick move should report moved stack");
        ItemStack inInput = menu.getSlot(0).getItem();
        helper.assertTrue(inInput.is(ItemRegister.ASTEROID_CHIP.get())
                        && ItemRegister.ASTEROID_CHIP.get().getUUID(inInput) != null
                        && ItemRegister.ASTEROID_CHIP.get().getUUID(inInput) == 42L
                        && ItemRegister.ASTEROID_CHIP.get().getMaxData(inInput) == 1000,
                "chip should move into input row with components, got " + inInput);
        helper.assertTrue(player.getInventory().getItem(9).isEmpty(), "source slot should be empty");
        menu.quickMoveStack(player, 0);
        int found = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ItemRegister.ASTEROID_CHIP.get())) {
                found++;
                helper.assertTrue(stack.getCount() == 1
                                && ItemRegister.ASTEROID_CHIP.get().getUUID(stack) == 42L
                                && ItemRegister.ASTEROID_CHIP.get().getMaxData(stack) == 1000,
                        "returned chip should keep components, got " + stack);
            }
        }
        helper.assertTrue(found == 1, "chip should be back in player inventory once, found " + found);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large", timeoutTicks = 40)
    public static void blackHoleGeneratorDropsControllerAndInputs(GameTestHelper helper) {
        TileBlackHoleGenerator machine = placeBlack(helper, Direction.NORTH, BLACK_IN, BLACK_OUT, BLACK_OPTIONAL);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "black hole generator should assemble");
        IItemHandler inputs = machine.getItemHandler();
        inputs.insertItem(0, new ItemStack(Items.STONE), false);
        inputs.insertItem(1, new ItemStack(Items.DIRT), false);
        inputs.insertItem(2, new ItemStack(Items.COBBLESTONE), false);
        BlockPos abs = helper.absolutePos(CONTROLLER);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS).set(true, null);
        player.gameMode.destroyBlock(abs);
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4));
            Map<Item, Integer> counts = new java.util.HashMap<>();
            for (ItemEntity e : drops) counts.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
            Item controller = BlockRegister.BLACK_HOLE_GENERATOR.get().asItem();
            helper.assertTrue(counts.getOrDefault(controller, 0) == 1,
                    "expected one controller drop, got " + counts);
            for (Item item : List.of(Items.STONE, Items.DIRT, Items.COBBLESTONE)) {
                helper.assertTrue(counts.getOrDefault(item, 0) == 1,
                        "expected one " + item + " drop, got " + counts);
            }
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ solar generation

    private static void prepareDay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
    }

    @net.minecraft.gametest.framework.GameTest(template = "large", skyAccess = true)
    public static void solarArrayProduces126FePerTick(GameTestHelper helper) {
        prepareDay(helper);
        TileSolarArray machine = placeSolar(helper, Direction.NORTH, 63);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "solar array should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        machine.tick(helper.getLevel());
        helper.assertTrue(machine.getPowerMadeLastTick() == 126,
                "expected 126 FE/t from 63 panels, got " + machine.getPowerMadeLastTick());
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 126,
                "expected 126 FE stored, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large", skyAccess = true)
    public static void solarArrayRematchesDynamicPanels(GameTestHelper helper) {
        prepareDay(helper);
        TileSolarArray machine = placeSolar(helper, Direction.NORTH, 1);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "solar array should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        machine.tick(helper.getLevel());
        helper.assertTrue(machine.getPowerMadeLastTick() == 2,
                "single panel should produce 2 FE/t, got " + machine.getPowerMadeLastTick());
        // Add a second panel inside the existing structure.
        BlockPos secondPanel = pos(Direction.NORTH, new BlockPos(1, 0, -1));
        helper.setBlock(secondPanel, BlockRegister.SOLAR_ARRAY_PANEL.get());
        machine.tick(helper.getLevel());
        helper.assertTrue(machine.getPowerMadeLastTick() == 4,
                "two panels should produce 4 FE/t after rematch, got " + machine.getPowerMadeLastTick());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large", timeoutTicks = 40, skyAccess = true)
    public static void solarArrayStopsWhenShaded(GameTestHelper helper) {
        prepareDay(helper);
        TileSolarArray machine = placeSolar(helper, Direction.NORTH, 63);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "solar array should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        machine.tick(helper.getLevel());
        helper.assertTrue(machine.getPowerMadeLastTick() == 126,
                "array should generate before shading, got " + machine.getPowerMadeLastTick());
        helper.setBlock(pos(Direction.NORTH, new BlockPos(0, 2, 0)), Blocks.STONE);
        helper.runAfterDelay(2, () -> {
            machine.tick(helper.getLevel());
            helper.assertTrue(machine.getPowerMadeLastTick() == 0,
                    "shaded array should produce 0 FE/t, got " + machine.getPowerMadeLastTick());
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ black hole orbit guard

    @net.minecraft.gametest.framework.GameTest(template = "large", timeoutTicks = 40)
    public static void blackHoleGeneratorDoesNotBurnOutsideBlackHoleOrbit(GameTestHelper helper) {
        TileBlackHoleGenerator machine = placeBlack(helper, Direction.NORTH, BLACK_IN, BLACK_OUT, BLACK_OPTIONAL);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "black hole generator should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        machine.getItemHandler().setStackInSlot(0, new ItemStack(Items.STONE));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(machine.getItemHandler().getStackInSlot(0).is(Items.STONE)
                            && machine.getItemHandler().getStackInSlot(0).getCount() == 1,
                    "fuel must not be consumed outside a black hole orbit");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                    "energy must remain zero outside black hole orbit");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ crafting rejection

    private static ItemStack tagItem(String namespace, String path) {
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(namespace, path));
        var holders = BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) throw new IllegalStateException("item tag " + tag + " is empty");
        return new ItemStack(holders.iterator().next().value());
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++) {
            char key = rows[row].charAt(col);
            if (key == ' ') items.add(ItemStack.EMPTY);
            else items.add(keys.get(key).copy());
        }
        return items;
    }

    private static void assertRecipeRejectedWithBedrock(GameTestHelper helper, String recipe, List<ItemStack> grid) {
        List<ItemStack> broken = new ArrayList<>(grid.stream().map(ItemStack::copy).toList());
        int first = -1;
        for (int i = 0; i < broken.size(); i++) if (!broken.get(i).isEmpty()) { first = i; break; }
        broken.set(first, new ItemStack(Items.BEDROCK));
        CraftingInput input = CraftingInput.of(3, 3, broken);
        RecipeHolder<CraftingRecipe> holder = helper.getLevel().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        ResourceLocation expected = ResourceLocation.fromNamespaceAndPath("advancedrocketry", recipe);
        helper.assertTrue(holder == null || !holder.id().equals(expected),
                "bedrock replacement must not match recipe " + expected + ", got " + (holder == null ? null : holder.id()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void generatorRecipesRejectBedrockReplacement(GameTestHelper helper) {
        ItemStack structureBlock = new ItemStack(BlockRegister.STRUCTURE_BLOCK.get().asItem());
        assertRecipeRejectedWithBedrock(helper, "solararray",
                grid(Map.of('r', tagItem("c", "rods/iron"), 'u', tagItem("c", "user_interfaces"),
                        'g', tagItem("c", "glass_panes"), 'b', structureBlock), "rur", "gbg", "rrr"));
        assertRecipeRejectedWithBedrock(helper, "solarpanel",
                grid(Map.of('r', tagItem("c", "dusts/redstone"), 'g', tagItem("c", "dusts/glowstone"),
                        'b', structureBlock, 'p', tagItem("c", "plates/gold")), "rrr", "gbg", "ppp"));
        assertRecipeRejectedWithBedrock(helper, "solararraypanel",
                grid(Map.of('p', new ItemStack(BlockRegister.SOLAR_PANEL.get().asItem()),
                        's', new ItemStack(BlockRegister.STRUCTURE_TOWER.get().asItem())), "ppp", "psp", "ppp"));
        helper.succeed();
    }
}
