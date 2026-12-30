package passplease.advancedRocketry.gametest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.ResearchMenu;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetSavedData;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.rocket.RocketPayload;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.TileAstrobodyDataProcessor;
import passplease.advancedRocketry.tile.multiblock.TileObservatory;
import passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder;
import passplease.advancedRocketry.util.AsteroidDefinition;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side coverage for the satellite builder, observatory, and astrobody data processor. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SatelliteObservatoryProcessorGameTests {
    private static final ResourceLocation SMALL_ASTEROID =
            ResourceLocation.fromNamespaceAndPath("advancedrocketry", "small");

    private static ServerPlayer playerBeside(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 2.5, 0, 0);
        return player;
    }

    private static ResearchMenu openMenu(GameTestHelper helper, ServerLevel level, BlockPos controller, ServerPlayer player) {
        useBlock(helper, level, controller, player);
        helper.assertTrue(player.containerMenu instanceof ResearchMenu,
                "expected ResearchMenu at " + controller + ", got " + player.containerMenu);
        return (ResearchMenu) player.containerMenu;
    }

    private static TileSatelliteBuilder placeBuilder(GameTestHelper helper, ServerLevel level) {
        var placed = placeInWorld(level, "satellitebuilder", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        return blockEntity(level, placed.controller(), TileSatelliteBuilder.class);
    }

    private static TileSatelliteBuilder constructBuilder(GameTestHelper helper, ServerLevel level) {
        var placed = placeInWorld(level, "satellitebuilder", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileSatelliteBuilder machine = blockEntity(level, placed.controller(), TileSatelliteBuilder.class);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "satellite builder should assemble with its energy input");
        return machine;
    }

    private static void loadStandardPayload(TileSatelliteBuilder builder) {
        ItemStackHandler items = builder.getItemHandler();
        items.setStackInSlot(0, new ItemStack(ItemRegister.OPTICAL_SENSOR.get()));
        items.setStackInSlot(1, new ItemStack(ItemRegister.BASIC_SOLAR_PANEL.get()));
        items.setStackInSlot(2, new ItemStack(ItemRegister.BASIC_SOLAR_PANEL.get()));
        items.setStackInSlot(3, new ItemStack(ItemRegister.BASIC_BATTERY.get()));
        items.setStackInSlot(4, new ItemStack(ItemRegister.DATA_UNIT.get()));
    }

    private static CompoundTag payloadTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(RocketPayload.KEY);
    }

    private static void charge(TileSatelliteBuilder builder, int amount) {
        int received = builder.getEnergyHandler().receiveEnergy(amount, false);
        if (received != amount) throw new AssertionError("builder accepted " + received + " instead of " + amount);
    }

    private static long lastSatelliteId(DimensionManager manager) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        return getField(data, PlanetSavedData.class, "lastSatelliteId");
    }

    private static void restoreLastSatelliteId(DimensionManager manager, long value) {
        Object data = getField(manager, DimensionManager.class, "savedData");
        setField(data, PlanetSavedData.class, "lastSatelliteId", value);
    }

    private static Planet freshPlanet(MinecraftServer server, String path) {
        return unboundPlanet(DimensionManager.get(server), path, null);
    }

    private static long addOwnedSatellite(DimensionManager manager, Planet planet, ResourceLocation type,
                                          long requestedId, int generation, int capacity, UUID owner) {
        PoweredSatellite satellite = (PoweredSatellite) (requestedId < 0
                ? manager.createSatellite(type)
                : manager.restoreSatellite(type, requestedId).orElseThrow());
        satellite.configure(generation, capacity, 0);
        satellite.launchedBy(owner);
        planet.addSatellite(satellite);
        return satellite.getId();
    }

    private static MultiblockGameTestSupport.Chooser observatoryChooser(BlockState motor) {
        return (offset, options) -> {
            if (offset.equals(new BlockPos(0, 3, -1)) || offset.equals(new BlockPos(0, 2, -2))
                    || offset.equals(new BlockPos(0, 1, -3))) return Blocks.GLASS.defaultBlockState();
            if (offset.equals(new BlockPos(0, -1, -2))) return motor;
            return null;
        };
    }

    private static TileObservatory placeObservatory(GameTestHelper helper, ServerLevel level, BlockState motor) {
        var placed = placeInWorldAt(level, nextSpot(level), "observatory", Direction.NORTH, observatoryChooser(motor));
        return blockEntity(level, placed.controller(), TileObservatory.class);
    }

    private static TileObservatory constructObservatory(GameTestHelper helper, ServerLevel level, BlockState motor) {
        TileObservatory machine = placeObservatory(helper, level, motor);
        BlockPos controller = machine.getBlockPos();
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "observatory should assemble at " + controller);
        return machine;
    }

    private static int[] observatoryData(TileObservatory machine) {
        return getField(machine, TileObservatory.class, "data");
    }

    private static List<ResourceLocation> menuResults(ResearchMenu menu) {
        return getField(menu, ResearchMenu.class, "results");
    }

    private static List<Long> menuSatellites(ResearchMenu menu) {
        return getField(menu, ResearchMenu.class, "satellites");
    }

    private static int menuValue(ResearchMenu menu, int index) {
        return callInt(menu, ResearchMenu.class, "value", new Class<?>[]{int.class}, index);
    }

    private static long menuSelected(ResearchMenu menu) {
        return callLong(menu, ResearchMenu.class, "selected", new Class<?>[]{});
    }

    private static int menuSize(ResearchMenu menu) {
        return getField(menu, ResearchMenu.class, "size");
    }

    private static TileAstrobodyDataProcessor placeProcessor(GameTestHelper helper, ServerLevel level) {
        var placed = placeInWorld(level, "planetanalyser", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        return blockEntity(level, placed.controller(), TileAstrobodyDataProcessor.class);
    }

    private static TileAstrobodyDataProcessor constructProcessor(GameTestHelper helper, ServerLevel level) {
        TileAstrobodyDataProcessor machine = placeProcessor(helper, level);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "planet analyser should assemble at " + machine.getBlockPos());
        return machine;
    }

    private static void chargeProcessor(TileAstrobodyDataProcessor machine, int amount) {
        int received = machine.getEnergyHandler().receiveEnergy(amount, false);
        if (received != amount) throw new AssertionError("processor accepted " + received + " instead of " + amount);
    }

    private static void tickProcessor(GameTestHelper helper, ServerLevel level, TileAstrobodyDataProcessor machine,
                                      int ticks) {
        for (int i = 0; i < ticks; i++) machine.tick(level);
    }

    private static void reloadPlanet(ServerLevel level, Planet planet) {
        var registries = level.registryAccess();
        CompoundTag saved = planet.serializeNBT(registries);
        planet.deserializeNBT(registries, saved);
    }

    // ------------------------------------------------------------ satellite builder

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderEnergyPortOpensMenu(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        var placed = placeInWorld(level, "satellitebuilder", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileSatelliteBuilder machine = blockEntity(level, placed.controller(), TileSatelliteBuilder.class);
        ServerPlayer player = playerBeside(helper, level, placed.controller());
        ResearchMenu menu = openMenu(helper, level, placed.controller(), player);
        helper.assertTrue(machine.constructed(), "satellite builder should assemble from its full definition");
        helper.assertTrue(menu.stillValid(player), "opened menu should stay valid for a nearby player");
        BlockPos energyPos = memberWithRole(machine.boundLayout(), MultiblockPorts.ENERGY_INPUT);
        IEnergyStorage port = level.getCapability(Capabilities.EnergyStorage.BLOCK, energyPos, null);
        helper.assertTrue(port != null, "energy input port should expose storage");
        helper.assertTrue(port.receiveEnergy(100, false) == 100, "energy input port should accept 100 FE");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 100,
                "controller should receive 100 FE, got " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderRejectsMissingSolarPanel(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        ItemStackHandler items = machine.getItemHandler();
        items.setStackInSlot(0, new ItemStack(ItemRegister.OPTICAL_SENSOR.get()));
        items.setStackInSlot(1, new ItemStack(ItemRegister.BASIC_BATTERY.get()));
        charge(machine, 1000);
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertFalse(menu.clickMenuButton(player, 3), "assembling without a solar panel must be rejected");
        for (int i = 0; i < 101; i++) machine.tick(level);
        helper.assertTrue(machine.getItemHandler().getStackInSlot(8).isEmpty(), "no product should be created");
        helper.assertTrue(machine.progress() == 0, "progress should remain zero, got " + machine.progress());
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 1000, "energy must not be spent");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(0).is(ItemRegister.OPTICAL_SENSOR.get()),
                "optical sensor should remain in input");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(1).is(ItemRegister.BASIC_BATTERY.get()),
                "basic battery should remain in input");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderProducesUnnumberedPayload(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        loadStandardPayload(machine);
        charge(machine, 1000);
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(menu.clickMenuButton(player, 3), "valid unnumbered payload should start assembling");
        for (int i = 0; i < TileSatelliteBuilder.DURATION; i++) machine.tick(level);
        ItemStack product = machine.getItemHandler().getStackInSlot(8);
        helper.assertFalse(product.isEmpty(), "builder should produce a satellite payload");
        helper.assertTrue(RocketPayload.valid(product), "product should be a valid RocketPayload");
        var data = payloadTag(product);
        helper.assertTrue(data.getString("type").equals(BuiltinSatellites.OPTICAL.toString()),
                "payload type should be optical, got " + data.getString("type"));
        helper.assertTrue(data.getInt("generation") == 8, "generation should be 8, got " + data.getInt("generation"));
        helper.assertTrue(data.getInt("capacity") == 10000, "capacity should be 10000, got " + data.getInt("capacity"));
        helper.assertTrue(data.getInt("data_capacity") == 1000,
                "data capacity should be 1000, got " + data.getInt("data_capacity"));
        helper.assertTrue(product.get(ItemRegister.SATELLITE_ID.get()) == null,
                "unnumbered payload must not carry a satellite id");
        for (int slot = 0; slot <= 6; slot++) {
            helper.assertTrue(machine.getItemHandler().getStackInSlot(slot).isEmpty(),
                    "ingredient slot " + slot + " should be consumed");
        }
        helper.assertTrue(machine.progress() == 0, "progress should reset after completion");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "exactly 1000 FE should be consumed, left " + machine.getEnergyHandler().getEnergyStored());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderReloadContinuesAfterPowerLoss(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        loadStandardPayload(machine);
        charge(machine, 400);
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(menu.clickMenuButton(player, 3), "payload assembly should start");
        for (int i = 0; i < 60; i++) machine.tick(level);
        helper.assertTrue(machine.progress() == 40, "400 FE should pay for 40 work ticks, got " + machine.progress());
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0, "400 FE should be spent");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(8).isEmpty(), "no product before finishing");
        TileSatelliteBuilder loaded = replaceAndReload(level, controller, machine);
        helper.assertTrue(MultiBlockController.construct(level, loaded) == MultiBlockController.Validation.VALID,
                "reloaded builder should reassemble");
        helper.assertTrue(loaded.getItemHandler().getStackInSlot(0).is(ItemRegister.OPTICAL_SENSOR.get()),
                "reloaded builder should keep its payload parts");
        charge(loaded, 600);
        loaded.tick(level);
        loaded.tick(level);
        for (int i = 0; i < 58; i++) loaded.tick(level);
        ItemStack product = loaded.getItemHandler().getStackInSlot(8);
        helper.assertTrue(product.is(ItemRegister.SATELLITE.get()) && product.getCount() == 1,
                "reloaded builder should finish exactly one payload, got " + product);
        helper.assertTrue(RocketPayload.valid(product), "finished payload should be valid");
        helper.assertTrue(loaded.getEnergyHandler().getEnergyStored() == 0,
                "the 600 FE supplement should be fully consumed");
        helper.assertTrue(loaded.progress() == 0, "progress should reset after completion");
        for (int slot = 0; slot <= 6; slot++) {
            helper.assertTrue(loaded.getItemHandler().getStackInSlot(slot).isEmpty(),
                    "ingredient slot " + slot + " should be consumed");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderChangingComponentCancelsBuild(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        loadStandardPayload(machine);
        charge(machine, 1000);
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(menu.clickMenuButton(player, 3), "payload assembly should start");
        for (int i = 0; i < 50; i++) machine.tick(level);
        helper.assertTrue(machine.progress() == 50, "expected progress 50, got " + machine.progress());
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 500, "50 ticks should cost 500 FE");
        ItemStack removed = machine.getItemHandler().extractItem(0, 1, false);
        helper.assertTrue(removed.is(ItemRegister.OPTICAL_SENSOR.get()), "test should remove the optical sensor");
        machine.getItemHandler().setStackInSlot(0, new ItemStack(ItemRegister.COMPOSITION_SENSOR.get()));
        helper.assertTrue(machine.progress() == 0, "changing a functional part should reset progress");
        for (int i = 0; i < 60; i++) machine.tick(level);
        helper.assertTrue(machine.getItemHandler().getStackInSlot(8).isEmpty(),
                "cancelled build must not create a product");
        helper.assertTrue(machine.progress() == 0, "progress should stay zero after cancellation");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 500,
                "cancelled build must not spend further energy");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(0).is(ItemRegister.COMPOSITION_SENSOR.get()),
                "replacement component should remain in slot 0");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderOwnerUsesLauncherOnDeploy(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet target = freshPlanet(level.getServer(), "sop_launch_target");
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        loadStandardPayload(machine);
        charge(machine, 1000);
        ServerPlayer assembler = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, assembler);
        helper.assertTrue(menu.clickMenuButton(assembler, 3), "player A should start assembling");
        for (int i = 0; i < TileSatelliteBuilder.DURATION; i++) machine.tick(level);
        ItemStack product = machine.getItemHandler().getStackInSlot(8).copy();
        helper.assertTrue(RocketPayload.valid(product), "assembler should produce a valid payload");
        ServerPlayer launcher = playerBeside(helper, level, controller);
        long longAssigned = RocketPayload.deploy(level, target, product, launcher.getUUID());
        GameTestSupport.onFinish(helper, () -> {
            target.removeSatellite(longAssigned);
            restoreLastSatelliteId(manager, previousLastId);
        });
        helper.assertTrue(longAssigned > 0, "deploy should assign a positive satellite id");
        helper.assertTrue(lastSatelliteId(manager) == previousLastId + 1,
                "deploy should allocate exactly one long id, was " + previousLastId + " now " + lastSatelliteId(manager));
        reloadPlanet(level, target);
        helper.assertTrue(target.getAllSatellites().size() == 1,
                "planet reload should restore exactly one satellite, got " + target.getAllSatellites());
        var restored = target.getSatellite(longAssigned);
        helper.assertTrue(restored instanceof PoweredSatellite powered, "restored satellite should be powered");
        PoweredSatellite satellite = (PoweredSatellite) restored;
        helper.assertTrue(satellite.belongsTo(launcher.getUUID()),
                "launched satellite should belong to player B");
        helper.assertFalse(satellite.belongsTo(assembler.getUUID()),
                "assembled payload launched by B must not belong to player A");
        helper.assertTrue(satellite.getType().equals(BuiltinSatellites.OPTICAL),
                "restored satellite should keep its optical type");
        helper.assertTrue(satellite.getPowerPerTick() == 8, "restored generation should be 8");
        helper.assertTrue(satellite.getEnergyCapacity() == 10000, "restored capacity should be 10000");
        helper.assertTrue(satellite.getDataCapacity() == 1000, "restored data capacity should be 1000");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderListsOnlyOwnedSatellitesAcrossPlanets(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet first = freshPlanet(level.getServer(), "sop_select_first");
        Planet second = freshPlanet(level.getServer(), "sop_select_second");
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        ServerPlayer player = playerBeside(helper, level, controller);
        UUID owner = player.getUUID();
        UUID stranger = new UUID(0L, 0x5E1EC7L);
        long firstOwned = addOwnedSatellite(manager, first, BuiltinSatellites.OPTICAL, -1, 4, 1000, owner);
        long firstForeign = addOwnedSatellite(manager, first, BuiltinSatellites.MASS, -1, 4, 1000, stranger);
        long secondOwned = addOwnedSatellite(manager, second, BuiltinSatellites.COMPOSITION, -1, 4, 1000, owner);
        long secondForeign = addOwnedSatellite(manager, second, BuiltinSatellites.MASS, -1, 4, 1000, stranger);
        GameTestSupport.onFinish(helper, () -> {
            for (long id : new long[]{firstOwned, firstForeign, secondOwned, secondForeign}) {
                first.removeSatellite(id);
                second.removeSatellite(id);
            }
            restoreLastSatelliteId(manager, previousLastId);
        });
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(menu.clickMenuButton(player, 5), "scan button should populate owned satellites");
        List<Long> listed = menuSatellites(menu);
        List<Long> expected = List.of(Math.min(firstOwned, secondOwned), Math.max(firstOwned, secondOwned));
        helper.assertTrue(listed.equals(expected),
                "menu should list only player A's two satellites " + expected + ", got " + listed);
        helper.assertTrue(menuValue(menu, 9) == 2, "menu should report two choices");
        helper.assertTrue(menuSelected(menu) == expected.get(0),
                "first selection should be the first sorted id " + expected.get(0) + ", got " + menuSelected(menu));
        helper.assertTrue(menu.clickMenuButton(player, 2), "next page button should advance selection");
        helper.assertTrue(menuSelected(menu) == expected.get(1),
                "second selection should be the other id, got " + menuSelected(menu));
        helper.assertTrue(menu.clickMenuButton(player, 2), "second next page should wrap to the first id");
        helper.assertTrue(menuSelected(menu) == expected.get(0),
                "wrapped selection should return to the first id, got " + menuSelected(menu));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderWritesLongSatelliteId(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = freshPlanet(level.getServer(), "sop_long_target");
        long longId = (1L << 60) + 19L;
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        ServerPlayer player = playerBeside(helper, level, controller);
        addOwnedSatellite(manager, planet, BuiltinSatellites.OPTICAL, longId, 4, 1000, player.getUUID());
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(longId);
            restoreLastSatelliteId(manager, previousLastId);
        });
        machine.getItemHandler().setStackInSlot(7, ItemRegister.satelliteChip(longId));
        charge(machine, 1000);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(menu.clickMenuButton(player, 5), "builder should list the long-id satellite");
        helper.assertTrue(menuSelected(menu) == longId, "long id should survive menu selection");
        helper.assertTrue(menu.clickMenuButton(player, 4), "writing the long-id chip should start");
        for (int i = 0; i < TileSatelliteBuilder.DURATION; i++) machine.tick(level);
        helper.assertTrue(machine.getItemHandler().getStackInSlot(7).isEmpty(),
                "the input satellite chip should be consumed once");
        ItemStack output = machine.getItemHandler().getStackInSlot(8);
        helper.assertTrue(output.is(ItemRegister.SATELLITE_CHIP.get()) && output.getCount() == 1,
                "builder should output exactly one programmed chip, got " + output);
        Long written = output.get(ItemRegister.SATELLITE_ID.get());
        helper.assertTrue(written != null && written == longId,
                "output satellite_id should keep the full long value, got " + written);
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "100 work ticks should consume 1000 FE");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void satelliteBuilderRejectsExpiredTarget(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        DimensionManager manager = DimensionManager.get(level.getServer());
        long previousLastId = lastSatelliteId(manager);
        Planet planet = freshPlanet(level.getServer(), "sop_expired_target");
        TileSatelliteBuilder machine = placeBuilder(helper, level);
        BlockPos controller = machine.getBlockPos();
        ServerPlayer player = playerBeside(helper, level, controller);
        long id = addOwnedSatellite(manager, planet, BuiltinSatellites.OPTICAL, -1, 4, 1000, player.getUUID());
        GameTestSupport.onFinish(helper, () -> {
            planet.removeSatellite(id);
            restoreLastSatelliteId(manager, previousLastId);
        });
        ItemStack inputChip = ItemRegister.satelliteChip(id);
        machine.getItemHandler().setStackInSlot(7, inputChip.copy());
        charge(machine, 1000);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(menu.clickMenuButton(player, 5), "builder should list the owned satellite");
        helper.assertTrue(menu.clickMenuButton(player, 4), "writing should start for the owned satellite");
        helper.assertTrue((boolean) getField(machine, TileSatelliteBuilder.class, "building"),
                "builder should enter building state");
        planet.removeSatellite(id);
        for (int i = 0; i < TileSatelliteBuilder.DURATION; i++) machine.tick(level);
        helper.assertTrue(machine.getItemHandler().getStackInSlot(8).isEmpty(),
                "expired satellite target must not produce an output chip");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(7).is(ItemRegister.SATELLITE_CHIP.get()),
                "input chip should remain when target validation fails");
        helper.assertTrue(machine.progress() == 0, "failed build should reset progress");
        helper.assertFalse((boolean) getField(machine, TileSatelliteBuilder.class, "building"),
                "failed build should leave building state");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "work ticks are still paid before the final ownership check");
        helper.succeed();
    }

    // ------------------------------------------------------------ observatory

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatoryRangeScalesWithMotorTier(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        BlockState[] motors = {
                BlockRegister.MOTOR.get().defaultBlockState(),
                BlockRegister.ADVANCED_MOTOR.get().defaultBlockState(),
                BlockRegister.ENHANCED_MOTOR.get().defaultBlockState(),
                BlockRegister.ELITE_MOTOR.get().defaultBlockState()
        };
        int[] expected = {35, 60, 110, 185};
        for (int i = 0; i < motors.length; i++) {
            var placed = placeInWorld(level, "observatory", Direction.NORTH, observatoryChooser(motors[i]));
            TileObservatory machine = blockEntity(level, placed.controller(), TileObservatory.class);
            ServerPlayer player = playerBeside(helper, level, placed.controller());
            useBlock(helper, level, placed.controller(), player);
            helper.assertTrue(machine.constructed(), "observatory should assemble with motor tier " + i);
            helper.assertTrue(player.containerMenu instanceof ResearchMenu,
                    "assembled observatory should open its menu");
            helper.assertTrue(machine.range() == expected[i],
                    "tier " + i + " should yield range " + expected[i] + ", got " + machine.range());
            clearInWorld(level, placed, "observatory", Direction.NORTH);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatoryMotorSlotRejectsStructureBlock(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        BlockState advancedStructure = BlockRegister.ADVANCED_STRUCTURE_BLOCK.get().defaultBlockState();
        var placed = placeInWorld(level, "observatory", Direction.NORTH, observatoryChooser(advancedStructure));
        TileObservatory machine = blockEntity(level, placed.controller(), TileObservatory.class);
        ServerPlayer player = playerBeside(helper, level, placed.controller());
        useBlock(helper, level, placed.controller(), player);
        helper.assertFalse(machine.constructed(),
                "advanced structure block in the motor cell must not satisfy the motor option");
        helper.assertFalse(player.containerMenu instanceof ResearchMenu,
                "failed observatory assembly must not open its menu");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatorySpaceOrbitCollectsEvenWhenCovered(GameTestHelper helper) {
        ServerLevel space = requiredLevel(helper, DimensionManager.SPACE_STATION);
        DimensionManager manager = DimensionManager.get(space.getServer());
        StellarBody star = star(manager, "sop_observatory_star", false);
        int stationId = 140;
        IOrbitable body = star;
        SpaceStation station = stationIn(space.getServer(), DimensionManager.SPACE_STATION, stationId, body);
        BlockPos controllerPos = stationSpot(space.getServer(), DimensionManager.SPACE_STATION, stationId, 120);
        var placed = placeInWorldAt(space, controllerPos, "observatory", Direction.NORTH,
                observatoryChooser(BlockRegister.MOTOR.get().defaultBlockState()));
        TileObservatory machine = blockEntity(space, controllerPos, TileObservatory.class);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                space.setBlock(controllerPos.offset(dx, 4, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        ServerPlayer player = playerBeside(helper, space, controllerPos);
        ResearchMenu menu = openMenu(helper, space, controllerPos, player);
        helper.assertTrue(machine.constructed(), "space observatory should assemble");
        helper.assertFalse(machine.isEnabled(), "observatory should start disabled");
        helper.assertTrue(menu.clickMenuButton(player, 0), "enable button should be accepted");
        helper.assertTrue(machine.isEnabled(), "observatory should be enabled");
        invokeRunMachine(machine, space, TileObservatory.PERIOD);
        helper.assertTrue(machine.points(0) == 100 && machine.points(1) == 100 && machine.points(2) == 100,
                "one space period should add 100 to each channel, got " + machine.points(0) + "/"
                        + machine.points(1) + "/" + machine.points(2));
        clearInWorld(space, placed, "observatory", Direction.NORTH);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatoryExportsPartialDataUnit(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileObservatory machine = placeObservatory(helper, level, BlockRegister.MOTOR.get().defaultBlockState());
        BlockPos controller = machine.getBlockPos();
        observatoryData(machine)[2] = 1200;
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(machine.constructed(), "observatory should assemble");
        machine.getItemHandler().setStackInSlot(1, new ItemStack(ItemRegister.DATA_UNIT.get()));
        helper.assertTrue(menu.clickMenuButton(player, 8), "mass transfer button should be accepted");
        helper.assertTrue(machine.points(2) == 200, "machine should keep 200 mass points, got " + machine.points(2));
        ItemStack unit = machine.getItemHandler().getStackInSlot(1);
        helper.assertTrue(unit.is(ItemRegister.DATA_UNIT.get()), "slot 1 should hold the data unit");
        helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(unit, Research.MASS) == 1000,
                "exported data unit should receive 1000 mass points");
        helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(menu.getSlot(1).getItem(), Research.MASS) == 1000,
                "synchronized menu slot should show 1000 mass points");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatoryImportsPartialDataUnit(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileObservatory machine = placeObservatory(helper, level, BlockRegister.MOTOR.get().defaultBlockState());
        BlockPos controller = machine.getBlockPos();
        observatoryData(machine)[1] = 1950;
        machine.getItemHandler().setStackInSlot(1, dataUnit(Research.COMPOSITION, 100));
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(machine.constructed(), "observatory should assemble");
        helper.assertTrue(menu.clickMenuButton(player, 7), "composition transfer button should be accepted");
        helper.assertTrue(machine.points(1) == 2000, "machine should reach 2000 composition points");
        ItemStack unit = machine.getItemHandler().getStackInSlot(1);
        helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(unit, Research.COMPOSITION) == 50,
                "imported unit should retain 50 composition points, got "
                        + ItemRegister.DATA_UNIT.get().getAmount(unit, Research.COMPOSITION));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatoryRefreshConsumesDistanceOnce(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileObservatory machine = placeObservatory(helper, level, BlockRegister.MOTOR.get().defaultBlockState());
        BlockPos controller = machine.getBlockPos();
        observatoryData(machine)[0] = 100;
        ServerPlayer player = playerBeside(helper, level, controller);
        ResearchMenu menu = openMenu(helper, level, controller, player);
        helper.assertTrue(machine.constructed(), "observatory should assemble");
        helper.assertTrue(menu.clickMenuButton(player, 3), "search refresh should be accepted");
        helper.assertTrue(machine.points(0) == 0, "refresh should consume exactly 100 distance points");
        long seed = machine.seed();
        helper.assertTrue(seed >= 0, "refresh should record the search seed");
        menu.broadcastChanges();
        helper.assertTrue(machine.range() == 35, "basic observatory range should be 35");
        List<ResourceLocation> expected = AsteroidDefinition.search(level, seed, 35);
        List<ResourceLocation> results = menuResults(menu);
        helper.assertTrue(!expected.isEmpty() && results.equals(expected),
                "menu should publish the registered targets for seed " + seed + ", expected " + expected + ", got " + results);
        helper.assertTrue(menuValue(menu, 9) == expected.size(), "menu result count should match the search");
        helper.assertTrue(menuSelected(menu) == seed, "menu should publish the exact search seed");
        helper.assertFalse(menu.clickMenuButton(player, 3), "refresh should fail without distance points");
        helper.assertTrue(machine.points(0) == 0, "failed refresh must not consume anything");
        helper.assertTrue(machine.seed() == seed, "failed refresh must not change the seed");
        menu.broadcastChanges();
        helper.assertTrue(menuResults(menu).equals(expected) && menuValue(menu, 9) == expected.size(),
                "failed refresh must not change results");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void observatoryWritesChipLooseDataRequirements(GameTestHelper helper) {
        ServerLevel space = requiredLevel(helper, DimensionManager.SPACE_STATION);
        BlockPos controller = stationSpot(space.getServer(), DimensionManager.SPACE_STATION, 141, 120);
        var placed = placeInWorldAt(space, controller, "observatory", Direction.NORTH,
                observatoryChooser(BlockRegister.MOTOR.get().defaultBlockState()));
        GameTestSupport.onFinish(helper, () -> clearInWorld(space, placed, "observatory", Direction.NORTH));
        TileObservatory machine = blockEntity(space, controller, TileObservatory.class);
        int[] data = observatoryData(machine);
        data[0] = 100;
        ServerPlayer player = playerBeside(helper, space, controller);
        ResearchMenu menu = openMenu(helper, space, controller, player);
        helper.assertTrue(machine.constructed(), "observatory should assemble");
        helper.assertTrue(menu.clickMenuButton(player, 0) && machine.isEnabled(), "observatory should enable");
        helper.assertTrue(menu.clickMenuButton(player, 3), "search refresh should succeed");
        menu.broadcastChanges();
        long seed = machine.seed();
        List<ResourceLocation> results = menuResults(menu);
        helper.assertTrue(!results.isEmpty(), "search should produce at least one target");
        ResourceLocation expectedType = results.get(0);
        data[1] = 200;
        data[2] = 1200;
        machine.getEnergyHandler().receiveEnergy(500, false);
        machine.getItemHandler().setStackInSlot(0, new ItemStack(ItemRegister.ASTEROID_CHIP.get()));
        helper.assertTrue(menu.clickMenuButton(player, 4), "writing the selected target should succeed");
        helper.assertTrue(machine.points(1) == 0, "composition points floor at zero");
        helper.assertTrue(machine.points(2) == 200, "mass points should drop from 1200 to 200");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "writing should cost 500 FE");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(0).isEmpty(),
                "empty input chip should be moved to output");
        ItemStack output = machine.getItemHandler().getStackInSlot(2);
        helper.assertTrue(output.is(ItemRegister.ASTEROID_CHIP.get()),
                "output slot should contain the programmed asteroid chip");
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getUUID(output) != null
                        && ItemRegister.ASTEROID_CHIP.get().getUUID(output) == seed,
                "chip seed should equal the search seed");
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getType(output) != null
                        && ItemRegister.ASTEROID_CHIP.get().getType(output).equals(expectedType.toString()),
                "chip type should equal the selected target");
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getMaxData(output) == 1000,
                "written chip should have max data 1000");
        menu.broadcastChanges();
        helper.assertTrue(menuValue(menu, 5) == 0 && menuValue(menu, 6) == 200,
                "menu should synchronize the reduced composition and mass values");
        helper.succeed();
    }

    // ------------------------------------------------------------ astrobody data processor

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetAnalyserProcessesChannelsInParallel(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileAstrobodyDataProcessor machine = placeProcessor(helper, level);
        ItemStackHandler items = machine.getItemHandler();
        items.setStackInSlot(0, asteroidChip(1, SMALL_ASTEROID, 3));
        items.setStackInSlot(1, dataUnit(Research.DISTANCE, 20));
        items.setStackInSlot(2, dataUnit(Research.COMPOSITION, 20));
        items.setStackInSlot(3, dataUnit(Research.MASS, 20));
        chargeProcessor(machine, 2000);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "planet analyser should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        tickProcessor(helper, level, machine, 20);
        ItemStack chip = items.getStackInSlot(0);
        helper.assertTrue(chip.is(ItemRegister.ASTEROID_CHIP.get()), "chip should remain in the input slot");
        for (Research type : Research.values()) {
            if (type != Research.DISTANCE && type != Research.COMPOSITION && type != Research.MASS) continue;
            helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getAmount(chip, type) == 1,
                    "chip " + type + " should advance to 1, got " + ItemRegister.ASTEROID_CHIP.get().getAmount(chip, type));
        }
        for (int i = 0; i < 3; i++) {
            Research type = List.of(Research.DISTANCE, Research.COMPOSITION, Research.MASS).get(i);
            helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(items.getStackInSlot(1 + i), type) == 19,
                    type + " unit should have 19 left, got "
                            + ItemRegister.DATA_UNIT.get().getAmount(items.getStackInSlot(1 + i), type));
        }
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "20 parallel work ticks should consume 2000 FE");
        helper.assertTrue(items.getStackInSlot(4).isEmpty(), "chip should not be full yet");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetAnalyserSkipsFullChannelWithoutCost(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileAstrobodyDataProcessor machine = placeProcessor(helper, level);
        ItemStackHandler items = machine.getItemHandler();
        ItemStack chip = asteroidChip(2, SMALL_ASTEROID, 1);
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().setData(chip, Research.DISTANCE, 1),
                "test setup should fill the chip distance field");
        items.setStackInSlot(0, chip);
        items.setStackInSlot(1, dataUnit(Research.DISTANCE, 20));
        machine.toggle(1);
        machine.toggle(2);
        helper.assertTrue(machine.channels() == 1, "only the distance channel should remain enabled");
        chargeProcessor(machine, 2000);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "planet analyser should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        tickProcessor(helper, level, machine, 21);
        ItemStack stored = items.getStackInSlot(0);
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getAmount(stored, Research.DISTANCE) == 1,
                "full distance field must stay at 1");
        helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(items.getStackInSlot(1), Research.DISTANCE) == 20,
                "distance unit must not be drained");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000,
                "full channel must not consume energy, left " + machine.getEnergyHandler().getEnergyStored());
        helper.assertFalse(machine.isActive(), "machine should not report active without work");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetAnalyserKeepsChipWhenOutputBlocked(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileAstrobodyDataProcessor machine = placeProcessor(helper, level);
        ItemStackHandler items = machine.getItemHandler();
        ItemStack chip = asteroidChip(3, SMALL_ASTEROID, 1);
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().setData(chip, Research.DISTANCE, 1),
                "test setup should fill distance");
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().setData(chip, Research.COMPOSITION, 1),
                "test setup should fill composition");
        items.setStackInSlot(0, chip);
        items.setStackInSlot(3, dataUnit(Research.MASS, 1));
        items.setStackInSlot(4, new ItemStack(Items.COBBLESTONE));
        chargeProcessor(machine, 2000);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "planet analyser should assemble");
        if (!machine.isEnabled()) machine.toggleEnabled();
        tickProcessor(helper, level, machine, 20);
        helper.assertTrue(items.getStackInSlot(4).is(Items.COBBLESTONE),
                "blocked output must keep its blocking item");
        helper.assertTrue(items.getStackInSlot(0).is(ItemRegister.ASTEROID_CHIP.get()),
                "completed chip should remain in the input slot while output is blocked");
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getAmount(items.getStackInSlot(0), Research.MASS) == 1,
                "chip mass should be complete");
        helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(items.getStackInSlot(3), Research.MASS) == 0,
                "mass unit should be drained");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 0,
                "twenty ticks should consume 2000 FE");
        items.setStackInSlot(4, ItemStack.EMPTY);
        machine.tick(level);
        helper.assertTrue(items.getStackInSlot(0).isEmpty(), "unblocked output should move the finished chip");
        helper.assertTrue(items.getStackInSlot(4).is(ItemRegister.ASTEROID_CHIP.get())
                        && items.getStackInSlot(4).getCount() == 1,
                "output slot should hold the finished chip exactly once");
        machine.tick(level);
        helper.assertTrue(items.getStackInSlot(4).is(ItemRegister.ASTEROID_CHIP.get())
                        && items.getStackInSlot(4).getCount() == 1,
                "finished chip must not be duplicated on the next tick");
        helper.assertTrue(items.getStackInSlot(0).isEmpty(), "input slot should stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetAnalyserInputPortRejectsExtraction(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        TileAstrobodyDataProcessor machine = constructProcessor(helper, level);
        BlockPos inputPos = memberWithRole(machine.boundLayout(), MultiblockPorts.ITEM_INPUT);
        IItemHandler port = level.getCapability(Capabilities.ItemHandler.BLOCK, inputPos, null);
        helper.assertTrue(port != null, "item input port should expose an item handler");
        ItemStack chip = asteroidChip(5, SMALL_ASTEROID, 10);
        ItemStack rest = port.insertItem(0, chip.copy(), false);
        helper.assertTrue(rest.isEmpty(), "valid asteroid chip should be inserted into the input port");
        machine.tick(level);
        ItemStack extracted = port.extractItem(0, 1, false);
        helper.assertTrue(extracted.isEmpty(), "item input port must not allow extraction");
        helper.assertTrue(port.getStackInSlot(0).is(ItemRegister.ASTEROID_CHIP.get()),
                "chip must stay in the input slot");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(0).is(ItemRegister.ASTEROID_CHIP.get()),
                "controller inventory should still own the chip");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void planetAnalyserDropsChipAndUnitWithData(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        var placed = placeInWorld(level, "planetanalyser", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAstrobodyDataProcessor machine = blockEntity(level, placed.controller(), TileAstrobodyDataProcessor.class);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "planet analyser should assemble");
        ItemStack chip = asteroidChip(6, SMALL_ASTEROID, 10);
        helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().setData(chip, Research.MASS, 4),
                "test setup should store mass data on the chip");
        machine.getItemHandler().setStackInSlot(0, chip);
        machine.getItemHandler().setStackInSlot(3, dataUnit(Research.MASS, 7));
        BlockPos controller = placed.controller();
        GameTestSupport.onFinish(helper, () -> {
            for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(4))) {
                entity.discard();
            }
        });
        level.setBlock(controller, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(4));
            Map<Item, Integer> counts = new HashMap<>();
            ItemStack droppedChip = null;
            ItemStack droppedUnit = null;
            for (ItemEntity entity : drops) {
                ItemStack stack = entity.getItem();
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
                if (stack.is(ItemRegister.ASTEROID_CHIP.get())) droppedChip = stack;
                if (stack.is(ItemRegister.DATA_UNIT.get())) droppedUnit = stack;
            }
            helper.assertTrue(counts.getOrDefault(ItemRegister.ASTEROID_CHIP.get(), 0) == 1,
                    "controller removal should drop exactly one chip, got " + counts);
            helper.assertTrue(counts.getOrDefault(ItemRegister.DATA_UNIT.get(), 0) == 1,
                    "controller removal should drop exactly one data unit, got " + counts);
            if (droppedChip == null || droppedUnit == null) throw new AssertionError("missing expected drops");
            helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getUUID(droppedChip) != null
                            && ItemRegister.ASTEROID_CHIP.get().getUUID(droppedChip) == 6L,
                    "dropped chip should keep its seed");
            helper.assertTrue(ItemRegister.ASTEROID_CHIP.get().getAmount(droppedChip, Research.MASS) == 4,
                    "dropped chip should keep its stored mass points");
            helper.assertTrue(ItemRegister.DATA_UNIT.get().getAmount(droppedUnit, Research.MASS) == 7,
                    "dropped data unit should keep its stored mass points");
            for (ItemEntity entity : drops) entity.discard();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ shared checks

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void researchMachinesRejectFarAwayMenuButtons(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);

        TileSatelliteBuilder builder = placeBuilder(helper, level);
        loadStandardPayload(builder);
        charge(builder, 1000);
        ServerPlayer builderPlayer = playerBeside(helper, level, builder.getBlockPos());
        ResearchMenu builderMenu = openMenu(helper, level, builder.getBlockPos(), builderPlayer);
        builderPlayer.teleportTo(level, builder.getBlockPos().getX() + 20.5,
                builder.getBlockPos().getY() + 1.0, builder.getBlockPos().getZ() + 20.5, 0, 0);
        helper.assertFalse(builderMenu.stillValid(builderPlayer), "far builder menu should become invalid");
        helper.assertFalse(builderMenu.clickMenuButton(builderPlayer, 3),
                "far builder assemble button must be rejected");
        helper.assertFalse((boolean) getField(builder, TileSatelliteBuilder.class, "building"),
                "far builder assemble must not start");
        helper.assertTrue(builder.getEnergyHandler().getEnergyStored() == 1000,
                "far builder assemble must not spend energy");

        TileObservatory observatory = placeObservatory(helper, level, BlockRegister.MOTOR.get().defaultBlockState());
        ServerPlayer observatoryPlayer = playerBeside(helper, level, observatory.getBlockPos());
        ResearchMenu observatoryMenu = openMenu(helper, level, observatory.getBlockPos(), observatoryPlayer);
        helper.assertTrue(observatory.constructed(), "observatory should assemble");
        observatoryPlayer.teleportTo(level, observatory.getBlockPos().getX() + 20.5,
                observatory.getBlockPos().getY() + 1.0, observatory.getBlockPos().getZ() + 20.5, 0, 0);
        helper.assertFalse(observatoryMenu.stillValid(observatoryPlayer),
                "far observatory menu should become invalid");
        helper.assertFalse(observatoryMenu.clickMenuButton(observatoryPlayer, 0),
                "far observatory toggle must be rejected");
        helper.assertFalse(observatory.isEnabled(), "far toggle must not change observatory state");
        helper.assertTrue(observatory.points(0) == 0 && observatory.points(1) == 0 && observatory.points(2) == 0,
                "far toggle must not change observatory data");

        TileAstrobodyDataProcessor processor = placeProcessor(helper, level);
        ServerPlayer processorPlayer = playerBeside(helper, level, processor.getBlockPos());
        ResearchMenu processorMenu = openMenu(helper, level, processor.getBlockPos(), processorPlayer);
        helper.assertTrue(processor.constructed(), "planet analyser should assemble");
        processorPlayer.teleportTo(level, processor.getBlockPos().getX() + 20.5,
                processor.getBlockPos().getY() + 1.0, processor.getBlockPos().getZ() + 20.5, 0, 0);
        helper.assertFalse(processorMenu.stillValid(processorPlayer),
                "far analyser menu should become invalid");
        helper.assertFalse(processorMenu.clickMenuButton(processorPlayer, 6),
                "far analyser channel toggle must be rejected");
        helper.assertTrue(processor.channels() == 7, "far toggle must not change analyser channels");
        helper.assertTrue(processor.ticks(0) == 0 && processor.ticks(1) == 0 && processor.ticks(2) == 0,
                "far toggle must not change analyser ticks");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void researchMachinesQuickMoveAcceptsOnlyValidInputs(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);

        TileSatelliteBuilder builder = placeBuilder(helper, level);
        ServerPlayer builderPlayer = playerBeside(helper, level, builder.getBlockPos());
        ResearchMenu builderMenu = openMenu(helper, level, builder.getBlockPos(), builderPlayer);
        int builderSize = menuSize(builderMenu);
        ItemStack sensor = new ItemStack(ItemRegister.OPTICAL_SENSOR.get());
        builderPlayer.getInventory().setItem(9, sensor.copy());
        builderPlayer.getInventory().setItem(10, new ItemStack(Items.DIRT));
        helper.assertFalse(builderMenu.quickMoveStack(builderPlayer, builderSize).isEmpty(),
                "builder should accept a valid input on quick move");
        helper.assertTrue(builder.getItemHandler().getStackInSlot(0).is(ItemRegister.OPTICAL_SENSOR.get()),
                "optical sensor should move into builder slot 0");
        helper.assertTrue(builderPlayer.getInventory().getItem(9).isEmpty(),
                "moved sensor should leave the player inventory");
        helper.assertTrue(builderMenu.quickMoveStack(builderPlayer, builderSize + 1).isEmpty(),
                "builder quick move must reject dirt");
        helper.assertTrue(builderPlayer.getInventory().getItem(10).is(Items.DIRT),
                "dirt should stay in the player inventory");
        helper.assertTrue(builder.getItemHandler().getStackInSlot(8).isEmpty(), "builder output must stay empty");

        TileObservatory observatory = constructObservatory(helper, level, BlockRegister.MOTOR.get().defaultBlockState());
        ServerPlayer observatoryPlayer = playerBeside(helper, level, observatory.getBlockPos());
        ResearchMenu observatoryMenu = openMenu(helper, level, observatory.getBlockPos(), observatoryPlayer);
        int observatorySize = menuSize(observatoryMenu);
        ItemStack emptyChip = new ItemStack(ItemRegister.ASTEROID_CHIP.get());
        observatoryPlayer.getInventory().setItem(9, emptyChip.copy());
        observatoryPlayer.getInventory().setItem(10, new ItemStack(Items.DIRT));
        helper.assertFalse(observatoryMenu.quickMoveStack(observatoryPlayer, observatorySize).isEmpty(),
                "observatory should accept an unprogrammed chip on quick move");
        helper.assertTrue(observatory.getItemHandler().getStackInSlot(0).is(ItemRegister.ASTEROID_CHIP.get()),
                "empty asteroid chip should move into observatory slot 0");
        helper.assertTrue(observatoryPlayer.getInventory().getItem(9).isEmpty(),
                "moved chip should leave the player inventory");
        helper.assertTrue(observatoryMenu.quickMoveStack(observatoryPlayer, observatorySize + 1).isEmpty(),
                "observatory quick move must reject dirt");
        helper.assertTrue(observatoryPlayer.getInventory().getItem(10).is(Items.DIRT),
                "dirt should stay in the player inventory");
        helper.assertTrue(observatory.getItemHandler().getStackInSlot(2).isEmpty(), "observatory output must stay empty");

        TileAstrobodyDataProcessor processor = constructProcessor(helper, level);
        ServerPlayer processorPlayer = playerBeside(helper, level, processor.getBlockPos());
        ResearchMenu processorMenu = openMenu(helper, level, processor.getBlockPos(), processorPlayer);
        int processorSize = menuSize(processorMenu);
        ItemStack validChip = asteroidChip(77, SMALL_ASTEROID, 10);
        processorPlayer.getInventory().setItem(9, validChip.copy());
        processorPlayer.getInventory().setItem(10, new ItemStack(Items.DIRT));
        helper.assertFalse(processorMenu.quickMoveStack(processorPlayer, processorSize).isEmpty(),
                "analyser should accept a valid asteroid chip on quick move");
        helper.assertTrue(processor.getItemHandler().getStackInSlot(0).is(ItemRegister.ASTEROID_CHIP.get()),
                "valid asteroid chip should move into analyser slot 0");
        helper.assertTrue(processorPlayer.getInventory().getItem(9).isEmpty(),
                "moved chip should leave the player inventory");
        helper.assertTrue(processorMenu.quickMoveStack(processorPlayer, processorSize + 1).isEmpty(),
                "analyser quick move must reject dirt");
        helper.assertTrue(processorPlayer.getInventory().getItem(10).is(Items.DIRT),
                "dirt should stay in the player inventory");
        helper.assertTrue(processor.getItemHandler().getStackInSlot(4).isEmpty(), "analyser output must stay empty");
        helper.succeed();
    }
}
