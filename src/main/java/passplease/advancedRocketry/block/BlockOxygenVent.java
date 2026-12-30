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
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/** 氧气通风口；服务器 ticker 驱动新大气后端。 */
public class BlockOxygenVent extends BaseBlockEntityHolder {
    public static final MapCodec<BlockOxygenVent> CODEC = simpleCodec(BlockOxygenVent::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty STATE = BooleanProperty.create("state");

    public BlockOxygenVent(Properties properties) {
        super(properties, () -> BlockRegister.OXYGEN_VENT_ENTITY.get());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, false));
    }

    @Override
    protected MapCodec<? extends BlockOxygenVent> codec() { return CODEC; }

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
    protected void dropInventory(Level level, BlockPos pos, BlockEntity entity) {
        if (entity instanceof TileOxygenVent tile) {
            for (int slot = 0; slot < tile.getItemHandler().getSlots(); slot++) {
                ItemStack stack = tile.getItemHandler().extractItem(slot, Integer.MAX_VALUE, false);
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
            level.updateNeighbourForOutputSignal(pos, this);
        }
    }
    @Override
    protected void openMenu(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.MenuProvider provider,
                            Level level, BlockPos pos, BlockState state) {
        player.openMenu(provider, buffer -> buffer.writeBlockPos(pos));
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return createTickerHelper(type, BlockRegister.OXYGEN_VENT_ENTITY.get(), level.isClientSide
                ? ClientTicker::tick : TileOxygenVent::serverTick);
    }
    private static final class ClientTicker {
        private static void tick(Level level, BlockPos pos, BlockState state, TileOxygenVent vent) {
            passplease.advancedRocketry.client.VentSound.tick(vent);
        }
    }
}
