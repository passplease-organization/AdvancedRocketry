package passplease.advancedRocketry.Mixin.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin(FireBlock.class)
public abstract class FireSpreadMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$extinguish(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!Combustion.canBurn(level, pos)) {
            level.removeBlock(pos, false);
            ci.cancel();
        }
    }

    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$spread(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) {
        if (!Combustion.canBurn(level, pos)) ci.cancel();
    }
}
