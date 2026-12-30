package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.armor.ItemSpaceArmor;
import passplease.advancedRocketry.armor.ItemSpaceChest;
import passplease.advancedRocketry.atmosphere.AtmosphereProtection;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.item.ItemRegister;

/** Server-side tests for the space suit pieces, component slots and atmosphere protection. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SuitGameTests {
    private static ItemStack oxygenTank(int amount) {
        return EquipmentGameTestSupport.tankWithFluid(ItemRegister.LOW_PRESSURE_TANK.get(),
                FluidsRegister.fluidOxygen, amount);
    }

    private static ItemStack hydrogenTank(int amount) {
        return EquipmentGameTestSupport.tankWithFluid(ItemRegister.LOW_PRESSURE_TANK.get(),
                FluidsRegister.fluidHydrogen, amount);
    }

    private static ItemStack emptyTank(Item tank) {
        return new ItemStack(tank);
    }

    private static ItemStack fullSuitChest(ItemSpaceChest chestItem, int oxygen) {
        ItemStack chest = new ItemStack(chestItem);
        if (oxygen > 0) {
            ItemStack tank = oxygenTank(oxygen);
            if (!chestItem.addArmorComponent(chest, tank, 0)) {
                throw new IllegalStateException("could not install oxygen tank");
            }
        }
        return chest;
    }

    private static void equipFullSuit(Player player, ItemStack chest, boolean boots) {
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ItemRegister.SPACE_HELMET.get()));
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ItemRegister.SPACE_LEGGINGS.get()));
        if (boots) player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ItemRegister.SPACE_BOOTS.get()));
    }

    // ------------------------------------------------------------ equipment basics

    private static void assertEquipmentSlot(GameTestHelper helper, Item item, EquipmentSlot expected) {
        ItemStack stack = new ItemStack(item);
        EquipmentSlot actual = ((ArmorItem) stack.getItem()).getEquipmentSlot();
        helper.assertTrue(actual == expected, "expected " + expected + ", got " + actual);
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void helmetEquipmentSlot(GameTestHelper helper) {
        assertEquipmentSlot(helper, ItemRegister.SPACE_HELMET.get(), EquipmentSlot.HEAD);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void chestEquipmentSlot(GameTestHelper helper) {
        assertEquipmentSlot(helper, ItemRegister.SPACE_CHESTPLATE.get(), EquipmentSlot.CHEST);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void leggingsEquipmentSlot(GameTestHelper helper) {
        assertEquipmentSlot(helper, ItemRegister.SPACE_LEGGINGS.get(), EquipmentSlot.LEGS);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void bootsEquipmentSlot(GameTestHelper helper) {
        assertEquipmentSlot(helper, ItemRegister.SPACE_BOOTS.get(), EquipmentSlot.FEET);
    }

    private static void assertNotDamageable(GameTestHelper helper, Item item) {
        helper.assertFalse(new ItemStack(item).isDamageableItem(), item + " must not be damageable");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void helmetNotDamageable(GameTestHelper helper) {
        assertNotDamageable(helper, ItemRegister.SPACE_HELMET.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void chestNotDamageable(GameTestHelper helper) {
        assertNotDamageable(helper, ItemRegister.SPACE_CHESTPLATE.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void leggingsNotDamageable(GameTestHelper helper) {
        assertNotDamageable(helper, ItemRegister.SPACE_LEGGINGS.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void bootsNotDamageable(GameTestHelper helper) {
        assertNotDamageable(helper, ItemRegister.SPACE_BOOTS.get());
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitGrantsNoVanillaArmor(GameTestHelper helper) {
        ServerPlayer player = EquipmentGameTestSupport.survivalPlayer(helper);
        int bare = player.getArmorValue();
        equipFullSuit(player, new ItemStack(ItemRegister.SPACE_CHESTPLATE.get()), true);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(player.getArmorValue() == bare,
                    "suit pieces must not add vanilla armor: expected " + bare + ", got " + player.getArmorValue());
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void suitCreativeTabEntries(GameTestHelper helper) {
        CreativeModeTab tab = ItemRegister.DEFAULT_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(),
                false, helper.getLevel().registryAccess()));
        for (Item item : List.of(ItemRegister.SPACE_HELMET.get(), ItemRegister.SPACE_CHESTPLATE.get(),
                ItemRegister.SPACE_LEGGINGS.get(), ItemRegister.SPACE_BOOTS.get())) {
            List<ItemStack> entries = tab.getDisplayItems().stream().filter(s -> s.getItem() == item).toList();
            helper.assertTrue(entries.size() == 1, "expected one creative entry for " + item + ", got " + entries.size());
            helper.assertTrue(entries.get(0).getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .getSlots() == 0, "creative suit entry must not have preinstalled components");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void helmetSlotCount(GameTestHelper helper) {
        ItemSpaceArmor armor = ItemRegister.SPACE_HELMET.get();
        helper.assertTrue(armor.getNumSlots(new ItemStack(armor)) == 4, "helmet should have 4 slots");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void chestSlotCount(GameTestHelper helper) {
        ItemSpaceChest armor = ItemRegister.SPACE_CHESTPLATE.get();
        helper.assertTrue(armor.getNumSlots(new ItemStack(armor)) == 6, "chestplate should have 6 slots");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void leggingsSlotCount(GameTestHelper helper) {
        ItemSpaceArmor armor = ItemRegister.SPACE_LEGGINGS.get();
        helper.assertTrue(armor.getNumSlots(new ItemStack(armor)) == 4, "leggings should have 4 slots");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void bootsSlotCount(GameTestHelper helper) {
        ItemSpaceArmor armor = ItemRegister.SPACE_BOOTS.get();
        helper.assertTrue(armor.getNumSlots(new ItemStack(armor)) == 4, "boots should have 4 slots");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dyePreservesComponents(GameTestHelper helper) {
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        ItemStack upgrade = new ItemStack(ItemRegister.HOVER_UPGRADE.get());
        helper.assertTrue(helmetItem.addArmorComponent(helmet, upgrade, 3), "hover upgrade should install");
        ItemStack dyed = DyedItemColor.applyDyes(helmet, List.of((DyeItem) Items.RED_DYE));
        helper.assertTrue(dyed.has(DataComponents.DYED_COLOR), "red dye should add the dyed color component");
        helper.assertTrue(helmetItem.getComponentInSlot(dyed, 3).is(ItemRegister.HOVER_UPGRADE.get()),
                "dying must preserve installed components");
        helper.succeed();
    }

    // ------------------------------------------------------------ component slots

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void rejectsComponentFromAnotherSlot(GameTestHelper helper) {
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        ItemStack bionicLegs = new ItemStack(ItemRegister.BIONIC_LEGS.get());
        helper.assertFalse(helmetItem.addArmorComponent(helmet, bionicLegs, 0),
                "leg component must not install into helmet");
        helper.assertTrue(bionicLegs.getCount() == 1, "rejected component must not be consumed");
        helper.assertTrue(helmetItem.getComponentInSlot(helmet, 0).isEmpty(), "helmet slot must stay empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void rejectsOutOfRangeSlot(GameTestHelper helper) {
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        ItemStack hover = new ItemStack(ItemRegister.HOVER_UPGRADE.get());
        helper.assertFalse(helmetItem.addArmorComponent(helmet, hover, 4),
                "slot 4 is out of range for a helmet");
        helper.assertTrue(hover.getCount() == 1, "rejected component must not be consumed");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void installConsumesOneComponent(GameTestHelper helper) {
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        ItemStack hover = new ItemStack(ItemRegister.HOVER_UPGRADE.get());
        helper.assertTrue(helmetItem.addArmorComponent(helmet, hover, 3), "hover upgrade should install");
        helper.assertTrue(hover.isEmpty(), "source stack should lose one item, got " + hover.getCount());
        helper.assertTrue(helmetItem.getComponentInSlot(helmet, 3).is(ItemRegister.HOVER_UPGRADE.get()),
                "slot 3 should hold the hover upgrade");
        for (int slot = 0; slot < 3; slot++) {
            helper.assertTrue(helmetItem.getComponentInSlot(helmet, slot).isEmpty(),
                    "slot " + slot + " should stay empty");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void occupiedSlotRejectsSecondComponent(GameTestHelper helper) {
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        ItemStack hover = new ItemStack(ItemRegister.HOVER_UPGRADE.get());
        helper.assertTrue(helmetItem.addArmorComponent(helmet, hover, 3), "first component should install");
        ItemStack visor = new ItemStack(ItemRegister.ANTI_FOG_VISOR.get());
        helper.assertFalse(helmetItem.addArmorComponent(helmet, visor, 3), "occupied slot must reject");
        helper.assertTrue(visor.getCount() == 1, "rejected visor must remain in source stack");
        helper.assertTrue(helmetItem.getComponentInSlot(helmet, 3).is(ItemRegister.HOVER_UPGRADE.get()),
                "original component must remain");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void removingLastComponentClearsContainer(GameTestHelper helper) {
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        ItemStack upgrade = new ItemStack(ItemRegister.HOVER_UPGRADE.get());
        helper.assertTrue(helmetItem.addArmorComponent(helmet, upgrade, 3), "hover upgrade should install");
        ItemStack removed = helmetItem.removeComponent(helmet, 3);
        helper.assertTrue(removed.is(ItemRegister.HOVER_UPGRADE.get()) && removed.getCount() == 1,
                "removed stack should be one hover upgrade, got " + removed);
        helper.assertFalse(helmet.has(DataComponents.CONTAINER), "empty container component should be removed");
        helper.succeed();
    }

    // ------------------------------------------------------------ chest components and oxygen

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void chestComponentCopyIsIsolated(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = fullSuitChest(chestItem, 200);
        ItemStack copy = chestItem.getComponentInSlot(chest, 0);
        var handler = copy.getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(handler != null, "tank copy should expose fluid capability");
        handler.drain(new FluidStack(FluidsRegister.fluidOxygen, 100), FluidAction.EXECUTE);
        helper.assertTrue(chestItem.getAirRemaining(chest) == 200,
                "draining a component copy must not alter the chest, got " + chestItem.getAirRemaining(chest));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void emptyChestAcceptsNoOxygen(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.getMaxAir(chest) == 0, "empty chest capacity should be 0");
        helper.assertTrue(chestItem.increment(chest, 100, FluidAction.EXECUTE) == 0,
                "empty chest must accept no oxygen");
        helper.assertTrue(chestItem.getAirRemaining(chest) == 0, "empty chest remains empty");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void dedicatedSlotsRejectHydrogen(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        for (int slot = 0; slot < 2; slot++) {
            ItemStack chest = new ItemStack(chestItem);
            ItemStack tank = hydrogenTank(20);
            helper.assertFalse(chestItem.addArmorComponent(chest, tank, slot),
                    "slot " + slot + " must reject a hydrogen tank");
            helper.assertTrue(tank.getCount() == 1, "rejected tank must remain");
            helper.assertTrue(EquipmentGameTestSupport.fluidAmount(tank, FluidsRegister.fluidHydrogen) == 20,
                    "rejected tank hydrogen amount must remain 20");
            helper.assertTrue(chestItem.getComponentInSlot(chest, slot).isEmpty(),
                    "dedicated slot " + slot + " should stay empty");
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void onlyGenericChestSlotsAreExternallyModifiable(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        for (int slot = 0; slot < 6; slot++) {
            boolean expected = slot >= 2;
            helper.assertTrue(chestItem.canBeExternallyModified(chest, slot) == expected,
                    "slot " + slot + " externality expected " + expected);
        }
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void genericSlotEmptyTankTakesNoOxygen(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        ItemStack tank = emptyTank(ItemRegister.LOW_PRESSURE_TANK.get());
        helper.assertTrue(chestItem.addArmorComponent(chest, tank, 2), "slot 2 should accept empty tank");
        helper.assertTrue(chestItem.increment(chest, 100, FluidAction.EXECUTE) == 0,
                "empty generic tank must not be filled with oxygen");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void genericSlotOxygenTankIsFilled(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        ItemStack tank = oxygenTank(200);
        helper.assertTrue(chestItem.addArmorComponent(chest, tank, 5), "slot 5 should accept oxygen tank");
        helper.assertTrue(chestItem.increment(chest, 100, FluidAction.EXECUTE) == 100,
                "filling oxygen tank in generic slot should accept 100");
        helper.assertTrue(chestItem.getMaxAir(chest) == 1000,
                "expected capacity 1000, got " + chestItem.getMaxAir(chest));
        helper.assertTrue(chestItem.getAirRemaining(chest) == 300,
                "expected 300 mB oxygen, got " + chestItem.getAirRemaining(chest));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void simulateOxygenFillReportsCapacityWithoutChangingChest(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.addArmorComponent(chest, emptyTank(ItemRegister.LOW_PRESSURE_TANK.get()), 0),
                "slot 0 should accept empty low pressure tank");
        helper.assertTrue(chestItem.addArmorComponent(chest, emptyTank(ItemRegister.PRESSURE_TANK.get()), 1),
                "slot 1 should accept empty pressure tank");
        int simulated = chestItem.increment(chest, 4000, FluidAction.SIMULATE);
        helper.assertTrue(simulated == 3000, "expected simulated 3000 mB, got " + simulated);
        helper.assertTrue(chestItem.getAirRemaining(chest) == 0,
                "simulation must not store oxygen, got " + chestItem.getAirRemaining(chest));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void oxygenDrainSpansBothTanks(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.addArmorComponent(chest, oxygenTank(1000), 0), "slot 0 tank should install");
        ItemStack pressure = EquipmentGameTestSupport.tankWithFluid(ItemRegister.PRESSURE_TANK.get(),
                FluidsRegister.fluidOxygen, 800);
        helper.assertTrue(chestItem.addArmorComponent(chest, pressure, 1), "slot 1 tank should install");
        int drained = chestItem.decrementAir(chest, 1100, FluidAction.EXECUTE);
        helper.assertTrue(drained == 1100, "expected 1100 mB drained, got " + drained);
        ItemStack emptyTank = chestItem.getComponentInSlot(chest, 0);
        helper.assertTrue(emptyTank.is(ItemRegister.LOW_PRESSURE_TANK.get()) && emptyTank.getCount() == 1,
                "slot 0 should retain its low-pressure tank");
        helper.assertTrue(EquipmentGameTestSupport.tankFluid(emptyTank).isEmpty(), "slot 0 tank should contain no fluid");
        ItemStack remaining = chestItem.getComponentInSlot(chest, 1);
        helper.assertTrue(EquipmentGameTestSupport.fluidAmount(remaining, FluidsRegister.fluidOxygen) == 700,
                "slot 1 should have 700 mB oxygen, got " + EquipmentGameTestSupport.tankFluid(remaining));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void chestInventoryPersists(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.addArmorComponent(chest, oxygenTank(400), 0), "slot 0 tank should install");
        helper.assertTrue(chestItem.addArmorComponent(chest, hydrogenTank(700), 5), "slot 5 tank should install");
        ItemStack loaded = EquipmentGameTestSupport.reload(helper, chest);
        helper.assertTrue(loaded.is(chestItem), "loaded stack should remain chestplate");
        helper.assertTrue(EquipmentGameTestSupport.fluidAmount(chestItem.getComponentInSlot(loaded, 0),
                FluidsRegister.fluidOxygen) == 400, "slot 0 oxygen should persist");
        helper.assertTrue(EquipmentGameTestSupport.fluidAmount(chestItem.getComponentInSlot(loaded, 5),
                FluidsRegister.fluidHydrogen) == 700, "slot 5 hydrogen should persist");
        helper.succeed();
    }

    // ------------------------------------------------------------ atmosphere protection

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void simulatedProtectionKeepsOxygen(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = fullSuitChest(chestItem, 2);
        AtmosphereProtection.Armor armor = chest.getCapability(AtmosphereProtection.ARMOR);
        helper.assertTrue(armor != null, "chestplate should provide atmosphere protection capability");
        helper.assertTrue(armor.protects(AtmosphereType.VACUUM, chest, false),
                "chestplate should protect in vacuum");
        helper.assertTrue(chestItem.getAirRemaining(chest) == 2,
                "non-committing protection must keep 2 mB, got " + chestItem.getAirRemaining(chest));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void fullSuitProtectsVacuumAndConsumesOneMillibucket(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        equipFullSuit(player, fullSuitChest(chestItem, 2), true);
        helper.assertTrue(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                "full suit should protect in vacuum");
        helper.assertTrue(chestItem.getAirRemaining(player.getItemBySlot(EquipmentSlot.CHEST)) == 1,
                "vacuum protection should consume exactly 1 mB");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void missingBootsFailsVacuumProtection(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        equipFullSuit(player, fullSuitChest(chestItem, 2), false);
        helper.assertFalse(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                "suit without boots must not protect in vacuum");
        helper.assertTrue(chestItem.getAirRemaining(player.getItemBySlot(EquipmentSlot.CHEST)) == 2,
                "failed protection must not consume oxygen");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void maskOnlyProtectionWorksWithHelmetAndChest(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ItemRegister.SPACE_HELMET.get()));
        player.setItemSlot(EquipmentSlot.CHEST, fullSuitChest(chestItem, 2));
        helper.assertTrue(AtmosphereProtection.isProtected(player, AtmosphereType.NOO2, true),
                "maskOnly NOO2 protection should succeed with helmet and chestplate");
        helper.assertTrue(chestItem.getAirRemaining(player.getItemBySlot(EquipmentSlot.CHEST)) == 1,
                "mask protection should consume exactly 1 mB");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void exhaustedSuitFailsVacuumProtection(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        equipFullSuit(player, new ItemStack(ItemRegister.SPACE_CHESTPLATE.get()), true);
        helper.assertFalse(AtmosphereProtection.isProtected(player, AtmosphereType.VACUUM, false),
                "suit with no oxygen must not protect in vacuum");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void combustionEnvironmentNeedsNoOxygen(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        equipFullSuit(player, new ItemStack(ItemRegister.SPACE_CHESTPLATE.get()), true);
        helper.assertTrue(AtmosphereProtection.isProtected(player, AtmosphereType.HIGHPRESSURE, false),
                "full suit should protect in high pressure combustion atmosphere without tanks");
        helper.succeed();
    }

    // ------------------------------------------------------------ upgrade effects (server side)

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hoverUpgradeAllowsHoverMode(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        EquipmentGameTestSupport.teleport(helper, player, new BlockPos(5, 4, 5), 0.5, 0.0, 0.5);
        ItemSpaceArmor helmetItem = ItemRegister.SPACE_HELMET.get();
        ItemStack helmet = new ItemStack(helmetItem);
        helper.assertTrue(helmetItem.addArmorComponent(helmet, new ItemStack(ItemRegister.HOVER_UPGRADE.get()), 3),
                "hover upgrade should install into helmet");
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.addArmorComponent(chest, new ItemStack(ItemRegister.JETPACK.get()), 2),
                "jetpack should install");
        helper.assertTrue(chestItem.addArmorComponent(chest, hydrogenTank(20), 3), "hydrogen tank should install");
        helper.assertTrue(chestItem.setJetpackEnabled(chest, 2, true), "jetpack should enable");
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        helper.assertTrue(chestItem.changeJetpackMode(player, 2), "mode toggle should succeed");
        helper.assertTrue(ItemRegister.JETPACK.get().isHovering(chestItem.getComponentInSlot(chest, 2)),
                "jetpack should enter hover mode");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void flightSpeedUpgradeIncreasesHorizontalSpeed(GameTestHelper helper) {
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ServerPlayer base = GameTestSupport.localPlayer(helper.getLevel());
        ServerPlayer upgraded = GameTestSupport.localPlayer(helper.getLevel());
        EquipmentGameTestSupport.teleport(helper, base, new BlockPos(3, 4, 3), 0.5, 0.0, 0.5);
        EquipmentGameTestSupport.teleport(helper, upgraded, new BlockPos(6, 4, 3), 0.5, 0.0, 0.5);

        ItemStack baseChest = jetpackChest(chestItem, 20);
        ItemStack upgradedChest = jetpackChest(chestItem, 20);
        base.setItemSlot(EquipmentSlot.CHEST, baseChest);
        upgraded.setItemSlot(EquipmentSlot.CHEST, upgradedChest);
        ItemSpaceArmor legsItem = ItemRegister.SPACE_LEGGINGS.get();
        ItemStack legs = new ItemStack(legsItem);
        helper.assertTrue(legsItem.addArmorComponent(legs, new ItemStack(ItemRegister.FLIGHT_SPEED_UPGRADE.get()), 0),
                "speed upgrade should install into leggings");
        upgraded.setItemSlot(EquipmentSlot.LEGS, legs);

        base.setDeltaMovement(1.0, 0.0, 0.0);
        upgraded.setDeltaMovement(1.0, 0.0, 0.0);
        base.tickCount = 0;
        upgraded.tickCount = 0;
        NetworkGameTestSupport.sendJetpackInput(base, true);
        NetworkGameTestSupport.sendJetpackInput(upgraded, true);
        EquipmentGameTestSupport.tickJetpack(helper, base, baseChest);
        EquipmentGameTestSupport.tickJetpack(helper, upgraded, upgradedChest);
        double baseSpeed = base.getDeltaMovement().horizontalDistance();
        double upgradedSpeed = upgraded.getDeltaMovement().horizontalDistance();
        helper.assertTrue(upgradedSpeed > baseSpeed,
                "upgraded legs should be faster: " + upgradedSpeed + " vs " + baseSpeed);
        helper.assertTrue(Math.abs(upgradedSpeed - 1.02) < 1e-6,
                "one speed upgrade should multiply horizontal speed by 1.02, got " + upgradedSpeed);
        helper.succeed();
    }

    private static ItemStack jetpackChest(ItemSpaceChest chestItem, int hydrogen) {
        ItemStack chest = new ItemStack(chestItem);
        if (!chestItem.addArmorComponent(chest, new ItemStack(ItemRegister.JETPACK.get()), 2)) {
            throw new IllegalStateException("could not install jetpack");
        }
        if (!chestItem.addArmorComponent(chest, hydrogenTank(hydrogen), 3)) {
            throw new IllegalStateException("could not install hydrogen tank");
        }
        if (!chestItem.setJetpackEnabled(chest, 2, true)) {
            throw new IllegalStateException("could not enable jetpack");
        }
        return chest;
    }
}
