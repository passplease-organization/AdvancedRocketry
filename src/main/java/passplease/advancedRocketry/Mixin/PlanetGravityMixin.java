package passplease.advancedRocketry.Mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;

/** 在实体读取重力时缩放一次。原版负责水中运动、阻力和每 tick 的实际积分。 */
@Mixin(Entity.class)
public abstract class PlanetGravityMixin {
    @Inject(method = "getGravity", at = @At("RETURN"), cancellable = true)
    private void advancedRocketry$planetGravity(CallbackInfoReturnable<Double> result) {
        double original = result.getReturnValueD();
        if (original == 0) return;
        Entity entity = (Entity) (Object) this;
        var planet = DimensionManager.surfacePlanet(entity.level());
        double adjusted = Planet.gravityFor(planet, entity, original);
        if (adjusted != original) result.setReturnValue(adjusted);
    }
}
