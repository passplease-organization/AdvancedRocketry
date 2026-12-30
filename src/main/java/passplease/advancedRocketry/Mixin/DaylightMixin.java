package passplease.advancedRocketry.Mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin({Zombie.class, AbstractSkeleton.class})
public abstract class DaylightMixin {
    @Unique private int advancedRocketry$sunTicks;
    @Unique private int advancedRocketry$sunCooldown;

    // 原版已通过日照和头盔检查后才会到达点火调用。无氧时以独立计时保留日照伤害。
    @Inject(method = "aiStep", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Zombie;igniteForSeconds(F)V"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/AbstractSkeleton;igniteForSeconds(F)V")
    })
    private void advancedRocketry$exposure(CallbackInfo ci) {
        if (Combustion.suppressFire((Mob)(Object)this)) advancedRocketry$sunTicks = 160;
    }

    @Inject(method = "aiStep", at = @At("HEAD"))
    private void advancedRocketry$sunDamage(CallbackInfo ci) {
        if (advancedRocketry$sunTicks == 0) return;
        Mob mob = (Mob)(Object)this;
        if (!Combustion.suppressFire(mob) || mob.isInWaterRainOrBubble() || mob.isInPowderSnow) {
            advancedRocketry$sunTicks = advancedRocketry$sunCooldown = 0;
            return;
        }
        if (advancedRocketry$sunCooldown == 0 && !mob.isInLava()) {
            mob.hurt(mob.damageSources().onFire(), 1.0F);
            advancedRocketry$sunCooldown = 20;
        }
        if (advancedRocketry$sunCooldown > 0) advancedRocketry$sunCooldown--;
        advancedRocketry$sunTicks--;
    }
}
