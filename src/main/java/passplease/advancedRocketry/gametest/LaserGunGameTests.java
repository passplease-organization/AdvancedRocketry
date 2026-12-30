package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.item.ItemRegister;

/**
 * Server-side tests for the basic laser gun. The {@code large} template is a 64x16x64 air volume,
 * which provides the 52-block corridor required for range tests.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class LaserGunGameTests {
    private static final int TARGET_Y = 5;
    private static final int TARGET_Z = 32;
    private static final int TARGET_X = 45;

    private static void placePlayer(GameTestHelper helper, ServerPlayer player, double x, double z) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + x, origin.getY() + 4.0, origin.getZ() + z);
        player.setYRot(-90.0F); // east (+X)
        player.setYHeadRot(-90.0F);
        player.setXRot(0.0F);
    }

    private static ServerPlayer laserPlayer(GameTestHelper helper, Block targetBlock) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.getAbilities().mayBuild = true;
        helper.setBlock(target, targetBlock);
        placePlayer(helper, player, 5.1, 32.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.BASIC_LASER_GUN.get()));
        return player;
    }

    private static boolean beginUse(ServerPlayer player) {
        ItemStack gun = player.getMainHandItem();
        InteractionResultHolder<ItemStack> result = gun.use(player.level(), player, InteractionHand.MAIN_HAND);
        return result.getResult().consumesAction();
    }

    private static void advanceUse(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) EquipmentGameTestSupport.tickUse(player);
    }

    private static List<ItemEntity> dropsNear(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(relative)).inflate(3.0));
    }

    // ------------------------------------------------------------ timing and target rules

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void breaksStoneOnSixteenthUseTick(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.STONE);
        helper.assertTrue(beginUse(player), "use should start on stone target");
        advanceUse(player, 15);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.STONE),
                "stone should remain after 15 use ticks");
        advanceUse(player, 1);
        helper.assertTrue(helper.getBlockState(target).isAir(),
                "stone should be removed on the 16th use tick");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void breaksObsidianOnSixteenthUseTick(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.OBSIDIAN);
        helper.assertTrue(beginUse(player), "use should start on obsidian target");
        advanceUse(player, 15);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.OBSIDIAN),
                "obsidian should remain after 15 use ticks");
        advanceUse(player, 1);
        helper.assertTrue(helper.getBlockState(target).isAir(),
                "obsidian should be removed on the 16th use tick");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void targetAtFortyNinePointNineBlocksIsReached(GameTestHelper helper) {
        BlockPos target = new BlockPos(55, TARGET_Y, TARGET_Z);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        helper.setBlock(target, Blocks.STONE);
        placePlayer(helper, player, 5.1, 32.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.BASIC_LASER_GUN.get()));
        helper.assertTrue(beginUse(player), "49.9-block target should be within range");
        advanceUse(player, 16);
        helper.assertTrue(helper.getBlockState(target).isAir(),
                "49.9-block target should be removed on the 16th tick");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void targetAtFiftyPointOneBlocksIsOutOfRange(GameTestHelper helper) {
        BlockPos target = new BlockPos(55, TARGET_Y, TARGET_Z);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        helper.setBlock(target, Blocks.STONE);
        placePlayer(helper, player, 4.9, 32.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.BASIC_LASER_GUN.get()));
        helper.assertFalse(beginUse(player), "50.1-block target must not start use");
        advanceUse(player, 16);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.STONE),
                "50.1-block target must remain intact");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void bedrockCannotBeTargeted(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.BEDROCK);
        helper.assertFalse(beginUse(player), "bedrock target must fail use");
        helper.assertFalse(player.isUsingItem(), "bedrock must not start item use");
        advanceUse(player, 16);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.BEDROCK), "bedrock must stay intact");
        helper.assertTrue(dropsNear(helper, target).isEmpty(), "bedrock must not drop items");
        helper.succeed();
    }

    // ------------------------------------------------------------ interruption rules

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void releasingResetsMiningProgress(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.STONE);
        helper.assertTrue(beginUse(player), "first use should start");
        advanceUse(player, 8);
        player.releaseUsingItem();
        helper.assertFalse(player.isUsingItem(), "release should stop using item");
        helper.assertTrue(beginUse(player), "second use should start");
        advanceUse(player, 8);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.STONE),
                "target must not break after only 8 ticks of the new use");
        advanceUse(player, 8);
        helper.assertTrue(helper.getBlockState(target).isAir(),
                "target should break after 16 ticks of the new use");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void switchingToAdjacentBlockInterruptsUse(GameTestHelper helper) {
        BlockPos first = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        BlockPos second = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z + 1);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        helper.setBlock(first, Blocks.STONE);
        helper.setBlock(second, Blocks.STONE);
        placePlayer(helper, player, 5.1, 32.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.BASIC_LASER_GUN.get()));
        helper.assertTrue(beginUse(player), "first target should start use");
        advanceUse(player, 8);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 5.1, origin.getY() + 4.0, origin.getZ() + 33.5);
        EquipmentGameTestSupport.tickUse(player);
        helper.assertFalse(player.isUsingItem(), "switching targets should stop using item");
        advanceUse(player, 8);
        helper.assertTrue(helper.getBlockState(first).is(Blocks.STONE), "first target must stay intact");
        helper.assertTrue(helper.getBlockState(second).is(Blocks.STONE), "second target must stay intact");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void replacingTargetStateInterruptsUse(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.STONE);
        helper.assertTrue(beginUse(player), "use should start on stone");
        advanceUse(player, 8);
        helper.setBlock(target, Blocks.GOLD_ORE);
        EquipmentGameTestSupport.tickUse(player);
        helper.assertFalse(player.isUsingItem(), "changing target block state should stop use");
        advanceUse(player, 8);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.GOLD_ORE),
                "replacement gold ore must not be mined by the old use");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void nearerObstacleInterruptsUse(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        BlockPos obstacle = new BlockPos(15, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.STONE);
        helper.assertTrue(beginUse(player), "use should start on target");
        advanceUse(player, 8);
        helper.setBlock(obstacle, Blocks.STONE);
        EquipmentGameTestSupport.tickUse(player);
        helper.assertFalse(player.isUsingItem(), "a nearer block on the ray should stop use");
        advanceUse(player, 8);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.STONE), "far target must stay intact");
        helper.assertTrue(helper.getBlockState(obstacle).is(Blocks.STONE), "near obstacle must stay intact");
        helper.succeed();
    }

    // ------------------------------------------------------------ drops, events, entities, hands

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void obsidianDropsSingleItemWithoutDamagingGun(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.OBSIDIAN);
        helper.assertTrue(beginUse(player), "use should start on obsidian");
        advanceUse(player, 16);
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = dropsNear(helper, target);
            helper.assertTrue(drops.size() == 1, "expected one obsidian drop, got " + drops.size());
            helper.assertTrue(drops.get(0).getItem().is(Blocks.OBSIDIAN.asItem()),
                    "drop should be obsidian, got " + drops.get(0).getItem());
            ItemStack gun = player.getMainHandItem();
            helper.assertTrue(gun.is(ItemRegister.BASIC_LASER_GUN.get()) && gun.getCount() == 1,
                    "laser gun should remain in main hand");
            helper.assertFalse(gun.isDamaged(), "laser gun must not be damaged");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void breakEventCancellationPreventsRemovalAndDrops(GameTestHelper helper) {
        BlockPos targetRel = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        BlockPos targetAbs = helper.absolutePos(targetRel);
        int[] events = {0};
        Object listener = new Object() {
            @SubscribeEvent
            public void onBreak(BlockEvent.BreakEvent event) {
                if (event.getLevel() == helper.getLevel() && event.getPos().equals(targetAbs)) {
                    events[0]++;
                    event.setCanceled(true);
                }
            }
        };
        NeoForge.EVENT_BUS.register(listener);
        GameTestSupport.onFinish(helper, () -> NeoForge.EVENT_BUS.unregister(listener));
        ServerPlayer player = laserPlayer(helper, Blocks.STONE);
        helper.assertTrue(beginUse(player), "use should start on stone");
        advanceUse(player, 16);
        helper.assertTrue(events[0] == 1, "expected exactly one break event, got " + events[0]);
        helper.assertTrue(helper.getBlockState(targetRel).is(Blocks.STONE), "cancelled break must keep block");
        helper.assertTrue(dropsNear(helper, targetRel).isEmpty(), "cancelled break must not drop items");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void mobOnRayIsNotHarmed(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = laserPlayer(helper, Blocks.STONE);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(20, TARGET_Y, TARGET_Z));
        cow.setPos(origin.getX() + 20.5, origin.getY() + TARGET_Y, origin.getZ() + 32.5);
        cow.setNoAi(true);
        cow.setDeltaMovement(Vec3.ZERO);
        cow.setInvulnerable(false);
        cow.invulnerableTime = 0;
        float health = cow.getHealth();
        int hurtTime = cow.hurtTime;
        int invulnerable = cow.invulnerableTime;
        helper.assertTrue(beginUse(player), "use should start through mob toward stone");
        advanceUse(player, 16);
        helper.assertTrue(cow.getHealth() == health, "mob health must not change");
        helper.assertTrue(cow.hurtTime == hurtTime, "mob hurtTime must not change");
        helper.assertTrue(cow.invulnerableTime == invulnerable, "mob invulnerableTime must not change");
        helper.assertTrue(helper.getBlockState(target).isAir(), "stone behind mob should be mined");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void offhandUseDoesNotStartLaserMining(GameTestHelper helper) {
        BlockPos target = new BlockPos(TARGET_X, TARGET_Y, TARGET_Z);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        helper.setBlock(target, Blocks.STONE);
        placePlayer(helper, player, 5.1, 32.5);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ItemRegister.BASIC_LASER_GUN.get()));
        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
        InteractionResultHolder<ItemStack> result = offhand.use(player.level(), player, InteractionHand.OFF_HAND);
        helper.assertFalse(result.getResult().consumesAction(), "offhand laser gun must not start use");
        helper.assertFalse(player.isUsingItem(), "offhand must not enter using state");
        advanceUse(player, 16);
        helper.assertTrue(helper.getBlockState(target).is(Blocks.STONE), "stone must remain with offhand gun");
        helper.assertTrue(pickaxe.getDamageValue() == 0, "main hand pickaxe durability must not change");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "large")
    public static void holdingLaserGunDoesNotChangeInteractionRange(GameTestHelper helper) {
        ServerPlayer player = EquipmentGameTestSupport.survivalPlayer(helper);
        placePlayer(helper, player, 5.1, 32.5);
        double blockRange = player.blockInteractionRange();
        double entityRange = player.entityInteractionRange();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegister.BASIC_LASER_GUN.get()));
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(Math.abs(player.blockInteractionRange() - blockRange) < 1e-6,
                    "block interaction range must match empty hand");
            helper.assertTrue(Math.abs(player.entityInteractionRange() - entityRange) < 1e-6,
                    "entity interaction range must match empty hand");
            helper.succeed();
        });
    }
}
