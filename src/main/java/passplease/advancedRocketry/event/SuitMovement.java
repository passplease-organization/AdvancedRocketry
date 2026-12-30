package passplease.advancedRocketry.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;

final class SuitMovement {
    private static final ResourceLocation SPEED = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "bionic_legs");

    static void tick(PlayerTickEvent.Pre event) {
        var player = event.getEntity();
        if (player.level().isClientSide || !player.isAlive()) return;
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        var leggings = player.getItemBySlot(EquipmentSlot.LEGS);
        var suit = ItemRegister.SPACE_LEGGINGS.get();
        long count = player.isSprinting() && leggings.is(suit)
                ? suit.getComponents(leggings).stream().filter(s -> s.is(ItemRegister.BIONIC_LEGS.get())).count() : 0;
        // 旧版每件增加 0.1 基础步速。只管理本模组的临时加成，保留其他来源的修饰符。
        updateSpeed(speed, count);
        var boots = player.getItemBySlot(EquipmentSlot.FEET);
        var feet = ItemRegister.SPACE_BOOTS.get();
        if (player.fallDistance > 0 && boots.is(feet)
                && feet.getComponents(boots).stream().anyMatch(s -> s.is(ItemRegister.LANDING_BOOTS.get()))
                && (!ARConfiguration.getCurrentConfig().lowGravityBoots
                    || DimensionManager.getGravityMultiplier(player.level(), player.blockPosition()) < 1f))
            player.resetFallDistance();
    }

    static void updateSpeed(net.minecraft.world.entity.ai.attributes.AttributeInstance speed, long count) {
        var previous = speed.getModifier(SPEED);
        if (count == 0) {
            if (previous != null) speed.removeModifier(SPEED);
        } else if (previous == null || previous.amount() != count * 0.1) {
            speed.addOrUpdateTransientModifier(new AttributeModifier(SPEED, count * 0.1, AttributeModifier.Operation.ADD_VALUE));
        }
    }
}
