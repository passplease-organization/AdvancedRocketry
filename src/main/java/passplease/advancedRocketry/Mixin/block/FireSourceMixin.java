package passplease.advancedRocketry.Mixin.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin(BaseFireBlock.class)
public abstract class FireSourceMixin {
    @Inject(method = "inPortalDimension", at = @At("HEAD"), cancellable = true)
    private static void advancedRocketry$portal(Level level, CallbackInfoReturnable<Boolean> cir) {
        if (!level.dimension().equals(Level.OVERWORLD)) cir.setReturnValue(false);
    }

    @Inject(method = "canBePlacedAt", at = @At("HEAD"), cancellable = true)
    private static void advancedRocketry$ignite(Level level, BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (!Combustion.canBurn(level, pos) && BaseFireBlock.getState(level, pos).is(Blocks.FIRE))
            cir.setReturnValue(false);
    }
}
