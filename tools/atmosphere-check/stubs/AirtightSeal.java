package passplease.advancedRocketry.armor;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;

/** The region fixtures do not equip chemically sealed armor. */
public final class AirtightSeal {
    public static boolean sealed(ItemStack stack) { return false; }
    public static boolean protects(ItemStack stack, EquipmentSlot slot, IAtmosphere.IAtmosphereHolder holder) {
        throw new AssertionError("Unexpected sealed armor in region test");
    }
}
