package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import passplease.advancedRocketry.tile.atmosphere.TileCO2Scrubber;

/** 旧 BlockTileComparatorOverride 的洗涤器实例，公共实体行为复用根类。 */
public class BlockCO2Scrubber extends BaseBlockEntityHolder {
    public static final MapCodec<BlockCO2Scrubber> CODEC = simpleCodec(BlockCO2Scrubber::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty STATE = BooleanProperty.create("state");

    public BlockCO2Scrubber(Properties properties) {
        super(properties, () -> BlockRegister.CO2_SCRUBBER_ENTITY.get());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, false));
    }

    @Override
    protected MapCodec<? extends BlockCO2Scrubber> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STATE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TileCO2Scrubber tile ? tile.getComparatorOverride() : 0;
    }

    @Override
    protected void dropInventory(Level level, BlockPos pos, BlockEntity entity) {
        if (entity instanceof TileCO2Scrubber tile) {
            ItemStack stack = tile.getItemHandler().extractItem(0, 1, false);
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            level.updateNeighbourForOutputSignal(pos, this);
        }
    }
    // STATE 的开关仍由氧气通风口驱动；后者迁移时接入，不在此新增计时器。
}
