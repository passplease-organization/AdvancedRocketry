package passplease.advancedRocketry.armor;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.item.ItemRegister;

public final class AirtightSeal {
    private AirtightSeal() {}
    public static final TagKey<Item> SHEETS = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:sheets/titanium_aluminide"));
    private static final ResourceKey<Enchantment> DISPLAY = ResourceKey.create(Registries.ENCHANTMENT,
            ResourceLocation.parse("advancedrocketry:spacebreathing"));

    public static boolean sealed(ItemStack stack) {
        return stack.getOrDefault(ItemRegister.AIRTIGHT.get(), false);
    }

    public static EquipmentSlot slot(ItemStack stack) {
        var slot = stack.getEquipmentSlot();
        if (slot != null) return slot;
        var wearable = Equipable.get(stack);
        return wearable == null ? null : wearable.getEquipmentSlot();
    }

    public static boolean canSeal(ItemStack stack) {
        if (stack.isEmpty() || sealed(stack) || stack.getItem() instanceof ItemSpaceArmor) return false;
        var slot = slot(stack);
        return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
    }

    public static ItemStack apply(ItemStack armor, HolderLookup.Provider registries) {
        if (!canSeal(armor)) return ItemStack.EMPTY;
        var result = armor.copyWithCount(1);
        result.set(ItemRegister.AIRTIGHT.get(), true);
        registries.lookupOrThrow(Registries.ENCHANTMENT).get(DISPLAY).ifPresent(enchantment -> {
            if (result.getEnchantmentLevel(enchantment) == 0) result.enchant(enchantment, 1);
        });
        return result;
    }

    public static int capacity() {
        return Math.clamp(1200L * ARConfiguration.getCurrentConfig().spaceSuitOxygenTime, 0, Integer.MAX_VALUE);
    }

    public static int oxygen(ItemStack stack) {
        var stored = stack.getOrDefault(ItemRegister.SUIT_OXYGEN.get(), SimpleFluidContent.EMPTY);
        return stored.is(FluidsRegister.fluidOxygen) ? stored.getAmount() : 0;
    }

    public static FluidHandlerItemStack tank(ItemStack stack) {
        if (!sealed(stack) || slot(stack) != EquipmentSlot.CHEST) return null;
        return new FluidHandlerItemStack(ItemRegister.SUIT_OXYGEN, stack, capacity()) {
            @Override public boolean canFillFluidType(net.neoforged.neoforge.fluids.FluidStack fluid) {
                return fluid.is(FluidsRegister.fluidOxygen) && oxygen(container) < capacity;
            }
        };
    }

    public static boolean protects(ItemStack stack, EquipmentSlot slot, IAtmosphere.IAtmosphereHolder atmosphere) {
        if (slot != EquipmentSlot.CHEST || atmosphere instanceof AtmosphereType.Holder h && h.allowsCombustion()) return true;
        var tank = tank(stack);
        return tank != null && oxygen(stack) > 0 && tank.drain(1, FluidAction.EXECUTE).getAmount() == 1;
    }
}
