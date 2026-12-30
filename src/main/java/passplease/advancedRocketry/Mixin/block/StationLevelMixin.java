package passplease.advancedRocketry.Mixin.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.dimension.StationBoundary;

@Mixin(Level.class)
public abstract class StationLevelMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z", at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$stationBoundary(BlockPos pos, BlockState state, int flags, int depth,
            CallbackInfoReturnable<Boolean> result) {
        if (!state.isAir() && StationBoundary.blocked((Level)(Object)this, pos))
            result.setReturnValue(false);
    }
}
