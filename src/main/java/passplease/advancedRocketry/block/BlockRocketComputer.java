package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import passplease.advancedRocketry.tile.RocketComputer;

public final class BlockRocketComputer extends BaseBlockEntityHolder {
    private static final MapCodec<BlockRocketComputer> COMPUTER_CODEC = simpleCodec(BlockRocketComputer::new);
    public BlockRocketComputer(Properties properties) {
        super(properties, () -> BlockRegister.GUIDANCE_COMPUTER_ENTITY.get());
    }
    @Override protected MapCodec<BlockRocketComputer> codec() { return COMPUTER_CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected void dropInventory(Level level, BlockPos pos, BlockEntity entity) {
        if (entity instanceof RocketComputer computer) {
            var stack = computer.chip.extractItem(0, 1, false);
            if (!stack.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
    }
}
