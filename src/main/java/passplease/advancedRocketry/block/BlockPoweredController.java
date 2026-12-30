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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public class BlockPoweredController extends BaseBlockEntityHolder {
    private static final MapCodec<BlockPoweredController> CODEC =
            com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(instance -> instance.group(
                    propertiesCodec(),
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.byNameCodec()
                            .fieldOf("block_entity_type").forGetter(BlockPoweredController::getBlockEntityType)
            ).apply(instance, (properties, type) -> new BlockPoweredController(properties, () -> type)));

    public BlockPoweredController(Properties properties, java.util.function.Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<BlockPoweredController> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }


    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof PoweredController machine) {
            if (MultiBlockController.construct(machine)) {
                player.openMenu(machine);
            } else {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(machine.incompleteMessage()), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != getBlockEntityType()) return null;
        if (level.isClientSide) return type == BlockRegister.OBSERVATORY_ENTITY.get()
                || type == BlockRegister.SPACE_LASER_ENTITY.get()
                || type == BlockRegister.GRAVITY_MACHINE_ENTITY.get()
                || type == BlockRegister.BEACON_ENTITY.get() || type == BlockRegister.TERRAFORMER_ENTITY.get()
                ? (world, pos, current, entity) -> ((PoweredController) entity).clientTick() : null;
        return (world, pos, current, entity) -> ((PoweredController) entity).tick((ServerLevel) world);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof PoweredController machine) {
            machine.onDeconstruct(server, pos, state);
            var items = machine.getItemHandler();
            if (items != null) {
                for (int i = 0; i < items.getSlots(); i++)
                    net.minecraft.world.Containers.dropItemStack(server, pos.getX(), pos.getY(), pos.getZ(),
                            items.extractItem(i, Integer.MAX_VALUE, false));
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
