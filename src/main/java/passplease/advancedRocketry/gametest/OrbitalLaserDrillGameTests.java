package passplease.advancedRocketry.gametest;

import java.util.LinkedList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.LaserDrillMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.PlanetDimension;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiblockBindings;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.LaserDrillOres;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side coverage for the orbital laser drill multiblock. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class OrbitalLaserDrillGameTests {
    private record Fixture(ServerLevel space, SpaceStation station, BlockPos controller,
                           MultiblockGameTestSupport.Placed placed, TileOrbitalLaserDrill machine) {}

    private static ARConfiguration configureLaser(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean enable = config.enableLaserDrill;
        float power = config.spaceLaserPowerMult;
        List<ResourceLocation> blacklist = new LinkedList<>(config.laserBlackListDims);
        config.enableLaserDrill = true;
        config.spaceLaserPowerMult = 1f;
        config.laserBlackListDims.clear();
        GameTestSupport.onFinish(helper, () -> {
            config.enableLaserDrill = enable;
            config.spaceLaserPowerMult = power;
            config.laserBlackListDims.clear();
            config.laserBlackListDims.addAll(blacklist);
        });
        return config;
    }

    private static ServerPlayer playerNearFree(GameTestHelper helper, ServerLevel level, BlockPos controller) {
        int[][] offsets = {
                {0, 1}, {1, 1}, {-1, 1}, {1, 0}, {-1, 0}, {0, -1}, {1, -1}, {-1, -1},
                {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 1}, {-2, 1}, {2, -1}, {-2, -1}
        };
        for (int[] offset : offsets) {
            BlockPos feet = controller.offset(offset[0], 1, offset[1]);
            if (level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()) {
                ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
                player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 0, 0);
                return player;
            }
        }
        throw new AssertionError("no air position near controller " + controller);
    }

    private static void clearBeamColumn(ServerLevel space, BlockPos emitter) {
        SpaceGameTestSupport.loadChunkAt(space, emitter);
        space.setBlock(emitter.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    // 默认战利品表也会抽取行星矿物。独立的无矿维度让两条路径都产出五个圆石。
    private static Planet emptyLaserPlanet(GameTestHelper helper) {
        var dimension = key("laser_empty");
        ServerLevel surface = requiredLevel(helper, dimension);
        var ores = LaserDrillOres.find(surface);
        helper.assertTrue(ores.isEmpty(), "test:laser_empty must have no drill ores, got " + ores);
        var manager = DimensionManager.get(surface.getServer());
        return manager.getPlanet(dimension).orElseGet(() -> {
            Planet planet = new Planet(dimension.location(), "Empty Laser Test Planet");
            planet.setInitiallyKnown(false);
            manager.register(PlanetDimension.existing(dimension, planet));
            return planet;
        });
    }

    private static Fixture setupLaser(GameTestHelper helper, int stationId, boolean assemble) {
        ServerLevel space = requiredLevel(helper, SPACE_A);
        Planet planet = emptyLaserPlanet(helper);
        SpaceStation station = station(space.getServer(), stationId, planet);
        BlockPos controller = stationControllerPos(stationId);
        var placed = placeInWorldAt(space, controller, "spacelaser", Direction.NORTH,
                MultiblockGameTestSupport.DEFAULT);
        TileOrbitalLaserDrill machine = blockEntity(space, controller, TileOrbitalLaserDrill.class);
        clearBeamColumn(space, machine.emitter());
        if (assemble) {
            helper.assertTrue(MultiBlockController.construct(space, machine) == MultiBlockController.Validation.VALID,
                    "spacelaser should assemble from its full definition at station " + stationId);
        }
        return new Fixture(space, station, controller, placed, machine);
    }

    private static void prepareLaser(TileOrbitalLaserDrill machine) {
        machine.lens().setStackInSlot(0, new ItemStack(ItemRegister.LENS.get()));
        int received = machine.getEnergyHandler().receiveEnergy(100_000, false);
        if (received != 100_000) throw new AssertionError("laser drill accepted " + received + " instead of 100000");
    }

    private static void powerOn(ServerLevel space, BlockPos controller) {
        space.setBlock(controller.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void powerOff(ServerLevel space, BlockPos controller) {
        space.setBlock(controller.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void fillOutputAlmostFull(TileOrbitalLaserDrill machine) {
        for (int i = 0; i < 17; i++) {
            machine.output().setStackInSlot(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        machine.output().setStackInSlot(17, new ItemStack(Items.COBBLESTONE, 62));
    }

    private static int outputCount(TileOrbitalLaserDrill machine) {
        int total = 0;
        for (int i = 0; i < machine.output().getSlots(); i++) {
            total += machine.output().getStackInSlot(i).getCount();
        }
        return total;
    }

    private static ItemStackHandler pendingOf(TileOrbitalLaserDrill machine) {
        return getField(machine, TileOrbitalLaserDrill.class, "pending");
    }

    private static void tickLaser(TileOrbitalLaserDrill machine, ServerLevel space, int ticks) {
        for (int i = 0; i < ticks; i++) machine.tick(space);
    }

    private static void discardDrops(ServerLevel space, BlockPos near) {
        for (ItemEntity entity : space.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(4))) {
            entity.discard();
        }
    }

    @GameTest(template = "empty")
    public static void spacelaserAssemblesWithAllMembersAndPorts(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 201, false);
        helper.assertTrue(f.placed.members().size() == 121,
                "spacelaser definition should contain 121 member cells, got " + f.placed.members().size());
        ServerPlayer player = playerNearFree(helper, f.space, f.controller);
        useBlock(helper, f.space, f.controller, player);
        helper.assertTrue(f.machine.constructed(), "right click should assemble the spacelaser");
        helper.assertTrue(player.containerMenu instanceof LaserDrillMenu,
                "assembled spacelaser should open LaserDrillMenu, got " + player.containerMenu);
        for (BlockPos member : f.placed.members()) {
            helper.assertTrue(MultiblockBindings.isBound(f.space, member, f.machine),
                    "spacelaser member should be bound: " + member);
        }
        helper.assertTrue(f.machine.boundLayout().countRole(MultiblockPorts.ENERGY_INPUT) == 8,
                "spacelaser should expose eight energy input cells");
        helper.assertTrue(f.machine.boundLayout().countRole(MultiblockPorts.ITEM_OUTPUT) == 2,
                "spacelaser should expose two item output cells");
        for (BlockPos pos : membersWithRole(f.machine.boundLayout(), MultiblockPorts.ENERGY_INPUT)) {
            helper.assertTrue(f.space.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null) != null,
                    "energy input capability should be valid at " + pos);
        }
        for (BlockPos pos : membersWithRole(f.machine.boundLayout(), MultiblockPorts.ITEM_OUTPUT)) {
            helper.assertTrue(f.space.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null,
                    "item output capability should be valid at " + pos);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spacelaserRejectsMissingVacuumLaser(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 202, false);
        BlockPos removed = null;
        for (BlockPos member : f.placed.members()) {
            if (f.space.getBlockState(member).is(BlockRegister.VACUUM_LASER.get())) {
                removed = member;
                break;
            }
        }
        helper.assertTrue(removed != null, "spacelaser should contain a vacuum laser block");
        f.space.setBlock(removed, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        ServerPlayer player = playerNearFree(helper, f.space, f.controller);
        useBlock(helper, f.space, f.controller, player);
        helper.assertFalse(f.machine.constructed(), "missing vacuum laser must reject assembly");
        helper.assertFalse(player.containerMenu instanceof LaserDrillMenu,
                "failed spacelaser assembly must not open LaserDrillMenu");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void laserDrillLensQuickMoveTransfersOne(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 203, true);
        ServerPlayer player = playerNearFree(helper, f.space, f.controller);
        useBlock(helper, f.space, f.controller, player);
        helper.assertTrue(player.containerMenu instanceof LaserDrillMenu,
                "assembled laser drill should open LaserDrillMenu");
        LaserDrillMenu menu = (LaserDrillMenu) player.containerMenu;
        player.getInventory().setItem(9, new ItemStack(ItemRegister.LENS.get(), 2));
        ItemStack moved = menu.quickMoveStack(player, 19);
        helper.assertFalse(moved.isEmpty(), "quick move should report the moved lens stack");
        helper.assertTrue(f.machine.lens().getStackInSlot(0).is(ItemRegister.LENS.get())
                        && f.machine.lens().getStackInSlot(0).getCount() == 1,
                "machine lens slot should receive exactly one lens, got " + f.machine.lens().getStackInSlot(0));
        helper.assertTrue(player.getInventory().getItem(9).is(ItemRegister.LENS.get())
                        && player.getInventory().getItem(9).getCount() == 1,
                "player should retain one lens, got " + player.getInventory().getItem(9));
        helper.assertTrue(menu.getSlot(0).getItem().getCount() == 1 && menu.getSlot(19).getItem().getCount() == 1,
                "synchronized menu slots should show one lens on each side");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void laserDrillRejectsInvalidLensQuickMove(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 204, true);
        ServerPlayer player = playerNearFree(helper, f.space, f.controller);
        useBlock(helper, f.space, f.controller, player);
        helper.assertTrue(player.containerMenu instanceof LaserDrillMenu,
                "assembled laser drill should open LaserDrillMenu");
        LaserDrillMenu menu = (LaserDrillMenu) player.containerMenu;
        player.getInventory().setItem(9, new ItemStack(Items.COBBLESTONE));
        helper.assertTrue(menu.quickMoveStack(player, 19).isEmpty(),
                "cobblestone quick move into the lens slot must be rejected");
        helper.assertTrue(f.machine.lens().getStackInSlot(0).isEmpty(), "lens slot must stay empty");
        helper.assertTrue(player.getInventory().getItem(9).is(Items.COBBLESTONE)
                        && player.getInventory().getItem(9).getCount() == 1,
                "cobblestone should remain in the player inventory");
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "menu lens slot should stay empty");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillMinesCobblestoneOnEmptyPlanet(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 205, true);
        prepareLaser(f.machine);
        powerOn(f.space, f.controller);
        tickLaser(f.machine, f.space, 3);
        helper.assertTrue(outputCount(f.machine) == 0, "first three ticks should not mine yet");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 100_000,
                "first three ticks must not spend energy");
        tickLaser(f.machine, f.space, 1);
        ItemStack output = f.machine.output().getStackInSlot(0);
        helper.assertTrue(output.is(Items.COBBLESTONE) && output.getCount() == 5,
                "fourth tick should output five cobblestone, got " + output);
        helper.assertTrue(outputCount(f.machine) == 5, "output should contain exactly five cobblestone");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 90_000,
                "one mining operation should leave 90000 FE");
        helper.assertTrue(f.machine.lens().getStackInSlot(0).is(ItemRegister.LENS.get()), "lens should remain");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillRejectsTiltedStation(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 206, true);
        prepareLaser(f.machine);
        long time = f.space.getGameTime();
        f.station.setRotation(Direction.Axis.X, 0.125, time);
        powerOn(f.space, f.controller);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(outputCount(f.machine) == 0, "tilted station must not mine");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 100_000,
                "tilted station must not spend energy");
        f.station.setRotation(Direction.Axis.X, 0, time);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(outputCount(f.machine) == 5, "zero tilt should resume mining");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 90_000,
                "resumed mining should cost 10000 FE");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillStopsWhenEmitterBlocked(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 207, true);
        prepareLaser(f.machine);
        powerOn(f.space, f.controller);
        BlockPos belowEmitter = f.machine.emitter().below();
        f.space.setBlock(belowEmitter, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(outputCount(f.machine) == 0, "blocked emitter must not mine");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 100_000,
                "blocked emitter must not spend energy");
        f.space.setBlock(belowEmitter, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(outputCount(f.machine) == 5, "clearing the emitter column should resume mining");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 90_000,
                "resumed mining should cost 10000 FE");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillRequiresRedstone(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 208, true);
        prepareLaser(f.machine);
        tickLaser(f.machine, f.space, 10);
        helper.assertTrue(outputCount(f.machine) == 0, "laser drill must not mine without redstone signal");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 100_000,
                "laser drill must not spend energy without redstone signal");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillStopsDuringWarp(GameTestHelper helper) {
        ARConfiguration config = configureLaser(helper);
        float previousTravel = config.travelTimeMultiplier;
        boolean previousDiscovery = config.planetsMustBeDiscovered;
        config.travelTimeMultiplier = 1f;
        config.planetsMustBeDiscovered = false;
        GameTestSupport.onFinish(helper, () -> {
            config.travelTimeMultiplier = previousTravel;
            config.planetsMustBeDiscovered = previousDiscovery;
        });
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(space.getServer());
        StellarBody star = star(manager, "old_warp_star", false);
        Planet origin = unboundPlanet(manager, "old_warp_origin", star);
        origin.orbitalDist = 100;
        origin.orbitTheta = 0;
        Planet target = unboundPlanet(manager, "old_warp_target", star);
        target.orbitalDist = 120;
        target.orbitTheta = 0;
        int stationId = 209;
        SpaceStation station = station(space.getServer(), stationId, origin);
        BlockPos controller = stationControllerPos(stationId);
        var placed = placeInWorldAt(space, controller, "spacelaser", Direction.NORTH,
                MultiblockGameTestSupport.DEFAULT);
        TileOrbitalLaserDrill machine = blockEntity(space, controller, TileOrbitalLaserDrill.class);
        clearBeamColumn(space, machine.emitter());
        helper.assertTrue(MultiBlockController.construct(space, machine) == MultiBlockController.Validation.VALID,
                "spacelaser should assemble");
        prepareLaser(machine);
        powerOn(space, controller);
        helper.assertTrue(station.registerWarpCore(station.getSpawnLocation()), "warp core should register");
        helper.assertTrue(station.addFuel(100) == 100, "warp fuel should be accepted");
        helper.assertTrue(station.setDestination(target), "destination should be accepted");
        helper.assertTrue(station.beginWarp() == SpaceStation.WarpResult.SUCCESS, "warp should start");
        helper.assertTrue(station.isWarping(), "station should be warping");
        helper.assertTrue(station.getRemainingWarpTime(space.getGameTime()) > 10,
                "warp duration should exceed ten ticks for this test");
        tickLaser(machine, space, 4);
        helper.assertTrue(outputCount(machine) == 0, "warping station must not mine");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 100_000,
                "warping station must not spend energy");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillOutputPortDirection(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 210, true);
        prepareLaser(f.machine);
        powerOn(f.space, f.controller);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(outputCount(f.machine) == 5, "test setup should have mined five cobblestone");
        powerOff(f.space, f.controller);
        List<BlockPos> outputs = membersWithRole(f.machine.boundLayout(), MultiblockPorts.ITEM_OUTPUT);
        helper.assertTrue(outputs.size() == 2, "expected two item output ports");
        IItemHandler first = f.space.getCapability(Capabilities.ItemHandler.BLOCK, outputs.get(0), null);
        IItemHandler second = f.space.getCapability(Capabilities.ItemHandler.BLOCK, outputs.get(1), null);
        helper.assertTrue(first != null && second != null, "both item output ports should expose handlers");
        ItemStack rejected = first.insertItem(0, new ItemStack(Items.COBBLESTONE), false);
        helper.assertTrue(rejected.is(Items.COBBLESTONE) && rejected.getCount() == 1,
                "item output port must reject insertion unchanged, got " + rejected);
        ItemStack extracted = second.extractItem(0, 5, false);
        helper.assertTrue(extracted.is(Items.COBBLESTONE) && extracted.getCount() == 5,
                "other output port should extract all five cobblestone, got " + extracted);
        helper.assertTrue(f.machine.lens().getStackInSlot(0).is(ItemRegister.LENS.get()),
                "extracting output must keep the lens");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillJammedStatePersistsAcrossReload(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 211, true);
        prepareLaser(f.machine);
        fillOutputAlmostFull(f.machine);
        powerOn(f.space, f.controller);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 90_000,
                "first operation should cost 10000 FE");
        helper.assertTrue(f.machine.jammed(), "full output should leave pending drops");
        helper.assertTrue(pendingOf(f.machine).getStackInSlot(0).getCount() == 3,
                "two of five pending drops should fit, leaving three");
        helper.assertTrue(outputCount(f.machine) == 1152, "output should be completely full after retry");
        tickLaser(f.machine, f.space, 10);
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 90_000,
                "jammed drill must not spend further energy");
        helper.assertTrue(outputCount(f.machine) == 1152 && f.machine.jammed(),
                "jammed drill must keep output and pending unchanged");
        powerOff(f.space, f.controller);
        TileOrbitalLaserDrill loaded = replaceAndReload(f.space, f.controller, f.machine);
        discardDrops(f.space, f.controller);
        helper.assertTrue(MultiBlockController.construct(f.space, loaded) == MultiBlockController.Validation.VALID,
                "reloaded laser drill should reassemble");
        helper.assertTrue(loaded.jammed(), "reloaded drill should restore its pending drops");
        helper.assertTrue(loaded.getEnergyHandler().getEnergyStored() == 90_000,
                "reloaded drill should keep 90000 FE");
        helper.assertTrue(outputCount(loaded) == 1152, "reloaded output should stay full");
        helper.assertTrue(loaded.output().extractItem(0, 64, false).getCount() == 64,
                "test setup should remove one full cobblestone stack");
        helper.assertTrue(outputCount(loaded) == 1088, "removing one stack should free 64 spaces");
        loaded.tick(f.space);
        helper.assertFalse(loaded.jammed(), "one tick should drain the three pending items and clear the jam");
        helper.assertTrue(outputCount(loaded) == 1091,
                "only three pending cobblestone should return to output, total " + outputCount(loaded));
        helper.assertTrue(loaded.getEnergyHandler().getEnergyStored() == 90_000,
                "retrying with redstone off must not spend energy");
        helper.assertTrue(loaded.lens().getStackInSlot(0).is(ItemRegister.LENS.get()), "lens should persist");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillRetryRejectedWhenPlayerFar(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 212, true);
        prepareLaser(f.machine);
        fillOutputAlmostFull(f.machine);
        powerOn(f.space, f.controller);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(f.machine.jammed(), "test setup should jam the laser drill");
        helper.assertTrue(pendingOf(f.machine).getStackInSlot(0).getCount() == 3,
                "test setup should leave three pending cobblestone");
        ServerPlayer player = playerNearFree(helper, f.space, f.controller);
        useBlock(helper, f.space, f.controller, player);
        helper.assertTrue(player.containerMenu instanceof LaserDrillMenu,
                "assembled laser drill should open LaserDrillMenu");
        LaserDrillMenu menu = (LaserDrillMenu) player.containerMenu;
        player.teleportTo(f.space, f.controller.getX() + 20.5, f.controller.getY() + 1.0,
                f.controller.getZ() + 20.5, 0, 0);
        helper.assertFalse(menu.stillValid(player), "far laser menu should become invalid");
        helper.assertTrue(f.machine.output().extractItem(0, 64, false).getCount() == 64,
                "test setup should free one output stack");
        helper.assertTrue(outputCount(f.machine) == 1088, "output should now have space for pending items");
        helper.assertFalse(menu.clickMenuButton(player, 0), "far retry button must be rejected");
        helper.assertTrue(pendingOf(f.machine).getStackInSlot(0).getCount() == 3,
                "pending items must not move when retry is rejected");
        helper.assertTrue(outputCount(f.machine) == 1088, "rejected retry must leave output unchanged");
        helper.assertTrue(f.machine.jammed(), "jam should remain until a valid retry");
        helper.assertTrue(f.machine.getEnergyHandler().getEnergyStored() == 90_000,
                "rejected retry must not spend energy");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void orbitalLaserDrillDeconstructDropsLensOutputAndPending(GameTestHelper helper) {
        configureLaser(helper);
        Fixture f = setupLaser(helper, 213, true);
        prepareLaser(f.machine);
        fillOutputAlmostFull(f.machine);
        powerOn(f.space, f.controller);
        tickLaser(f.machine, f.space, 4);
        helper.assertTrue(f.machine.jammed(), "test setup should jam the laser drill");
        helper.assertTrue(pendingOf(f.machine).getStackInSlot(0).getCount() == 3,
                "test setup should leave three pending cobblestone");
        GameTestSupport.onFinish(helper, () -> discardDrops(f.space, f.controller));
        f.space.setBlock(f.controller, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = f.space.getEntitiesOfClass(ItemEntity.class,
                    new AABB(f.controller).inflate(4));
            int lensCount = 0;
            int cobbleTotal = 0;
            for (ItemEntity entity : drops) {
                ItemStack stack = entity.getItem();
                if (stack.is(ItemRegister.LENS.get())) lensCount += stack.getCount();
                else if (stack.is(Items.COBBLESTONE)) {
                    cobbleTotal += stack.getCount();
                    // Vanilla splits inventory stacks into random-sized item entities.
                    helper.assertTrue(stack.getCount() > 0 && stack.getCount() <= stack.getMaxStackSize(),
                            "invalid cobblestone drop size: " + stack.getCount());
                }
            }
            helper.assertTrue(lensCount == 1, "removing the controller should drop the lens once, got " + lensCount);
            helper.assertTrue(cobbleTotal == 1155,
                    "output plus pending should drop 1155 cobblestone total, got " + cobbleTotal);
            discardDrops(f.space, f.controller);
            helper.succeed();
        });
    }
}
