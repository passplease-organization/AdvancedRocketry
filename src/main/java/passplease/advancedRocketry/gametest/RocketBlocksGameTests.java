package passplease.advancedRocketry.gametest;

import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.IFuelTank;
import passplease.advancedRocketry.api.IIntake;
import passplease.advancedRocketry.api.IRocketEngine;
import passplease.advancedRocketry.api.IRocketNuclearCore;
import passplease.advancedRocketry.block.BlockCrystal;
import passplease.advancedRocketry.block.BlockElectricMushroom;
import passplease.advancedRocketry.block.BlockFuelTankBase;
import passplease.advancedRocketry.block.BlockLinkedHorizontalTexture;
import passplease.advancedRocketry.block.BlockMiningDrill;
import passplease.advancedRocketry.block.BlockQuartzCrucible;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockRocketFire;
import passplease.advancedRocketry.block.BlockSeat;
import passplease.advancedRocketry.entity.EntityDummy;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class RocketBlocksGameTests {
    private static final BlockPos POS = new BlockPos(8, 3, 8);

    private static ServerPlayer playerNear(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        player.getAbilities().mayBuild = true;
        BlockPos abs = helper.absolutePos(pos);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 1.0, abs.getZ() + 0.5);
        return player;
    }

    private static BlockPlaceContext airContext(GameTestHelper helper, BlockPos target, float yaw, float pitch,
                                                ItemStack stack) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().mayBuild = true;
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(pitch);
        player.setPos(helper.absolutePos(target).getX() + 0.5, helper.absolutePos(target).getY(),
                helper.absolutePos(target).getZ() + 0.5);
        BlockPos abs = helper.absolutePos(target);
        return new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
    }

    private static BlockPlaceContext clickContext(GameTestHelper helper, BlockPos support, Direction face,
                                                  float yaw, float pitch, ItemStack stack) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().mayBuild = true;
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(pitch);
        BlockPos absSupport = helper.absolutePos(support);
        BlockPos targetAbs = absSupport.relative(face);
        player.setPos(targetAbs.getX() + 0.5, targetAbs.getY() + 0.5, targetAbs.getZ() + 0.5);
        Vec3 hitLocation = Vec3.atCenterOf(absSupport).add(
                face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        return new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(hitLocation, face, absSupport, false));
    }

    private static BlockState placeWithItem(GameTestHelper helper, BlockPos support, Direction face,
                                            float yaw, float pitch, ItemStack stack, BlockPos expectedTarget) {
        BlockPlaceContext context = clickContext(helper, support, face, yaw, pitch, stack);
        BlockItem item = (BlockItem) stack.getItem();
        item.place(context);
        return helper.getBlockState(expectedTarget);
    }

    // ------------------------------------------------------------ components & placement

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void vacuumLaserSupportsSixFacingDirections(GameTestHelper helper) {
        Direction[] look = { Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST };
        float[][] rotations = {
                { 0f, 90f }, { 0f, -90f }, { 180f, 0f }, { 0f, 0f }, { 90f, 0f }, { -90f, 0f }
        };
        Block vacuumLaser = BlockRegister.VACUUM_LASER.get();
        for (int i = 0; i < look.length; i++) {
            BlockPos target = new BlockPos(4 + i, 4, 6);
            BlockPlaceContext context = airContext(helper, target, rotations[i][0], rotations[i][1],
                    new ItemStack(vacuumLaser));
            BlockState state = vacuumLaser.getStateForPlacement(context);
            helper.assertTrue(state != null, "laser should have placement state for " + look[i]);
            helper.assertTrue(state.getValue(net.minecraft.world.level.block.DirectionalBlock.FACING)
                            == look[i].getOpposite(),
                    "laser facing should oppose look " + look[i] + ", got "
                            + state.getValue(net.minecraft.world.level.block.DirectionalBlock.FACING));
            helper.setBlock(target, state);
            helper.assertTrue(helper.getBlockState(target).getValue(net.minecraft.world.level.block.DirectionalBlock.FACING)
                    == look[i].getOpposite(), "placed laser state should keep facing for " + look[i]);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void sawBladeKeepsHorizontalFacing(GameTestHelper helper) {
        float[] yaws = { 0f, 90f, 180f, -90f };
        Direction[] expected = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
        Block saw = BlockRegister.SAW_BLADE.get();
        for (int i = 0; i < yaws.length; i++) {
            BlockPos target = new BlockPos(4 + i, 4, 6);
            BlockPlaceContext context = airContext(helper, target, yaws[i], 0f, new ItemStack(saw));
            BlockState state = saw.getStateForPlacement(context);
            helper.assertTrue(state != null, "saw blade should have placement state");
            helper.assertTrue(state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING)
                            == expected[i],
                    "saw blade facing should be " + expected[i] + ", got "
                            + state.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING));
            helper.setBlock(target, state);
            helper.assertTrue(helper.getBlockState(target)
                            .getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING) == expected[i],
                    "placed saw blade should retain facing " + expected[i]);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void miningDrillClearAboveReportsFullSpeed(GameTestHelper helper) {
        BlockMiningDrill drill = BlockRegister.DRILL.get();
        helper.setBlock(POS, drill);
        helper.assertTrue(drill.getMiningSpeed(helper.getLevel(), helper.absolutePos(POS)) == 0.02f,
                "clear above two cells should report 0.02");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void miningDrillBlockedAboveReportsReducedSpeed(GameTestHelper helper) {
        BlockMiningDrill drill = BlockRegister.DRILL.get();
        helper.setBlock(POS, drill);
        helper.setBlock(POS.above(2), Blocks.STONE);
        helper.assertTrue(drill.getMiningSpeed(helper.getLevel(), helper.absolutePos(POS)) == 0.01f,
                "blocked upper cell should report 0.01");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void intakeReportsFixedAmount(GameTestHelper helper) {
        Block intakeBlock = BlockRegister.INTAKE.get();
        helper.setBlock(POS, intakeBlock);
        IIntake intake = BlockRegister.INTAKE.get();
        helper.assertTrue(intake.getIntakeAmt(helper.getBlockState(POS)) == 10,
                "intake amount should be 10");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void nuclearCoreUsesCurrentConfigMultiplier(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegister.NUCLEAR_CORE.get());
        IRocketNuclearCore core = BlockRegister.NUCLEAR_CORE.get();
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        double previous = config.nuclearCoreThrustRatio;
        int thrust;
        try {
            config.nuclearCoreThrustRatio = 1.75;
            thrust = core.getMaxThrust(helper.getLevel(), helper.absolutePos(POS));
        } finally {
            config.nuclearCoreThrustRatio = previous;
        }
        helper.assertTrue(thrust == (int) (1000 * 1.75),
                "nuclear core thrust should follow config ratio, got " + thrust);
        helper.succeed();
    }

    private static void assertEngine(GameTestHelper helper, IRocketEngine engine, int thrust, int fuelRate) {
        BlockPos abs = helper.absolutePos(POS);
        helper.assertTrue(engine.getThrust(helper.getLevel(), abs) == thrust,
                "expected thrust " + thrust + ", got " + engine.getThrust(helper.getLevel(), abs));
        helper.assertTrue(engine.getFuelConsumptionRate(helper.getLevel(), abs.getX(), abs.getY(), abs.getZ())
                        == fuelRate,
                "expected fuel rate " + fuelRate + ", got "
                        + engine.getFuelConsumptionRate(helper.getLevel(), abs.getX(), abs.getY(), abs.getZ()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void standardRocketMotorNumbers(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegister.ROCKET_MOTOR.get());
        assertEngine(helper, BlockRegister.ROCKET_MOTOR.get(), 10, 1);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void advancedRocketMotorNumbers(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegister.ADVANCED_ROCKET_MOTOR.get());
        assertEngine(helper, BlockRegister.ADVANCED_ROCKET_MOTOR.get(), 50, 3);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void nuclearRocketMotorNumbers(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegister.NUCLEAR_ROCKET_MOTOR.get());
        assertEngine(helper, BlockRegister.NUCLEAR_ROCKET_MOTOR.get(), 35, 1);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void bipropellantRocketMotorNumbers(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get());
        assertEngine(helper, BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get(), 10, 1);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void advancedBipropellantRocketMotorNumbers(GameTestHelper helper) {
        helper.setBlock(POS, BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get());
        assertEngine(helper, BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get(), 50, 3);
        helper.succeed();
    }

    // ------------------------------------------------------------ fuel tanks

    private static BlockState placementStateAt(GameTestHelper helper, BlockPos pos, BlockFuelTankBase tank) {
        BlockPos abs = helper.absolutePos(pos);
        BlockPlaceContext context = new BlockPlaceContext(helper.getLevel(), helper.makeMockPlayer(GameType.CREATIVE),
                InteractionHand.MAIN_HAND, new ItemStack(tank),
                new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
        BlockState state = tank.getStateForPlacement(context);
        if (state == null) throw new IllegalStateException("tank should have placement state");
        return state;
    }

    private static void placeTank(GameTestHelper helper, BlockPos pos, BlockFuelTankBase tank) {
        helper.setBlock(pos, placementStateAt(helper, pos, tank));
    }

    private static void assertTankState(GameTestHelper helper, BlockPos pos, BlockFuelTankBase.TankStates expected) {
        BlockState state = helper.getBlockState(pos);
        helper.assertTrue(state.getValue(BlockFuelTankBase.TANKSTATES) == expected,
                "expected " + expected + " at " + pos + ", got " + state.getValue(BlockFuelTankBase.TANKSTATES));
    }

    private static void fuelTankStates(GameTestHelper helper, BlockFuelTankBase tank) {
        BlockPos single = new BlockPos(4, 3, 4);
        placeTank(helper, single, tank);
        assertTankState(helper, single, BlockFuelTankBase.TankStates.MIDDLE);

        BlockPos bottom = new BlockPos(6, 2, 5);
        BlockPos middle = bottom.above();
        BlockPos top = middle.above();
        placeTank(helper, bottom, tank);
        placeTank(helper, middle, tank);
        placeTank(helper, top, tank);
        assertTankState(helper, bottom, BlockFuelTankBase.TankStates.BOTTOM);
        assertTankState(helper, middle, BlockFuelTankBase.TankStates.MIDDLE);
        assertTankState(helper, top, BlockFuelTankBase.TankStates.TOP);

        helper.setBlock(top, Blocks.AIR);
        assertTankState(helper, middle, BlockFuelTankBase.TankStates.TOP);
        helper.setBlock(middle, Blocks.AIR);
        assertTankState(helper, bottom, BlockFuelTankBase.TankStates.MIDDLE);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void fuelTankStatesUpdateWithNeighbors(GameTestHelper helper) {
        fuelTankStates(helper, BlockRegister.FUEL_TANK.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void bipropellantTankStatesUpdateWithNeighbors(GameTestHelper helper) {
        fuelTankStates(helper, BlockRegister.BIPROPELLANT_FUEL_TANK.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void oxidizerTankStatesUpdateWithNeighbors(GameTestHelper helper) {
        fuelTankStates(helper, BlockRegister.OXIDIZER_FUEL_TANK.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void nuclearTankStatesUpdateWithNeighbors(GameTestHelper helper) {
        fuelTankStates(helper, BlockRegister.NUCLEAR_FUEL_TANK.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void differentFuelTankTypesDoNotConnect(GameTestHelper helper) {
        List<BlockFuelTankBase> tanks = BlockRegister.fuelTanks();
        for (int i = 0; i < tanks.size(); i++) {
            BlockFuelTankBase first = tanks.get(i);
            BlockFuelTankBase second = tanks.get((i + 1) % tanks.size());
            BlockPos lower = new BlockPos(4 + i, 3, 7);
            BlockPos upper = lower.above();
            placeTank(helper, lower, first);
            placeTank(helper, upper, second);
            assertTankState(helper, lower, BlockFuelTankBase.TankStates.MIDDLE);
            assertTankState(helper, upper, BlockFuelTankBase.TankStates.MIDDLE);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void allFuelTanksReportCapacity1000(GameTestHelper helper) {
        List<BlockFuelTankBase> tanks = BlockRegister.fuelTanks();
        for (int i = 0; i < tanks.size(); i++) {
            BlockFuelTankBase tank = tanks.get(i);
            BlockPos pos = new BlockPos(4 + i, 3, 7);
            helper.setBlock(pos, tank);
            IFuelTank fuelTank = tank;
            BlockState state = helper.getBlockState(pos);
            BlockPos abs = helper.absolutePos(pos);
            int capacity = fuelTank.getMaxFill(helper.getLevel(), abs, state);
            helper.assertTrue(capacity == 1000, "expected capacity 1000 for " + tank + ", got " + capacity);
        }
        helper.succeed();
    }

    // ------------------------------------------------------------ launch pad

    private static void launchpadConnection(GameTestHelper helper, Direction direction) {
        BlockLinkedHorizontalTexture launchpad = BlockRegister.LAUNCHPAD.get();
        BlockPos center = new BlockPos(8, 2, 8);
        BlockPos neighbor = center.relative(direction);
        helper.setBlock(center, launchpad);
        helper.setBlock(neighbor, launchpad);
        BlockState connected = helper.getBlockState(center);
        boolean bit = switch (direction) {
            case EAST -> BlockLinkedHorizontalTexture.isEastConnected(connected);
            case NORTH -> BlockLinkedHorizontalTexture.isNorthConnected(connected);
            case WEST -> BlockLinkedHorizontalTexture.isWestConnected(connected);
            case SOUTH -> BlockLinkedHorizontalTexture.isSouthConnected(connected);
            default -> throw new IllegalArgumentException(direction.toString());
        };
        helper.assertTrue(bit, "connection bit should be set toward " + direction);
        helper.setBlock(neighbor, Blocks.AIR);
        BlockState removed = helper.getBlockState(center);
        boolean afterRemoval = switch (direction) {
            case EAST -> BlockLinkedHorizontalTexture.isEastConnected(removed);
            case NORTH -> BlockLinkedHorizontalTexture.isNorthConnected(removed);
            case WEST -> BlockLinkedHorizontalTexture.isWestConnected(removed);
            case SOUTH -> BlockLinkedHorizontalTexture.isSouthConnected(removed);
            default -> throw new IllegalArgumentException(direction.toString());
        };
        helper.assertFalse(afterRemoval, "connection bit should clear toward " + direction);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void launchpadConnectsEast(GameTestHelper helper) { launchpadConnection(helper, Direction.EAST); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void launchpadConnectsNorth(GameTestHelper helper) { launchpadConnection(helper, Direction.NORTH); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void launchpadConnectsWest(GameTestHelper helper) { launchpadConnection(helper, Direction.WEST); }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void launchpadConnectsSouth(GameTestHelper helper) { launchpadConnection(helper, Direction.SOUTH); }

    // ------------------------------------------------------------ rocket fire

    @net.minecraft.gametest.framework.GameTest(batch = "rocketFireAges", template = "lab")
    public static void rocketFireAgesIntoNormalFire(GameTestHelper helper) {
        FireEnvironmentGameTests.prepareAir(helper);
        BlockPos base = new BlockPos(8, 2, 8);
        BlockPos firePos = base.above();
        helper.setBlock(base, Blocks.NETHERRACK);
        BlockRocketFire fire = BlockRegister.ROCKET_FIRE.get();
        helper.setBlock(firePos, fire.defaultBlockState().setValue(BlockRocketFire.AGE, 15));
        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(firePos).is(Blocks.FIRE),
                "age 15 rocket fire should become normal fire, got " + helper.getBlockState(firePos)));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rocketFireDoesNotSpreadWhenFireTickDisabled(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameRules rules = level.getGameRules();
        boolean previous = rules.getBoolean(GameRules.RULE_DOFIRETICK);
        rules.getRule(GameRules.RULE_DOFIRETICK).set(false, level.getServer());
        BlockPos base = new BlockPos(8, 2, 8);
        BlockPos firePos = base.above();
        BlockPos planksPos = firePos.east();
        helper.setBlock(base, Blocks.NETHERRACK);
        helper.setBlock(planksPos, Blocks.OAK_PLANKS);
        helper.setBlock(firePos, BlockRegister.ROCKET_FIRE.get());
        helper.runAfterDelay(12, () -> {
            rules.getRule(GameRules.RULE_DOFIRETICK).set(previous, level.getServer());
            helper.assertTrue(helper.getBlockState(planksPos).is(Blocks.OAK_PLANKS),
                    "flammable neighbour must remain when doFireTick is false, got " + helper.getBlockState(planksPos));
            for (int x = -1; x <= 1; x++) {
                for (int y = 0; y <= 2; y++) {
                    for (int z = -1; z <= 1; z++) {
                        BlockPos pos = firePos.offset(x, y, z);
                        if (pos.equals(firePos)) continue;
                        Block block = helper.getBlockState(pos).getBlock();
                        helper.assertFalse(block == Blocks.FIRE || block == BlockRegister.ROCKET_FIRE.get(),
                                "no new fire should appear at " + pos);
                    }
                }
            }
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rocketFireContactDealsLavaDamage(GameTestHelper helper) {
        BlockPos base = new BlockPos(8, 2, 8);
        BlockPos firePos = base.above();
        helper.setBlock(base, Blocks.STONE);
        helper.setBlock(firePos, BlockRegister.ROCKET_FIRE.get());
        // 保留重力和移动更新，让牛下落时触发原版方块接触检查。
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, firePos.above());
        cow.setInvulnerable(false);
        cow.invulnerableTime = 0;
        float before = cow.getHealth();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(cow.getHealth() < before,
                    "rocket fire should damage entity, health " + before + " -> " + cow.getHealth());
            helper.assertTrue(cow.getLastDamageSource() != null
                            && cow.getLastDamageSource().is(net.minecraft.world.damagesource.DamageTypes.LAVA),
                    "rocket fire should apply lava damage source, got " + cow.getLastDamageSource());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void rocketFireDropsNoItems(GameTestHelper helper) {
        BlockPos base = new BlockPos(8, 2, 8);
        BlockPos firePos = base.above();
        helper.setBlock(base, Blocks.STONE);
        BlockRocketFire fire = BlockRegister.ROCKET_FIRE.get();
        BlockState state = fire.defaultBlockState();
        helper.setBlock(firePos, state);
        BlockPos abs = helper.absolutePos(firePos);
        List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), abs, null);
        helper.assertTrue(drops.isEmpty(), "rocket fire technical block should have no drops, got " + drops);
        helper.destroyBlock(firePos);
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> items = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(abs).inflate(3.0));
            helper.assertTrue(items.isEmpty(), "breaking rocket fire must not spawn items, got " + items);
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ seat

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void seatCreatesMountAndSeatsPlayer(GameTestHelper helper) {
        BlockPos seatPos = new BlockPos(8, 2, 8);
        helper.setBlock(seatPos, BlockRegister.SEAT.get());
        ServerPlayer player = playerNear(helper, seatPos);
        helper.useBlock(seatPos, player);
        List<EntityDummy> mounts = helper.getLevel().getEntitiesOfClass(EntityDummy.class,
                new AABB(helper.absolutePos(seatPos)).inflate(1.0));
        helper.assertTrue(mounts.size() == 1, "one dummy mount should exist, got " + mounts.size());
        EntityDummy mount = mounts.get(0);
        helper.assertTrue(player.getVehicle() == mount, "player should ride the dummy mount");
        helper.assertTrue(mount.getPassengers().contains(player), "mount passenger list should contain player");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void occupiedSeatRejectsSecondPlayer(GameTestHelper helper) {
        BlockPos seatPos = new BlockPos(8, 2, 8);
        helper.setBlock(seatPos, BlockRegister.SEAT.get());
        ServerPlayer first = playerNear(helper, seatPos);
        helper.useBlock(seatPos, first);
        ServerPlayer second = playerNear(helper, seatPos);
        helper.useBlock(seatPos, second);
        List<EntityDummy> mounts = helper.getLevel().getEntitiesOfClass(EntityDummy.class,
                new AABB(helper.absolutePos(seatPos)).inflate(1.0));
        helper.assertTrue(mounts.size() == 1, "second interaction must reuse/reject existing mount");
        EntityDummy mount = mounts.get(0);
        helper.assertTrue(mount.getPassengers().size() == 1 && mount.getPassengers().contains(first),
                "mount should keep only first player, got " + mount.getPassengers());
        helper.assertFalse(second.getVehicle() == mount, "second player must not ride occupied seat");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void breakingSeatRemovesMount(GameTestHelper helper) {
        BlockPos seatPos = new BlockPos(8, 2, 8);
        helper.setBlock(seatPos, BlockRegister.SEAT.get());
        ServerPlayer player = playerNear(helper, seatPos);
        helper.useBlock(seatPos, player);
        List<EntityDummy> mounts = helper.getLevel().getEntitiesOfClass(EntityDummy.class,
                new AABB(helper.absolutePos(seatPos)).inflate(1.0));
        helper.assertTrue(mounts.size() == 1, "mount should exist before breaking seat");
        EntityDummy mount = mounts.get(0);
        helper.setBlock(seatPos, Blocks.AIR);
        helper.assertTrue(mount.isRemoved(), "removing seat should discard its dummy mount");
        helper.succeed();
    }

    // ------------------------------------------------------------ ordinary blocks

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void quartzCrucibleIgnoresPrecipitation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8, 2, 8);
        BlockQuartzCrucible crucible = BlockRegister.QUARTZ_CRUCIBLE.get();
        helper.setBlock(pos, crucible);
        BlockState before = helper.getBlockState(pos);
        crucible.handlePrecipitation(before, helper.getLevel(), helper.absolutePos(pos), Biome.Precipitation.RAIN);
        BlockState after = helper.getBlockState(pos);
        helper.assertTrue(after.is(crucible) && after.equals(before),
                "quartz crucible should stay empty after precipitation, got " + after);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void charcoalLogKeepsClickedAxis(GameTestHelper helper) {
        RotatedPillarBlock log = BlockRegister.CHARCOAL_LOG.get();
        Direction[] faces = { Direction.UP, Direction.EAST, Direction.NORTH };
        for (int i = 0; i < faces.length; i++) {
            Direction face = faces[i];
            BlockPos support = new BlockPos(4 + i, 2, 5);
            helper.setBlock(support, Blocks.STONE);
            BlockState state = log.getStateForPlacement(contextClickingAir(helper, support, face));
            helper.assertTrue(state != null, "charcoal log should allow placement on " + face);
            helper.assertTrue(state.getValue(RotatedPillarBlock.AXIS) == face.getAxis(),
                    "axis should match clicked face " + face + ", got " + state.getValue(RotatedPillarBlock.AXIS));
            BlockPos target = support.relative(face);
            helper.setBlock(target, state);
            helper.assertTrue(helper.getBlockState(target).getValue(RotatedPillarBlock.AXIS) == face.getAxis(),
                    "placed log axis should match " + face.getAxis());
        }
        helper.succeed();
    }

    private static BlockPlaceContext contextClickingAir(GameTestHelper helper, BlockPos support, Direction face) {
        return clickContext(helper, support, face, 0f, 0f, new ItemStack(BlockRegister.CHARCOAL_LOG.get()));
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void thermiteTorchSelectsStandingAndWallForm(GameTestHelper helper) {
        ItemStack torchStack = new ItemStack(BlockRegister.TORCH.get());
        BlockPos floor = new BlockPos(4, 2, 5);
        helper.setBlock(floor, Blocks.STONE);
        BlockPos floorTarget = floor.above();
        BlockState standing = placeWithItem(helper, floor, Direction.UP, 0f, 90f, torchStack.copy(), floorTarget);
        helper.assertTrue(standing.is(BlockRegister.THERMITE_TORCH.get()),
                "top-face placement should create standing thermite torch, got " + standing);

        BlockPos wallSupport = new BlockPos(6, 3, 5);
        helper.setBlock(wallSupport, Blocks.STONE);
        BlockPos wallTarget = wallSupport.east();
        BlockState wall = placeWithItem(helper, wallSupport, Direction.EAST, 90f, 0f, torchStack.copy(), wallTarget);
        helper.assertTrue(wall.is(BlockRegister.WALL_THERMITE_TORCH.get()),
                "wall-face placement should create wall thermite torch, got " + wall);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void crystalItemBlockStateSelectsPlacedColor(GameTestHelper helper) {
        BlockCrystal.ItemBlockCrystal crystalItem = BlockRegister.CRYSTAL_ITEM.get();
        BlockCrystal.EnumCrystal[] colors = BlockCrystal.EnumCrystal.values();
        for (int i = 0; i < colors.length; i++) {
            BlockCrystal.EnumCrystal color = colors[i];
            ItemStack stack = crystalItem.createStack(color);
            helper.assertTrue(BlockCrystal.ItemBlockCrystal.getColor(stack) == color,
                    "created stack should carry color " + color);
            BlockPos support = new BlockPos(3 + i, 2, 10);
            helper.setBlock(support, Blocks.STONE);
            BlockPos target = support.above();
            BlockState placed = placeWithItem(helper, support, Direction.UP, 0f, 90f, stack, target);
            helper.assertTrue(placed.is(BlockRegister.CRYSTAL.get()),
                    "crystal item should place crystal block, got " + placed);
            helper.assertTrue(placed.getValue(BlockCrystal.CRYSTALPROPERTY) == color,
                    "placed crystal color should be " + color + ", got "
                            + placed.getValue(BlockCrystal.CRYSTALPROPERTY));
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void electricMushroomSurvivesOnValidSoil(GameTestHelper helper) {
        BlockPos soil = new BlockPos(8, 2, 8);
        BlockPos mushroom = soil.above();
        helper.setBlock(soil, Blocks.DIRT);
        helper.setBlock(mushroom, BlockRegister.ELECTRIC_MUSHROOM.get());
        helper.setBlock(mushroom.east(), Blocks.STONE);
        helper.setBlock(mushroom.east(), Blocks.AIR);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(helper.getBlockState(mushroom).is(BlockRegister.ELECTRIC_MUSHROOM.get()),
                    "mushroom should survive neighbour update on valid soil, got " + helper.getBlockState(mushroom));
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "lab")
    public static void electricMushroomRandomTickDoesNotSpreadToInvalidSoil(GameTestHelper helper) {
        BlockPos soil = new BlockPos(8, 2, 8);
        BlockPos mushroom = soil.above();
        helper.setBlock(soil, Blocks.DIRT);
        BlockBlockPlacement(helper, mushroom);
        BlockState state = helper.getBlockState(mushroom);
        BlockPos abs = helper.absolutePos(mushroom);
        invokeRandomTick(BlockRegister.ELECTRIC_MUSHROOM.get(), state, helper.getLevel(), abs,
                RandomSource.create(12345L));
        int[][] offsets = {
                { 1, 0, 0 }, { -1, 0, 0 }, { 0, 0, 1 }, { 0, 0, -1 },
                { 1, 0, 1 }, { 1, 0, -1 }, { -1, 0, 1 }, { -1, 0, -1 },
                { 2, 0, 0 }, { -2, 0, 0 }, { 0, 0, 2 }, { 0, 0, -2 }
        };
        for (int[] offset : offsets) {
            BlockPos candidate = mushroom.offset(offset[0], offset[1], offset[2]);
            helper.assertTrue(helper.getLevel().isEmptyBlock(helper.absolutePos(candidate)),
                    "candidate without legal soil must stay empty at " + candidate);
        }
        helper.assertTrue(helper.getBlockState(mushroom).is(BlockRegister.ELECTRIC_MUSHROOM.get()),
                "original mushroom should remain");
        helper.succeed();
    }

    private static void BlockBlockPlacement(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, BlockRegister.ELECTRIC_MUSHROOM.get());
    }

    private static void invokeRandomTick(Block block, BlockState state, ServerLevel level, BlockPos pos,
                                        RandomSource random) {
        Class<?> type = block.getClass();
        while (type != null) {
            try {
                Method method = type.getDeclaredMethod("randomTick", BlockState.class, ServerLevel.class,
                        BlockPos.class, RandomSource.class);
                method.setAccessible(true);
                method.invoke(block, state, level, pos, random);
                return;
            } catch (NoSuchMethodException e) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("could not invoke randomTick", e);
            }
        }
        throw new IllegalStateException("no randomTick method on " + block);
    }
}
