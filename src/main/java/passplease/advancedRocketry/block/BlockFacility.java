package passplease.advancedRocketry.block;

import java.util.function.Supplier;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidUtil;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.infrastructure.RocketPort;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;

public final class BlockFacility extends BaseBlockEntityHolder {
    public final Facility.Kind kind;
    private final Supplier<? extends BlockEntityType<?>> type;

    public BlockFacility(Properties properties, Facility.Kind kind, Supplier<? extends BlockEntityType<?>> type) {
        super(properties, type);
        this.kind = kind;
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }
    @Override protected MapCodec<BlockFacility> codec() {
        return simpleCodec(properties -> new BlockFacility(properties, kind, type));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected void openMenu(ServerPlayer player, MenuProvider provider, Level level, BlockPos pos, BlockState state) {
        if (kind == Facility.Kind.CHART) passplease.advancedRocketry.GUI.ChartMenu.open(player, level.getBlockEntity(pos));
        else player.openMenu(provider, buf -> buf.writeEnum(kind));
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (kind == Facility.Kind.GAS_PAD && stack.getCapability(Capabilities.FluidHandler.ITEM) != null
                && level.getBlockEntity(pos) instanceof passplease.advancedRocketry.tile.atmosphere.TileGasChargePad pad) {
            if (!level.isClientSide && !FluidUtil.interactWithFluidHandler(player, hand, pad.tank))
                return ItemInteractionResult.FAIL;
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (kind.liquid() && stack.getCapability(Capabilities.FluidHandler.ITEM) != null
                && level.getBlockEntity(pos) instanceof RocketPort port) {
            if (!level.isClientSide && !FluidUtil.interactWithFluidHandler(player, hand, port.tank))
                return ItemInteractionResult.FAIL;
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != getBlockEntityType() || kind == Facility.Kind.BUILDER || kind == Facility.Kind.GAS_BUILDER || kind == Facility.Kind.BAY) return null;
        return (world, pos, current, tile) -> ((Facility) tile).tick((ServerLevel) world);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof TileRocketBuilder builder) builder.refresh(level);
    }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level,
            BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        if (kind == Facility.Kind.WIRELESS) return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case NORTH -> Block.box(4, 4, 12, 12, 12, 16);
            case SOUTH -> Block.box(4, 4, 0, 12, 12, 4);
            case WEST -> Block.box(12, 4, 4, 16, 12, 12);
            case EAST -> Block.box(0, 4, 4, 4, 12, 12);
            default -> throw new IllegalStateException("Vertical wireless facing");
        };
        return kind == Facility.Kind.HOLO || kind == Facility.Kind.GAS_PAD ? Block.box(0, 0, 0, 16, 8, 16) : super.getShape(state, level, pos, context);
    }
    @Override protected boolean isSignalSource(BlockState state) { return kind.range > 0 && kind != Facility.Kind.MONITOR; }
    @Override protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof Facility f ? f.signal(direction.getOpposite()) : 0;
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Facility f ? f.comparator() : 0;
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof Facility f) {
            if (f instanceof TileRocketBuilder builder) builder.onDeconstruct(server, pos, state);
            if (f instanceof passplease.advancedRocketry.tile.infrastructure.RocketPort port) port.unlink();
            var inventory = f.items();
            for (int i = 0; i < inventory.getSlots(); i++)
                Containers.dropItemStack(server, pos.getX(), pos.getY(), pos.getZ(), inventory.extractItem(i, Integer.MAX_VALUE, false));
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
