package passplease.advancedRocketry.atmosphere;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.ItemCapability;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;

/** 现代防护接入口。装备通过 RegisterCapabilitiesEvent 提供能力，消耗由提供者完成。 */
public final class AtmosphereProtection {
    private AtmosphereProtection() {}

    @FunctionalInterface
    public interface Armor {
        /** 根据 Holder 参数区分环境；所有内置环境共用一个 atmosphere Type。 */
        boolean protects(IAtmosphere.IAtmosphereHolder atmosphere, ItemStack stack, boolean commitProtection);
    }

    /** 宇航服由 ItemRegister 注册，其他装备可以独立提供此能力。 */
    public static final ItemCapability<Armor, Void> ARMOR = ItemCapability.createVoid(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere_protection"), Armor.class);

    /** 载具迁移时实现，替代对旧火箭和电梯实体类的硬引用。 */
    public interface Vehicle {
        boolean protectsPassenger(LivingEntity passenger, IAtmosphere.IAtmosphereHolder atmosphere);
    }

    public static boolean isProtected(LivingEntity entity, IAtmosphere.IAtmosphereHolder holder,
                                      boolean maskOnly) {
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) return true;
        if (ARConfiguration.getCurrentConfig().bypassEntity.contains(entity.getType())
                || entity.getType().is(AtmosphereRegister.IMMUNE_ENTITIES)) return true;
        if (vehicleProtects(entity, holder)) return true;
        // 胸甲可能扣氧，必须最后检查；一次 affectEntity 只进入此流程一次。
        return (maskOnly || (protects(entity, EquipmentSlot.LEGS, holder)
                && protects(entity, EquipmentSlot.FEET, holder)))
                && protects(entity, EquipmentSlot.HEAD, holder)
                && protects(entity, EquipmentSlot.CHEST, holder);
    }

    private static boolean protects(LivingEntity entity, EquipmentSlot slot, IAtmosphere.IAtmosphereHolder holder) {
        ItemStack stack = entity.getItemBySlot(slot);
        if (stack.isEmpty()) return false;
        if (AirtightSeal.sealed(stack)) return AirtightSeal.protects(stack, slot, holder);
        Armor armor = stack.getCapability(ARMOR);
        return armor != null && armor.protects(holder, stack, true);
    }

    private static boolean vehicleProtects(LivingEntity entity, IAtmosphere.IAtmosphereHolder holder) {
        return entity.getVehicle() instanceof Vehicle vehicle && vehicle.protectsPassenger(entity, holder);
    }
}
