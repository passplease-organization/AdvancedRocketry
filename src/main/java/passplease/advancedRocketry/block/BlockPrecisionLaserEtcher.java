package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import passplease.advancedRocketry.api.multiblock.MultiBlockStructure;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionLaserEtcher;

public class BlockPrecisionLaserEtcher extends BaseBlockEntityHolder implements MultiBlockStructure.Model {
    public static final MapCodec<BlockPrecisionLaserEtcher> CODEC = simpleCodec(BlockPrecisionLaserEtcher::new);

    public BlockPrecisionLaserEtcher(Properties properties) {
        super(properties, () -> BlockRegister.PRECISION_LASER_ETCHER_ENTITY.get());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockLathePart.HIDDEN, false));
    }

    @Override protected MapCodec<BlockPrecisionLaserEtcher> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockLathePart.HIDDEN);
    }
    @Override public RenderShape structureRenderShape(BlockState state) {
        return state.getValue(BlockLathePart.HIDDEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof TilePrecisionLaserEtcher machine) {
            if (MultiBlockController.construct(machine)) {
                player.openMenu(machine);
            } else {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.advancedrocketry.precisionlaseretcher.incomplete"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BlockRegister.PRECISION_LASER_ETCHER_ENTITY.get(),
                (world, pos, current, machine) -> machine.tick((ServerLevel) world));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof TilePrecisionLaserEtcher machine) machine.breakController(server);
        super.onRemove(state, level, pos, replacement, moving);
    }
}
