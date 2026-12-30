package passplease.advancedRocketry.Mixin.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import passplease.advancedRocketry.block.BlockRegister;

@Mixin(PistonHeadBlock.class)
public abstract class PistonHeadMixin {

    @ModifyVariable(
            method = "isFittingBase(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)Z",
            at = @At("STORE"),
            ordinal = 0,
            require = 1
    )
    private Block advancedRocketry$acceptPlatePress(Block original, BlockState headState, BlockState baseState) {
        if (original == Blocks.PISTON && baseState.is(BlockRegister.PLATE_PRESS)) {
            return BlockRegister.PLATE_PRESS.get();
        }
        return original;
    }
}
