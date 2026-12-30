package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.SuitWorkstationMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.armor.ItemSpaceArmor;
import passplease.advancedRocketry.armor.ItemSpaceChest;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.components.ItemJetpack;

/** Server-side tests for jetpack slots, fuel, thrust, hover and speed upgrades. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class JetpackGameTests {
    private static final BlockPos PLAYER_POS = new BlockPos(5, 4, 5);
    private static final BlockPos STATION = new BlockPos(4, 2, 4);

    private static ItemStack hydrogenTank(int amount) {
        return EquipmentGameTestSupport.tankWithFluid(ItemRegister.PRESSURE_TANK.get(),
                FluidsRegister.fluidHydrogen, amount);
    }

    private static ItemSpaceChest chestItem() {
        return ItemRegister.SPACE_CHESTPLATE.get();
    }

    private static ItemStack chestWithJetpack(int hydrogen, boolean enabled) {
        ItemSpaceChest item = chestItem();
        ItemStack chest = new ItemStack(item);
        if (!item.addArmorComponent(chest, new ItemStack(ItemRegister.JETPACK.get()), 2)) {
            throw new IllegalStateException("could not install jetpack");
        }
        if (!item.addArmorComponent(chest, hydrogenTank(hydrogen), 3)) {
            throw new IllegalStateException("could not install hydrogen tank");
        }
        if (enabled && !item.setJetpackEnabled(chest, 2, true)) {
            throw new IllegalStateException("could not enable jetpack");
        }
        return chest;
    }

    private static ServerPlayer airbornePlayer(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        EquipmentGameTestSupport.teleport(helper, player, PLAYER_POS, 0.5, 0.0, 0.5);
        player.setOnGround(false);
        return player;
    }

    private static ItemStack equipChest(ServerPlayer player, ItemStack chest) {
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        return player.getItemBySlot(EquipmentSlot.CHEST);
    }

    private static ItemJetpack pack() {
        return ItemRegister.JETPACK.get();
    }

    private static int hydrogen(ItemStack chest) {
        return EquipmentGameTestSupport.fluidAmount(chestItem().getComponentInSlot(chest, 3),
                FluidsRegister.fluidHydrogen);
    }

    private static void tick(GameTestHelper helper, ServerPlayer player, ItemStack chest) {
        EquipmentGameTestSupport.tickJetpack(helper, player, chest);
    }

    private static void jump(ServerPlayer player, boolean jumping) {
        NetworkGameTestSupport.sendJetpackInput(player, jumping);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void workstationAcceptsJetpackOnlyInSlotTwo(GameTestHelper helper) {
        helper.setBlock(STATION, BlockRegister.SUIT_WORKSTATION.get().defaultBlockState()
                .setValue(passplease.advancedRocketry.block.BlockSuitWorkstation.FACING, Direction.NORTH));
        ServerPlayer player = EquipmentGameTestSupport.survivalPlayer(helper);
        EquipmentGameTestSupport.teleport(helper, player, STATION, 0.5, 1.0, 2.5);
        helper.useBlock(STATION, player);
        if (!(player.containerMenu instanceof SuitWorkstationMenu menu)) {
            throw new IllegalStateException("expected suit workstation menu, got " + player.containerMenu);
        }
        ItemSpaceChest item = chestItem();
        menu.getSlot(0).set(new ItemStack(item));
        ItemStack jetpack = new ItemStack(ItemRegister.JETPACK.get());

        menu.setCarried(jetpack.copy());
        menu.clicked(1, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "slot 0 oxygen slot must reject jetpack");
        helper.assertTrue(ItemStack.matches(menu.getCarried(), jetpack), "rejected jetpack stays on cursor");

        menu.clicked(2, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), "slot 1 oxygen slot must reject jetpack");
        helper.assertTrue(ItemStack.matches(menu.getCarried(), jetpack), "rejected jetpack stays on cursor");

        menu.clicked(3, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty(), "installing the jetpack must clear the cursor");
        helper.assertTrue(menu.getSlot(3).getItem().is(ItemRegister.JETPACK.get()),
                "slot 2 should accept jetpack, got " + menu.getSlot(3).getItem());
        helper.assertTrue(item.getComponentInSlot(menu.getSlot(0).getItem(), 2).is(ItemRegister.JETPACK.get()),
                "chestplate slot 2 should store jetpack");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void disabledJetpackProducesNoThrustOrFuelUse(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, false));
        player.setDeltaMovement(0, 0, 0);
        player.tickCount = 0;
        jump(player, true);
        tick(helper, player, chest);
        helper.assertTrue(player.getDeltaMovement().y == 0,
                "disabled jetpack must not add thrust, got " + player.getDeltaMovement());
        helper.assertTrue(hydrogen(chest) == 20, "disabled jetpack must not consume hydrogen");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void enabledStatePersistsThroughSerialization(GameTestHelper helper) {
        ItemSpaceChest item = chestItem();
        ItemStack chest = chestWithJetpack(20, true);
        helper.assertTrue(item.setJetpackEnabled(chest, 2, true), "setJetpackEnabled should succeed");
        ItemStack loaded = EquipmentGameTestSupport.reload(helper, chest);
        ItemStack packStack = item.getComponentInSlot(loaded, 2);
        helper.assertTrue(packStack.is(ItemRegister.JETPACK.get()), "slot 2 should contain jetpack");
        helper.assertTrue(pack().isEnabled(packStack), "reloaded jetpack should be enabled");
        helper.assertFalse(pack().isHovering(packStack), "freshly enabled jetpack should use normal mode");
        helper.assertTrue(hydrogen(loaded) == 20, "slot 3 hydrogen tank should persist");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jumpingConsumesHydrogenAndAddsThrust(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        player.setDeltaMovement(0, 0, 0);
        player.tickCount = 0;
        jump(player, true);
        tick(helper, player, chest);
        double expected = ARConfiguration.getCurrentConfig().jetPackThrust * 0.1;
        helper.assertTrue(Math.abs(player.getDeltaMovement().y - expected) < 1e-6,
                "expected vertical thrust " + expected + ", got " + player.getDeltaMovement().y);
        helper.assertTrue(hydrogen(chest) == 19, "expected 19 mB hydrogen after one thrust, got " + hydrogen(chest));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void releasingJumpStopsHydrogenUse(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        player.setDeltaMovement(0, 0, 0);
        player.tickCount = 0;
        jump(player, true);
        tick(helper, player, chest);
        helper.assertTrue(hydrogen(chest) == 19, "first thrust should consume one mB");
        jump(player, false);
        player.setDeltaMovement(0, 0, 0);
        tick(helper, player, chest);
        helper.assertTrue(hydrogen(chest) == 19, "after release no hydrogen should be consumed");
        helper.assertTrue(player.getDeltaMovement().y == 0, "after release no thrust should be added");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void heldJumpInputExpiresAfterTenTicks(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        player.tickCount = 0;
        jump(player, true);
        for (int i = 0; i < 11; i++) {
            player.tickCount++;
            player.setDeltaMovement(0, 0, 0);
            tick(helper, player, chest);
        }
        int afterExpiry = hydrogen(chest);
        player.tickCount++;
        player.setDeltaMovement(0, 0, 0);
        tick(helper, player, chest);
        helper.assertTrue(hydrogen(chest) == afterExpiry,
                "hydrogen should remain unchanged after input expires: " + afterExpiry + " -> " + hydrogen(chest));
        helper.assertTrue(player.getDeltaMovement().y == 0,
                "expired input should produce no thrust, got " + player.getDeltaMovement());
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void oxygenInFuelSlotProducesNoThrust(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemSpaceChest item = chestItem();
        ItemStack chest = new ItemStack(item);
        helper.assertTrue(item.addArmorComponent(chest, new ItemStack(ItemRegister.JETPACK.get()), 2), "install pack");
        ItemStack oxygen = EquipmentGameTestSupport.tankWithFluid(ItemRegister.PRESSURE_TANK.get(),
                FluidsRegister.fluidOxygen, 20);
        helper.assertTrue(item.addArmorComponent(chest, oxygen, 3), "install oxygen tank");
        helper.assertTrue(item.setJetpackEnabled(chest, 2, true), "enable pack");
        ItemStack equipped = equipChest(player, chest);
        player.setDeltaMovement(0, 0, 0);
        player.tickCount = 0;
        jump(player, true);
        tick(helper, player, equipped);
        helper.assertTrue(player.getDeltaMovement().y == 0, "oxygen must not fuel jetpack");
        ItemStack oxygenSlot = item.getComponentInSlot(equipped, 3);
        helper.assertTrue(EquipmentGameTestSupport.fluidAmount(oxygenSlot, FluidsRegister.fluidOxygen) == 20,
                "oxygen amount must remain 20");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jetpackInHotbarIsInert(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = chestWithJetpack(20, true);
        player.getInventory().setItem(0, chest);
        player.setDeltaMovement(0, 0, 0);
        player.tickCount = 0;
        jump(player, true);
        tick(helper, player, chest);
        helper.assertTrue(player.getDeltaMovement().y == 0, "unequipped jetpack must not add thrust");
        helper.assertTrue(hydrogen(chest) == 20, "unequipped jetpack must not consume hydrogen");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void modeToggleWithoutHelmetStaysNormal(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        chestItem().changeJetpackMode(player, 2);
        ItemStack packStack = chestItem().getComponentInSlot(chest, 2);
        helper.assertFalse(pack().isHovering(packStack), "without a hover helmet the jetpack must stay normal");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hoverModeConsumesOneMillibucketWithoutJump(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        helper.assertTrue(helmetItem.addArmorComponent(helmet, new ItemStack(ItemRegister.HOVER_UPGRADE.get()), 3),
                "hover upgrade should install");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertTrue(chestItem().changeJetpackMode(player, 2), "mode change should succeed");
        helper.assertTrue(pack().isHovering(chestItem().getComponentInSlot(chest, 2)), "should enter hover mode");
        double targetY = player.getY();
        player.setPos(player.getX(), targetY - 2.0, player.getZ());
        player.setOnGround(false);
        player.setDeltaMovement(0, 0, 0);
        tick(helper, player, chest);
        helper.assertTrue(hydrogen(chest) == 19, "hovering below target height should consume 1 mB, got "
                + hydrogen(chest));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void removingHelmetResetsHoverMode(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        helper.assertTrue(helmetItem.addArmorComponent(helmet, new ItemStack(ItemRegister.HOVER_UPGRADE.get()), 3),
                "hover upgrade should install");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        helper.assertTrue(chestItem().changeJetpackMode(player, 2), "mode change should succeed");
        helper.assertTrue(pack().isHovering(chestItem().getComponentInSlot(chest, 2)), "should start hovering");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        tick(helper, player, chest);
        helper.assertFalse(pack().isHovering(chestItem().getComponentInSlot(chest, 2)),
                "removing the hover helmet should reset mode to normal");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void twoSpeedUpgradesMultiplyHorizontalSpeedByOnePointZeroFour(GameTestHelper helper) {
        ServerPlayer player = airbornePlayer(helper);
        ItemStack chest = equipChest(player, chestWithJetpack(20, true));
        ItemSpaceArmor legsItem = ItemRegister.SPACE_LEGGINGS.get();
        ItemStack legs = new ItemStack(legsItem);
        helper.assertTrue(legsItem.addArmorComponent(legs, new ItemStack(ItemRegister.FLIGHT_SPEED_UPGRADE.get()), 0),
                "first speed upgrade should install");
        helper.assertTrue(legsItem.addArmorComponent(legs, new ItemStack(ItemRegister.FLIGHT_SPEED_UPGRADE.get()), 1),
                "second speed upgrade should install");
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setDeltaMovement(1.0, 0.0, 1.0);
        player.tickCount = 0;
        jump(player, true);
        tick(helper, player, chest);
        var movement = player.getDeltaMovement();
        helper.assertTrue(Math.abs(movement.x - 1.04) < 1e-6,
                "expected x speed 1.04, got " + movement.x);
        helper.assertTrue(Math.abs(movement.z - 1.04) < 1e-6,
                "expected z speed 1.04, got " + movement.z);
        helper.succeed();
    }
}
