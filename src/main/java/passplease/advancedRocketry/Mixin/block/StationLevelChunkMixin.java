package passplease.advancedRocketry.Mixin.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.dimension.StationBoundary;

@Mixin(LevelChunk.class)
public abstract class StationLevelChunkMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$stationBoundary(BlockPos pos, BlockState state, boolean moving,
            CallbackInfoReturnable<BlockState> result) {
        if (!state.isAir() && StationBoundary.blocked(((LevelChunk)(Object)this).getLevel(), pos))
            result.setReturnValue(null);
    }
}
