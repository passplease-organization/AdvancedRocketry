package passplease.advancedRocketry.Mixin;

import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.dimension.CelestialLifecycle;

@Mixin(MinecraftServer.class)
public abstract class CelestialShutdownMixin {
    // 世界和资源包已关闭，仍持有本存档的会话锁。异常退出没有正常停服授权。
    @Inject(method = "stopServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess;close()V"))
    private void advancedrocketry$commit(CallbackInfo ci) {
        CelestialLifecycle.closed((MinecraftServer) (Object) this);
    }
}
