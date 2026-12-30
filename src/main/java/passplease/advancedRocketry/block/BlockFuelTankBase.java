package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import passplease.advancedRocketry.api.IFuelTank;

import java.util.Locale;

public class BlockFuelTankBase extends Block implements IFuelTank {
    public static final EnumProperty<TankStates> TANKSTATES = EnumProperty.create("tankstates", TankStates.class);

    public BlockFuelTankBase(Properties properties) {
        // 非完整立方体模型，不遮挡相邻方块；碰撞仍沿用旧版完整方块。
        super(properties.noOcclusion());
        registerDefaultState(defaultBlockState().setValue(TANKSTATES, TankStates.MIDDLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TANKSTATES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return updateTankState(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction.getAxis() == Direction.Axis.Y) {
            return updateTankState(state, level, pos);
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    private BlockState updateTankState(BlockState state, BlockGetter level, BlockPos pos) {
        boolean above = level.getBlockState(pos.above()).getBlock() == this;
        boolean below = level.getBlockState(pos.below()).getBlock() == this;
        TankStates type = above == below ? TankStates.MIDDLE : above ? TankStates.BOTTOM : TankStates.TOP;
        return state.setValue(TANKSTATES, type);
    }

    @Override
    public int getMaxFill(Level level, BlockPos pos, BlockState blockState) {
        return 1000;
    }

    public enum TankStates implements StringRepresentable {
        TOP,
        BOTTOM,
        MIDDLE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ENGLISH);
        }
    }
}
