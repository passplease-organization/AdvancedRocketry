package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import passplease.advancedRocketry.rocket.RocketStats;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;

public final class BlockRocketBuilder extends BaseBlockEntityHolder {
    private static final MapCodec<BlockRocketBuilder> BUILDER_CODEC = simpleCodec(BlockRocketBuilder::new);

    public BlockRocketBuilder(Properties properties) {
        super(properties, () -> BlockRegister.ROCKET_BUILDER_ENTITY.get());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<BlockRocketBuilder> codec() { return BUILDER_CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof TileRocketBuilder builder) builder.refresh(level);
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> WRENCH =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.parse("c:tools/wrench"));

    public static boolean isTool(ItemStack stack) {
        return stack.is(Items.STICK) || stack.is(WRENCH);
    }

    @Override public <T extends net.minecraft.world.level.block.entity.BlockEntity>
    net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, BlockRegister.ROCKET_BUILDER_ENTITY.get(),
                (world, pos, block, builder) -> builder.process((ServerLevel) world));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof TileRocketBuilder builder
                && builder.access(server)) {
            builder.refresh(server.serverLevel());
            server.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, user) ->
                    new passplease.advancedRocketry.GUI.RocketBuilderMenu(id, inventory, builder), getName()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void showScan(Player player, RocketStats stats) {
        String key = "message.advancedrocketry.scan.";
        var size = stats.size();
        if (stats.mass() > 0) {
            player.sendSystemMessage(Component.translatable(key + "summary", size.getX(), size.getZ(), size.getY(),
                    stats.mass(), stats.thrust(), stats.engines().size(), stats.seats().size(),
                    String.format(java.util.Locale.ROOT, "%.5f", stats.acceleration()),
                    String.format(java.util.Locale.ROOT, "%.2f", stats.drillingPower())));
            for (var fuel : RocketStats.Fuel.values()) {
                var supply = stats.supplies().get(fuel);
                if (supply.capacity() == 0 && supply.rate() == 0) continue;
                player.sendSystemMessage(Component.translatable(key + "supply",
                        Component.translatable(key + fuel.name().toLowerCase(java.util.Locale.ROOT)),
                        supply.capacity(), supply.rate(), supply.required()));
            }
        }
        for (var problem : RocketStats.Problem.values()) {
            if (!stats.problems().contains(problem)) continue;
            var message = Component.translatable(key + problem.name().toLowerCase(java.util.Locale.ROOT));
            if (problem == RocketStats.Problem.FORBIDDEN)
                message.append(" " + stats.origin().offset(stats.forbidden().getFirst()).toShortString());
            player.sendSystemMessage(message.withStyle(net.minecraft.ChatFormatting.RED));
        }
    }
}
