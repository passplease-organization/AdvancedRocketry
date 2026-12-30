package passplease.advancedRocketry.GUI;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import passplease.advancedRocketry.armor.ItemSpaceArmor;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

public class SuitWorkstationMenu extends AbstractContainerMenu {
    private static final int ARMOR_START = 7;
    private static final int INVENTORY_START = ARMOR_START + 4;
    private final ContainerLevelAccess access;
    private final SimpleContainer equipment = new SimpleContainer(1);

    public SuitWorkstationMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public SuitWorkstationMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(GUIRegister.SUIT_WORKSTATION.get(), id);
        this.access = access;
        addSlot(new Slot(equipment, 0, 15, 19) {
            @Override
            public boolean mayPlace(ItemStack stack) { return suit(stack) != null; }

            @Override
            public int getMaxStackSize() { return 1; }
        });
        // 服务端直接读写装备。客户端使用普通槽接收菜单同步，避免回写装备。
        SimpleContainer components = inventory.player.level().isClientSide
                ? new SimpleContainer(6) : new ComponentView();
        for (int i = 0; i < 6; i++) {
            addSlot(new Slot(components, i, 15 + 18 * i, 43) {
                @Override
                public boolean isActive() {
                    ItemStack stack = equipment.getItem(0);
                    ItemSpaceArmor armor = suit(stack);
                    return armor != null && getContainerSlot() < armor.getNumSlots(stack);
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    ItemSpaceArmor armor = suit(equipment.getItem(0));
                    return armor != null && armor.isItemValidForSlot(stack, getContainerSlot());
                }

                @Override
                public int getMaxStackSize() { return 1; }
            });
        }
        var icons = java.util.List.of(InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS, InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS,
                InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE, InventoryMenu.EMPTY_ARMOR_SLOT_HELMET);
        for (var part : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            addSlot(new Slot(inventory, 36 + part.getIndex(), 151, 8 + (3 - part.getIndex()) * 18) {
                @Override
                public int getMaxStackSize() { return 1; }

                @Override
                public boolean mayPlace(ItemStack stack) { return stack.canEquip(part, inventory.player); }

                @Override
                public boolean mayPickup(Player player) {
                    return player.isCreative() || !EnchantmentHelper.has(getItem(), EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
                }

                @Override
                public void setByPlayer(ItemStack stack, ItemStack previous) {
                    inventory.player.onEquipItem(part, previous, stack);
                    super.setByPlayer(stack, previous);
                }
            }.setBackground(InventoryMenu.BLOCK_ATLAS, icons.get(part.getIndex())));
        }
        for (int i = 0; i < 27; i++)
            addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, 84 + i / 9 * 18));
        for (int i = 0; i < 9; i++)
            addSlot(new Slot(inventory, i, 8 + i * 18, 142));
    }

    private static ItemSpaceArmor suit(ItemStack stack) {
        if (stack.is(ItemRegister.SPACE_HELMET.get())) return ItemRegister.SPACE_HELMET.get();
        if (stack.is(ItemRegister.SPACE_CHESTPLATE.get())) return ItemRegister.SPACE_CHESTPLATE.get();
        if (stack.is(ItemRegister.SPACE_LEGGINGS.get())) return ItemRegister.SPACE_LEGGINGS.get();
        if (stack.is(ItemRegister.SPACE_BOOTS.get())) return ItemRegister.SPACE_BOOTS.get();
        return null;
    }

    private final class ComponentView extends SimpleContainer {
        ComponentView() { super(6); }

        @Override
        public ItemStack getItem(int index) {
            ItemStack stack = equipment.getItem(0);
            ItemSpaceArmor armor = suit(stack);
            return armor == null ? ItemStack.EMPTY : armor.getComponentInSlot(stack, index);
        }

        @Override
        public ItemStack removeItem(int index, int count) {
            ItemStack stack = equipment.getItem(0);
            ItemSpaceArmor armor = suit(stack);
            return armor == null || count <= 0 ? ItemStack.EMPTY : armor.removeComponent(stack, index);
        }

        @Override
        public void setItem(int index, ItemStack component) {
            ItemStack stack = equipment.getItem(0);
            ItemSpaceArmor armor = suit(stack);
            if (armor == null) return;
            if (component.isEmpty()) {
                armor.removeComponent(stack, index);
            } else if (armor.isItemValidForSlot(component, index)) {
                // 交换槽位时原组件由原版菜单交给玩家。安装接口会消耗传入栈。
                armor.removeComponent(stack, index);
                armor.addArmorComponent(stack, component.copy(), index);
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, BlockRegister.SUIT_WORKSTATION.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, equipment));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot source = getSlot(index);
        if (!source.hasItem() || !source.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        if (index < ARMOR_START) {
            if (!moveItemStackTo(stack, INVENTORY_START, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, ARMOR_START, false)) {
            if (index >= INVENTORY_START || !moveItemStackTo(stack, INVENTORY_START, slots.size(), false))
                return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY, original);
        else source.setChanged();
        source.onTake(player, stack);
        return original;
    }
}
