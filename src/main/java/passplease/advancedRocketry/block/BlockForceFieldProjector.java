package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** 无方块实体；红石只唤醒力场链，后续工作由力场计划 tick 推进。 */
public class BlockForceFieldProjector extends Block {
    public static final int MAX_RANGE = 32;
    public static final int DELAY = 5;
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final IntegerProperty RANGE = IntegerProperty.create("range", 0, MAX_RANGE);

    public BlockForceFieldProjector(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                .setValue(POWERED, false).setValue(RANGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, RANGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        if (!oldState.is(this) || oldState.getValue(FACING) != state.getValue(FACING)) refresh(level, pos, state);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   BlockPos fromPos, boolean moving) {
        refresh(level, pos, state);
    }

    private void refresh(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) return;
        boolean powered = level.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != powered) {
            state = state.setValue(POWERED, powered);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
        int range = state.getValue(RANGE);
        Direction facing = state.getValue(FACING);
        if (range > 0) {
            BlockPos tip = pos.relative(facing, range);
            if (level.hasChunkAt(tip)) level.scheduleTick(tip, BlockRegister.FORCE_FIELD.get(), DELAY);
        } else if (powered) {
            BlockPos first = pos.relative(facing);
            if (level.hasChunkAt(first) && level.getBlockState(first).canBeReplaced()
                    && !level.getBlockState(first).is(BlockRegister.FORCE_FIELD.get())) {
                if (level.setBlock(first, BlockRegister.FORCE_FIELD.get().defaultBlockState()
                        .setValue(BlockForceField.FACING, facing).setValue(BlockForceField.DISTANCE, 1), Block.UPDATE_ALL)) {
                    // 邻居通知可能改变输入：只更新进度，绝不写回过期的 POWERED。
                    BlockState current = level.getBlockState(pos);
                    if (current.is(this)) level.setBlock(pos, current.setValue(RANGE, 1), Block.UPDATE_CLIENTS);
                    level.scheduleTick(first, BlockRegister.FORCE_FIELD.get(), DELAY);
                }
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && (!replacement.is(this)
                || replacement.getValue(FACING) != state.getValue(FACING))) {
            BlockPos tip = pos.relative(state.getValue(FACING), state.getValue(RANGE));
            if (state.getValue(RANGE) > 0 && level.hasChunkAt(tip))
                level.scheduleTick(tip, BlockRegister.FORCE_FIELD.get(), DELAY);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(RANGE, 0);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }
}
