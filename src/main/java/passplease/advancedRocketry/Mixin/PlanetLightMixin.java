package passplease.advancedRocketry.Mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.client.PlanetVisuals;

@Mixin(LightTexture.class)
public abstract class PlanetLightMixin {
    @Unique private float advancedRocketry$skyLight = 1;

    @Inject(method = "updateLightTexture", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyDarken(F)F"))
    private void advancedRocketry$sample(float partial, CallbackInfo ci) {
        advancedRocketry$skyLight = PlanetVisuals.light(Minecraft.getInstance().level, partial);
    }

    // 每个像素第一次采样是天光，第二次是方块光。
    @ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/LightTexture;getBrightness(Lnet/minecraft/world/level/dimension/DimensionType;I)F"))
    private float advancedRocketry$sky(float brightness) {
        return brightness * advancedRocketry$skyLight;
    }
}
