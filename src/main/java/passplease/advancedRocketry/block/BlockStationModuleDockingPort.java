package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import passplease.advancedRocketry.tile.station.TileDockingPort;

/** 空间站对接端口；公共实体/菜单行为复用 BaseBlockEntityHolder。 */
public class BlockStationModuleDockingPort extends BaseBlockEntityHolder {
    public static final MapCodec<BlockStationModuleDockingPort> CODEC = simpleCodec(BlockStationModuleDockingPort::new);
    public static final DirectionProperty FACING = DirectionalBlock.FACING;

    public BlockStationModuleDockingPort(Properties properties) {
        super(properties, () -> BlockRegister.DOCKING_PORT_ENTITY.get());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    @Override
    protected MapCodec<? extends BlockStationModuleDockingPort> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (context.getPlayer() != null) {
            float pitch = context.getPlayer().getXRot();
            if (Math.abs(pitch) > 60) facing = pitch > 0 ? Direction.UP : Direction.DOWN;
        }
        return defaultBlockState().setValue(FACING, facing);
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
    protected void openMenu(ServerPlayer player, MenuProvider provider, Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof TileDockingPort tile) {
            player.openMenu(provider, buffer -> {
                buffer.writeBlockPos(pos);
                buffer.writeUtf(tile.getMyId(), TileDockingPort.MAX_ID_LENGTH);
                buffer.writeUtf(tile.getTargetId(), TileDockingPort.MAX_ID_LENGTH);
            });
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof TileDockingPort tile) {
            tile.unregisterTileWithStation(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
