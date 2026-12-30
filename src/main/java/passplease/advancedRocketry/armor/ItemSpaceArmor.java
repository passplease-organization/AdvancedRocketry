package passplease.advancedRocketry.armor;

import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.Ingredient;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.atmosphere.AtmosphereProtection;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.item.ItemRegister;

public class ItemSpaceArmor extends ArmorItem implements AtmosphereProtection.Armor {
    private final TagKey<Item> allowed;
    private final int slots;

    public static ArmorMaterial material() {
        var texture = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "spacesuit");
        // 仅在 HUD 上显示护甲点数，不授予实际护甲或韧性。
        return new ArmorMaterial(Map.of(), 15, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.EMPTY,
                List.of(new ArmorMaterial.Layer(texture, "", true),
                        new ArmorMaterial.Layer(texture, "_overlay", false)), 0, 0);
    }

    public ItemSpaceArmor(Properties properties, Type type, TagKey<Item> allowed) {
        super(ItemRegister.SPACE_SUIT_MATERIAL, type, properties.stacksTo(1));
        this.allowed = allowed;
        this.slots = type == Type.CHESTPLATE ? 6 : 4;
    }

    public int getNumSlots(ItemStack armor) {
        return slots;
    }

    public boolean canBeExternallyModified(ItemStack armor, int slot) {
        return slot >= 0 && slot < slots;
    }

    public boolean isItemValidForSlot(ItemStack component, int slot) {
        return slot >= 0 && slot < slots && !component.isEmpty() && component.is(allowed);
    }

    protected NonNullList<ItemStack> loadComponents(ItemStack armor) {
        var contents = armor.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        var items = NonNullList.withSize(Math.max(slots, contents.getSlots()), ItemStack.EMPTY);
        contents.copyInto(items);
        return items;
    }

    protected void saveComponents(ItemStack armor, List<ItemStack> items) {
        var contents = ItemContainerContents.fromItems(items);
        if (contents.getSlots() == 0) armor.remove(DataComponents.CONTAINER);
        else armor.set(DataComponents.CONTAINER, contents);
    }

    public ItemStack getComponentInSlot(ItemStack armor, int slot) {
        var contents = armor.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        return slot >= 0 && slot < slots && slot < contents.getSlots()
                ? contents.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    public List<ItemStack> getComponents(ItemStack armor) {
        return loadComponents(armor).stream().limit(slots).filter(stack -> !stack.isEmpty()).toList();
    }

    /** 仅写入空槽，成功时从传入栈取走一件。 */
    public boolean addArmorComponent(ItemStack armor, ItemStack component, int slot) {
        if (!armor.is(this) || !isItemValidForSlot(component, slot)) return false;
        var items = loadComponents(armor);
        if (!items.get(slot).isEmpty()) return false;
        items.set(slot, component.copyWithCount(1));
        saveComponents(armor, items);
        component.shrink(1);
        return true;
    }

    public ItemStack removeComponent(ItemStack armor, int slot) {
        if (!armor.is(this) || slot < 0 || slot >= slots) return ItemStack.EMPTY;
        var items = loadComponents(armor);
        ItemStack removed = items.set(slot, ItemStack.EMPTY);
        if (!removed.isEmpty()) saveComponents(armor, items);
        return removed;
    }

    @Override
    public boolean protects(IAtmosphere.IAtmosphereHolder atmosphere, ItemStack stack, boolean commitProtection) {
        return stack.is(this) && atmosphere instanceof AtmosphereType.Holder holder && !holder.isBreathable();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.advancedrocketry.suit.modules"));
        for (ItemStack component : getComponents(stack)) {
            tooltip.add(component.getHoverName().copy().withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
