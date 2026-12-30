package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class BlockLinkedHorizontalTexture extends BlockPadMember {
    public static final IntegerProperty CONNECTIONS = IntegerProperty.create("connections", 0, 15);

    public BlockLinkedHorizontalTexture(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CONNECTIONS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CONNECTIONS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int mask = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (context.getLevel().getBlockState(context.getClickedPos().relative(direction)).getBlock() == this) {
                mask |= connectionBit(direction);
            }
        }
        return defaultBlockState().setValue(CONNECTIONS, mask);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        int bit = connectionBit(direction);
        if (bit == 0) {
            return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        }
        int mask = state.getValue(CONNECTIONS);
        // 只更新发生变化的方向，保留其余三个方向。
        mask = neighborState.getBlock() == this ? mask | bit : mask & ~bit;
        return state.setValue(CONNECTIONS, mask);
    }

    public static boolean isEastConnected(BlockState state) {
        return (state.getValue(CONNECTIONS) & connectionBit(Direction.EAST)) != 0;
    }

    public static boolean isNorthConnected(BlockState state) {
        return (state.getValue(CONNECTIONS) & connectionBit(Direction.NORTH)) != 0;
    }

    public static boolean isWestConnected(BlockState state) {
        return (state.getValue(CONNECTIONS) & connectionBit(Direction.WEST)) != 0;
    }

    public static boolean isSouthConnected(BlockState state) {
        return (state.getValue(CONNECTIONS) & connectionBit(Direction.SOUTH)) != 0;
    }

    private static int connectionBit(Direction direction) {
        return switch (direction) {
            case EAST -> 1;
            case NORTH -> 2;
            case WEST -> 4;
            case SOUTH -> 8;
            default -> 0;
        };
    }
}