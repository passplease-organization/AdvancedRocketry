package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.armor.ItemSpaceChest;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetSavedData;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemLinker;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.ResearchSatellite;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.atmosphere.TileGasChargePad;
import passplease.advancedRocketry.tile.cables.TileWirelessTransciever;
import passplease.advancedRocketry.tile.hatch.TileDataBus;
import passplease.advancedRocketry.tile.multiblock.TileObservatory;
import passplease.advancedRocketry.tile.satellite.TileSatelliteTerminal;
import passplease.advancedRocketry.tile.station.StationControl;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static passplease.advancedRocketry.gametest.EquipmentGameTestSupport.tankFluid;
import static passplease.advancedRocketry.gametest.EquipmentGameTestSupport.tankWithFluid;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/**
 * Server-side tests for the gas charge pad, data bus, wireless transceiver, and their recipes.
 *
 * <p>The merge/save-while-unloaded test from the TODO is intentionally not implemented here:
 * there is no existing fixture for a real chunk unload, world save/reload, and reloading only the
 * previously unloaded network members. The data-bus persistence test exercises block-entity NBT
 * save/load through the existing world-space reload helper, not a full chunk reload.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class GasDataWirelessGameTests {
    private static final BlockPos GAS_PAD = new BlockPos(5, 3, 5);
    private static final BlockPos BUS_POS = new BlockPos(5, 3, 5);
    private static final BlockPos WIRE_BASE = new BlockPos(5, 4, 5);
    private static final BlockPos TABLE = new BlockPos(8, 2, 8);

    private record Wire(ServerLevel level, BlockPos sourceBusPos, BlockPos sourceRadioPos,
                        BlockPos targetBusPos, BlockPos targetRadioPos,
                        TileDataBus sourceBus, TileDataBus targetBus,
                        TileWirelessTransciever sourceRadio, TileWirelessTransciever targetRadio) {}

    // ------------------------------------------------------------ shared helpers

    private static ServerPlayer testPlayer(GameTestHelper helper, ServerLevel level, BlockPos blockPos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().mayBuild = true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        player.teleportTo(level, blockPos.getX() + 0.5, blockPos.getY() + 1.0, blockPos.getZ() + 0.5, 0, 0);
        GameTestSupport.onFinish(helper, () -> player.discard());
        return player;
    }

    private static ServerPlayer linkerPlayer(GameTestHelper helper, ServerLevel level, BlockPos blockPos) {
        ServerPlayer player = GameTestSupport.localPlayer(level, blockPos.above());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.LINKER.get()));
        return player;
    }

    private static void useLinker(ServerPlayer player, BlockPos pos, boolean sneak) {
        boolean previous = player.isShiftKeyDown();
        player.setShiftKeyDown(sneak);
        try {
            ItemStack linker = player.getMainHandItem();
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            linker.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        } finally {
            player.setShiftKeyDown(previous);
        }
    }

    private static void linkRadios(GameTestHelper helper, ServerPlayer player,
                                   BlockPos sourceRadioPos, BlockPos targetRadioPos) {
        useLinker(player, sourceRadioPos, false);
        helper.assertTrue(ItemLinker.origin(player.getMainHandItem()).isPresent(),
                "linker should remember the source radio");
        useLinker(player, targetRadioPos, false);
        helper.assertTrue(ItemLinker.origin(player.getMainHandItem()).isEmpty(),
                "successful radio link should clear the linker");
    }

    private static void configureWireless(GameTestHelper helper, ServerPlayer player,
                                          TileWirelessTransciever source, TileWirelessTransciever target) {
        helper.assertTrue(source.press(player, 0), "source radio sending toggle should be accepted");
        helper.assertTrue(source.press(player, 1), "source radio enable toggle should be accepted");
        helper.assertTrue(target.press(player, 1), "target radio enable toggle should be accepted");
        int network = radioNetwork(source);
        helper.assertTrue(network > 0 && network == radioNetwork(target),
                "linked radios should share a network, got " + network + " and " + radioNetwork(target));
        helper.assertTrue(radioSending(source), "source radio should be sending");
        helper.assertTrue(radioEnabled(source) && radioEnabled(target), "both radios should be enabled");
    }

    private static int radioNetwork(TileWirelessTransciever radio) {
        return getField(radio, TileWirelessTransciever.class, "network");
    }

    private static boolean radioSending(TileWirelessTransciever radio) {
        return getField(radio, TileWirelessTransciever.class, "sending");
    }

    private static boolean radioEnabled(TileWirelessTransciever radio) {
        return getField(radio, TileWirelessTransciever.class, "enabled");
    }

    private static int radioPoints(TileWirelessTransciever radio, Research type) {
        int[] buffer = getField(radio, TileWirelessTransciever.class, "buffer");
        return buffer[type.ordinal()];
    }

    private static int busPoints(TileDataBus bus) {
        return getField(bus, TileDataBus.class, "points");
    }

    private static Research busType(TileDataBus bus) {
        return getField(bus, TileDataBus.class, "type");
    }

    private static int busAmount(TileDataBus bus, Research type) {
        return busType(bus) == type ? busPoints(bus) : 0;
    }

    private static BlockState wirelessState(Direction facing) {
        return BlockRegister.WIRELESS.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    private static void face(ServerLevel level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing), 3);
    }

    private static void clear(ServerLevel level, BlockPos... positions) {
        for (BlockPos pos : positions) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
    }

    private static void discardDrops(ServerLevel level, BlockPos center) {
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(6))) {
            entity.discard();
        }
    }

    private static void forceAndLoad(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        SpaceGameTestSupport.loadChunkAt(level, pos);
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        level.setChunkForced(cx, cz, true);
        GameTestSupport.onFinish(helper, () -> level.setChunkForced(cx, cz, false));
    }

    private static TileDataBus placeBus(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BUS_POS);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, pos);
            discardDrops(level, pos);
        });
        level.setBlock(pos, BlockRegister.DATA_BUS.get().defaultBlockState(), 3);
        return blockEntity(level, pos, TileDataBus.class);
    }

    private static Wire labWire(GameTestHelper helper, int distancePoints) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(WIRE_BASE);
        BlockPos sourceBusPos = base;
        BlockPos sourceRadioPos = base.east();
        BlockPos targetBusPos = base.east(4);
        BlockPos targetRadioPos = base.east(5);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, sourceBusPos, sourceRadioPos, targetBusPos, targetRadioPos);
            discardDrops(level, base.east(2));
        });
        level.setBlock(sourceBusPos, BlockRegister.DATA_BUS.get().defaultBlockState(), 3);
        level.setBlock(sourceRadioPos, wirelessState(Direction.EAST), 3);
        level.setBlock(targetBusPos, BlockRegister.DATA_BUS.get().defaultBlockState(), 3);
        level.setBlock(targetRadioPos, wirelessState(Direction.EAST), 3);
        TileDataBus sourceBus = blockEntity(level, sourceBusPos, TileDataBus.class);
        TileDataBus targetBus = blockEntity(level, targetBusPos, TileDataBus.class);
        TileWirelessTransciever sourceRadio = blockEntity(level, sourceRadioPos, TileWirelessTransciever.class);
        TileWirelessTransciever targetRadio = blockEntity(level, targetRadioPos, TileWirelessTransciever.class);
        int put = sourceBus.put(Research.DISTANCE, distancePoints);
        if (put != distancePoints) {
            throw new IllegalStateException("source bus should accept " + distancePoints + ", got " + put);
        }
        return new Wire(level, sourceBusPos, sourceRadioPos, targetBusPos, targetRadioPos,
                sourceBus, targetBus, sourceRadio, targetRadio);
    }

    private static MultiblockGameTestSupport.Chooser observatoryChooser(BlockState motor) {
        return (offset, options) -> {
            if (offset.equals(new BlockPos(0, 3, -1)) || offset.equals(new BlockPos(0, 2, -2))
                    || offset.equals(new BlockPos(0, 1, -3))) return Blocks.GLASS.defaultBlockState();
            if (offset.equals(new BlockPos(0, -1, -2))) return motor;
            return null;
        };
    }

    private static int[] searchPoints(StationControl control) {
        Object search = getField(control, StationControl.class, "search");
        int[] points = getField(search, search.getClass(), "points");
        return points.clone();
    }

    private static int searchRemaining(StationControl control) {
        Object search = getField(control, StationControl.class, "search");
        return getField(search, search.getClass(), "remaining");
    }

    private static boolean searchRunning(StationControl control) {
        Object search = getField(control, StationControl.class, "search");
        return (Boolean) callMethod(search, search.getClass(), "running", new Class<?>[]{});
    }

    private static long lastSatelliteId(DimensionManager manager) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        return getField(data, PlanetSavedData.class, "lastSatelliteId");
    }

    private static void restoreLastSatelliteId(DimensionManager manager, long value) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        setField(data, PlanetSavedData.class, "lastSatelliteId", value);
    }

    private static void removeBody(DimensionManager manager, ResourceLocation... ids) {
        try {
            Object value = getField(manager, DimensionManager.class, "bodies");
            if (value instanceof Map<?, ?> bodies) {
                for (ResourceLocation id : ids) bodies.remove(id);
            }
        } catch (RuntimeException ignored) {
            // Best-effort cleanup for unique test body IDs.
        }
    }

    // ------------------------------------------------------------ gas charge pad

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void gasPadChargesSealedChestWithOxygen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(GAS_PAD);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, pos);
            discardDrops(level, pos);
        });
        ItemStack chest = AirtightSeal.apply(new ItemStack(Items.IRON_CHESTPLATE), level.registryAccess());
        helper.assertFalse(chest.isEmpty(), "iron chestplate should be sealable");
        int capacity = AirtightSeal.capacity();
        helper.assertTrue(capacity > 30, "spaceSuitOxygenTime must yield capacity above 30 mB, got " + capacity);
        var tank = AirtightSeal.tank(chest);
        helper.assertTrue(tank != null, "sealed chest should expose an oxygen tank");
        int initial = capacity - 30;
        int filled = tank.fill(new FluidStack(FluidsRegister.fluidOxygen, initial), EXECUTE);
        helper.assertTrue(filled == initial, "expected to fill " + initial + " mB, got " + filled);
        chest = tank.getContainer();
        helper.assertTrue(AirtightSeal.oxygen(chest) == initial,
                "expected " + initial + " mB initial oxygen, got " + AirtightSeal.oxygen(chest));

        helper.setBlock(GAS_PAD, BlockRegister.OXYGEN_CHARGER.get());
        TileGasChargePad pad = blockEntity(level, pos, TileGasChargePad.class);
        int accepted = pad.tank.fill(new FluidStack(FluidsRegister.fluidOxygen, 200), EXECUTE);
        helper.assertTrue(accepted == 200, "pad should start with 200 mB oxygen, got " + accepted);
        ServerPlayer player = testPlayer(helper, level, pos);
        player.setItemSlot(EquipmentSlot.CHEST, chest);

        helper.runAfterDelay(2, () -> {
            TileGasChargePad current = blockEntity(level, pos, TileGasChargePad.class);
            ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
            helper.assertTrue(AirtightSeal.oxygen(worn) == capacity,
                    "sealed chest should be full after 2 ticks, got " + AirtightSeal.oxygen(worn));
            helper.assertTrue(current.tank.getFluid().is(FluidsRegister.fluidOxygen)
                            && current.tank.getFluidAmount() == 170,
                    "pad should keep 170 mB oxygen, got " + current.tank.getFluid());
            helper.succeed();
        });
    }

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void gasPadFillsHydrogenTankAtCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(GAS_PAD);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, pos);
            discardDrops(level, pos);
        });
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        var tankItem = ItemRegister.LOW_PRESSURE_TANK.get();
        int capacity = tankItem.getCapacity();
        helper.assertTrue(capacity > 124, "pressure tank capacity must exceed 124 mB, got " + capacity);
        helper.assertTrue(chestItem.addArmorComponent(chest, new ItemStack(tankItem), 0),
                "empty tank should install in the dedicated slot");
        ItemStack hydrogen = tankWithFluid(tankItem, FluidsRegister.fluidHydrogen, capacity - 124);
        helper.assertTrue(chestItem.addArmorComponent(chest, hydrogen, 2),
                "hydrogen tank should install in a general slot");
        ItemStack equipped = chestItem.getComponentInSlot(chest, 0);
        helper.assertTrue(equipped.is(tankItem) && tankFluid(equipped).isEmpty(),
                "dedicated slot should start with an empty tank");

        helper.setBlock(GAS_PAD, BlockRegister.OXYGEN_CHARGER.get());
        TileGasChargePad pad = blockEntity(level, pos, TileGasChargePad.class);
        int accepted = pad.tank.fill(new FluidStack(FluidsRegister.fluidHydrogen, 300), EXECUTE);
        helper.assertTrue(accepted == 300, "pad should start with 300 mB hydrogen, got " + accepted);
        ServerPlayer player = testPlayer(helper, level, pos);
        player.setItemSlot(EquipmentSlot.CHEST, chest);

        helper.runAfterDelay(1, () -> {
            TileGasChargePad current = blockEntity(level, pos, TileGasChargePad.class);
            helper.assertTrue(current.tank.getFluid().is(FluidsRegister.fluidHydrogen)
                            && current.tank.getFluidAmount() == 200,
                    "after tick 1 pad should keep 200 mB hydrogen, got " + current.tank.getFluid());
            helper.startSequence().thenExecuteAfter(1, () -> {
                TileGasChargePad second = blockEntity(level, pos, TileGasChargePad.class);
                helper.assertTrue(second.tank.getFluid().is(FluidsRegister.fluidHydrogen)
                                && second.tank.getFluidAmount() == 176,
                        "after tick 2 pad should keep 176 mB hydrogen, got " + second.tank.getFluid());
                ItemStack dedicated = chestItem.getComponentInSlot(
                        player.getItemBySlot(EquipmentSlot.CHEST), 0);
                helper.assertTrue(dedicated.is(tankItem) && tankFluid(dedicated).isEmpty(),
                        "dedicated slot should remain an empty tank, got " + dedicated);
                helper.startSequence().thenExecuteAfter(1, () -> {
                    TileGasChargePad third = blockEntity(level, pos, TileGasChargePad.class);
                    helper.assertTrue(third.tank.getFluidAmount() == 176,
                            "after tick 3 pad should stay at 176 mB, got " + third.tank.getFluid());
                    ItemStack currentChest = player.getItemBySlot(EquipmentSlot.CHEST);
                    ItemStack stillEmpty = chestItem.getComponentInSlot(currentChest, 0);
                    helper.assertTrue(stillEmpty.is(tankItem) && tankFluid(stillEmpty).isEmpty(),
                            "dedicated slot must stay an empty tank");
                    ItemStack filled = chestItem.getComponentInSlot(currentChest, 2);
                    helper.assertTrue(tankFluid(filled).is(FluidsRegister.fluidHydrogen)
                                    && tankFluid(filled).getAmount() == capacity,
                            "general slot tank should be full after charging, got " + filled);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void gasPadStopsOnBlockedOutput(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(GAS_PAD);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, pos);
            discardDrops(level, pos);
        });
        Item oxygenBucket = ItemRegister.FLUID_BUCKETS.get("oxygen").get();
        helper.setBlock(GAS_PAD, BlockRegister.OXYGEN_CHARGER.get());
        TileGasChargePad pad = blockEntity(level, pos, TileGasChargePad.class);
        pad.items().setStackInSlot(0, new ItemStack(oxygenBucket));
        pad.items().setStackInSlot(1, new ItemStack(Items.BUCKET));

        helper.runAfterDelay(2, () -> {
            TileGasChargePad blocked = blockEntity(level, pos, TileGasChargePad.class);
            helper.assertTrue(blocked.items().getStackInSlot(0).is(oxygenBucket),
                    "input should stay unchanged while output is occupied");
            helper.assertTrue(blocked.items().getStackInSlot(1).is(Items.BUCKET),
                    "occupied output slot should stay an empty bucket");
            helper.assertTrue(blocked.tank.isEmpty(),
                    "blocked pad should not drain the bucket, got " + blocked.tank.getFluid());
            blocked.items().setStackInSlot(1, ItemStack.EMPTY);
            helper.startSequence().thenExecuteAfter(1, () -> {
                TileGasChargePad emptied = blockEntity(level, pos, TileGasChargePad.class);
                helper.assertTrue(emptied.items().getStackInSlot(0).isEmpty(),
                        "input should become empty after draining the bucket");
                ItemStack output = emptied.items().getStackInSlot(1);
                helper.assertTrue(output.is(Items.BUCKET) && output.getCount() == 1,
                        "output should hold one empty bucket, got " + output);
                helper.assertTrue(emptied.tank.getFluid().is(FluidsRegister.fluidOxygen)
                                && emptied.tank.getFluidAmount() == 1000,
                        "pad should hold 1000 mB oxygen, got " + emptied.tank.getFluid());
                helper.succeed();
            });
        });
    }

    // ------------------------------------------------------------ data bus

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void dataBusAutomationImportsUnitThroughCapability(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TileDataBus bus = placeBus(helper);
        BlockPos pos = bus.getBlockPos();
        helper.assertTrue(bus.put(Research.DISTANCE, 1990) == 1990, "bus should accept 1990 distance points");
        IItemHandler automation = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        helper.assertTrue(automation != null, "data bus should expose block item automation capability");
        ItemStack unit = dataUnit(Research.DISTANCE, 30);
        ItemStack remainder = automation.insertItem(0, unit, false);
        helper.assertTrue(remainder.isEmpty(), "automation should insert data unit into slot 0, remainder " + remainder);
        helper.assertTrue(automation.extractItem(0, 1, true).isEmpty(),
                "automation must not extract input slot 0");
        ItemStack rejected = automation.insertItem(1, new ItemStack(ItemRegister.DATA_UNIT.get()), true);
        helper.assertTrue(rejected.getCount() == 1, "automation must not insert into output slot 1");

        helper.runAfterDelay(1, () -> {
            helper.assertTrue(busPoints(bus) == 2000, "bus should reach 2000 points, got " + busPoints(bus));
            helper.assertTrue(busType(bus) == Research.DISTANCE, "bus type should stay DISTANCE");
            helper.assertTrue(bus.items().getStackInSlot(0).isEmpty(), "input slot should be emptied");
            ItemStack output = bus.items().getStackInSlot(1);
            helper.assertTrue(output.is(ItemRegister.DATA_UNIT.get()), "output should hold the data unit");
            helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(output, Research.DISTANCE) == 20,
                    "output unit should retain 20 points, got "
                            + ItemRegister.DATA_UNIT.get().getAmount(output, Research.DISTANCE));
            helper.assertTrue(automation.extractItem(0, 1, true).isEmpty(),
                    "automation must still not extract input slot 0");
            ItemStack simulated = automation.extractItem(1, 1, true);
            helper.assertTrue(simulated.is(ItemRegister.DATA_UNIT.get())
                            && ItemRegister.DATA_UNIT.get().getAmount(simulated, Research.DISTANCE) == 20,
                    "automation should extract the output unit with 20 points, got " + simulated);
            helper.succeed();
        });
    }

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void dataBusRejectsMismatchedTypeUntilDrained(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TileDataBus bus = placeBus(helper);
        helper.assertTrue(bus.put(Research.DISTANCE, 10) == 10, "bus should accept 10 distance points");
        bus.items().setStackInSlot(0, dataUnit(Research.MASS, 50));

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(busPoints(bus) == 10 && busType(bus) == Research.DISTANCE,
                    "bus should keep 10 distance points, got " + busPoints(bus) + " " + busType(bus));
            ItemStack input = bus.items().getStackInSlot(0);
            helper.assertTrue(input.is(ItemRegister.DATA_UNIT.get())
                            && ItemRegister.DATA_UNIT.get().getAmount(input, Research.MASS) == 50,
                    "mismatched input unit should remain unchanged in slot 0");
            helper.assertTrue(bus.items().getStackInSlot(1).isEmpty(), "output slot should remain empty");
            int drained = bus.take(Research.DISTANCE, 100);
            helper.assertTrue(drained == 10 && busPoints(bus) == 0,
                    "research port should drain all 10 distance points, got drained=" + drained
                            + " left=" + busPoints(bus));
            helper.startSequence().thenExecuteAfter(1, () -> {
                helper.assertTrue(busPoints(bus) == 50 && busType(bus) == Research.MASS,
                        "bus should import 50 mass points, got " + busPoints(bus) + " " + busType(bus));
                helper.assertTrue(bus.items().getStackInSlot(0).isEmpty(), "input slot should be emptied");
                ItemStack output = bus.items().getStackInSlot(1);
                helper.assertTrue(output.is(ItemRegister.DATA_UNIT.get()), "output should hold the data unit");
                helper.assertTrue(ItemRegister.DATA_UNIT.get().getDataType(output).isEmpty(),
                        "consumed unit should be empty, got " + output);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void dataBusStatePersistsAcrossReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TileDataBus bus = placeBus(helper);
        BlockPos pos = bus.getBlockPos();
        helper.assertTrue(bus.put(Research.DISTANCE, 15) == 15, "bus should start with 15 distance points");
        bus.items().setStackInSlot(0, dataUnit(Research.DISTANCE, 10));
        bus.items().setStackInSlot(1, new ItemStack(ItemRegister.DATA_UNIT.get()));
        TileDataBus reloaded = replaceAndReload(level, pos, bus);
        discardDrops(level, pos);
        helper.assertTrue(reloaded == blockEntity(level, pos, TileDataBus.class),
                "block entity should be reloaded at " + pos);

        helper.runAfterDelay(1, () -> {
            TileDataBus current = blockEntity(level, pos, TileDataBus.class);
            helper.assertTrue(busPoints(current) == 15 && busType(current) == Research.DISTANCE,
                    "reloaded bus should keep 15 distance points, got " + busPoints(current) + " " + busType(current));
            ItemStack input = current.items().getStackInSlot(0);
            helper.assertTrue(input.is(ItemRegister.DATA_UNIT.get())
                            && ItemRegister.DATA_UNIT.get().getAmount(input, Research.DISTANCE) == 10,
                    "input slot should remain a unit with 10 distance points, got " + input);
            ItemStack output = current.items().getStackInSlot(1);
            helper.assertTrue(output.is(ItemRegister.DATA_UNIT.get())
                            && ItemRegister.DATA_UNIT.get().getDataType(output).isEmpty(),
                    "output slot should remain an empty data unit, got " + output);
            current.items().setStackInSlot(1, ItemStack.EMPTY);
            helper.startSequence().thenExecuteAfter(1, () -> {
                TileDataBus updated = blockEntity(level, pos, TileDataBus.class);
                helper.assertTrue(busPoints(updated) == 25 && busType(updated) == Research.DISTANCE,
                        "bus should reach 25 distance points, got " + busPoints(updated) + " " + busType(updated));
                helper.assertTrue(updated.items().getStackInSlot(0).isEmpty(), "input slot should be emptied");
                ItemStack exported = updated.items().getStackInSlot(1);
                helper.assertTrue(exported.is(ItemRegister.DATA_UNIT.get())
                                && ItemRegister.DATA_UNIT.get().getDataType(exported).isEmpty(),
                        "output should hold the consumed empty data unit, got " + exported);
                helper.succeed();
            });
        });
    }

    // ------------------------------------------------------------ wireless transceivers

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void wirelessRequiresRearPortContact(GameTestHelper helper) {
        Wire wire = labWire(helper, 20);
        ServerLevel level = wire.level();
        ServerPlayer player = linkerPlayer(helper, level, wire.sourceBusPos());
        linkRadios(helper, player, wire.sourceRadioPos(), wire.targetRadioPos());
        configureWireless(helper, player, wire.sourceRadio(), wire.targetRadio());
        face(level, wire.sourceRadioPos(), Direction.NORTH);

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(busPoints(wire.sourceBus()) == 20,
                    "source bus should keep 20 points with rear off the bus, got " + busPoints(wire.sourceBus()));
            helper.assertTrue(radioPoints(wire.sourceRadio(), Research.DISTANCE) == 0,
                    "source radio should stay empty while rear faces away");
            helper.assertTrue(busPoints(wire.targetBus()) == 0,
                    "target bus should still be empty, got " + busPoints(wire.targetBus()));
            face(level, wire.sourceRadioPos(), Direction.EAST);
            helper.startSequence().thenExecuteAfter(3, () -> {
                helper.assertTrue(busPoints(wire.targetBus()) == 2,
                        "target bus should receive 2 points after 3 aligned ticks, got "
                                + busPoints(wire.targetBus()));
                int total = busPoints(wire.sourceBus())
                        + radioPoints(wire.sourceRadio(), Research.DISTANCE)
                        + radioPoints(wire.targetRadio(), Research.DISTANCE)
                        + busPoints(wire.targetBus());
                helper.assertTrue(total == 20, "wireless chain should conserve 20 points, got " + total);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "lab", timeoutTicks = 80)
    public static void wirelessDisablesUntilEnabledAndLimitsTransfer(GameTestHelper helper) {
        Wire wire = labWire(helper, 20);
        ServerLevel level = wire.level();
        ServerPlayer player = linkerPlayer(helper, level, wire.sourceBusPos());
        linkRadios(helper, player, wire.sourceRadioPos(), wire.targetRadioPos());

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(busPoints(wire.sourceBus()) == 20,
                    "disabled radios should keep 20 points on the source bus, got " + busPoints(wire.sourceBus()));
            helper.assertTrue(busPoints(wire.targetBus()) == 0 && radioPoints(wire.targetRadio(), Research.DISTANCE) == 0,
                    "disabled radios must not transfer any points");
            configureWireless(helper, player, wire.sourceRadio(), wire.targetRadio());
            helper.startSequence().thenExecuteAfter(5, () -> {
                helper.assertTrue(busPoints(wire.targetBus()) == 4,
                        "target bus should have 4 points after 5 ticks, got " + busPoints(wire.targetBus()));
                helper.assertTrue(radioPoints(wire.targetRadio(), Research.DISTANCE) == 1,
                        "receiving radio should buffer 1 point, got "
                                + radioPoints(wire.targetRadio(), Research.DISTANCE));
                helper.assertTrue(wire.sourceRadio().press(player, 0), "source should turn sending off");
                helper.startSequence().thenExecuteAfter(2, () -> {
                    helper.assertTrue(busPoints(wire.targetBus()) == 5,
                            "target bus should stop at 5 points, got " + busPoints(wire.targetBus()));
                    int total = busPoints(wire.sourceBus())
                            + radioPoints(wire.sourceRadio(), Research.DISTANCE)
                            + radioPoints(wire.targetRadio(), Research.DISTANCE)
                            + busPoints(wire.targetBus());
                    helper.assertTrue(total == 20, "wireless chain should conserve 20 points, got " + total);
                    helper.succeed();
                });
            });
        });
    }

    // TODO item "合并存档" is intentionally skipped: no faithful chunk-unload/save-reopen fixture.

    @GameTest(template = "lab", timeoutTicks = 60)
    public static void wirelessUnlinkDetachesOnlySender(GameTestHelper helper) {
        Wire wire = labWire(helper, 20);
        ServerLevel level = wire.level();
        ServerPlayer player = linkerPlayer(helper, level, wire.sourceBusPos());
        linkRadios(helper, player, wire.sourceRadioPos(), wire.targetRadioPos());
        configureWireless(helper, player, wire.sourceRadio(), wire.targetRadio());
        int originalNetwork = radioNetwork(wire.targetRadio());
        helper.assertTrue(originalNetwork > 0, "linked target should have a network id");
        helper.assertTrue(ItemLinker.origin(player.getMainHandItem()).isEmpty(),
                "linker should be blank before unlinking");
        useLinker(player, wire.sourceRadioPos(), true);
        helper.assertTrue(radioNetwork(wire.sourceRadio()) == 0,
                "unlinked source radio should have no network id");
        helper.assertTrue(radioNetwork(wire.targetRadio()) == originalNetwork,
                "target radio should keep its original network id");

        helper.runAfterDelay(3, () -> {
            helper.assertTrue(radioNetwork(wire.sourceRadio()) == 0, "source radio should remain unlinked");
            helper.assertTrue(radioNetwork(wire.targetRadio()) == originalNetwork,
                    "target radio should keep its network id after ticks");
            helper.assertTrue(busPoints(wire.sourceBus()) == 20,
                    "source bus should keep 20 points after unlink, got " + busPoints(wire.sourceBus()));
            helper.assertTrue(busPoints(wire.targetBus()) == 0
                            && radioPoints(wire.sourceRadio(), Research.DISTANCE) == 0
                            && radioPoints(wire.targetRadio(), Research.DISTANCE) == 0,
                    "unlinked pair must not transfer any points");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wirelessExportsObservatoryDistance(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        BlockPos controller = nextSpot(level).offset(8, 0, 8);
        forceAndLoad(helper, level, controller);
        var placed = placeInWorldAt(level, controller, "observatory", Direction.NORTH,
                observatoryChooser(BlockRegister.MOTOR.get().defaultBlockState()));
        GameTestSupport.onFinish(helper, () -> clearInWorld(level, placed, "observatory", Direction.NORTH));
        TileObservatory observatory = blockEntity(level, controller, TileObservatory.class);
        helper.assertTrue(MultiBlockController.construct(level, observatory) == MultiBlockController.Validation.VALID,
                "observatory should assemble at " + controller);
        int[] data = getField(observatory, TileObservatory.class, "data");
        data[0] = 10;
        BlockPos sourceRadioPos = controller.north();
        BlockPos targetBusPos = controller.east(4);
        BlockPos targetRadioPos = targetBusPos.east();
        GameTestSupport.onFinish(helper, () -> {
            clear(level, sourceRadioPos, targetBusPos, targetRadioPos);
            discardDrops(level, controller.east(2));
        });
        level.setBlock(sourceRadioPos, wirelessState(Direction.NORTH), 3);
        level.setBlock(targetBusPos, BlockRegister.DATA_BUS.get().defaultBlockState(), 3);
        level.setBlock(targetRadioPos, wirelessState(Direction.EAST), 3);
        TileWirelessTransciever sourceRadio = blockEntity(level, sourceRadioPos, TileWirelessTransciever.class);
        TileWirelessTransciever targetRadio = blockEntity(level, targetRadioPos, TileWirelessTransciever.class);
        TileDataBus targetBus = blockEntity(level, targetBusPos, TileDataBus.class);
        ServerPlayer player = linkerPlayer(helper, level, sourceRadioPos);
        linkRadios(helper, player, sourceRadioPos, targetRadioPos);
        configureWireless(helper, player, sourceRadio, targetRadio);

        // 强制加载后首个工作刻不固定，从接收端首次拿到距离数据开始计时。
        helper.startSequence().thenWaitUntil(() ->
                helper.assertTrue(radioPoints(targetRadio, Research.DISTANCE) > 0,
                        "waiting for the first wireless transfer"))
                .thenExecute(() -> assertObservatoryTransfer(helper, observatory, sourceRadio, targetRadio, targetBus, 0))
                .thenExecuteAfter(1, () -> assertObservatoryTransfer(helper, observatory, sourceRadio, targetRadio, targetBus, 1))
                .thenSucceed();
    }

    private static void assertObservatoryTransfer(GameTestHelper helper, TileObservatory observatory,
                                                  TileWirelessTransciever source, TileWirelessTransciever target,
                                                  TileDataBus bus, int delivered) {
        int sent = radioPoints(source, Research.DISTANCE);
        int received = radioPoints(target, Research.DISTANCE);
        int stored = busPoints(bus);
        helper.assertTrue(stored == delivered && received == 1,
                "expected " + delivered + " distance in bus and 1 in receiver, got " + stored + " and " + received);
        int total = observatory.points(0) + sent + received + stored;
        helper.assertTrue(total == 10, "observatory chain should conserve 10 distance points, got " + total);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wirelessPullsSatelliteTerminalDataAfterPower(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet moon = machinePlanet(level.getServer());
        Planet originalParent = moon.getParentProperties();
        Planet root = unboundPlanet(manager, "gdw_terminal_root", null);
        long previousLastId = lastSatelliteId(manager);
        ResearchSatellite source = (ResearchSatellite) attachSatellite(manager, root,
                BuiltinSatellites.OPTICAL, -1, 0, 1000, 2000, null);
        setField(source, ResearchSatellite.class, "points", 20);
        GameTestSupport.onFinish(helper, () -> {
            moon.setParentPlanet(originalParent);
            root.removeSatellite(source.getId());
            restoreLastSatelliteId(manager, previousLastId);
            removeBody(manager, root.getId());
        });
        moon.setParentPlanet(root);

        BlockPos base = nextSpot(level).offset(8, 0, 8);
        forceAndLoad(helper, level, base);
        BlockPos sourceRadioPos = base.east();
        BlockPos targetBusPos = base.east(4);
        BlockPos targetRadioPos = base.east(5);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, base, sourceRadioPos, targetBusPos, targetRadioPos);
            discardDrops(level, base.east(2));
        });
        level.setBlock(base, BlockRegister.SATELLITE_TERMINAL.get().defaultBlockState(), 3);
        level.setBlock(sourceRadioPos, wirelessState(Direction.EAST), 3);
        level.setBlock(targetBusPos, BlockRegister.DATA_BUS.get().defaultBlockState(), 3);
        level.setBlock(targetRadioPos, wirelessState(Direction.EAST), 3);
        TileSatelliteTerminal terminal = blockEntity(level, base, TileSatelliteTerminal.class);
        terminal.items().setStackInSlot(0, ItemRegister.satelliteChip(source.getId()));
        TileWirelessTransciever sourceRadio = blockEntity(level, sourceRadioPos, TileWirelessTransciever.class);
        TileWirelessTransciever targetRadio = blockEntity(level, targetRadioPos, TileWirelessTransciever.class);
        TileDataBus targetBus = blockEntity(level, targetBusPos, TileDataBus.class);
        ServerPlayer player = linkerPlayer(helper, level, sourceRadioPos);
        linkRadios(helper, player, sourceRadioPos, targetRadioPos);
        configureWireless(helper, player, sourceRadio, targetRadio);

        helper.runAfterDelay(2, () -> {
            helper.assertTrue(source.getPoints() == 20,
                    "unpowered terminal must not draw satellite points, got " + source.getPoints());
            helper.assertTrue(busPoints(targetBus) == 0, "unpowered target bus should stay empty");
            helper.assertTrue(radioPoints(sourceRadio, Research.DISTANCE) == 0,
                    "unpowered source radio should stay empty");
            TileSatelliteTerminal current = blockEntity(level, base, TileSatelliteTerminal.class);
            int accepted = current.power.receiveEnergy(100, false);
            helper.assertTrue(accepted == 100, "terminal should accept 100 FE, got " + accepted);
            helper.startSequence().thenExecuteAfter(2, () -> {
                TileSatelliteTerminal powered = blockEntity(level, base, TileSatelliteTerminal.class);
                TileWirelessTransciever src = blockEntity(level, sourceRadioPos, TileWirelessTransciever.class);
                TileWirelessTransciever dst = blockEntity(level, targetRadioPos, TileWirelessTransciever.class);
                TileDataBus bus = blockEntity(level, targetBusPos, TileDataBus.class);
                int stored = getField(powered, TileSatelliteTerminal.class, "stored");
                helper.assertTrue(busPoints(bus) == 1, "powered chain should deliver 1 distance point, got "
                        + busPoints(bus));
                int total = source.getPoints() + stored
                        + radioPoints(src, Research.DISTANCE)
                        + radioPoints(dst, Research.DISTANCE)
                        + busPoints(bus);
                helper.assertTrue(total == 20, "terminal chain should conserve 20 distance points, got " + total);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 372)
    public static void wirelessRespectsWarpSearchReserve(GameTestHelper helper) {
        GameTestSupport.retry(helper, 3, 120, GasDataWirelessGameTests::wirelessRespectsWarpSearchReserveAttempt);
    }

    private static void wirelessRespectsWarpSearchReserveAttempt(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.planetsMustBeDiscovered = true;
        ServerLevel level = spaceLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        StellarBody star = star(manager, "gdw_warp_star", false);
        Planet origin = unboundPlanet(manager, "gdw_warp_origin", star, true);
        Planet target = unboundPlanet(manager, "gdw_warp_target", star);
        origin.orbitalDist = 100;
        target.orbitalDist = 140;
        int stationId = retryStationId(manager, 350);
        SpaceStation station = stationIn(level.getServer(), DimensionGameTestSupport.SPACE_A, stationId, origin);
        BlockPos controller = stationControllerPos(stationId);
        GameTestSupport.onFinish(helper, () -> {
            config.planetsMustBeDiscovered = previousDiscovery;
            try {
                manager.getStationManager().unregister(station);
            } catch (RuntimeException ignored) {
                // Best-effort cleanup for the test-only station id.
            }
            removeBody(manager, star.getId(), origin.getId(), target.getId());
        });
        forceAndLoad(helper, level, controller);
        BlockPos sourceRadioPos = controller.east();
        BlockPos targetBusPos = controller.east(4);
        BlockPos targetRadioPos = controller.east(5);
        GameTestSupport.onFinish(helper, () -> {
            clear(level, controller, sourceRadioPos, targetBusPos, targetRadioPos);
            discardDrops(level, controller.east(2));
        });
        level.setBlock(controller, BlockRegister.WARP_MONITOR.get().defaultBlockState(), 3);
        level.setBlock(sourceRadioPos, wirelessState(Direction.EAST), 3);
        level.setBlock(targetBusPos, BlockRegister.DATA_BUS.get().defaultBlockState(), 3);
        level.setBlock(targetRadioPos, wirelessState(Direction.EAST), 3);
        StationControl control = blockEntity(level, controller, StationControl.class);
        control.items().setStackInSlot(5, dataUnit(Research.DISTANCE, 110));
        control.items().setStackInSlot(6, dataUnit(Research.MASS, 110));
        control.items().setStackInSlot(7, dataUnit(Research.COMPOSITION, 110));
        control.items().setStackInSlot(8, new ItemStack(ItemRegister.PLANET_CHIP.get()));
        ServerPlayer player = linkerPlayer(helper, level, sourceRadioPos);
        helper.assertTrue(control.press(player, 4), "warp search import button should accept data units");
        int[] imported = searchPoints(control);
        helper.assertTrue(imported[0] == 110 && imported[1] == 110 && imported[2] == 110,
                "warp search should hold 110 per channel after import, got " + Arrays.toString(imported));
        helper.assertTrue(control.press(player, 6), "warp search start button should accept a valid chip");
        helper.assertTrue(searchRunning(control), "warp search should be running");
        helper.assertTrue(searchRemaining(control) > 20,
                "warp search should have more than 20 ticks left, got " + searchRemaining(control));
        TileWirelessTransciever sourceRadio = blockEntity(level, sourceRadioPos, TileWirelessTransciever.class);
        TileWirelessTransciever targetRadio = blockEntity(level, targetRadioPos, TileWirelessTransciever.class);
        TileDataBus targetBus = blockEntity(level, targetBusPos, TileDataBus.class);
        linkRadios(helper, player, sourceRadioPos, targetRadioPos);
        configureWireless(helper, player, sourceRadio, targetRadio);

        // Wait until the forced chunk has actually ticked its transmitting radio.
        helper.startSequence().thenWaitUntil(() -> {
            int[] points = searchPoints(control);
            helper.assertTrue(points[0] < 110 || points[1] < 110 || points[2] < 110,
                    "waiting for the radio to export the surplus");
        }).thenExecute(() -> {
            int[] points = searchPoints(control);
            helper.assertTrue(points[0] == 100 && points[1] == 100 && points[2] == 100,
                    "warp search should keep 100 per channel reserve, got " + Arrays.toString(points));
            TileWirelessTransciever source = blockEntity(level, sourceRadioPos, TileWirelessTransciever.class);
            TileWirelessTransciever sink = blockEntity(level, targetRadioPos, TileWirelessTransciever.class);
            TileDataBus bus = blockEntity(level, targetBusPos, TileDataBus.class);
            for (Research type : List.of(Research.DISTANCE, Research.MASS, Research.COMPOSITION)) {
                int total = radioPoints(source, type) + radioPoints(sink, type) + busAmount(bus, type);
                helper.assertTrue(total == 10,
                        "wireless chain should carry 10 " + type + " above the reserve, got " + total);
            }
        }).thenSucceed();
    }

    // ------------------------------------------------------------ recipes

    private static ItemStack tagItem(String namespace, String path) {
        TagKey<Item> tag = TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(namespace, path));
        var holders = net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(tag);
        if (!holders.iterator().hasNext()) {
            throw new IllegalStateException("item tag " + tag + " is empty");
        }
        return new ItemStack(holders.iterator().next().value());
    }

    private static ItemStack tagItem(String path) {
        return tagItem("c", path);
    }

    private static ItemStack structureBlock() {
        return new ItemStack(BlockRegister.STRUCTURE_BLOCK.get().asItem());
    }

    private static List<ItemStack> grid(Map<Character, ItemStack> keys, String... rows) {
        List<ItemStack> items = new ArrayList<>();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                char key = rows[row].charAt(column);
                if (key == ' ') {
                    items.add(ItemStack.EMPTY);
                } else {
                    ItemStack stack = keys.get(key);
                    if (stack == null) throw new IllegalArgumentException("missing key " + key);
                    items.add(stack.copy());
                }
            }
        }
        return items;
    }

    private static void craft(GameTestHelper helper, String recipeId, Item expected, int count,
                              List<ItemStack> grid) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("advancedrocketry", recipeId);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        CraftingInput input = CraftingInput.of(3, 3, grid);
        RecipeHolder<CraftingRecipe> holder = manager
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElse(null);
        if (holder == null) {
            throw new IllegalStateException("expected crafting recipe " + id + ", but no recipe matched the grid");
        }
        helper.assertTrue(holder.id().equals(id), "expected recipe " + id + ", got " + holder.id());
        ItemStack assembled = holder.value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(assembled.is(expected) && assembled.getCount() == count,
                "expected " + count + "x " + expected + ", got " + assembled);

        helper.setBlock(TABLE, Blocks.CRAFTING_TABLE);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        BlockPos abs = helper.absolutePos(TABLE);
        GameTestSupport.onFinish(helper, () -> {
            helper.getLevel().setBlock(abs, Blocks.AIR.defaultBlockState(), 3);
            player.discard();
        });
        CraftingMenu menu = GameTestSupport.craftingMenu(helper, TABLE, player);
        for (int i = 0; i < 9; i++) menu.getSlot(1 + i).set(grid.get(i).copy());
        menu.slotsChanged(menu.getSlot(1).container);
        ItemStack result = menu.getSlot(0).getItem();
        helper.assertTrue(result.is(expected) && result.getCount() == count,
                "workbench result should be " + count + "x " + expected + ", got " + result);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.runAfterDelay(1, () -> {
            ItemStack taken = menu.getCarried();
            helper.assertTrue(taken.is(expected) && taken.getCount() == count,
                    "taking result should yield " + count + "x " + expected + ", got " + taken);
            for (int i = 0; i < 9; i++) {
                if (grid.get(i).isEmpty()) continue;
                helper.assertTrue(menu.getSlot(1 + i).getItem().isEmpty(),
                        "ingredient slot " + i + " should be consumed, still " + menu.getSlot(1 + i).getItem());
            }
            helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "result slot should clear after taking");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4.0));
            helper.assertTrue(drops.isEmpty(), "crafting should not drop extra items: " + drops);
            helper.succeed();
        });
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void oxygenChargerRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "oxygencharger", BlockRegister.OXYGEN_CHARGER.get().asItem(), 1,
                grid(Map.of('f', tagItem("fans/steel"), 'i', tagItem("user_interfaces"),
                            't', new ItemStack(BlockRegister.FUEL_TANK.get()),
                            'b', structureBlock(), 'p', tagItem("plates/steel"),
                            'c', new ItemStack(Items.HEAVY_WEIGHTED_PRESSURE_PLATE)),
                        "fif", "tbt", "pcp"));
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void dataBusRecipeCraftsOne(GameTestHelper helper) {
        craft(helper, "databus", BlockRegister.DATA_BUS.get().asItem(), 1,
                grid(Map.of('m', structureBlock(), 'c', new ItemStack(ItemRegister.DATA_UNIT.get())),
                        "m  ", "c  ", "   "));
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void wirelessTranscieverRecipeCraftsFour(GameTestHelper helper) {
        craft(helper, "wirelesstransciever", BlockRegister.WIRELESS.get().asItem(), 4,
                grid(Map.of('g', tagItem("glass_panes/colorless"),
                            'd', new ItemStack(ItemRegister.DATA_UNIT.get())),
                        "ggg", " d ", "ggg"));
    }
}
