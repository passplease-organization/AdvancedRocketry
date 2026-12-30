package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.SpaceElevatorMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.entity.EntityElevatorCapsule;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.ItemSpaceElevatorChip;
import passplease.advancedRocketry.multiblock.MultiblockBindings;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.TileSpaceElevator;

import static passplease.advancedRocketry.gametest.DimensionGameTestSupport.*;
import static passplease.advancedRocketry.gametest.PlanetMachineGameTestSupport.*;

/** Server-side coverage for the space elevator controller and its two-endpoint chip linking. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SpaceElevatorGameTests {
    private static final String STRUCTURE = "spaceelevatorcontroller";
    private static final Direction FACING = Direction.NORTH;

    private record Ground(BlockPos pos, TileSpaceElevator tile) {}

    private record Pair(ServerLevel groundLevel, ServerLevel space, SpaceStation station,
                        BlockPos groundPos, TileSpaceElevator ground,
                        BlockPos stationPos, TileSpaceElevator stationTile) {}

    private static void requireTags(GameTestHelper helper) {
        requireBlockTag(helper, "c:storage_blocks/steel");
        requireBlockTag(helper, "minecraft:slabs");
    }

    private static TileSpaceElevator assemble(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        TileSpaceElevator tile = blockEntity(level, pos, TileSpaceElevator.class);
        MultiBlockController.Validation validation = MultiBlockController.construct(level, tile);
        helper.assertTrue(validation == MultiBlockController.Validation.VALID,
                "spaceelevatorcontroller should assemble at " + pos + ", got " + validation);
        return tile;
    }

    private static MultiblockGameTestSupport.Placed placeGroundStructure(GameTestHelper helper, ServerLevel level) {
        requireTags(helper);
        return placeInWorld(level, STRUCTURE, FACING, MultiblockGameTestSupport.DEFAULT);
    }

    private static Ground placeGround(GameTestHelper helper, ServerLevel level) {
        var placed = placeGroundStructure(helper, level);
        return new Ground(placed.controller(), assemble(helper, level, placed.controller()));
    }

    private static Pair placePair(GameTestHelper helper, int stationId, float orbitalDistance) {
        requireTags(helper);
        ServerLevel groundLevel = machineLevel(helper);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        Planet planet = machinePlanet(space.getServer());
        SpaceStation station = stationIn(space.getServer(), SPACE_A, stationId, planet);
        station.setOrbitalDistance(orbitalDistance);
        var groundPlaced = placeInWorld(groundLevel, STRUCTURE, FACING, MultiblockGameTestSupport.DEFAULT);
        TileSpaceElevator ground = assemble(helper, groundLevel, groundPlaced.controller());
        BlockPos stationPos = stationControllerPos(stationId);
        placeInWorldAt(space, stationPos, STRUCTURE, FACING, MultiblockGameTestSupport.DEFAULT);
        TileSpaceElevator stationTile = assemble(helper, space, stationPos);
        return new Pair(groundLevel, space, station, groundPlaced.controller(), ground, stationPos, stationTile);
    }

    private static InteractionResult useChip(ServerLevel level, ServerPlayer player, ItemStack chip, BlockPos pos) {
        UseOnContext context = new UseOnContext(level, player, InteractionHand.MAIN_HAND, chip,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return chip.getItem().onItemUseFirst(chip, context);
    }

    private static void teleportTo(ServerPlayer player, ServerLevel level, BlockPos pos) {
        player.teleportTo(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0);
    }

    private static List<EntityElevatorCapsule> capsulesNear(ServerLevel level, Vec3 center) {
        return level.getEntitiesOfClass(EntityElevatorCapsule.class,
                new net.minecraft.world.phys.AABB(center.x - 4, center.y - 4, center.z - 4,
                        center.x + 4, center.y + 4, center.z + 4))
                .stream().filter(capsule -> !capsule.isRemoved()).toList();
    }

    private static void discardCapsules(ServerLevel level, Vec3 center) {
        for (EntityElevatorCapsule capsule : capsulesNear(level, center)) capsule.discard();
    }

    private static void expectOrbitResult(GameTestHelper helper, int stationId, float distance, boolean accepted) {
        Pair f = placePair(helper, stationId, distance);
        String result = f.ground().link(f.stationTile().address());
        if (accepted) {
            helper.assertTrue("newDstAdded".equals(result),
                    "equatorial orbit distance " + distance + " should link, got " + result);
            helper.assertTrue(f.ground().connected() && f.stationTile().connected(),
                    "accepted link should connect both ends");
            helper.assertTrue(f.ground().destination() != null
                            && f.ground().destination().address().equals(f.stationTile().address()),
                    "accepted link should resolve the station destination");
            helper.assertTrue(f.station().isAnchored(), "accepted link should anchor the station");
            helper.assertFalse(f.station().canChangeOrbit(), "anchored station must not change orbit");
        } else {
            helper.assertTrue("linkNotGeostationaryError".equals(result),
                    "orbit distance " + distance + " should be rejected, got " + result);
            helper.assertFalse(f.ground().connected() || f.stationTile().connected(),
                    "rejected orbit distance must not connect either end");
            helper.assertFalse(f.station().isAnchored(), "rejected link must not anchor the station");
            helper.assertTrue(f.station().canChangeOrbit(), "rejected link should leave the station movable");
            helper.assertTrue(f.ground().destination() == null, "rejected link must not create a destination");
        }
    }

    @GameTest(template = "empty")
    public static void spaceElevatorAssemblesWithEnergyPorts(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        var placed = placeGroundStructure(helper, level);
        helper.assertTrue(placed.members().size() == 67,
                "space elevator should have 67 non-air member cells, got " + placed.members().size());
        helper.assertTrue(placed.air().size() == 22,
                "space elevator should have 22 air cells, got " + placed.air().size());
        TileSpaceElevator machine = blockEntity(level, placed.controller(), TileSpaceElevator.class);
        ServerPlayer player = playerAt(helper, level, placed.controller());
        useBlock(helper, level, placed.controller(), player);
        helper.assertTrue(machine.constructed(), "right click should assemble the space elevator");
        helper.assertFalse(machine.orbital(), "a ground platform must not be flagged as orbital");
        helper.assertTrue(player.containerMenu instanceof SpaceElevatorMenu,
                "assembled space elevator should open SpaceElevatorMenu, got " + player.containerMenu);
        helper.assertTrue(machine.boundLayout().countRole(MultiblockPorts.ENERGY_INPUT) == 2,
                "space elevator should expose two energy input cells");
        for (BlockPos member : placed.members()) {
            helper.assertTrue(MultiblockBindings.isBound(level, member, machine),
                    "space elevator member should be bound: " + member);
        }
        List<BlockPos> ports = membersWithRole(machine.boundLayout(), MultiblockPorts.ENERGY_INPUT);
        IEnergyStorage first = level.getCapability(Capabilities.EnergyStorage.BLOCK, ports.get(0), null);
        IEnergyStorage second = level.getCapability(Capabilities.EnergyStorage.BLOCK, ports.get(1), null);
        helper.assertTrue(first != null && second != null, "both energy input ports should expose handlers");
        helper.assertTrue(first.receiveEnergy(100, false) == 100, "first energy port should accept 100 FE");
        helper.assertTrue(second.receiveEnergy(200, false) == 200, "second energy port should accept 200 FE");
        helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 300,
                "energy from both ports should reach the controller buffer");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void spaceElevatorRejectsBlockedAirCell(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        var placed = placeGroundStructure(helper, level);
        helper.assertTrue(placed.air().size() == 22, "expected 22 air cells before blocking one");
        level.setBlock(placed.air().get(0), Blocks.STONE.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
        TileSpaceElevator machine = blockEntity(level, placed.controller(), TileSpaceElevator.class);
        helper.assertTrue(MultiBlockController.construct(level, machine) != MultiBlockController.Validation.VALID,
                "a stone block in an air cell must invalidate the elevator");
        ServerPlayer player = playerAt(helper, level, placed.controller());
        useBlock(helper, level, placed.controller(), player);
        helper.assertFalse(machine.constructed(), "blocked space elevator must stay unconstructed");
        helper.assertFalse(player.containerMenu instanceof SpaceElevatorMenu,
                "failed space elevator assembly must not open its menu");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorChipRecordsAndClearsController(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Ground first = placeGround(helper, level);
        Ground second = placeGround(helper, level);
        ServerPlayer player = playerAt(helper, level, first.pos());
        ItemStack chip = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip item = (ItemSpaceElevatorChip) chip.getItem();
        helper.assertTrue(useChip(level, player, chip, first.pos()) == InteractionResult.CONSUME,
                "chip click on an assembled elevator should consume the use");
        List<GlobalPos> positions = item.getBlockPositions(chip);
        helper.assertTrue(positions.size() == 1 && positions.get(0).equals(first.tile().address()),
                "chip should record only the clicked elevator address, got " + positions);
        helper.assertFalse(first.tile().connected() || second.tile().connected(),
                "recording one elevator must not link anything");
        player.setShiftKeyDown(true);
        helper.assertTrue(useChip(level, player, chip, second.pos()) == InteractionResult.CONSUME,
                "shift click on another elevator should consume the use");
        player.setShiftKeyDown(false);
        helper.assertTrue(item.getBlockPositions(chip).isEmpty(),
                "shift click should clear the recorded elevator address");
        helper.assertFalse(first.tile().connected() || second.tile().connected(),
                "clearing the chip must not link anything");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorChipRejectsSameDimension(GameTestHelper helper) {
        ServerLevel level = machineLevel(helper);
        Ground first = placeGround(helper, level);
        Ground second = placeGround(helper, level);
        helper.assertTrue(second.tile().link(first.tile().address()).equals("sameDimensionError"),
                "linking two elevators in the same dimension should report sameDimensionError");
        ServerPlayer player = playerAt(helper, level, first.pos());
        ItemStack chip = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip item = (ItemSpaceElevatorChip) chip.getItem();
        helper.assertTrue(useChip(level, player, chip, first.pos()) == InteractionResult.CONSUME,
                "chip should record the first ground elevator");
        helper.assertTrue(useChip(level, player, chip, second.pos()) == InteractionResult.CONSUME,
                "chip click on the second ground elevator should be handled");
        List<GlobalPos> positions = item.getBlockPositions(chip);
        helper.assertTrue(positions.size() == 1 && positions.get(0).equals(first.tile().address()),
                "rejected same-dimension link should keep the recorded address, got " + positions);
        helper.assertFalse(first.tile().connected() || second.tile().connected(),
                "same-dimension rejection must leave both elevators unconnected");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorChipLinksStationAndGround(GameTestHelper helper) {
        Pair f = placePair(helper, 230, 179f);
        helper.assertTrue(f.stationTile().orbital(), "elevator inside a station region should be orbital");
        helper.assertFalse(f.ground().orbital(), "ground elevator must not be orbital");
        ServerPlayer player = playerAt(helper, f.space(), f.stationPos());
        ItemStack chip = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip item = (ItemSpaceElevatorChip) chip.getItem();
        helper.assertTrue(useChip(f.space(), player, chip, f.stationPos()) == InteractionResult.CONSUME,
                "chip should record the station elevator");
        List<GlobalPos> positions = item.getBlockPositions(chip);
        helper.assertTrue(positions.size() == 1 && positions.get(0).equals(f.stationTile().address()),
                "chip should hold the station address before the second click");
        teleportTo(player, f.groundLevel(), f.groundPos());
        helper.assertTrue(useChip(f.groundLevel(), player, chip, f.groundPos()) == InteractionResult.CONSUME,
                "second chip click should attempt to link the ground elevator");
        helper.assertTrue(item.getBlockPositions(chip).isEmpty(),
                "successful link should clear the chip positions");
        helper.assertTrue(f.ground().connected() && f.stationTile().connected(),
                "successful link should connect both endpoints");
        helper.assertTrue(f.ground().destination() != null
                        && f.ground().destination().address().equals(f.stationTile().address()),
                "ground destination should resolve to the station elevator");
        helper.assertTrue(f.stationTile().destination() != null
                        && f.stationTile().destination().address().equals(f.ground().address()),
                "station destination should resolve back to the ground elevator");
        helper.assertTrue(f.station().isAnchored(), "linking the elevator should anchor the station");
        helper.assertFalse(f.station().canChangeOrbit(), "anchored station must not change orbit");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorChipLinksGroundToStation(GameTestHelper helper) {
        Pair f = placePair(helper, 231, 179f);
        ServerPlayer player = playerAt(helper, f.groundLevel(), f.groundPos());
        ItemStack chip = new ItemStack(ItemRegister.SPACE_ELEVATOR_CHIP.get());
        ItemSpaceElevatorChip item = (ItemSpaceElevatorChip) chip.getItem();
        helper.assertTrue(useChip(f.groundLevel(), player, chip, f.groundPos()) == InteractionResult.CONSUME,
                "chip should record the ground elevator first");
        helper.assertTrue(item.getBlockPositions(chip).size() == 1
                        && item.getBlockPositions(chip).get(0).equals(f.ground().address()),
                "chip should hold the ground address before clicking the station");
        teleportTo(player, f.space(), f.stationPos());
        helper.assertTrue(useChip(f.space(), player, chip, f.stationPos()) == InteractionResult.CONSUME,
                "second chip click on the station should link to the recorded ground elevator");
        helper.assertTrue(item.getBlockPositions(chip).isEmpty(),
                "successful ground-to-station link should clear the chip");
        helper.assertTrue(f.ground().connected() && f.stationTile().connected(),
                "successful link should connect both endpoints");
        helper.assertTrue(f.stationTile().orbital() && !f.ground().orbital(),
                "station elevator should remain the orbital end after linking from the ground");
        helper.assertTrue(f.station().isAnchored(), "linking from either end should anchor the station");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorLinkRejectsWrongPlanet(GameTestHelper helper) {
        requireTags(helper);
        ServerLevel groundLevel = machineLevel(helper);
        ServerLevel space = requiredLevel(helper, SPACE_A);
        DimensionManager manager = DimensionManager.get(space.getServer());
        StellarBody otherStar = star(manager, "elevator_wrong_star", false);
        Planet wrongPlanet = unboundPlanet(manager, "elevator_wrong_planet", otherStar);
        SpaceStation station = stationIn(space.getServer(), SPACE_A, 232, wrongPlanet);
        station.setOrbitalDistance(179f);
        Ground ground = placeGround(helper, groundLevel);
        BlockPos stationPos = stationControllerPos(232);
        placeInWorldAt(space, stationPos, STRUCTURE, FACING, MultiblockGameTestSupport.DEFAULT);
        TileSpaceElevator stationTile = assemble(helper, space, stationPos);
        String result = ground.tile().link(stationTile.address());
        helper.assertTrue("linkNotGeostationaryError".equals(result),
                "station orbiting an unbound planet should be rejected, got " + result);
        helper.assertFalse(ground.tile().connected() || stationTile.connected(),
                "wrong-planet rejection must leave both ends unconnected");
        helper.assertFalse(station.isAnchored(), "wrong-planet rejection must not anchor the station");
        helper.assertTrue(station.canChangeOrbit(), "rejected station should stay able to change orbit");
        helper.assertTrue(ground.tile().destination() == null, "rejected link must not create a destination");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorLinkRequiresGeostationaryOrbit(GameTestHelper helper) {
        expectOrbitResult(helper, 233, 176f, false);
        expectOrbitResult(helper, 234, 182f, false);
        expectOrbitResult(helper, 235, 177f, true);
        expectOrbitResult(helper, 236, 181f, true);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorLinkRejectsTiltedStation(GameTestHelper helper) {
        Pair f = placePair(helper, 237, 179f);
        long now = f.space().getGameTime();
        f.station().setRotation(Direction.Axis.X, 0.04, now);
        helper.assertTrue(f.station().wouldStationBreakTether(now),
                "0.04 turn tilt should be enough to reject the tether");
        String rejected = f.ground().link(f.stationTile().address());
        helper.assertTrue("tetherWouldBreakError".equals(rejected),
                "tilted station should reject the link, got " + rejected);
        helper.assertFalse(f.ground().connected() || f.stationTile().connected(),
                "tilt rejection must leave both ends unconnected");
        helper.assertFalse(f.station().isAnchored(), "tilt rejection must not anchor the station");
        f.station().setRotation(Direction.Axis.X, 0, now);
        String retried = f.ground().link(f.stationTile().address());
        helper.assertTrue("newDstAdded".equals(retried),
                "leveling the station should allow the link retry, got " + retried);
        helper.assertTrue(f.station().isAnchored(), "retried link should anchor the station");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorLinkRejectsStationAngularVelocity(GameTestHelper helper) {
        Pair f = placePair(helper, 238, 179f);
        long now = f.space().getGameTime();
        f.station().setAngularVelocity(Direction.Axis.Y, 0.01, now);
        double velocity = f.station().getRotationState(Direction.Axis.Y).getAngularVelocity();
        helper.assertTrue(Math.abs(velocity - 0.01) < 1e-9,
                "test setup should set angular velocity, got " + velocity);
        String rejected = f.ground().link(f.stationTile().address());
        helper.assertTrue("tetherWouldBreakError".equals(rejected),
                "rotating station should reject the link, got " + rejected);
        helper.assertFalse(f.ground().connected() || f.stationTile().connected(),
                "angular velocity rejection must leave both ends unconnected");
        helper.assertFalse(f.station().isAnchored(), "angular velocity rejection must not anchor the station");
        helper.assertTrue(Math.abs(f.station().getRotationState(Direction.Axis.Y).getAngularVelocity() - 0.01) < 1e-9,
                "rejected link must not stop the station rotation");
        f.station().setAngularVelocity(Direction.Axis.Y, 0, now);
        f.station().setRotation(Direction.Axis.Y, 0, now);
        String retried = f.ground().link(f.stationTile().address());
        helper.assertTrue("newDstAdded".equals(retried),
                "stopping rotation should allow the link, got " + retried);
        helper.assertTrue(f.station().isAnchored(), "retried link should anchor the station");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorSummonMovesSingleCapsule(GameTestHelper helper) {
        Pair f = placePair(helper, 239, 179f);
        helper.assertTrue("newDstAdded".equals(f.ground().link(f.stationTile().address())),
                "test setup should link the elevator pair");
        Vec3 groundDock = f.ground().dock();
        Vec3 stationDock = f.stationTile().dock();
        SpaceGameTestSupport.loadChunkAt(f.groundLevel(), BlockPos.containing(groundDock));
        SpaceGameTestSupport.loadChunkAt(f.space(), BlockPos.containing(stationDock));
        GameTestSupport.onFinish(helper, () -> {
            discardCapsules(f.groundLevel(), groundDock);
            discardCapsules(f.space(), stationDock);
        });
        helper.assertTrue(f.ground().summon(), "first summon should park a capsule at the ground dock");
        List<EntityElevatorCapsule> groundCars = capsulesNear(f.groundLevel(), groundDock);
        helper.assertTrue(groundCars.size() == 1,
                "expected one capsule near the ground dock, got " + groundCars.size());
        EntityElevatorCapsule first = groundCars.get(0);
        helper.assertTrue(first.emptyAtRest(), "new ground capsule should be empty and at rest");
        helper.assertTrue(first.position().distanceTo(groundDock) < 1.0,
                "ground capsule should park at the dock, got " + first.position() + " vs " + groundDock);
        helper.assertTrue(capsulesNear(f.space(), stationDock).isEmpty(),
                "ground summon must not create a station capsule");
        helper.assertFalse(f.ground().summon(), "second ground summon should be rejected while its capsule exists");
        helper.assertTrue(capsulesNear(f.groundLevel(), groundDock).size() == 1,
                "rejected second summon must keep the single ground capsule");
        helper.assertTrue(f.stationTile().summon(), "station summon should recall the capsule from the ground");
        helper.assertTrue(capsulesNear(f.groundLevel(), groundDock).isEmpty(),
                "station summon should remove the live ground capsule");
        List<EntityElevatorCapsule> stationCars = capsulesNear(f.space(), stationDock);
        helper.assertTrue(stationCars.size() == 1,
                "expected one capsule near the station dock, got " + stationCars.size());
        EntityElevatorCapsule second = stationCars.get(0);
        helper.assertTrue(first.isRemoved(), "old ground capsule should be discarded after recall");
        helper.assertTrue(!second.getUUID().equals(first.getUUID()),
                "recalled capsule should be a new entity");
        helper.assertTrue(f.ground().owns(second.getUUID()) && f.stationTile().owns(second.getUUID()),
                "both elevator ends should own the recalled capsule");
        helper.assertTrue(second.emptyAtRest(), "recalled capsule should be empty and at rest");
        helper.assertTrue(second.position().distanceTo(stationDock) < 1.0,
                "station capsule should park at the station dock, got " + second.position() + " vs " + stationDock);
        helper.assertFalse(f.ground().isEnabled(), "elevator should start disabled");
        helper.assertTrue(f.ground().getEnergyHandler().receiveEnergy(TileSpaceElevator.COST + 1000, false)
                        == TileSpaceElevator.COST + 1000,
                "controller buffer should accept launch energy");
        helper.assertFalse(f.ground().launch(second.getUUID()), "disabled elevator must reject launch");
        helper.assertTrue(f.ground().getEnergyHandler().getEnergyStored() == TileSpaceElevator.COST + 1000,
                "rejected launch must not spend energy");
        f.ground().toggleEnabled();
        helper.assertTrue(f.ground().launch(second.getUUID()), "enabled linked elevator should launch");
        helper.assertTrue(f.ground().getEnergyHandler().getEnergyStored() == 1000,
                "launch should cost exactly " + TileSpaceElevator.COST + " FE");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorMenuRejectsFarButtonPress(GameTestHelper helper) {
        Pair f = placePair(helper, 240, 179f);
        helper.assertTrue("newDstAdded".equals(f.ground().link(f.stationTile().address())),
                "test setup should link the elevator pair");
        Vec3 groundDock = f.ground().dock();
        Vec3 stationDock = f.stationTile().dock();
        SpaceGameTestSupport.loadChunkAt(f.groundLevel(), BlockPos.containing(groundDock));
        SpaceGameTestSupport.loadChunkAt(f.space(), BlockPos.containing(stationDock));
        GameTestSupport.onFinish(helper, () -> {
            discardCapsules(f.groundLevel(), groundDock);
            discardCapsules(f.space(), stationDock);
        });
        helper.assertTrue(f.ground().getEnergyHandler().receiveEnergy(40_000, false) == 40_000,
                "controller buffer should accept 40000 FE");
        ServerPlayer player = playerAt(helper, f.groundLevel(), f.groundPos());
        useBlock(helper, f.groundLevel(), f.groundPos(), player);
        helper.assertTrue(player.containerMenu instanceof SpaceElevatorMenu,
                "assembled elevator should open SpaceElevatorMenu, got " + player.containerMenu);
        SpaceElevatorMenu menu = (SpaceElevatorMenu) player.containerMenu;
        helper.assertTrue(menu.connected(), "linked elevator menu should report connected");
        helper.assertFalse(menu.enabled(), "elevator menu should report disabled initially");
        helper.assertTrue(menu.energy() == 40_000, "menu energy should combine both data words, got " + menu.energy());
        helper.assertTrue(menu.clickMenuButton(player, 0), "near toggle button should be accepted");
        helper.assertTrue(f.ground().isEnabled() && menu.enabled(), "toggle button should enable the elevator");
        helper.assertFalse(menu.clickMenuButton(player, 2), "unknown menu button should be rejected");
        player.teleportTo(f.groundLevel(), f.groundPos().getX() + 20.5, f.groundPos().getY() + 1,
                f.groundPos().getZ() + 20.5, 0, 0);
        helper.assertFalse(menu.stillValid(player), "far player should invalidate the elevator menu");
        helper.assertFalse(menu.clickMenuButton(player, 1), "far summon button must be rejected");
        helper.assertTrue(capsulesNear(f.groundLevel(), groundDock).isEmpty(),
                "rejected far summon must not create a ground capsule");
        helper.assertTrue(capsulesNear(f.space(), stationDock).isEmpty(),
                "rejected far summon must not create a station capsule");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elevatorDeconstructReleasesStationAnchor(GameTestHelper helper) {
        Pair f = placePair(helper, 241, 179f);
        helper.assertTrue("newDstAdded".equals(f.ground().link(f.stationTile().address())),
                "test setup should link the elevator pair");
        helper.assertTrue(f.station().isAnchored(), "linked station should be anchored");
        helper.assertFalse(f.station().canChangeOrbit(), "anchored station must not change orbit");
        f.groundLevel().setBlock(f.groundPos(), Blocks.AIR.defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
        helper.runAfterDelay(1, () -> {
            helper.assertFalse(f.stationTile().connected(), "removing the ground controller should clear the station link");
            helper.assertFalse(f.ground().connected(), "removed ground controller should clear its link");
            helper.assertFalse(f.station().isAnchored(), "removing the ground controller should release the station anchor");
            helper.assertTrue(f.station().canChangeOrbit(), "released station should change orbit again");
            helper.assertTrue(f.stationTile().destination() == null, "station destination should be cleared");
            f.station().setOrbitalDistance(185f);
            helper.assertTrue(Math.abs(f.station().getOrbitalDistance() - 185f) < 1e-6,
                    "released station should accept a new orbital distance, got " + f.station().getOrbitalDistance());
            helper.succeed();
        });
    }
}
