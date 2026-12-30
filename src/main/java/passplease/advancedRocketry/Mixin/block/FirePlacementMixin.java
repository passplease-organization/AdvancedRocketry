package passplease.advancedRocketry.Mixin.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.atmosphere.Combustion;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;

@Mixin(Level.class)
public abstract class FirePlacementMixin {
    private static final String AR_SET = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z";

    @Inject(method = AR_SET, at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$fire(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
        if (state.is(Blocks.FIRE) && !Combustion.canBurn((Level)(Object)this, pos)) cir.setReturnValue(false);
    }

    @Inject(method = AR_SET, at = @At("RETURN"))
    private void advancedRocketry$light(BlockPos pos, BlockState state, int flags, int depth, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !(state.is(Blocks.LANTERN) || Combustion.isTorch(state)
                || state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)
                && (state.is(Blocks.JACK_O_LANTERN) || Combustion.usesFlame(state)))) return;
        Level level = (Level)(Object)this;
        if (level.isClientSide || !AtmosphereHandler.isLevelSupported(level) || level.getBlockState(pos) != state) return;
        AtmosphereHandler.reviewLight(level, pos, state);
    }
}
