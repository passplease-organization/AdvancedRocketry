package passplease.advancedRocketry.gametest;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.SPACE_A;
import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.requiredLevel;

import java.lang.reflect.Field;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.RocketBuilderMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockRocketBuilder;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.LaunchPad;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.rocket.RocketScanner;
import passplease.advancedRocketry.rocket.RocketStats;
import passplease.advancedRocketry.rocket.RocketStats.Fuel;
import passplease.advancedRocketry.rocket.RocketStats.Problem;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.RocketComputer;
import passplease.advancedRocketry.tile.atmosphere.TileCO2Scrubber;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;
import passplease.advancedRocketry.tile.station.TileLandingPad;

/**
 * Server-side finish tests for the rocket assembler and its nearby facilities.
 * Cases needing a restart, real chunk unload, two loaded dimensions, runData or client HUD
 * are omitted; wrench-tag interaction is not covered because no wrench item exists in this repo.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class RocketAssemblerFinishGameTests {
    private static final BlockPos BUILDER = new BlockPos(32, 4, 40);
    /** Wall cell directly below the vent; full-cube collision keeps the 9x3x7 room sealed. */
    private static final BlockPos SCRUBBER = new BlockPos(2, 2, 9);

    private record UnitConfig(float buildSpeedMultiplier, double rocketThrustMultiplier,
                              double fuelCapacityMultiplier, boolean rocketRequireFuel,
                              boolean gravityAffectsFuel, int orbit, int stationClearanceHeight) {
        static UnitConfig capture() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            return new UnitConfig(c.buildSpeedMultiplier, c.rocketThrustMultiplier, c.fuelCapacityMultiplier,
                    c.rocketRequireFuel, c.gravityAffectsFuel, c.orbit, c.stationClearanceHeight);
        }

        void restore() {
            ARConfiguration c = ARConfiguration.getCurrentConfig();
            c.buildSpeedMultiplier = buildSpeedMultiplier;
            c.rocketThrustMultiplier = rocketThrustMultiplier;
            c.fuelCapacityMultiplier = fuelCapacityMultiplier;
            c.rocketRequireFuel = rocketRequireFuel;
            c.gravityAffectsFuel = gravityAffectsFuel;
            c.orbit = orbit;
            c.stationClearanceHeight = stationClearanceHeight;
        }
    }

    private static void prepareUnitConfig(GameTestHelper helper) {
        UnitConfig snapshot = UnitConfig.capture();
        GameTestSupport.onFinish(helper, snapshot::restore);
        ARConfiguration c = ARConfiguration.getCurrentConfig();
        c.buildSpeedMultiplier = 1f;
        c.rocketThrustMultiplier = 1.0;
        c.fuelCapacityMultiplier = 1.0;
        c.rocketRequireFuel = true;
        c.gravityAffectsFuel = true;
        c.orbit = 1000;
        c.stationClearanceHeight = 1000;
    }

    private static ServerPlayer spawnPlayer(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().mayBuild = true;
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
        return player;
    }

    private static TileRocketBuilder placeAssemblerPad(ServerLevel level, BlockPos builder) {
        RocketGameTestSupport.placePad(level, builder, BlockRegister.ROCKET_BUILDER.get());
        return (TileRocketBuilder) level.getBlockEntity(builder);
    }

    private static void placeCompactRocket(ServerLevel level, BlockPos builder, ItemStack chip) {
        BlockPos base = RocketGameTestSupport.rocketBase(builder);
        level.setBlock(base, BlockRegister.ADVANCED_ROCKET_MOTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 1; i <= 5; i++) {
            level.setBlock(base.above(i), BlockRegister.FUEL_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos computer = base.above(6);
        level.setBlock(computer, BlockRegister.GUIDANCE_COMPUTER.get().defaultBlockState(), Block.UPDATE_ALL);
        if (chip != null && !chip.isEmpty()) {
            RocketComputer tile = (RocketComputer) level.getBlockEntity(computer);
            tile.chip.setStackInSlot(0, chip);
        }
    }

    private static void assertCompactRocketStructure(GameTestHelper helper, ServerLevel level, BlockPos builder) {
        BlockPos base = RocketGameTestSupport.rocketBase(builder);
        helper.assertTrue(level.getBlockState(base).is(BlockRegister.ADVANCED_ROCKET_MOTOR.get()),
                "rocket motor should remain at " + base);
        for (int i = 1; i <= 5; i++) {
            helper.assertTrue(level.getBlockState(base.above(i)).is(BlockRegister.FUEL_TANK.get()),
                    "fuel tank should remain at " + base.above(i));
        }
        BlockPos computer = base.above(6);
        helper.assertTrue(level.getBlockState(computer).is(BlockRegister.GUIDANCE_COMPUTER.get()),
                "guidance computer should remain at " + computer);
        helper.assertTrue(level.getBlockEntity(computer) instanceof RocketComputer,
                "guidance computer block entity should remain at " + computer);
    }

    private static void assertEnergy(GameTestHelper helper, TileRocketBuilder tile, int energy, String context) {
        helper.assertTrue(tile.display(0) == (energy & 32767),
                context + ": low energy display should be " + (energy & 32767) + ", got " + tile.display(0));
        helper.assertTrue(tile.display(1) == (energy >>> 15),
                context + ": high energy display should be " + (energy >>> 15) + ", got " + tile.display(1));
    }

    private static void assertDisplayNumber(GameTestHelper helper, TileRocketBuilder tile,
                                            int low, int high, int value, String label) {
        helper.assertTrue(tile.display(low) == (value & 32767),
                label + " low display should be " + (value & 32767) + ", got " + tile.display(low));
        helper.assertTrue(tile.display(high) == (value >>> 15),
                label + " high display should be " + (value >>> 15) + ", got " + tile.display(high));
    }

    private static void assertScanProgress(GameTestHelper helper, TileRocketBuilder tile,
                                           int energy, int elapsed, int duration) {
        assertEnergy(helper, tile, energy, "tick " + elapsed);
        helper.assertTrue(tile.display(2) == 1,
                "tick " + elapsed + ": action display should stay 1 (scan), got " + tile.display(2));
        int expected = (int) (elapsed * 1000L / duration);
        helper.assertTrue(tile.display(3) == expected,
                "tick " + elapsed + ": progress display should be " + expected + ", got " + tile.display(3));
    }

    private static IEnergyStorage energyCapability(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        helper.assertTrue(storage != null, "builder at " + pos + " should expose an energy capability");
        return storage;
    }

    private static void clearStationPad(ServerLevel level, BlockPos floorOrigin, BlockPos towerBase, BlockPos base) {
        for (int y = 0; y < 12; y++) level.setBlock(base.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (int y = 0; y < 13; y++) level.setBlock(towerBase.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < 5; z++) {
                level.setBlock(floorOrigin.offset(x, 0, -z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private static void assertBlockAndItem(GameTestHelper helper, String path, Block block) {
        ResourceLocation expected = ResourceLocation.fromNamespaceAndPath(GameTestSupport.TEST_NAMESPACE, path);
        ResourceLocation actual = BuiltInRegistries.BLOCK.getKey(block);
        helper.assertTrue(expected.equals(actual),
                "block id should be " + expected + ", got " + actual);
        Item item = BuiltInRegistries.ITEM.get(expected);
        helper.assertTrue(item != Items.AIR, "missing item " + expected);
        helper.assertTrue(item == block.asItem(), "item " + expected + " should point to the registered block");
        helper.assertTrue(expected.equals(BuiltInRegistries.ITEM.getKey(item)),
                "item id should be " + expected + ", got " + BuiltInRegistries.ITEM.getKey(item));
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void stickAndEmptyHandBuilderInteraction(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        placeAssemblerPad(level, builder);
        placeCompactRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer player = spawnPlayer(helper, level, builder);
        ItemStack stick = new ItemStack(Items.STICK);
        helper.assertTrue(BlockRocketBuilder.isTool(stick), "stick should be recognized as a builder tool");
        helper.assertFalse(BlockRocketBuilder.isTool(ItemStack.EMPTY), "empty hand must not be a builder tool");
        helper.assertFalse(BlockRocketBuilder.isTool(new ItemStack(Items.STONE)), "plain stone must not be a builder tool");
        player.setItemInHand(InteractionHand.MAIN_HAND, stick);
        helper.useBlock(BUILDER, player);
        if (player.containerMenu instanceof RocketBuilderMenu) player.closeContainer();
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(RocketGameTestSupport.rockets(level, builder).isEmpty(),
                    "stick interaction must not create a rocket");
            TileRocketBuilder tile = (TileRocketBuilder) level.getBlockEntity(builder);
            helper.assertTrue(tile != null && tile.pad() != null, "builder should keep a valid launch pad");
            helper.assertTrue(tile.display(2) == 0,
                    "stick interaction must not start a build action, got " + tile.display(2));
            assertCompactRocketStructure(helper, level, builder);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.useBlock(BUILDER, player);
            helper.assertTrue(player.containerMenu instanceof RocketBuilderMenu,
                    "empty hand should open the builder menu, got " + player.containerMenu);
            RocketBuilderMenu menu = (RocketBuilderMenu) player.containerMenu;
            helper.assertTrue(menu.slots.isEmpty(),
                    "builder menu should expose no item slots, got " + menu.slots.size());
            helper.assertTrue(menu.quickMoveStack(player, 0).isEmpty(), "quick move should return empty");
            player.closeContainer();
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void scanSpendsEnergyPerTickAndReportsStats(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        TileRocketBuilder tile = placeAssemblerPad(level, builder);
        placeCompactRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer player = spawnPlayer(helper, level, builder);
        LaunchPad pad = tile.pad();
        helper.assertTrue(pad != null, "assembler pad should be present before scanning");
        RocketStats expected = RocketScanner.scan(level, builder, pad);
        helper.assertTrue(expected.mass() == 7, "compact rocket mass should be 7, got " + expected.mass());
        helper.assertTrue(expected.thrust() == 50, "compact rocket thrust should be 50, got " + expected.thrust());
        helper.assertTrue(expected.size().equals(new BlockPos(1, 7, 1)),
                "compact rocket size should be 1x7x1, got " + expected.size());
        helper.assertTrue(expected.origin().equals(RocketGameTestSupport.rocketBase(builder)),
                "compact rocket origin should be the rocket base, got " + expected.origin());
        RocketStats.Supply mono = expected.supplies().get(Fuel.MONOPROPELLANT);
        helper.assertTrue(mono != null && mono.capacity() == 5000 && mono.baseRate() == 3 && mono.rate() == 6,
                "monopropellant supply should be capacity 5000, rate 6, base 3, got " + mono);
        helper.assertTrue(expected.problems().contains(Problem.FUEL_CAPACITY),
                "orbit distance should report insufficient fuel capacity, got " + expected.problems());
        helper.assertFalse(expected.canAssemble(), "fuel-short rocket should not be assemblable");
        GameTestSupport.charge(energyCapability(helper, level, builder), 100000);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(BUILDER, player);
        helper.assertTrue(player.containerMenu instanceof RocketBuilderMenu,
                "empty hand should open the builder menu, got " + player.containerMenu);
        RocketBuilderMenu menu = (RocketBuilderMenu) player.containerMenu;
        helper.assertTrue(menu.clickMenuButton(player, 0), "scan button should start the scan action");
        player.closeContainer();
        int energy = 100000;
        for (int t = 1; t <= 16; t++) {
            tile.process(level);
            energy -= 100;
            assertScanProgress(helper, tile, energy, t, 17);
        }
        tile.process(level);
        energy -= 100;
        helper.assertTrue(energy == 98300, "scan should spend 1700 FE in total, remaining " + energy);
        assertEnergy(helper, tile, energy, "completed scan");
        helper.assertTrue(tile.display(2) == 0, "action display should clear after scan, got " + tile.display(2));
        helper.assertTrue(tile.display(3) == 0, "progress display should clear after scan, got " + tile.display(3));
        assertDisplayNumber(helper, tile, 7, 8, expected.mass(), "mass");
        assertDisplayNumber(helper, tile, 9, 10, expected.thrust(), "thrust");
        helper.assertTrue(tile.display(11) == 2,
                "unassemblable scan should display status 2, got " + tile.display(11));
        helper.assertTrue(tile.display(4) == 5 && tile.display(5) == 5 && tile.display(6) == 7,
                "pad size display should be 5x5x7, got " + tile.display(4) + "x" + tile.display(5) + "x" + tile.display(6));
        helper.assertTrue(tile.pad() != null, "scan must not clear the launch pad binding");
        assertCompactRocketStructure(helper, level, builder);
        helper.assertTrue(RocketGameTestSupport.rockets(level, builder).isEmpty(),
                "manual scan must not create a rocket");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void secondPlayerCannotPreemptOrCancelWhileOwnerNearby(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        TileRocketBuilder tile = placeAssemblerPad(level, builder);
        placeCompactRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer owner = spawnPlayer(helper, level, builder);
        ServerPlayer other = spawnPlayer(helper, level, builder.east());
        GameTestSupport.charge(energyCapability(helper, level, builder), 10000);
        helper.assertTrue(tile.begin(owner, 1), "owner should start a build action");
        tile.process(level);
        int energy = 9900;
        assertEnergy(helper, tile, energy, "first build tick");
        helper.assertTrue(tile.display(2) == 2, "action display should be 2 (build), got " + tile.display(2));
        helper.assertTrue(tile.display(3) == 58, "first build progress should be 58, got " + tile.display(3));
        helper.assertFalse(tile.begin(other, 1), "second player must not start another action");
        helper.assertFalse(tile.begin(other, 2), "second player must not cancel while the owner is nearby");
        assertEnergy(helper, tile, energy, "after rejected second-player actions");
        helper.assertTrue(tile.display(2) == 2 && tile.display(3) == 58,
                "rejected second-player actions must not alter action or progress");
        tile.process(level);
        energy -= 100;
        assertEnergy(helper, tile, energy, "second build tick");
        helper.assertTrue(tile.display(2) == 2, "owner action should continue after second tick");
        helper.assertTrue(tile.display(3) == 117, "second build progress should be 117, got " + tile.display(3));
        owner.teleportTo(level, builder.getX() + 32.5, builder.getY(), builder.getZ() + 0.5, 0f, 0f);
        helper.assertTrue(tile.begin(other, 2), "second player should cancel after owner leaves range");
        assertEnergy(helper, tile, energy, "after remote cancel");
        helper.assertTrue(tile.display(2) == 0 && tile.display(3) == 0,
                "cancel should clear action and progress, got " + tile.display(2) + "/" + tile.display(3));
        for (int i = 0; i < 17; i++) tile.process(level);
        assertEnergy(helper, tile, energy, "after cancelled build ticks");
        helper.assertTrue(tile.display(2) == 0, "cancelled build must not restart action");
        helper.assertTrue(tile.pad() != null, "cancel must keep the launch pad binding");
        assertCompactRocketStructure(helper, level, builder);
        helper.assertTrue(RocketGameTestSupport.rockets(level, builder).isEmpty(),
                "cancelling a build must not create a rocket");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void structureChangeCancelsBuildWithoutRocket(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        TileRocketBuilder tile = placeAssemblerPad(level, builder);
        placeCompactRocket(level, builder, ItemStack.EMPTY);
        ServerPlayer player = spawnPlayer(helper, level, builder);
        GameTestSupport.charge(energyCapability(helper, level, builder), 100000);
        helper.assertTrue(tile.begin(player, 1), "owner should start a powered build action");
        tile.process(level);
        int energy = 99900;
        assertEnergy(helper, tile, energy, "first build tick");
        helper.assertTrue(tile.display(2) == 2 && tile.display(3) == 58,
                "build should start in action 2 at progress 58, got " + tile.display(2) + "/" + tile.display(3));
        BlockPos floorOrigin = builder.below().north();
        BlockPos tower = floorOrigin.offset(0, 0, -5);
        for (int y = 0; y < 8; y++) {
            level.setBlock(tower.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(floorOrigin, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(tile.pad() == null,
                "removing the tower and floor anchor should unbind the launch pad");
        tile.process(level);
        assertEnergy(helper, tile, energy, "invalid-structure tick");
        helper.assertTrue(tile.display(2) == 0 && tile.display(3) == 0,
                "invalid structure should end the build action, got " + tile.display(2) + "/" + tile.display(3));
        helper.assertTrue(tile.pad() == null, "invalid structure must not restore the pad binding");
        assertCompactRocketStructure(helper, level, builder);
        for (int i = 0; i < 16; i++) tile.process(level);
        assertEnergy(helper, tile, energy, "late build ticks after structure loss");
        helper.assertTrue(tile.display(2) == 0, "late ticks must not resume the cancelled build");
        assertCompactRocketStructure(helper, level, builder);
        helper.assertTrue(RocketGameTestSupport.rockets(level, builder).isEmpty(),
                "structure loss must not capture blocks or create a rocket");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 60)
    public static void scanShowsParkedRocketStats(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ARConfiguration.getCurrentConfig().orbit = 100; // Within the compact fixture's fuel capacity.
        var level = helper.getLevel();
        var builder = helper.absolutePos(BUILDER);
        var tile = placeAssemblerPad(level, builder);
        placeCompactRocket(level, builder, ItemStack.EMPTY);
        var player = spawnPlayer(helper, level, builder);
        var rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, rocket::discard);
        var stats = rocket.stats();
        GameTestSupport.charge(energyCapability(helper, level, builder), 100000);
        helper.assertTrue(tile.begin(player, 0), "scan must be available on an occupied pad");
        for (int i = 0; i < 17; i++) tile.process(level);
        assertDisplayNumber(helper, tile, 7, 8, stats.mass(), "parked rocket mass");
        assertDisplayNumber(helper, tile, 9, 10, stats.thrust(), "parked rocket thrust");
        helper.assertTrue(tile.display(11) == 3 && stats.canAssemble(), "occupied status must not modify flight stats");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 60)
    public static void parkedRocketBlocksDuplicateAssemblyUntilClear(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ARConfiguration.getCurrentConfig().orbit = 100; // Within the compact fixture's fuel capacity.
        var level = helper.getLevel();
        var builder = helper.absolutePos(BUILDER);
        var tile = placeAssemblerPad(level, builder);
        placeCompactRocket(level, builder, ItemStack.EMPTY);
        var player = spawnPlayer(helper, level, builder);
        var rocket = RocketGameTestSupport.assemble(level, builder, player);
        GameTestSupport.onFinish(helper, rocket::discard);
        // A second, independently valid rocket makes this stronger than checking an empty pad.
        placeCompactRocket(level, builder.east(), ItemStack.EMPTY);
        helper.assertFalse(tile.begin(player, 1), "occupied pad must reject build before spending energy");
        helper.assertTrue(passplease.advancedRocketry.entity.RocketEntity.assemble(player, tile).isEmpty(),
                "final assembly must recheck pad occupancy");
        assertCompactRocketStructure(helper, level, builder.east());
        helper.assertTrue(RocketGameTestSupport.rockets(level, builder).size() == 1, "no duplicate entity");
        rocket.setPos(rocket.getX() + 5, rocket.getY(), rocket.getZ());
        helper.assertTrue(RocketScanner.scan(level, builder, tile.pad()).canAssemble(),
                "moving the rocket off the pad must release the remaining build");
        helper.succeed();
    }

    @GameTest(template = "large", timeoutTicks = 40)
    public static void creativeEngineReportsFullThrustAndNoFuel(GameTestHelper helper) {
        prepareUnitConfig(helper);
        ServerLevel level = helper.getLevel();
        BlockPos builder = helper.absolutePos(BUILDER);
        TileRocketBuilder tile = placeAssemblerPad(level, builder);
        BlockPos base = RocketGameTestSupport.rocketBase(builder);
        level.setBlock(base, BlockRegister.CREATIVE_ROCKET_MOTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(base.above(), BlockRegister.FUEL_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockPos computer = base.above(2);
        level.setBlock(computer, BlockRegister.GUIDANCE_COMPUTER.get().defaultBlockState(), Block.UPDATE_ALL);
        ServerPlayer player = spawnPlayer(helper, level, builder);
        GameTestSupport.charge(energyCapability(helper, level, builder), 100000);
        helper.assertTrue(tile.begin(player, 0), "first scan should start");
        for (int i = 0; i < 17; i++) tile.process(level);
        int energy = 100000 - 1700;
        assertEnergy(helper, tile, energy, "creative scan");
        helper.assertTrue(tile.display(2) == 0 && tile.display(3) == 0,
                "healthy creative scan should clear action and progress");
        assertDisplayNumber(helper, tile, 7, 8, 3, "creative mass");
        assertDisplayNumber(helper, tile, 9, 10, 100000, "creative thrust");
        helper.assertTrue(tile.display(11) == 1,
                "creative engine with guidance should display assemblable status 1, got " + tile.display(11));
        helper.assertTrue(tile.pad() != null, "creative scan should keep the pad binding");
        RocketStats first = RocketScanner.scan(level, builder, tile.pad());
        helper.assertTrue(first.mass() == 3, "creative rocket mass should be 3, got " + first.mass());
        helper.assertTrue(first.thrust() == 100000, "creative thrust should be 100000, got " + first.thrust());
        RocketStats.Supply mono = first.supplies().get(Fuel.MONOPROPELLANT);
        helper.assertTrue(mono != null && mono.capacity() == 1000,
                "one fuel tank should report capacity 1000, got " + mono);
        helper.assertTrue(mono.rate() == 0 && mono.baseRate() == 0 && mono.required() == 0,
                "creative engine should report zero rate and zero required fuel, got " + mono);
        helper.assertTrue(first.problems().isEmpty() && first.canAssemble(),
                "creative rocket with guidance should have no problems, got " + first.problems());
        level.setBlock(computer, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(tile.refresh(level) == MultiBlockController.Validation.VALID,
                "launch pad should stay valid after removing guidance");
        helper.assertTrue(tile.begin(player, 0), "second scan after removing guidance should start");
        for (int i = 0; i < 17; i++) tile.process(level);
        int energy2 = energy - 1700;
        assertEnergy(helper, tile, energy2, "guidance-less scan");
        assertDisplayNumber(helper, tile, 7, 8, 2, "guidance-less mass");
        assertDisplayNumber(helper, tile, 9, 10, 100000, "guidance-less thrust");
        helper.assertTrue(tile.display(11) == 2,
                "guidance-less scan should display status 2, got " + tile.display(11));
        RocketStats second = RocketScanner.scan(level, builder, tile.pad());
        helper.assertTrue(second.mass() == 2, "guidance-less mass should be 2, got " + second.mass());
        helper.assertTrue(second.thrust() == 100000, "guidance-less thrust should stay 100000, got " + second.thrust());
        helper.assertTrue(second.problems().contains(Problem.NO_GUIDANCE),
                "guidance-less scan should report NO_GUIDANCE, got " + second.problems());
        helper.assertFalse(second.canAssemble(), "guidance-less creative rocket must not be assemblable");
        RocketStats.Supply mono2 = second.supplies().get(Fuel.MONOPROPELLANT);
        helper.assertTrue(mono2 != null && mono2.capacity() == 1000
                        && mono2.rate() == 0 && mono2.baseRate() == 0 && mono2.required() == 0,
                "guidance-less creative fuel supply should stay zero-consumption, got " + mono2);
        helper.assertTrue(RocketGameTestSupport.rockets(level, builder).isEmpty(),
                "scanning did not assemble a rocket");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void wideRocketReservationRejectsObstacleAndClearsOccupied(GameTestHelper helper) {
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet earth = manager.getPlanet(DimensionManager.EARTH).orElseThrow();
        int id = RocketGameTestSupport.nextStationId();
        SpaceStation station = PlanetMachineGameTestSupport.stationIn(space.getServer(), SPACE_A, id, earth);
        station.setCreated(true);
        BlockPos padPos = SpaceGameTestSupport.center(id).offset(4, 0, 4);
        BlockPos base = padPos.above();
        BlockPos obstacle = padPos.east().above();
        SpaceGameTestSupport.loadChunkAt(space, padPos.offset(-1, 0, -1));
        SpaceGameTestSupport.loadChunkAt(space, padPos.offset(1, 0, 1));
        GameTestSupport.onFinish(helper, () -> {
            space.setBlock(obstacle, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            space.setBlock(padPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            try {
                manager.getStationManager().unregister(station);
            } catch (RuntimeException ignored) {
            }
        });
        space.setBlock(padPos, BlockRegister.LANDING_PAD.get().defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(space.getBlockEntity(padPos) instanceof TileLandingPad,
                "landing pad block entity should exist at " + padPos);
        helper.assertTrue(station.getLandingPad(padPos).isPresent(),
                "landing pad should register with station " + id);
        FlightPlan.Destination destination = new FlightPlan.Destination(space, earth, station, 0, 0);
        BlockPos size = new BlockPos(3, 3, 3);
        UUID rocketId = UUID.randomUUID();
        space.setBlock(obstacle, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(destination.reserve(size, rocketId) == null,
                "3x3x3 reservation should fail while an obstacle blocks the pad");
        helper.assertFalse(station.getLandingPad(padPos).orElseThrow().occupied(),
                "failed reservation must leave the pad unoccupied");
        space.setBlock(obstacle, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos reserved = destination.reserve(size, rocketId);
        helper.assertTrue(base.equals(reserved),
                "cleared pad should reserve at " + base + ", got " + reserved);
        helper.assertTrue(rocketId.equals(station.getLandingPad(padPos).orElseThrow().occupant()),
                "successful reservation should store the requesting rocket UUID");
        helper.succeed();
    }

    @GameTest(batch = "advancedrocketry.scrubberInsertRemoveAtNonChargeTickDoesNotConsumeDurability", template = "lab", timeoutTicks = 280)
    public static void scrubberInsertRemoveAtNonChargeTickDoesNotConsumeDurability(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        AtmosphereCommitGameTests.buildShell(helper);
        helper.setBlock(SCRUBBER, BlockRegister.CO2_SCRUBBER.get().defaultBlockState());
        AtmosphereCommitGameTests.placeVent(helper, AtmosphereCommitGameTests.ROOM_VENT,
                Direction.EAST, AtmosphereCommitGameTests.ROOM_POWER);
        GameTestSupport.onFinish(helper, () -> helper.setBlock(AtmosphereCommitGameTests.ROOM_VENT, Blocks.AIR));
        TileOxygenVent vent = helper.getBlockEntity(AtmosphereCommitGameTests.ROOM_VENT);
        TileCO2Scrubber scrubber = helper.getBlockEntity(SCRUBBER);
        vent.whenChunkLoaded();
        helper.assertTrue(vent.isRunning(), "vent should run in the sealed room");
        helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == AtmosphereCommitGameTests.ROOM_SIZE,
                "expected sealed room size " + AtmosphereCommitGameTests.ROOM_SIZE
                        + ", got " + AtmosphereHandler.getAtmosphereSize(vent));
        helper.assertTrue(vent.getOxygenAmount() == TileOxygenVent.TANK_CAPACITY,
                "vent oxygen should start full, got " + vent.getOxygenAmount());
        helper.assertTrue(vent.getEnergyStored() == 1000,
                "vent energy should start at 1000, got " + vent.getEnergyStored());
        final int[] state = {0};
        final int[] oxygenBefore = {0};
        final int[] energyBefore = {0};
        final int[] damage = {-1};
        helper.onEachTick(() -> {
            ServerLevel level = helper.getLevel();
            if (state[0] == 0) {
                long phase = level.getGameTime() % 200;
                if (phase < 20 || phase > 150) return;
                helper.assertTrue(vent.isRunning(), "vent should stay running before insertion");
                helper.assertTrue(scrubber.getItemHandler().getStackInSlot(0).isEmpty(),
                        "scrubber slot should start empty");
                ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
                helper.assertTrue(cartridge.getMaxDamage() > 0, "carbon cartridge should have durability");
                oxygenBefore[0] = vent.getOxygenAmount();
                energyBefore[0] = vent.getEnergyStored();
                ItemStack remainder = scrubber.getItemHandler().insertItem(0, cartridge, false);
                helper.assertTrue(remainder.isEmpty(), "scrubber should accept one cartridge, leftover " + remainder);
                damage[0] = scrubber.getItemHandler().getStackInSlot(0).getDamageValue();
                helper.assertTrue(damage[0] == 0, "insertion at non-charge tick should not damage cartridge");
                state[0] = 1;
            } else if (state[0] == 1) {
                helper.assertTrue(level.getGameTime() % 200 != 0,
                        "test window must avoid the 200-tick scrubber charge tick");
                helper.assertTrue(vent.getOxygenAmount() == oxygenBefore[0] - 1,
                        "one scrubber should consume 1 mB oxygen per tick, before "
                                + oxygenBefore[0] + " after " + vent.getOxygenAmount());
                helper.assertTrue(vent.getEnergyStored() == energyBefore[0] - 11,
                        "one scrubber should consume 11 FE per tick, before "
                                + energyBefore[0] + " after " + vent.getEnergyStored());
                helper.assertTrue(scrubber.getItemHandler().getStackInSlot(0).getDamageValue() == 0,
                        "automatic tick at non-charge tick must not consume cartridge durability");
                ItemStack removed = scrubber.getItemHandler().extractItem(0, 1, false);
                helper.assertTrue(removed.is(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get()),
                        "removed stack should be a carbon cartridge, got " + removed);
                helper.assertTrue(removed.getDamageValue() == 0,
                        "removed cartridge should still be undamaged, got " + removed.getDamageValue());
                helper.assertTrue(scrubber.getItemHandler().getStackInSlot(0).isEmpty(),
                        "scrubber slot should be empty after removal");
                oxygenBefore[0] = vent.getOxygenAmount();
                energyBefore[0] = vent.getEnergyStored();
                state[0] = 2;
            } else if (state[0] == 2) {
                helper.assertTrue(level.getGameTime() % 200 != 0,
                        "removal verification must also avoid the 200-tick charge tick");
                helper.assertTrue(vent.getOxygenAmount() == oxygenBefore[0] - 2,
                        "empty scrubber should consume 2 mB oxygen per tick, before "
                                + oxygenBefore[0] + " after " + vent.getOxygenAmount());
                helper.assertTrue(vent.getEnergyStored() == energyBefore[0] - 1,
                        "empty scrubber should consume 1 FE per tick, before "
                                + energyBefore[0] + " after " + vent.getEnergyStored());
                helper.assertTrue(scrubber.getItemHandler().getStackInSlot(0).isEmpty(),
                        "scrubber slot should stay empty after removal");
                helper.assertTrue(AtmosphereHandler.getAtmosphereSize(vent) == AtmosphereCommitGameTests.ROOM_SIZE,
                        "sealed room size should stay " + AtmosphereCommitGameTests.ROOM_SIZE);
                helper.succeed();
            }
        });
    }

    @GameTest(template = "empty")
    public static void delayedBlockRegistrationResolvesRequiredEntries(GameTestHelper helper) {
        assertBlockAndItem(helper, "oxygendetection", BlockRegister.ATMOSPHERE_DETECTOR.get());
        assertBlockAndItem(helper, "creativerocketmotor", BlockRegister.CREATIVE_ROCKET_MOTOR.get());
        assertBlockAndItem(helper, "planks", BlockRegister.LIGHTWOOD_PLANKS.get());
        assertBlockAndItem(helper, "lightwood_stairs", BlockRegister.LIGHTWOOD_STAIRS.get());
        try {
            Field field = StairBlock.class.getDeclaredField("baseState");
            field.setAccessible(true);
            Object baseState = field.get(BlockRegister.LIGHTWOOD_STAIRS.get());
            helper.assertTrue(BlockRegister.LIGHTWOOD_PLANKS.get().defaultBlockState().equals(baseState),
                    "lightwood stairs baseState should reference the registered planks state, got " + baseState);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not read StairBlock.baseState", e);
        }
        helper.succeed();
    }
}
