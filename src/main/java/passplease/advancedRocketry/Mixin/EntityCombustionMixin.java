package passplease.advancedRocketry.Mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin(Entity.class)
public abstract class EntityCombustionMixin {
    @Inject(method = "baseTick", at = @At("HEAD"))
    private void advancedRocketry$extinguish(CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (entity.getRemainingFireTicks() > 0 && Combustion.suppressFire(entity)) entity.clearFire();
    }

    @Inject(method = "setRemainingFireTicks", at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$ignite(int ticks, CallbackInfo ci) {
        Entity entity = (Entity)(Object)this;
        if (ticks > 0 && ticks > entity.getRemainingFireTicks() && Combustion.suppressFire(entity)) {
            if (entity.getRemainingFireTicks() > 0) entity.clearFire();
            ci.cancel();
        }
    }
}
