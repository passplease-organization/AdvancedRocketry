package passplease.advancedRocketry.Mixin.block;

import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.api.multiblock.MultiBlockStructure;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class MultiblockRenderShapeMixin {
    @Shadow
    protected abstract BlockState asState();

    @Inject(method = "getRenderShape", at = @At("HEAD"), cancellable = true)
    private void advancedRocketry$resolveMemberRenderShape(CallbackInfoReturnable<RenderShape> callback) {
        BlockState state = asState();
        if (state.getBlock() instanceof MultiBlockStructure.Model model) {
            callback.setReturnValue(model.structureRenderShape(state));
        }
    }
}
