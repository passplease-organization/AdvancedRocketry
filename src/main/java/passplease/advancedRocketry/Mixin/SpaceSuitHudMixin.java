package passplease.advancedRocketry.Mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import passplease.advancedRocketry.item.ItemRegister;

/** 仅改变客户端护甲图标和布局占位，不修改伤害结算。 */
@Mixin(Gui.class)
public abstract class SpaceSuitHudMixin {
    @Unique
    private static int advancedRocketry$displayArmor(Player player) {
        int points = player.getArmorValue();
        if (player.getItemBySlot(EquipmentSlot.HEAD).is(ItemRegister.SPACE_HELMET.get())) points++;
        if (player.getItemBySlot(EquipmentSlot.CHEST).is(ItemRegister.SPACE_CHESTPLATE.get())) points++;
        if (player.getItemBySlot(EquipmentSlot.LEGS).is(ItemRegister.SPACE_LEGGINGS.get())) points++;
        if (player.getItemBySlot(EquipmentSlot.FEET).is(ItemRegister.SPACE_BOOTS.get())) points++;
        return points;
    }

    @Redirect(method = "renderArmor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getArmorValue()I"))
    private static int advancedRocketry$armorIcons(Player player) {
        return advancedRocketry$displayArmor(player);
    }

    @Redirect(method = "renderArmorLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getArmorValue()I"))
    private int advancedRocketry$armorHeight(Player player) {
        return advancedRocketry$displayArmor(player);
    }
}
