package passplease.advancedRocketry.Mixin.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.LavaFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin(LavaFluid.class)
public abstract class LavaIgnitionMixin {
    // 仅让岩浆的原版随机点火尝试选中石头，不改变它在其他来源下的可燃性。
    @Inject(method = "isFlammable(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z",
            at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$stone(LevelReader reader, BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (face == Direction.UP && reader instanceof Level level && level.hasChunkAt(pos)
                && level.getBlockState(pos).is(Combustion.MAGMA_STONES) && !Combustion.canBurn(level, pos.above()))
            cir.setReturnValue(true);
    }
}
