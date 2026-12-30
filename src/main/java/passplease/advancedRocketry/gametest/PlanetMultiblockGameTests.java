package passplease.advancedRocketry.gametest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import passplease.advancedRocketry.GUI.LaserDrillMenu;
import passplease.advancedRocketry.GUI.PlanetMachineMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MachineFluids;
import passplease.advancedRocketry.multiblock.MultiblockBindings;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.TileAtmosphereTerraformer;
import passplease.advancedRocketry.tile.multiblock.TileBeacon;
import passplease.advancedRocketry.tile.multiblock.TileBiomeScanner;
import passplease.advancedRocketry.tile.multiblock.TileRailgun;
import passplease.advancedRocketry.tile.multiblock.TileWarpCore;
import passplease.advancedRocketry.world.biome.BiomeRegister;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side tests for planet multiblocks, beacons, warp cores, terraformers, scanners and railguns. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class PlanetMultiblockGameTests {
    private static final BlockPos LAB_CONTROLLER = new BlockPos(8, 4, 8);

    private static void assertBound(GameTestHelper helper, ServerLevel level, BlockPos controller,
                                    MultiblockGameTestSupport.Placed placed, MultiBlockController machine) {
        helper.assertTrue(MultiblockBindings.isBound(level, controller, machine), "controller should be bound");
        for (BlockPos member : placed.members()) {
            helper.assertTrue(MultiblockBindings.isBound(level, member, machine),
                    "member should be bound: " + member);
        }
    }

    private static BlockPos redstoneMember(ServerLevel level, MultiblockGameTestSupport.Placed placed) {
        for (BlockPos pos : placed.members()) {
            if (level.getBlockState(pos).is(Blocks.REDSTONE_BLOCK)) return pos;
        }
        throw new IllegalStateException("no redstone block member in " + placed.controller());
    }

    private static void restoreTerraformConfig(ARConfiguration config) {
        config.enableTerraforming = true;
        config.terraformSpeed = 1.0d;
        config.terraformRequiresFluid = true;
        config.terraformliquidRate = 40;
        config.allowTerraformNonAR = false;
    }

    private static ItemStack biomeChip(MinecraftServer server, Planet planet) {
        DimensionManager manager = DimensionManager.get(server);
        var satellite = (PoweredSatellite) manager.createSatellite(BuiltinSatellites.BIOME_CHANGER);
        satellite.configure(0, 1000, 0);
        planet.addSatellite(satellite);
        return ItemRegister.satelliteChip(satellite.getId());
    }

    private static void putChip(TileAtmosphereTerraformer machine, ItemStack chip) {
        machine.getItemHandler().setStackInSlot(0, chip.copy());
    }

    private static void setupTerraformer(GameTestHelper helper, ServerLevel level,
                                         TileAtmosphereTerraformer machine, Planet planet,
                                         boolean fillFluids, int energy) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        config.enableTerraforming = true;
        config.terraformSpeed = 1.0d / 18000d;
        config.terraformRequiresFluid = true;
        config.terraformliquidRate = 40;
        config.allowTerraformNonAR = false;
        planet.setAtmosphereDensityDirect(100);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID,
                "terraformer should assemble with energy and both fluid inputs");
        IEnergyStorage energyPort = level.getCapability(Capabilities.EnergyStorage.BLOCK,
                memberWithRole(machine.boundLayout(), MultiblockPorts.ENERGY_INPUT), null);
        helper.assertTrue(energyPort != null, "terraformer energy port should expose storage");
        helper.assertTrue(energyPort.receiveEnergy(energy, false) == energy,
                "terraformer energy port should accept " + energy + " FE");
        if (fillFluids) {
            IFluidHandler nitrogen = level.getCapability(Capabilities.FluidHandler.BLOCK,
                    memberWithRole(machine.boundLayout(), MultiblockPorts.FLUID_INPUT), null);
            IFluidHandler oxygen = level.getCapability(Capabilities.FluidHandler.BLOCK,
                    memberWithRole(machine.boundLayout(), MultiblockPorts.FLUID_INPUT_2), null);
            helper.assertTrue(nitrogen != null && oxygen != null, "terraformer fluid ports should expose tanks");
            helper.assertTrue(nitrogen.fill(new FluidStack(FluidsRegister.fluidNitrogen, 80), IFluidHandler.FluidAction.EXECUTE) == 80,
                    "fluid_input should accept 80 mB nitrogen");
            helper.assertTrue(oxygen.fill(new FluidStack(FluidsRegister.fluidOxygen, 80), IFluidHandler.FluidAction.EXECUTE) == 80,
                    "fluid_input_2 should accept 80 mB oxygen");
        }
        putChip(machine, biomeChip(helper.getLevel().getServer(), planet));
        if (!machine.isEnabled()) machine.toggleEnabled();
    }

    private static void assertFluid(TileAtmosphereTerraformer machine, int index, int amount) {
        int actual = machine.getFluidHandler().getFluidInTank(index).getAmount();
        if (actual != amount) throw new AssertionError("tank " + index + " expected " + amount + " mB, got " + actual);
    }

    private static BlockPos placeScanner(ServerLevel space, int stationId, IOrbitable body) {
        SpaceStation station = station(space.getServer(), stationId, body);
        BlockPos pos = stationControllerPos(stationId);
        SpaceGameTestSupport.loadChunkAt(space, pos);
        space.setBlock(pos, BlockRegister.BIOME_SCANNER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), Block.UPDATE_ALL);
        return pos;
    }

    // ------------------------------------------------------------ structure and menus

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void beaconAssemblesInFourFacingsAndOpensMenu(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var placed = MultiblockGameTestSupport.placeTemplate(helper, LAB_CONTROLLER, facing, "beacon",
                    MultiblockGameTestSupport.DEFAULT);
            ServerPlayer player = playerAt(helper, level, helper.absolutePos(LAB_CONTROLLER));
            helper.useBlock(LAB_CONTROLLER, player);
            TileBeacon machine = blockEntity(level, helper.absolutePos(LAB_CONTROLLER), TileBeacon.class);
            helper.assertTrue(machine.constructed(), "beacon should assemble facing " + facing);
            helper.assertTrue(player.containerMenu instanceof PlanetMachineMenu,
                    "expected PlanetMachineMenu facing " + facing + ", got " + player.containerMenu);
            for (BlockPos relative : placed.members()) {
                helper.assertTrue(MultiblockBindings.isBound(level, helper.absolutePos(relative), machine),
                        "beacon member should be bound facing " + facing + ": " + relative);
            }
            MultiblockGameTestSupport.clearTemplate(helper, LAB_CONTROLLER, facing, "beacon");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void missingMemberRejectsBeaconAssembly(GameTestHelper helper) {
        var placed = MultiblockGameTestSupport.placeTemplate(helper, LAB_CONTROLLER, Direction.NORTH, "beacon",
                MultiblockGameTestSupport.DEFAULT);
        helper.setBlock(placed.members().getFirst(), Blocks.AIR.defaultBlockState());
        ServerPlayer player = playerAt(helper, helper.getLevel(), helper.absolutePos(LAB_CONTROLLER));
        helper.useBlock(LAB_CONTROLLER, player);
        TileBeacon machine = blockEntity(helper.getLevel(), helper.absolutePos(LAB_CONTROLLER), TileBeacon.class);
        helper.assertFalse(machine.constructed(), "missing beacon member must reject assembly");
        helper.assertFalse(player.containerMenu instanceof PlanetMachineMenu, "failed assembly must not open menu");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void terraformerAssemblesAndOpensMenuWithPorts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        ServerPlayer player = playerAt(helper, level, placed.controller());
        useBlock(helper, level, placed.controller(), player);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        helper.assertTrue(machine.constructed(), "terraformer should assemble from full definition");
        helper.assertTrue(player.containerMenu instanceof PlanetMachineMenu, "terraformer should open its menu");
        helper.assertTrue(machine.boundLayout().countRole(MultiblockPorts.ENERGY_INPUT) > 0, "terraformer needs energy input");
        helper.assertTrue(machine.boundLayout().countRole(MultiblockPorts.FLUID_INPUT) > 0, "terraformer needs fluid_input");
        helper.assertTrue(machine.boundLayout().countRole(MultiblockPorts.FLUID_INPUT_2) > 0, "terraformer needs fluid_input_2");
        IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK,
                memberWithRole(machine.boundLayout(), MultiblockPorts.ENERGY_INPUT), null);
        helper.assertTrue(energy != null && energy.receiveEnergy(2000, false) == 2000, "energy port should accept FE");
        IFluidHandler nitrogen = level.getCapability(Capabilities.FluidHandler.BLOCK,
                memberWithRole(machine.boundLayout(), MultiblockPorts.FLUID_INPUT), null);
        helper.assertTrue(nitrogen != null
                        && nitrogen.fill(new FluidStack(FluidsRegister.fluidNitrogen, 80), IFluidHandler.FluidAction.EXECUTE) == 80,
                "fluid_input should accept nitrogen");
        clearInWorld(level, placed, "terraformer", Direction.NORTH);
        helper.succeed();
    }

    // ------------------------------------------------------------ beacon and warp core

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void beaconToggleTracksPlanetDiscovery(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        GameTestSupport.onFinish(helper, () -> {
            for (BlockPos pos : List.copyOf(planet.getBeacons())) planet.removeBeaconLocation(pos);
        });
        var placed = placeInWorld(level, "beacon", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        ServerPlayer player = playerAt(helper, level, placed.controller());
        useBlock(helper, level, placed.controller(), player);
        TileBeacon machine = blockEntity(level, placed.controller(), TileBeacon.class);
        helper.assertTrue(machine.constructed(), "beacon should assemble");
        helper.assertTrue(player.containerMenu instanceof PlanetMachineMenu, "beacon should open menu");
        helper.assertFalse(planet.isKnown(), "clean planet should start unknown");
        var menu = (PlanetMachineMenu) player.containerMenu;
        helper.assertTrue(menu.clickMenuButton(player, 0), "beacon toggle button should be accepted");
        helper.assertTrue(machine.isEnabled(), "beacon should become enabled");
        helper.assertTrue(planet.getBeacons().contains(placed.controller()), "enabled beacon should publish its position");
        helper.assertTrue(planet.isKnown(), "beacon position should mark planet known");
        helper.assertTrue(menu.clickMenuButton(player, 0), "second toggle should be accepted");
        helper.assertFalse(machine.isEnabled(), "beacon should become disabled");
        helper.assertTrue(planet.getBeacons().isEmpty(), "disabled last beacon should remove its position");
        helper.assertFalse(planet.isKnown(), "planet should be unknown after last beacon is removed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void destroyedBeaconKeepsOtherBeacon(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        GameTestSupport.onFinish(helper, () -> {
            for (BlockPos pos : List.copyOf(planet.getBeacons())) planet.removeBeaconLocation(pos);
        });
        var first = placeInWorld(level, "beacon", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        var second = placeInWorld(level, "beacon", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        var firstMachine = blockEntity(level, first.controller(), TileBeacon.class);
        var secondMachine = blockEntity(level, second.controller(), TileBeacon.class);
        helper.assertTrue(MultiBlockController.construct(level, firstMachine) == MultiBlockController.Validation.VALID, "first beacon should assemble");
        helper.assertTrue(MultiBlockController.construct(level, secondMachine) == MultiBlockController.Validation.VALID, "second beacon should assemble");
        if (!firstMachine.isEnabled()) firstMachine.toggleEnabled();
        if (!secondMachine.isEnabled()) secondMachine.toggleEnabled();
        helper.assertTrue(planet.getBeacons().contains(first.controller()) && planet.getBeacons().contains(second.controller()),
                "both enabled beacons should publish");
        level.setBlock(redstoneMember(level, first), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        firstMachine.tick(level);
        helper.assertFalse(firstMachine.constructed(), "broken beacon should deconstruct");
        helper.assertFalse(planet.getBeacons().contains(first.controller()), "broken beacon should disappear");
        helper.assertTrue(planet.getBeacons().equals(Set.of(second.controller())),
                "only the second beacon should remain, got " + planet.getBeacons());
        helper.assertTrue(planet.isKnown(), "remaining beacon should keep planet known");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void warpCoreRegistersOnlyWhenAssembledAndUnregistersWhenBroken(GameTestHelper helper) {
        requireBlockTag(helper, "c:storage_blocks/titanium");
        ServerLevel level = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(level.getServer());
        Planet planet = resetPlanet(level.getServer());
        SpaceStation station = station(level.getServer(), 101, planet);
        BlockPos controller = stationControllerPos(101);
        SpaceGameTestSupport.loadChunkAt(level, controller);
        level.setBlock(controller, MultiblockGameTestSupport.controllerState("warpcore", Direction.NORTH), Block.UPDATE_ALL);
        TileWarpCore machine = blockEntity(level, controller, TileWarpCore.class);
        machine.tick(level);
        helper.assertTrue(station.getWarpCoreCount() == 0, "controller alone must not register a warp core");
        MultiblockGameTestSupport.placeMembers(level, controller, Direction.NORTH, "warpcore",
                MultiblockGameTestSupport.DEFAULT);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID, "complete warp core should assemble");
        helper.assertTrue(station.getWarpCores().equals(Set.of(controller)),
                "assembled warp core should register exactly its controller, got " + station.getWarpCores());
        BlockPos gold = memberWithBlock(machine.boundLayout(), Blocks.GOLD_BLOCK);
        helper.assertTrue(gold != null, "warp core should contain a gold block member");
        level.setBlock(gold, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        machine.tick(level);
        helper.assertFalse(machine.constructed(), "broken warp core should deconstruct");
        helper.assertTrue(station.getWarpCoreCount() == 0, "broken warp core should unregister");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void warpCoreConsumesDilithiumOnlyWhenCapacityFits(GameTestHelper helper) {
        requireBlockTag(helper, "c:storage_blocks/titanium");
        ServerLevel level = requiredLevel(helper, SPACE_A);
        Planet planet = resetPlanet(level.getServer());
        SpaceStation station = station(level.getServer(), 102, planet);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        int previousPoints = config.fuelPointsPerDilithium;
        config.fuelPointsPerDilithium = 20;
        GameTestSupport.onFinish(helper, () -> config.fuelPointsPerDilithium = previousPoints);
        BlockPos controller = stationControllerPos(102);
        var placed = placeInWorldAt(level, controller, "warpcore", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileWarpCore machine = blockEntity(level, controller, TileWarpCore.class);
        helper.assertTrue(MultiBlockController.construct(level, machine) == MultiBlockController.Validation.VALID, "warp core should assemble");
        BlockPos inputPos = memberWithRole(machine.boundLayout(), MultiblockPorts.ITEM_INPUT);
        IItemHandler input = level.getCapability(Capabilities.ItemHandler.BLOCK, inputPos, null);
        helper.assertTrue(input != null, "warp core item input should expose item handler");
        ItemStack dilithium = new ItemStack(ItemRegister.DILITHIUM_GEM.get());
        helper.assertTrue(input.insertItem(0, dilithium.copy(), false).isEmpty(), "dilithium should be accepted");
        helper.assertTrue(input.extractItem(0, 1, false).isEmpty(), "item input port must not allow extraction");
        helper.assertTrue(station.getFuelAmount() == 0, "fresh station fuel should be zero");
        machine.tick(level);
        helper.assertTrue(station.getFuelAmount() == 20, "one dilithium should add 20 fuel, got " + station.getFuelAmount());
        helper.assertTrue(machine.getItemHandler().getStackInSlot(0).isEmpty(), "consumed dilithium should be removed");
        int partial = 1000 - station.getFuelAmount() - 19;
        helper.assertTrue(station.addFuel(partial) == partial && station.getFuelAmount() == 981,
                "test setup should leave 19 fuel of capacity, got " + station.getFuelAmount());
        helper.assertTrue(input.insertItem(0, new ItemStack(ItemRegister.DILITHIUM_GEM.get()), false).isEmpty(),
                "second dilithium should be accepted");
        machine.tick(level);
        machine.tick(level);
        helper.assertTrue(station.getFuelAmount() == 981, "remaining capacity below 20 must not consume fuel");
        helper.assertTrue(machine.getItemHandler().getStackInSlot(0).is(ItemRegister.DILITHIUM_GEM.get()),
                "unconsumed dilithium should remain in input");
        helper.succeed();
    }

    // ------------------------------------------------------------ atmosphere terraformer

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerIncreasesPressureConsumesFluidsAndPower(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, true, 2000);
        machine.tick(level);
        helper.assertTrue(machine.status() == TileAtmosphereTerraformer.Status.RUNNING, "expected RUNNING, got " + machine.status());
        helper.assertTrue(planet.getAtmosphereDensity() == 101, "pressure should rise to 101, got " + planet.getAtmosphereDensity());
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 1000, "one work tick should cost 1000 FE");
        assertFluid(machine, 0, 40);
        assertFluid(machine, 1, 40);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerDecreasesPressure(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, true, 2000);
        machine.reverse();
        machine.tick(level);
        helper.assertTrue(machine.decreasing(), "reverse should select decrease mode");
        helper.assertTrue(planet.getAtmosphereDensity() == 99, "pressure should fall to 99, got " + planet.getAtmosphereDensity());
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 1000, "one work tick should cost 1000 FE");
        assertFluid(machine, 0, 40);
        assertFluid(machine, 1, 40);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerStopsWhenFluidIsMissing(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, true, 2000);
        // Reduce the 80 mB oxygen charge to 39 mB so the 40 mB requirement fails.
        var fluids = machine.getFluidHandler();
        var tanks = (net.neoforged.neoforge.fluids.capability.templates.FluidTank[]) getField(fluids,
                MachineFluids.class, "inputs");
        helper.assertTrue(tanks[1].drain(41, IFluidHandler.FluidAction.EXECUTE).getAmount() == 41,
                "test setup should drain oxygen from 80 to 39 mB");
        machine.tick(level);
        helper.assertTrue(machine.status() == TileAtmosphereTerraformer.Status.FLUID,
                "missing oxygen should report FLUID, got " + machine.status());
        helper.assertFalse(machine.isEnabled(), "missing fluid should switch the machine off");
        helper.assertTrue(planet.getAtmosphereDensity() == 100, "pressure must not change when fluid is missing");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "energy must not be spent when fluid is missing");
        assertFluid(machine, 0, 80);
        assertFluid(machine, 1, 39);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerRejectsWrongChipsWithoutConsumption(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        MinecraftServer server = level.getServer();
        Planet planet = resetPlanet(server);
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, true, 2000);
        DimensionManager manager = DimensionManager.get(server);
        var microwave = (PoweredSatellite) manager.createSatellite(BuiltinSatellites.SOLAR_ENERGY);
        microwave.configure(0, 1000, 0);
        planet.addSatellite(microwave);
        Planet other = unboundPlanet(manager, "terraformer_other", null);
        ItemStack otherBiome = biomeChip(server, other);
        List<ItemStack> wrong = List.of(new ItemStack(ItemRegister.SATELLITE_CHIP.get()),
                ItemRegister.satelliteChip(microwave.getId()), otherBiome);
        for (ItemStack chip : wrong) {
            if (!machine.isEnabled()) machine.toggleEnabled();
            putChip(machine, chip);
            machine.tick(level);
            helper.assertTrue(machine.status() == TileAtmosphereTerraformer.Status.CHIP,
                    "wrong chip should report CHIP, got " + machine.status());
            helper.assertFalse(machine.isEnabled(), "wrong chip should switch the machine off");
            helper.assertTrue(planet.getAtmosphereDensity() == 100, "wrong chip must not modify pressure");
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "wrong chip must not spend energy");
            assertFluid(machine, 0, 80);
            assertFluid(machine, 1, 80);
        }
        helper.assertTrue(!machine.getItemHandler().isItemValid(0, new ItemStack(ItemRegister.SATELLITE_CHIP.get())),
                "blank satellite chip without id should be rejected by the input slot");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerRunsWithoutFluidWhenDisabledInConfig(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, false, 2000);
        config.terraformRequiresFluid = false;
        machine.tick(level);
        helper.assertTrue(machine.status() == TileAtmosphereTerraformer.Status.RUNNING, "expected RUNNING, got " + machine.status());
        helper.assertTrue(planet.getAtmosphereDensity() == 101, "pressure should rise once without fluid");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 1000, "one work tick should cost 1000 FE");
        assertFluid(machine, 0, 0);
        assertFluid(machine, 1, 0);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerStopsAtPressureLimits(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, true, 2000);
        planet.setAtmosphereDensity(0);
        machine.reverse();
        machine.tick(level);
        machine.tick(level);
        helper.assertTrue(machine.status() == TileAtmosphereTerraformer.Status.LIMIT, "floor pressure should report LIMIT");
        helper.assertTrue(planet.getAtmosphereDensity() == 0, "pressure must stay at zero");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "limit must not spend energy");
        assertFluid(machine, 0, 80);
        assertFluid(machine, 1, 80);
        planet.setAtmosphereDensity(1600);
        machine.reverse();
        machine.tick(level);
        machine.tick(level);
        helper.assertTrue(machine.status() == TileAtmosphereTerraformer.Status.LIMIT, "ceiling pressure should report LIMIT");
        helper.assertTrue(planet.getAtmosphereDensity() == 1600, "pressure must stay at 1600");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 2000, "ceiling must not spend energy");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void terraformerReloadContinuesFromSavedProgress(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Planet planet = resetPlanet(level.getServer());
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        GameTestSupport.onFinish(helper, () -> restoreTerraformConfig(config));
        var placed = placeInWorld(level, "terraformer", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileAtmosphereTerraformer machine = blockEntity(level, placed.controller(), TileAtmosphereTerraformer.class);
        setupTerraformer(helper, level, machine, planet, true, 2000);
        config.terraformSpeed = 2.0d / 18000d;
        machine.reverse();
        machine.tick(level);
        helper.assertTrue(machine.percent() == 50, "first tick of a two-tick cycle should leave half progress");
        helper.assertTrue(planet.getAtmosphereDensity() == 100, "pressure should not change before the cycle finishes");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 1000, "first tick should cost 1000 FE");
        TileAtmosphereTerraformer loaded = replaceAndReload(level, placed.controller(), machine);
        helper.assertTrue(MultiBlockController.construct(level, loaded) == MultiBlockController.Validation.VALID, "reloaded machine should reassemble");
        loaded.tick(level);
        helper.assertTrue(loaded.decreasing(), "reloaded machine should keep decrease mode");
        helper.assertTrue(loaded.getItemHandler().getStackInSlot(0).is(ItemRegister.SATELLITE_CHIP.get()),
                "reloaded machine should keep its chip");
        helper.assertTrue(planet.getAtmosphereDensity() == 99, "reloaded machine should finish one decrease, got "
                + planet.getAtmosphereDensity());
        helper.assertTrue(loaded.getEnergyHandler().getEnergyStored() == 0, "reloaded machine should spend remaining 1000 FE");
        assertFluid(loaded, 0, 0);
        assertFluid(loaded, 1, 0);
        helper.succeed();
    }

    // ------------------------------------------------------------ biome scanner

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void biomeScannerReportsPlanetBiomesAndBlockedColumn(GameTestHelper helper) {
        ServerLevel space = requiredLevel(helper, SPACE_A);
        Planet planet = unboundPlanet(DimensionManager.get(space.getServer()), "pm_scanner_surface", null);
        planet.averageTemperature = 350;
        planet.setAtmosphereDensityDirect(100);
        var biomes = Set.of(BiomeRegister.MARSH, BiomeRegister.OCEAN_SPIRES);
        planet.setBiomeLists(biomes, Set.of());
        helper.assertTrue(planet.getBiomes().keySet().equals(biomes),
                "scanner planet should expose marsh and ocean spires, got " + planet.getBiomes());
        BlockPos pos = placeScanner(space, 110, planet);
        BlockPos obstruction = pos.below(5);
        GameTestSupport.onFinish(helper, () -> {
            space.removeBlock(pos, false);
        });
        TileBiomeScanner scanner = blockEntity(space, pos, TileBiomeScanner.class);
        TileBiomeScanner.Scan scan = scanner.scan(space);
        helper.assertTrue(scan.status() == TileBiomeScanner.Status.BIOMES,
                "expected BIOMES, got " + scan.status());
        var registry = space.registryAccess().registryOrThrow(Registries.BIOME);
        List<Integer> expected = biomes.stream().sorted().map(registry::getOrThrow).map(registry::getId).toList();
        helper.assertTrue(scan.biomes().equals(expected),
                "scanner biomes should match planet biomes: expected " + expected + ", got " + scan.biomes());
        space.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        GameTestSupport.onFinish(helper, () -> space.removeBlock(obstruction, false));
        TileBiomeScanner.Scan blocked = scanner.scan(space);
        helper.assertTrue(blocked.status() == TileBiomeScanner.Status.BLOCKED,
                "block below scanner should report BLOCKED, got " + blocked.status());
        helper.assertTrue(blocked.biomes().isEmpty(), "blocked scan should have no biomes");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void biomeScannerReportsGasOrbitAndStar(GameTestHelper helper) {
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(space.getServer());
        Planet gas = new Planet(testId("pm_scanner_gas"), "Gas");
        gas.setGasGiant(true);
        manager.registerPlanet(gas);
        BlockPos gasPos = placeScanner(space, 111, gas);
        helper.assertTrue(blockEntity(space, gasPos, TileBiomeScanner.class).scan(space).status()
                == TileBiomeScanner.Status.GAS, "gas giant should report GAS");

        StellarBody star = star(manager, "pm_scanner_star", false);
        BlockPos starPos = placeScanner(space, 112, star);
        helper.assertTrue(blockEntity(space, starPos, TileBiomeScanner.class).scan(space).status()
                == TileBiomeScanner.Status.STAR, "star orbit should report STAR");

        Planet origin = unboundPlanet(manager, "pm_scanner_orbit_origin", star);
        Planet target = unboundPlanet(manager, "pm_scanner_orbit_target", star);
        origin.orbitalDist = 100;
        target.orbitalDist = 110;
        origin.orbitTheta = 0;
        target.orbitTheta = 0;
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        float previousTravel = config.travelTimeMultiplier;
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.travelTimeMultiplier = 1f;
        config.planetsMustBeDiscovered = false;
        GameTestSupport.onFinish(helper, () -> {
            config.travelTimeMultiplier = previousTravel;
            config.planetsMustBeDiscovered = previousDiscovery;
        });
        SpaceStation station = station(space.getServer(), 113, origin);
        BlockPos orbitPos = stationControllerPos(113);
        SpaceGameTestSupport.loadChunkAt(space, orbitPos);
        space.setBlock(orbitPos, BlockRegister.BIOME_SCANNER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), net.minecraft.world.level.block.Block.UPDATE_ALL);
        var scanner = blockEntity(space, orbitPos, TileBiomeScanner.class);
        helper.assertTrue(station.registerWarpCore(station.getSpawnLocation()), "warp core should register");
        helper.assertTrue(station.addFuel(100) == 100, "warp fuel should be accepted");
        helper.assertTrue(station.setDestination(target), "destination should be accepted");
        helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS, "warp should start");
        helper.assertTrue(station.isWarping(), "station should be warping");
        TileBiomeScanner.Scan orbit = scanner.scan(space);
        helper.assertTrue(orbit.status() == TileBiomeScanner.Status.ORBIT, "warping station should report ORBIT, got " + orbit.status());
        helper.assertTrue(orbit.biomes().isEmpty(), "orbit scan should have no biomes");
        helper.succeed();
    }

    // ------------------------------------------------------------ railgun routes

    private static TileRailgun assembleRailgun(GameTestHelper helper, ServerLevel level, BlockPos controller) {
        var placed = placeInWorldAt(level, controller, "railgun", Direction.NORTH, MultiblockGameTestSupport.DEFAULT);
        TileRailgun railgun = blockEntity(level, controller, TileRailgun.class);
        helper.assertTrue(MultiBlockController.construct(level, railgun) == MultiBlockController.Validation.VALID, "railgun should assemble at " + controller);
        return railgun;
    }

    private static void enableRailgun(TileRailgun railgun, TileRailgun receiver) {
        if (!railgun.isEnabled()) railgun.toggleEnabled();
        railgun.getItemHandler().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 1));
        railgun.getEnergyHandler().receiveEnergy(100_000, false);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty", timeoutTicks = 312)
    public static void railgunDeliversItemToSatelliteOrbitingChildPlanet(GameTestHelper helper) {
        GameTestSupport.retry(helper, 3, 100, PlanetMultiblockGameTests::railgunDeliversItemToSatelliteOrbitingChildPlanetAttempt);
    }

    private static void railgunDeliversItemToSatelliteOrbitingChildPlanetAttempt(GameTestHelper helper) {
        requireBlockTag(helper, "c:storage_blocks/titanium");
        ServerLevel planetLevel = machineLevel(helper);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(planetLevel.getServer());
        Planet launch = resetPlanet(planetLevel.getServer());
        Planet moon = manager.getPlanet(testId("pm_rail_moon")).orElseGet(() -> {
            Planet child = new Planet(testId("pm_rail_moon"));
            child.setParentPlanet(launch);
            manager.registerPlanet(child);
            return child;
        });
        int id = retryStationId(manager, 120);
        var destination = station(space.getServer(), id, moon);
        GameTestSupport.onFinish(helper, () -> manager.getStationManager().unregister(destination));
        TileRailgun source = assembleRailgun(helper, planetLevel,
                nextSpot(planetLevel));
        TileRailgun receiver = assembleRailgun(helper, space, stationControllerPos(id));
        helper.assertTrue(source.bind(receiver.address()), "valid destination should bind");
        enableRailgun(source, receiver);
        source.tick(planetLevel);
        helper.assertTrue(receiver.getItemHandler().getStackInSlot(TileRailgun.BANK).is(Items.IRON_INGOT)
                        && receiver.getItemHandler().getStackInSlot(TileRailgun.BANK).getCount() == 1,
                "receiver should get the sent ingot, got " + receiver.getItemHandler().getStackInSlot(TileRailgun.BANK));
        helper.assertTrue(source.getItemHandler().getStackInSlot(0).isEmpty(), "source cargo should be consumed");
        helper.assertTrue(source.getEnergyHandler().getEnergyStored() < 100_000, "shot should cost energy");
        helper.assertTrue(source.lastShot() == planetLevel.getGameTime(), "shot time should update");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void railgunRejectsStationToMoonRoute(GameTestHelper helper) {
        requireBlockTag(helper, "c:storage_blocks/titanium");
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(space.getServer());
        Planet parent = resetPlanet(space.getServer());
        Planet moon = new Planet(testId("pm_rail_reject_moon"));
        moon.setParentPlanet(parent);
        manager.registerPlanet(moon);
        station(space.getServer(), 121, parent);
        station(space.getServer(), 122, moon);
        TileRailgun source = assembleRailgun(helper, space, stationControllerPos(121));
        TileRailgun receiver = assembleRailgun(helper, space, stationControllerPos(122));
        helper.assertTrue(source.bind(receiver.address()), "destination should bind");
        enableRailgun(source, receiver);
        source.tick(space);
        helper.assertTrue(source.getItemHandler().getStackInSlot(0).is(Items.IRON_INGOT)
                        && source.getItemHandler().getStackInSlot(0).getCount() == 1,
                "rejected route must keep source cargo");
        helper.assertTrue(source.getEnergyHandler().getEnergyStored() == 100_000, "rejected route must not spend energy");
        helper.assertTrue(receiver.getItemHandler().getStackInSlot(TileRailgun.BANK).isEmpty(), "receiver must stay empty");
        helper.assertTrue(source.lastShot() == -201, "rejected route must not record a shot");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void railgunRejectsForeignPlanetRoute(GameTestHelper helper) {
        requireBlockTag(helper, "c:storage_blocks/titanium");
        ServerLevel planetLevel = machineLevel(helper);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(planetLevel.getServer());
        Planet launch = resetPlanet(planetLevel.getServer());
        Planet foreign = unboundPlanet(manager, "rail_foreign", null);
        station(space.getServer(), 123, foreign);
        TileRailgun source = assembleRailgun(helper, planetLevel, nextSpot(planetLevel));
        TileRailgun receiver = assembleRailgun(helper, space, stationControllerPos(123));
        helper.assertTrue(source.bind(receiver.address()), "destination should bind");
        enableRailgun(source, receiver);
        source.tick(planetLevel);
        helper.assertTrue(source.getItemHandler().getStackInSlot(0).is(Items.IRON_INGOT)
                        && source.getEnergyHandler().getEnergyStored() == 100_000,
                "foreign planet route must not spend cargo or energy");
        helper.assertTrue(receiver.getItemHandler().getStackInSlot(TileRailgun.BANK).isEmpty(),
                "foreign planet receiver must stay empty");
        helper.succeed();
    }
}
