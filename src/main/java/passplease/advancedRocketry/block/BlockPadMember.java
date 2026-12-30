package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.multiblock.MultiblockBindings;

public class BlockPadMember extends Block {
    public BlockPadMember(Properties properties) { super(properties); }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        MultiblockBindings.memberRemoved(level, pos, state, next);
        super.onRemove(state, level, pos, next, moved);
    }
}
