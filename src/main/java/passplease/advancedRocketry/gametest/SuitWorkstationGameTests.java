package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.GUI.SuitWorkstationMenu;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.armor.ItemSpaceChest;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

/** Server-side tests for the suit workstation block and menu. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class SuitWorkstationGameTests {
    private static final BlockPos STATION = new BlockPos(4, 2, 4);

    private static void placeStation(GameTestHelper helper) {
        helper.setBlock(STATION, BlockRegister.SUIT_WORKSTATION.get().defaultBlockState()
                .setValue(passplease.advancedRocketry.block.BlockSuitWorkstation.FACING, Direction.NORTH));
    }

    private static ServerPlayer playerNear(GameTestHelper helper) {
        ServerPlayer player = EquipmentGameTestSupport.survivalPlayer(helper);
        EquipmentGameTestSupport.teleport(helper, player, STATION, 0.5, 1.0, 2.5);
        return player;
    }

    private static SuitWorkstationMenu open(GameTestHelper helper, ServerPlayer player) {
        helper.useBlock(STATION, player);
        if (!(player.containerMenu instanceof SuitWorkstationMenu menu)) {
            throw new IllegalStateException("expected suit workstation menu, got " + player.containerMenu);
        }
        return menu;
    }

    private static SuitWorkstationMenu localMenu(GameTestHelper helper, ServerPlayer player) {
        var access = net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(STATION));
        var menu = new SuitWorkstationMenu(1, player.getInventory(), access);
        player.containerMenu = menu;
        return menu;
    }

    private static int countItem(ServerPlayer player, Item item) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static List<ItemEntity> nearbyDrops(GameTestHelper helper, BlockPos relative, double radius) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(relative)).inflate(radius));
    }

    private static ItemStack oxygenTank(int amount) {
        return EquipmentGameTestSupport.tankWithFluid(ItemRegister.LOW_PRESSURE_TANK.get(),
                FluidsRegister.fluidOxygen, amount);
    }

    private static ItemStack hydrogenTank(int amount) {
        return EquipmentGameTestSupport.tankWithFluid(ItemRegister.LOW_PRESSURE_TANK.get(),
                FluidsRegister.fluidHydrogen, amount);
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void placementFacesOppositePlayerAndHasNoBlockEntity(GameTestHelper helper) {
        BlockPos support = STATION.below();
        helper.setBlock(support, Blocks.STONE);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setYRot(180.0F);
        player.setXRot(0.0F);
        BlockPos absSupport = helper.absolutePos(support);
        BlockPos target = absSupport.above();
        player.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        ItemStack stack = new ItemStack(BlockRegister.SUIT_WORKSTATION.get());
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absSupport).add(0, 0.5, 0),
                Direction.UP, absSupport, false);
        BlockPlaceContext context = new BlockPlaceContext(helper.getLevel(), player,
                InteractionHand.MAIN_HAND, stack, hit);
        ((BlockItem) stack.getItem()).place(context);
        BlockState state = helper.getBlockState(STATION);
        helper.assertTrue(state.is(BlockRegister.SUIT_WORKSTATION.get()),
                "workstation should be placed at target position");
        helper.assertTrue(state.getValue(passplease.advancedRocketry.block.BlockSuitWorkstation.FACING)
                        == Direction.SOUTH,
                "north-facing player should place workstation facing south");
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(STATION)) == null,
                "workstation must not create a block entity");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void twoPlayersOpenIndependentEquipmentSlots(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer first = playerNear(helper);
        ServerPlayer second = playerNear(helper);
        SuitWorkstationMenu firstMenu = open(helper, first);
        SuitWorkstationMenu secondMenu = open(helper, second);
        firstMenu.setCarried(new ItemStack(ItemRegister.SPACE_HELMET.get()));
        firstMenu.clicked(0, 0, ClickType.PICKUP, first);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(firstMenu.getSlot(0).getItem().is(ItemRegister.SPACE_HELMET.get()),
                    "first player should place helmet into own menu");
            helper.assertTrue(secondMenu.getSlot(0).getItem().isEmpty(),
                    "second player's equipment slot must remain empty");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void emptyMenuRejectsNonSuitArmor(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        menu.setCarried(new ItemStack(Items.IRON_HELMET));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "equipment slot must reject iron helmet");
        helper.assertTrue(menu.getCarried().is(Items.IRON_HELMET) && menu.getCarried().getCount() == 1,
                "rejected helmet must stay on cursor");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void shiftClickEquippedHelmetMovesIntoWorkstation(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ItemRegister.SPACE_HELMET.get()));
        SuitWorkstationMenu menu = localMenu(helper, player);
        menu.clicked(7, 0, ClickType.QUICK_MOVE, player);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(),
                    "worn helmet should be removed from head slot");
            helper.assertTrue(menu.getSlot(0).getItem().is(ItemRegister.SPACE_HELMET.get()),
                    "workstation should receive the helmet");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void shiftClickTankInsertsIntoFirstOxygenSlot(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        ItemStack chest = new ItemStack(ItemRegister.SPACE_CHESTPLATE.get());
        menu.getSlot(0).set(chest);
        player.getInventory().setItem(0, new ItemStack(ItemRegister.PRESSURE_TANK.get()));
        menu.clicked(38, 0, ClickType.QUICK_MOVE, player);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(countItem(player, ItemRegister.PRESSURE_TANK.get()) == 0,
                    "pressure tank should leave the player inventory");
            ItemStack stationChest = menu.getSlot(0).getItem();
            helper.assertTrue(stationChest.is(ItemRegister.SPACE_CHESTPLATE.get()),
                    "workstation should still hold the chestplate");
            ItemStack component = ItemRegister.SPACE_CHESTPLATE.get().getComponentInSlot(stationChest, 0);
            helper.assertTrue(component.is(ItemRegister.PRESSURE_TANK.get()),
                    "first oxygen slot should hold the pressure tank, got " + component);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void manualTakePreservesTankFluid(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.addArmorComponent(chest, oxygenTank(200), 0), "tank should install");
        menu.getSlot(0).set(chest);
        menu.clicked(1, 0, ClickType.PICKUP, player);
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "taken slot should be empty");
            ItemStack carried = menu.getCarried();
            helper.assertTrue(carried.is(ItemRegister.LOW_PRESSURE_TANK.get()) && carried.getCount() == 1,
                    "cursor should hold one low pressure tank, got " + carried);
            helper.assertTrue(EquipmentGameTestSupport.fluidAmount(carried, FluidsRegister.fluidOxygen) == 200,
                    "taken tank should still contain 200 mB oxygen");
            helper.assertTrue(chestItem.getComponentInSlot(menu.getSlot(0).getItem(), 0).isEmpty(),
                    "chestplate slot should clear after taking");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void hydrogenTankIsRejectedByOxygenSlot(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        menu.getSlot(0).set(new ItemStack(ItemRegister.SPACE_CHESTPLATE.get()));
        menu.setCarried(hydrogenTank(200));
        menu.clicked(2, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), "second oxygen slot must reject hydrogen");
        ItemStack carried = menu.getCarried();
        helper.assertTrue(carried.is(ItemRegister.LOW_PRESSURE_TANK.get()) && carried.getCount() == 1,
                "hydrogen tank must remain on cursor");
        helper.assertTrue(EquipmentGameTestSupport.fluidAmount(carried, FluidsRegister.fluidHydrogen) == 200,
                "hydrogen tank contents must remain unchanged");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void componentSlotsFollowArmorAndKeepLastSlotUsable(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        for (var armor : List.of(ItemRegister.SPACE_HELMET.get(), ItemRegister.SPACE_CHESTPLATE.get(),
                ItemRegister.SPACE_LEGGINGS.get(), ItemRegister.SPACE_BOOTS.get())) {
            menu.getSlot(0).set(new ItemStack(armor));
            int expected = armor == ItemRegister.SPACE_CHESTPLATE.get() ? 6 : 4;
            for (int slot = 1; slot <= 6; slot++) {
                helper.assertTrue(menu.getSlot(slot).isActive() == (slot <= expected),
                        "wrong active state for menu slot " + slot + " on " + armor);
            }
        }
        ItemStack chest = new ItemStack(ItemRegister.SPACE_CHESTPLATE.get());
        menu.getSlot(0).set(chest);
        ItemStack tank = hydrogenTank(200);
        menu.setCarried(tank.copy());
        menu.clicked(6, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty(), "last slot must accept a fuel tank");
        helper.assertTrue(ItemStack.matches(ItemRegister.SPACE_CHESTPLATE.get().getComponentInSlot(chest, 5), tank),
                "last slot must store the complete tank");
        menu.clicked(6, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getSlot(6).getItem().isEmpty() && ItemStack.matches(menu.getCarried(), tank),
                "removing the fuel tank must return it intact");
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void closingReturnsChestplateWithComponents(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        ItemSpaceChest chestItem = ItemRegister.SPACE_CHESTPLATE.get();
        ItemStack chest = new ItemStack(chestItem);
        helper.assertTrue(chestItem.addArmorComponent(chest, new ItemStack(ItemRegister.LOW_PRESSURE_TANK.get()), 5),
                "slot 5 component should install");
        menu.getSlot(0).set(chest);
        player.closeContainer();
        helper.runAfterDelay(1, () -> {
            ItemStack found = ItemStack.EMPTY;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (stack.is(ItemRegister.SPACE_CHESTPLATE.get())) found = stack;
            }
            helper.assertTrue(!found.isEmpty(), "closed menu should return the chestplate to inventory");
            helper.assertTrue(chestItem.getComponentInSlot(found, 5).is(ItemRegister.LOW_PRESSURE_TANK.get()),
                    "returned chestplate must keep its sixth-slot component");
            helper.assertTrue(countItem(player, ItemRegister.LOW_PRESSURE_TANK.get()) == 0,
                    "installed component must not be returned as a separate item");
            helper.assertTrue(nearbyDrops(helper, STATION, 8).isEmpty(), "no item entity should drop");
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void closingWithFullInventoryDropsOnlyWornBoots(GameTestHelper helper) {
        placeStation(helper);
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel(), helper.absolutePos(STATION));
        SuitWorkstationMenu menu = localMenu(helper, player);
        menu.getSlot(0).set(new ItemStack(ItemRegister.SPACE_BOOTS.get()));
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        player.closeContainer();
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = nearbyDrops(helper, STATION, 8);
            helper.assertTrue(drops.size() == 1, "expected only one dropped item, got " + drops);
            ItemStack dropped = drops.get(0).getItem();
            helper.assertTrue(dropped.is(ItemRegister.SPACE_BOOTS.get()) && dropped.getCount() == 1,
                    "dropped item should be the boots, got " + dropped);
            helper.succeed();
        });
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void movingAwayInvalidatesMenuAndReturnsLeggings(GameTestHelper helper) {
        placeStation(helper);
        // The destination may be outside the template's ticking chunks.
        var destination = helper.absolutePos(STATION.east(10));
        GameTestSupport.keepChunkTicking(helper, helper.getLevel(), destination.getX() >> 4, destination.getZ() >> 4);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                helper.getLevel().isPositionEntityTicking(destination), "waiting for destination entity ticks"))
                .thenExecute(() -> checkMenuAfterMovingAway(helper));
    }

    private static void checkMenuAfterMovingAway(GameTestHelper helper) {
        ServerPlayer player = playerNear(helper);
        SuitWorkstationMenu menu = open(helper, player);
        menu.getSlot(0).set(new ItemStack(ItemRegister.SPACE_LEGGINGS.get()));
        EquipmentGameTestSupport.teleport(helper, player, STATION, 10.5, 1.0, 0.5);
        helper.assertFalse(menu.stillValid(player), "menu must be invalid immediately after moving away");
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(player.containerMenu instanceof SuitWorkstationMenu,
                    "moving more than interaction distance should close menu, got " + player.containerMenu);
            long total = countItem(player, ItemRegister.SPACE_LEGGINGS.get());
            for (ItemEntity drop : nearbyDrops(helper, STATION, 16)) {
                if (drop.getItem().is(ItemRegister.SPACE_LEGGINGS.get())) total += drop.getItem().getCount();
            }
            helper.assertTrue(total == 1, "leggings should be returned exactly once, found " + total);
            helper.succeed();
        });
    }
}
