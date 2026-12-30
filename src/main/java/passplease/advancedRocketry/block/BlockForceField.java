package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** 投射器生成的技术方块：保留实体碰撞，透明显示且不能被实体破坏。 */
public class BlockForceField extends Block {
    public BlockForceField(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(DISTANCE, 1));
    }

    public static final DirectionProperty FACING = BlockForceFieldProjector.FACING;
    public static final IntegerProperty DISTANCE = IntegerProperty.create("distance", 1, 32);

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DISTANCE);
    }

    private boolean belongs(BlockState state, Direction facing, int distance) {
        return state.is(this) && state.getValue(FACING) == facing && state.getValue(DISTANCE) == distance;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction facing = state.getValue(FACING);
        int distance = state.getValue(DISTANCE);
        BlockPos sourcePos = pos.relative(facing.getOpposite(), distance);
        // 未加载不等于拆除；不强制加载源或前方区块。
        if (!level.hasChunkAt(sourcePos)) {
            level.scheduleTick(pos, this, BlockForceFieldProjector.DELAY);
            return;
        }
        BlockState source = level.getBlockState(sourcePos);
        boolean valid = source.is(BlockRegister.FORCE_FIELD_PROJECTOR.get())
                && source.getValue(BlockForceFieldProjector.FACING) == facing;
        // 每次提交延伸前读实际红石，关闭后排队的 tick 只能撤回，不能继续延伸。
        boolean powered = valid && source.getValue(BlockForceFieldProjector.POWERED)
                && level.hasNeighborSignal(sourcePos);
        BlockPos next = pos.relative(facing);
        if (!level.hasChunkAt(next)) {
            level.scheduleTick(pos, this, BlockForceFieldProjector.DELAY);
            return;
        }
        if (distance < 32 && belongs(level.getBlockState(next), facing, distance + 1)) {
            if (!powered) level.scheduleTick(next, this, BlockForceFieldProjector.DELAY);
            return; // 只有末端工作，避免旧 tick 在链中重复延伸或提前撤回。
        }
        if (!powered) {
            level.removeBlock(pos, false);
            if (valid) level.setBlock(sourcePos, source.setValue(BlockForceFieldProjector.RANGE, distance - 1), Block.UPDATE_CLIENTS);
            if (distance > 1) {
                BlockPos previous = pos.relative(facing.getOpposite());
                if (belongs(level.getBlockState(previous), facing, distance - 1))
                    level.scheduleTick(previous, this, BlockForceFieldProjector.DELAY);
            }
            return;
        }
        if (source.getValue(BlockForceFieldProjector.RANGE) == distance && distance < 32
                && !level.getBlockState(next).is(this) && level.getBlockState(next).canBeReplaced()) {
            if (level.setBlock(next, state.setValue(DISTANCE, distance + 1), Block.UPDATE_ALL)) {
                BlockState current = level.getBlockState(sourcePos);
                if (current.is(BlockRegister.FORCE_FIELD_PROJECTOR.get()) && current.getValue(BlockForceFieldProjector.FACING) == facing)
                    level.setBlock(sourcePos, current.setValue(BlockForceFieldProjector.RANGE, distance + 1), Block.UPDATE_CLIENTS);
                level.scheduleTick(next, this, BlockForceFieldProjector.DELAY);
                return;
            }
        }
        // 末端等待障碍移除、断电或投射器被拆除，内部力场不周期轮询。
        level.scheduleTick(pos, this, BlockForceFieldProjector.DELAY);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override
    public boolean skipRendering(BlockState state, BlockState adjacentState, Direction side) {
        return adjacentState.getBlock() == this || super.skipRendering(state, adjacentState, side);
    }
}
