package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.GravityMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.tile.multiblock.TileAreaGravityController;

/** Server-side tests for the area gravity controller. Client and multiplayer cases are tracked in STATUS.md. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class GravityMachineGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(8, 5, 8);
    private static final BlockPos ENERGY = new BlockPos(0, -1, 0);
    private static final BlockPos[] SIDES = {
            new BlockPos(1, -1, 0), new BlockPos(-1, -1, 0),
            new BlockPos(0, -1, 1), new BlockPos(0, -1, -1)
    };

    private static BlockPos pos(BlockPos offset) {
        return GameTestSupport.local(CONTROLLER, Direction.NORTH, offset.getX(), offset.getY(), offset.getZ());
    }

    private static BlockPos posAt(BlockPos controller, BlockPos offset) {
        return controller.offset(offset);
    }

    private static void placeAt(GameTestHelper helper, BlockPos controller, Direction facing, boolean withEnergy) {
        helper.setBlock(controller, BlockRegister.GRAVITY_MACHINE.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing));
        for (BlockPos offset : SIDES) helper.setBlock(posAt(controller, offset), BlockRegister.ADVANCED_STRUCTURE_BLOCK.get());
        helper.setBlock(posAt(controller, ENERGY), withEnergy ? BlockRegister.ENERGY_INPUT_PORT.get() : Blocks.AIR);
    }

    private static TileAreaGravityController place(GameTestHelper helper, boolean withEnergy) {
        placeAt(helper, CONTROLLER, Direction.NORTH, withEnergy);
        return helper.getBlockEntity(CONTROLLER);
    }

    private static void clearAt(GameTestHelper helper, BlockPos controller) {
        helper.setBlock(controller, Blocks.AIR);
        for (BlockPos offset : SIDES) helper.setBlock(posAt(controller, offset), Blocks.AIR);
        helper.setBlock(posAt(controller, ENERGY), Blocks.AIR);
    }

    private static void configureMode(TileAreaGravityController machine, Direction side, int mode) {
        for (int i = 0; i < mode; i++) {
            if (!machine.configure(GravityMenu.SIDE + side.ordinal())) {
                throw new IllegalStateException("could not configure side " + side);
            }
        }
    }

    private static void setStrength(TileAreaGravityController machine, int strength) {
        try {
            Field field = TileAreaGravityController.class.getDeclaredField("strength");
            field.setAccessible(true);
            field.setInt(machine, strength);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not set gravity strength", e);
        }
    }

    private static TileAreaGravityController assembled(GameTestHelper helper) {
        TileAreaGravityController machine = place(helper, true);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "gravity controller structure should assemble");
        return machine;
    }

    private static void reachFullGravity(TileAreaGravityController machine) {
        machine.configure(GravityMenu.POWER + (100 - TileAreaGravityController.MIN_PERCENT));
        if (!machine.isEnabled()) machine.configure(GravityMenu.TOGGLE);
        setStrength(machine, 1000);
    }

    private static Vec3 center(GameTestHelper helper, BlockPos controller) {
        BlockPos abs = helper.absolutePos(controller);
        return new Vec3(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
    }

    private static Cow spawnCow(GameTestHelper helper, Vec3 pos) {
        Cow cow = EntityType.COW.create(helper.getLevel());
        if (cow == null) throw new IllegalStateException("could not create cow");
        cow.setPos(pos);
        helper.getLevel().addFreshEntity(cow);
        cow.setDeltaMovement(Vec3.ZERO);
        return cow;
    }

    private static ItemEntity spawnItem(GameTestHelper helper, Vec3 pos) {
        ItemEntity item = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, new ItemStack(Items.STONE));
        helper.getLevel().addFreshEntity(item);
        item.setDeltaMovement(Vec3.ZERO);
        return item;
    }

    private static Arrow spawnArrow(GameTestHelper helper, Vec3 pos) {
        Arrow arrow = new Arrow(helper.getLevel(), pos.x, pos.y, pos.z, new ItemStack(Items.ARROW), null);
        helper.getLevel().addFreshEntity(arrow);
        arrow.setDeltaMovement(Vec3.ZERO);
        return arrow;
    }

    private static void assertVec(GameTestHelper helper, Vec3 actual, Vec3 expected, String message) {
        helper.assertTrue(actual.distanceTo(expected) < 1e-5,
                message + ": expected " + expected + ", got " + actual);
    }

    // ------------------------------------------------------------ placement / assembly

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerPlacementFacingOppositePlayer(GameTestHelper helper) {
        for (Direction facing : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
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
            ItemStack stack = new ItemStack(BlockRegister.GRAVITY_MACHINE.get().asItem());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
            BlockState state = BlockRegister.GRAVITY_MACHINE.get().getStateForPlacement(
                    new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
            helper.assertTrue(state != null, "placement state should exist");
            helper.assertTrue(state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                            == facing.getOpposite(),
                    "facing should be opposite player for " + facing + ", got " + state);
            helper.setBlock(CONTROLLER, state);
            var be = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(be instanceof TileAreaGravityController, "placed block should create gravity controller BE");
            helper.assertTrue(be.getType() == BlockRegister.GRAVITY_MACHINE_ENTITY.get(),
                    "block entity type should be gravity machine");
            clearAt(helper, CONTROLLER);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerAssemblyOpensMenuWithDefaults(GameTestHelper helper) {
        TileAreaGravityController machine = place(helper, true);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "structure should assemble");
        helper.assertTrue(player.containerMenu instanceof GravityMenu,
                "expected GravityMenu, got " + player.containerMenu);
        GravityMenu menu = (GravityMenu) player.containerMenu;
        helper.assertFalse(menu.enabled(), "menu should open disabled by default");
        helper.assertTrue(menu.radius() == 15, "default radius should be 15, got " + menu.radius());
        helper.assertTrue(menu.percent() == 15, "default percent should be 15, got " + menu.percent());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerMissingPortRejectsAssembly(GameTestHelper helper) {
        TileAreaGravityController machine = place(helper, false);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertFalse(machine.constructed(), "missing energy port must reject assembly");
        helper.assertFalse(player.containerMenu instanceof GravityMenu, "menu must not open on failed assembly");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerConfigDisabledRejectsAssembly(GameTestHelper helper) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previous = config.enableGravityController;
        GameTestSupport.onFinish(helper, () -> config.enableGravityController = previous);
        config.enableGravityController = false;
        TileAreaGravityController machine = place(helper, true);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.INVALID,
                "disabled config must reject assembly");
        helper.assertFalse(machine.constructed(), "controller must remain unassembled");
        machine.tick(helper.getLevel());
        helper.assertTrue(machine.strength() == 0, "no gravity should be applied when disabled");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerEnergyPortIsInputOnlyAndSyncedToMenu(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        IEnergyStorage port = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(ENERGY)), null);
        helper.assertTrue(port != null, "energy port should expose storage");
        helper.assertTrue(port.receiveEnergy(99877, false) == 99877, "port should accept 99877 FE");
        helper.assertTrue(port.extractEnergy(1000, false) == 0, "input port must reject extraction");
        helper.assertFalse(port.canExtract(), "input port should report canExtract false");
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        GravityMenu menu = (GravityMenu) player.containerMenu;
        helper.assertTrue(menu.energy() == 99877, "menu should mirror 99877 FE, got " + menu.energy());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerDoesNotConsumeEnergy(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        IEnergyStorage port = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(ENERGY)), null);
        helper.assertTrue(port != null, "energy port should exist");
        GameTestSupport.charge(port, 500);
        machine.configure(GravityMenu.TOGGLE);
        configureMode(machine, Direction.EAST, 2);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(machine.getEnergyHandler().getEnergyStored() == 500,
                    "gravity controller should not consume FE, got " + machine.getEnergyHandler().getEnergyStored());
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ strength ramp and motion

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerStrengthRampsUpAndDown(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        ServerLevel level = helper.getLevel();
        machine.configure(GravityMenu.TOGGLE);
        for (int i = 0; i < 40; i++) machine.tick(level);
        helper.assertTrue(machine.strength() == 40, "strength should be 40 after 40 ticks, got " + machine.strength());
        machine.configure(GravityMenu.TOGGLE);
        machine.tick(level);
        helper.assertTrue(machine.strength() == 30,
                "disabling should reduce strength by 10 to 30, got " + machine.strength());
        helper.succeed();
    }

    private static void assertDirectionalAcceleration(GameTestHelper helper, String label,
                                                      java.util.function.BiFunction<GameTestHelper, Vec3, Entity> spawner) {
        for (Direction direction : Direction.values()) {
            if (!direction.getAxis().isHorizontal()) continue;
            TileAreaGravityController machine = assembled(helper);
            configureMode(machine, direction, 2);
            reachFullGravity(machine);
            Entity entity = spawner.apply(helper, center(helper, CONTROLLER));
            Vec3 before = entity.getDeltaMovement();
            machine.tick(helper.getLevel());
            Vec3 expected = new Vec3(direction.getStepX() * entity.getGravity(),
                    direction.getStepY() * entity.getGravity(), direction.getStepZ() * entity.getGravity());
            assertVec(helper, entity.getDeltaMovement().subtract(before), expected,
                    label + " acceleration " + direction);
            entity.discard();
            clearAt(helper, CONTROLLER);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerAcceleratesLivingInAllSixDirections(GameTestHelper helper) {
        assertDirectionalAcceleration(helper, "living", (h, pos) -> spawnCow(h, pos));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerAcceleratesItemsInAllSixDirections(GameTestHelper helper) {
        assertDirectionalAcceleration(helper, "item", (h, pos) -> spawnItem(h, pos));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerAcceleratesArrowsInAllSixDirections(GameTestHelper helper) {
        assertDirectionalAcceleration(helper, "arrow", (h, pos) -> spawnArrow(h, pos));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerSingleReplaceCancelsHorizontal(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        configureMode(machine, Direction.EAST, 1);
        configureMode(machine, Direction.WEST, 1);
        reachFullGravity(machine);
        Cow cow = spawnCow(helper, center(helper, CONTROLLER));
        machine.tick(helper.getLevel());
        assertVec(helper, cow.getDeltaMovement(),
                new Vec3(0, cow.getGravity(), 0), "single replace");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerOverlappingReplaceStacksVertical(GameTestHelper helper) {
        BlockPos secondController = CONTROLLER.offset(5, 0, 0);
        placeAt(helper, CONTROLLER, Direction.NORTH, true);
        TileAreaGravityController first = helper.getBlockEntity(CONTROLLER);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), first) == Validation.VALID,
                "first controller should assemble");
        placeAt(helper, secondController, Direction.NORTH, true);
        TileAreaGravityController second = helper.getBlockEntity(secondController);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), second) == Validation.VALID,
                "second controller should assemble");
        configureMode(first, Direction.EAST, 1);
        configureMode(second, Direction.WEST, 1);
        reachFullGravity(first);
        reachFullGravity(second);
        Vec3 midpoint = center(helper, CONTROLLER).add(2.5, 0, 0);
        Cow cow = spawnCow(helper, midpoint);
        first.tick(helper.getLevel());
        second.tick(helper.getLevel());
        assertVec(helper, cow.getDeltaMovement(),
                new Vec3(0, cow.getGravity() * 2, 0), "overlapping replace");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerIgnoresEntityOutsideRadius(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        machine.configure(GravityMenu.RADIUS);
        helper.assertTrue(machine.radius() == 10, "radius should be 10");
        configureMode(machine, Direction.EAST, 2);
        reachFullGravity(machine);
        Vec3 outside = center(helper, CONTROLLER).add(12, 0, 0);
        Cow cow = spawnCow(helper, outside);
        machine.tick(helper.getLevel());
        assertVec(helper, cow.getDeltaMovement(), Vec3.ZERO, "outside radius");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerSkipsFlyingPlayer(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        configureMode(machine, Direction.EAST, 2);
        reachFullGravity(machine);
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        player.setPos(center(helper, CONTROLLER));
        player.getAbilities().flying = true;
        player.setDeltaMovement(Vec3.ZERO);
        machine.tick(helper.getLevel());
        assertVec(helper, player.getDeltaMovement(), Vec3.ZERO, "flying player");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerClearsFallDistance(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        Cow cow = spawnCow(helper, center(helper, CONTROLLER));
        cow.fallDistance = 8f;
        machine.tick(helper.getLevel());
        helper.assertTrue(cow.fallDistance == 8f, "disabled controller should preserve fall distance");
        machine.configure(GravityMenu.TOGGLE);
        machine.tick(helper.getLevel());
        helper.assertTrue(cow.fallDistance == 0f, "fall distance should be cleared, got " + cow.fallDistance);
        helper.succeed();
    }

    // ------------------------------------------------------------ redstone gating

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerRedstoneHighGate(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        machine.configure(GravityMenu.REDSTONE); // mode 1: active only with signal
        machine.configure(GravityMenu.TOGGLE);
        ServerLevel level = helper.getLevel();
        machine.tick(level);
        machine.tick(level);
        helper.assertTrue(machine.strength() == 0, "no signal should keep high mode idle");
        BlockPos abs = helper.absolutePos(pos(new BlockPos(0, 0, 1)));
        helper.setBlock(pos(new BlockPos(0, 0, 1)), Blocks.REDSTONE_BLOCK);
        level.updateNeighborsAt(helper.absolutePos(CONTROLLER), Blocks.REDSTONE_BLOCK);
        machine.tick(level);
        machine.tick(level);
        helper.assertTrue(machine.strength() == 2, "high signal should ramp strength, got " + machine.strength());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerRedstoneLowGate(GameTestHelper helper) {
        TileAreaGravityController machine = assembled(helper);
        machine.configure(GravityMenu.REDSTONE);
        machine.configure(GravityMenu.REDSTONE); // mode 2: active only without signal
        machine.configure(GravityMenu.TOGGLE);
        ServerLevel level = helper.getLevel();
        machine.tick(level);
        helper.assertTrue(machine.strength() == 1, "low mode should run without signal, got " + machine.strength());
        helper.setBlock(pos(new BlockPos(0, 0, 1)), Blocks.REDSTONE_BLOCK);
        level.updateNeighborsAt(helper.absolutePos(CONTROLLER), Blocks.REDSTONE_BLOCK);
        machine.tick(level);
        helper.assertTrue(machine.strength() == 0, "low mode should stop with signal, got " + machine.strength());
        helper.succeed();
    }

    // ------------------------------------------------------------ menu / persistence / teardown

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerRejectsButtonFromFarAwayPlayer(GameTestHelper helper) {
        TileAreaGravityController machine = place(helper, true);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        GravityMenu menu = (GravityMenu) player.containerMenu;
        BlockPos abs = helper.absolutePos(CONTROLLER);
        player.teleportTo(abs.getX() + 20, abs.getY(), abs.getZ() + 20);
        helper.assertFalse(menu.clickMenuButton(player, GravityMenu.TOGGLE),
                "far away player button must be rejected");
        helper.assertFalse(machine.isEnabled(), "enabled state must remain unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void gravityControllerSettingsPersist(GameTestHelper helper) {
        TileAreaGravityController machine = place(helper, true);
        ServerPlayer player = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, player);
        helper.assertTrue(machine.constructed(), "structure should assemble");
        machine.configure(GravityMenu.RADIUS + (32 - TileAreaGravityController.MIN_RADIUS));
        machine.configure(GravityMenu.POWER + (195 - TileAreaGravityController.MIN_PERCENT));
        configureMode(machine, Direction.EAST, 1);
        configureMode(machine, Direction.WEST, 2);
        machine.configure(GravityMenu.REDSTONE);
        machine.configure(GravityMenu.REDSTONE);
        helper.assertTrue(machine.radius() == 32 && machine.percent() == 195
                        && machine.redstone() == 2,
                "settings should apply before reload");
        TileAreaGravityController loaded = MachineGameTestSupport.replaceAndReload(helper, CONTROLLER, machine);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), loaded) == Validation.VALID,
                "reloaded controller should assemble");
        ServerPlayer reopened = MachineGameTestSupport.playerNear(helper, CONTROLLER);
        helper.useBlock(CONTROLLER, reopened);
        GravityMenu menu = (GravityMenu) reopened.containerMenu;
        helper.assertTrue(menu.radius() == 32, "radius should persist, got " + menu.radius());
        helper.assertTrue(menu.percent() == 195, "percent should persist, got " + menu.percent());
        helper.assertTrue(menu.mode(Direction.EAST.ordinal()) == 1, "east replace should persist");
        helper.assertTrue(menu.mode(Direction.WEST.ordinal()) == 2, "west add should persist");
        helper.assertTrue(menu.redstone() == 2, "redstone mode should persist, got " + menu.redstone());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void gravityControllerDeconstructRevokesPorts(GameTestHelper helper) {
        TileAreaGravityController machine = place(helper, true);
        helper.assertTrue(MultiBlockController.construct(helper.getLevel(), machine) == Validation.VALID,
                "structure should assemble");
        IEnergyStorage cached = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                helper.absolutePos(pos(ENERGY)), null);
        helper.assertTrue(cached != null && cached.getMaxEnergyStored() > 0, "port should be usable");
        configureMode(machine, Direction.EAST, 2);
        reachFullGravity(machine);
        BlockPos side = pos(SIDES[0]);
        helper.setBlock(side, Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(machine.constructed(), "removing side block should deconstruct");
            helper.assertTrue(cached.getMaxEnergyStored() == 0,
                    "old port reference must become unusable, got " + cached.getMaxEnergyStored());
            Cow cow = spawnCow(helper, center(helper, CONTROLLER));
            machine.tick(helper.getLevel());
            assertVec(helper, cow.getDeltaMovement(), Vec3.ZERO, "deconstructed controller");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab", timeoutTicks = 40)
    public static void gravityControllerDropsItself(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, BlockRegister.GRAVITY_MACHINE.get());
        BlockPos abs = helper.absolutePos(CONTROLLER);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        helper.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS).set(true, null);
        player.gameMode.destroyBlock(abs);
        helper.assertTrue(helper.getLevel().getBlockState(abs).isAir(), "controller should be removed");
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4));
            long count = drops.stream().filter(e -> e.getItem().is(BlockRegister.GRAVITY_MACHINE.get().asItem())).count();
            helper.assertTrue(count == 1, "expected exactly one gravitymachine drop, got " + drops);
            helper.succeed();
        });
    }
}
