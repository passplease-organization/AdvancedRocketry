package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.armor.ItemSpaceArmor;
import passplease.advancedRocketry.armor.ItemSpaceChest;
import passplease.advancedRocketry.atmosphere.AtmosphereProtection;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.entity.EntityRegister;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.components.ItemJetpack;

/** Server-side tests for suit controls, bionic legs, landing boots and rocket passenger protection. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SuitSupplementGameTests {
    private static final BlockPos PLAYER_POS = new BlockPos(5, 4, 5);
    private static final ResourceLocation BIONIC_LEGS_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "bionic_legs");
    private static final ResourceLocation EXTERNAL_SPEED_MODIFIER =
            ResourceLocation.fromNamespaceAndPath("test", "external_speed");

    private static void installJetpack(GameTestHelper helper, ItemSpaceChest chestItem, ItemStack chest,
                                       int slot, boolean enabled) {
        ItemStack jetpack = new ItemStack(ItemRegister.JETPACK.get());
        helper.assertTrue(chestItem.addArmorComponent(chest, jetpack, slot),
                "jetpack should install into chestplate slot " + slot
                        + "; advancedrocketry:suit_components/chest must include advancedrocketry:jetpack");
        if (enabled) {
            helper.assertTrue(chestItem.setJetpackEnabled(chest, slot, true),
                    "jetpack in slot " + slot + " should enable");
        }
    }

    private static void postPlayerPre(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Pre(player));
    }

    private static ItemStack oxygenTank(int amount) {
        return EquipmentGameTestSupport.tankWithFluid(ItemRegister.LOW_PRESSURE_TANK.get(),
                FluidsRegister.fluidOxygen, amount);
    }

    private static void assertLandingBootsFall(GameTestHelper helper, float planetGravity, float expectedFall) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        boolean previousLowGravity = config.lowGravityBoots;
        DimensionManager manager = DimensionManager.get(helper.getLevel().getServer());
        Planet planet = manager.getPlanet(helper.getLevel().dimension()).orElseThrow(
                () -> new IllegalStateException("test level must be bound to a planet"));
        float previousGravity = planet.getGravitationalMultiplier();
        Runnable restore = () -> {
            config.lowGravityBoots = previousLowGravity;
            planet.setGravitationalMultiplier(previousGravity);
        };
        GameTestSupport.onFinish(helper, restore);
        config.lowGravityBoots = true;
        planet.setGravitationalMultiplier(planetGravity);
        try {
            ServerPlayer player = EquipmentGameTestSupport.survivalPlayer(helper);
            EquipmentGameTestSupport.teleport(helper, player, PLAYER_POS, 0.5, 0.0, 0.5);
            float actualGravity = DimensionManager.getGravityMultiplier(player.level(), player.blockPosition());
            helper.assertTrue(Math.abs(actualGravity - planetGravity) < 1e-6f,
                    "test planet gravity should be " + planetGravity + ", got " + actualGravity);
            ItemSpaceArmor bootsItem = ItemRegister.SPACE_BOOTS.get();
            ItemStack boots = new ItemStack(bootsItem);
            helper.assertTrue(bootsItem.addArmorComponent(boots, new ItemStack(ItemRegister.LANDING_BOOTS.get()), 0),
                    "landing boots component should install into space boots slot 0");
            player.setItemSlot(EquipmentSlot.FEET, boots);
            player.setOnGround(false);
            player.fallDistance = 8.0f;
            postPlayerPre(player);
            helper.assertTrue(Math.abs(player.fallDistance - expectedFall) < 1e-6f,
                    "expected fallDistance " + expectedFall + " after player tick, got " + player.fallDistance);
        } finally {
            restore.run();
        }
        helper.succeed();
    }

    private static Player nonCreativeSurvivalPlayer(GameTestHelper helper) {
        // This check only needs a survival player, without a server connection.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        BlockPos abs = helper.absolutePos(PLAYER_POS);
        player.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        return player;
    }

    private static RocketEntity spawnSeatedRocket(GameTestHelper helper) {
        RocketEntity rocket = EntityRegister.ROCKET.get().create(helper.getLevel());
        if (rocket == null) throw new IllegalStateException("could not create rocket entity");
        PlanetMachineGameTestSupport.setField(rocket, RocketEntity.class, "seats", List.of(BlockPos.ZERO));
        BlockPos abs = helper.absolutePos(PLAYER_POS);
        rocket.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        helper.assertTrue(helper.getLevel().addFreshEntity(rocket), "seated rocket should spawn in test level");
        return rocket;
    }

    private static Runnable rocketCleanup(Player player, RocketEntity rocket) {
        return () -> {
            if (player.getVehicle() == rocket) player.stopRiding();
            if (!rocket.isRemoved()) rocket.discard();
        };
    }

    // ------------------------------------------------------------ jetpack controls

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void jetpackToggleFlipsBothSlots(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemJetpack pack = ItemRegister.JETPACK.get();
        ItemStack chest = new ItemStack(chestItem);
        installJetpack(helper, chestItem, chest, 2, true);
        installJetpack(helper, chestItem, chest, 5, false);
        helper.assertTrue(chestItem.addArmorComponent(chest, oxygenTank(50), 3),
                "oxygen tank should install into chestplate slot 3");
        player.setItemSlot(EquipmentSlot.CHEST, chest);

        NetworkGameTestSupport.sendJetpackToggle(player, false);

        ItemStack equipped = player.getItemBySlot(EquipmentSlot.CHEST);
        helper.assertTrue(equipped.is(chestItem), "chestplate should stay equipped");
        helper.assertFalse(pack.isEnabled(chestItem.getComponentInSlot(equipped, 2)),
                "enabled jetpack in slot 2 should toggle off");
        helper.assertTrue(pack.isEnabled(chestItem.getComponentInSlot(equipped, 5)),
                "disabled jetpack in slot 5 should toggle on");
        helper.assertTrue(EquipmentGameTestSupport.fluidAmount(chestItem.getComponentInSlot(equipped, 3),
                FluidsRegister.fluidOxygen) == 50, "unrelated slot 3 oxygen tank must stay unchanged");
        for (int slot : new int[] {0, 1, 4}) {
            helper.assertTrue(chestItem.getComponentInSlot(equipped, slot).isEmpty(),
                    "slot " + slot + " should stay empty");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hoverModeRequiresHelmetUpgrade(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        EquipmentGameTestSupport.teleport(helper, player, PLAYER_POS, 0.5, 0.0, 0.5);
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        helper.assertTrue(helmetItem.addArmorComponent(helmet, new ItemStack(ItemRegister.HOVER_UPGRADE.get()), 3),
                "hover upgrade should install into helmet slot 3");
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        installJetpack(helper, chestItem, chest, 3, true);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        double expectedHeight = player.getY() + player.getBbHeight();
        ItemJetpack pack = ItemRegister.JETPACK.get();

        NetworkGameTestSupport.sendJetpackToggle(player, true);

        ItemStack packStack = chestItem.getComponentInSlot(player.getItemBySlot(EquipmentSlot.CHEST), 3);
        helper.assertTrue(pack.isEnabled(packStack), "hover toggle must keep jetpack enabled");
        helper.assertTrue(pack.isHovering(packStack), "helmet hover upgrade should enter hover mode");
        double height = pack.getHeight(packStack, Double.NaN);
        helper.assertTrue(Math.abs(height - expectedHeight) < 1e-6,
                "hover mode should write target height " + expectedHeight + ", got " + height);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hoverWithoutUpgradeStaysNormal(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        installJetpack(helper, chestItem, chest, 2, true);
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        ItemJetpack pack = ItemRegister.JETPACK.get();

        NetworkGameTestSupport.sendJetpackToggle(player, true);

        ItemStack packStack = chestItem.getComponentInSlot(player.getItemBySlot(EquipmentSlot.CHEST), 2);
        helper.assertTrue(pack.isEnabled(packStack), "normal jetpack should stay enabled");
        helper.assertFalse(pack.isHovering(packStack), "jetpack without hover helmet must stay in normal mode");
        helper.assertTrue(Double.isNaN(pack.getHeight(packStack, Double.NaN)),
                "normal mode should not write hover height");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void toggleRejectsUnequippedJetpack(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        installJetpack(helper, chestItem, chest, 2, false);
        player.getInventory().setItem(0, chest);
        ItemJetpack pack = ItemRegister.JETPACK.get();

        NetworkGameTestSupport.sendJetpackToggle(player, false);

        helper.runAfterDelay(1, () -> {
            ItemStack stored = player.getInventory().getItem(0);
            helper.assertTrue(stored.is(chestItem), "inventory chestplate should remain in slot 0");
            ItemStack packStack = chestItem.getComponentInSlot(stored, 2);
            helper.assertTrue(packStack.is(pack), "inventory jetpack should remain installed in slot 2");
            helper.assertFalse(pack.isEnabled(packStack),
                    "toggle request with empty chest slot must not enable an inventory jetpack");
            helper.assertFalse(pack.isHovering(packStack),
                    "toggle request with empty chest slot must not change inventory jetpack mode");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ bionic legs

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void bionicLegsStackSingleModifier(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed == null) throw new IllegalStateException("test player is missing movement speed attribute");
        ItemSpaceArmor legsItem = ItemRegister.SPACE_LEGGINGS.get();
        ItemStack legs = new ItemStack(legsItem);
        helper.assertTrue(legsItem.addArmorComponent(legs, new ItemStack(ItemRegister.BIONIC_LEGS.get()), 0),
                "first bionic legs component should install into leggings slot 0");
        helper.assertTrue(legsItem.addArmorComponent(legs, new ItemStack(ItemRegister.BIONIC_LEGS.get()), 1),
                "second bionic legs component should install into leggings slot 1");
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setSprinting(true);
        try {
            for (int tick = 0; tick < 5; tick++) postPlayerPre(player);
            long modifiers = speed.getModifiers().stream()
                    .filter(modifier -> modifier.id().equals(BIONIC_LEGS_MODIFIER)).count();
            helper.assertTrue(modifiers == 1,
                    "expected exactly one bionic leg speed modifier, got " + modifiers);
            AttributeModifier bonus = speed.getModifier(BIONIC_LEGS_MODIFIER);
            helper.assertTrue(bonus != null && Math.abs(bonus.amount() - 0.2) < 1e-6,
                    "expected bionic leg bonus 0.2, got " + bonus);
            helper.assertTrue(Math.abs(speed.getBaseValue() - 0.1) < 1e-6,
                    "base movement speed must stay 0.1, got " + speed.getBaseValue());
        } finally {
            player.setSprinting(false);
            speed.removeModifier(BIONIC_LEGS_MODIFIER);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void bionicLegsBonusRemovedKeepingExternal(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed == null) throw new IllegalStateException("test player is missing movement speed attribute");
        ItemSpaceArmor legsItem = ItemRegister.SPACE_LEGGINGS.get();
        ItemStack legs = new ItemStack(legsItem);
        helper.assertTrue(legsItem.addArmorComponent(legs, new ItemStack(ItemRegister.BIONIC_LEGS.get()), 0),
                "bionic legs component should install into leggings slot 0");
        speed.addOrUpdateTransientModifier(new AttributeModifier(EXTERNAL_SPEED_MODIFIER, 0.05,
                AttributeModifier.Operation.ADD_VALUE));
        Runnable cleanup = () -> {
            speed.removeModifier(BIONIC_LEGS_MODIFIER);
            speed.removeModifier(EXTERNAL_SPEED_MODIFIER);
        };
        GameTestSupport.onFinish(helper, cleanup);
        player.setItemSlot(EquipmentSlot.LEGS, legs);
        player.setSprinting(true);
        try {
            postPlayerPre(player);
            AttributeModifier bonus = speed.getModifier(BIONIC_LEGS_MODIFIER);
            helper.assertTrue(bonus != null && Math.abs(bonus.amount() - 0.1) < 1e-6,
                    "bionic leg bonus should become active with one component, got " + bonus);

            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            postPlayerPre(player);

            helper.assertTrue(speed.getModifier(BIONIC_LEGS_MODIFIER) == null,
                    "removing the leggings should remove the mod bionic leg modifier");
            AttributeModifier external = speed.getModifier(EXTERNAL_SPEED_MODIFIER);
            helper.assertTrue(external != null && Math.abs(external.amount() - 0.05) < 1e-6,
                    "external speed modifier must be preserved, got " + external);
        } finally {
            player.setSprinting(false);
            player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
            cleanup.run();
        }
        helper.succeed();
    }

    // ------------------------------------------------------------ landing boots

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void landingBootsClearFallInLowGravity(GameTestHelper helper) {
        assertLandingBootsFall(helper, 0.5f, 0.0f);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void landingBootsKeepFallAtNormalGravity(GameTestHelper helper) {
        assertLandingBootsFall(helper, 1.0f, 8.0f);
    }

    // ------------------------------------------------------------ rocket passenger protection

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void rocketRiderProtectedWithoutOxygenUse(GameTestHelper helper) {
        Player player = nonCreativeSurvivalPlayer(helper);
        RocketEntity rocket = spawnSeatedRocket(helper);
        Runnable cleanup = rocketCleanup(player, rocket);
        GameTestSupport.onFinish(helper, cleanup);
        try {
            helper.assertTrue(player.startRiding(rocket), "player should ride the parked seated rocket");
            helper.assertTrue(player.getVehicle() == rocket, "player vehicle should be the rocket");
            ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
            ItemStack chest = new ItemStack(chestItem);
            helper.assertTrue(chestItem.addArmorComponent(chest, oxygenTank(2), 0),
                    "oxygen tank should install into chestplate slot 0");
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ItemRegister.SPACE_HELMET.get()));
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ItemRegister.SPACE_LEGGINGS.get()));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ItemRegister.SPACE_BOOTS.get()));
            int before = chestItem.getAirRemaining(player.getItemBySlot(EquipmentSlot.CHEST));
            helper.assertTrue(before == 2, "chest oxygen should start at 2 mB, got " + before);
            helper.assertTrue(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                    "rocket passenger should be protected from vacuum");
            int after = chestItem.getAirRemaining(player.getItemBySlot(EquipmentSlot.CHEST));
            helper.assertTrue(after == before,
                    "rocket passenger protection must not consume chest oxygen, was " + before + " now " + after);
        } finally {
            cleanup.run();
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dismountedRiderLosesProtection(GameTestHelper helper) {
        Player player = nonCreativeSurvivalPlayer(helper);
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        RocketEntity rocket = spawnSeatedRocket(helper);
        Runnable cleanup = rocketCleanup(player, rocket);
        GameTestSupport.onFinish(helper, cleanup);
        try {
            helper.assertTrue(player.startRiding(rocket), "player should ride the parked seated rocket");
            helper.assertTrue(player.getVehicle() == rocket, "player should be riding before dismount");
            player.stopRiding();
            helper.assertTrue(player.getVehicle() == null, "dismount should clear the player's vehicle");
            helper.assertFalse(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                    "dismounted unprotected player must not receive rocket vehicle protection");
        } finally {
            cleanup.run();
        }
        helper.succeed();
    }
}
