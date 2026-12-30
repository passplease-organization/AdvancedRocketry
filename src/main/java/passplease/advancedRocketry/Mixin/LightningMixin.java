package passplease.advancedRocketry.Mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin(LightningBolt.class)
public abstract class LightningMixin {
    @Shadow private boolean visualOnly;
    @Shadow private BlockPos getStrikePosition() { throw new AssertionError(); }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LightningBolt;powerLightningRod()V"))
    private void advancedRocketry$strike(CallbackInfo ci) {
        LightningBolt bolt = (LightningBolt)(Object)this;
        if (!visualOnly) Combustion.heatStone(bolt.level(), getStrikePosition(), bolt.blockPosition());
    }
}
