package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import passplease.advancedRocketry.tile.station.TileLandingPad;
import net.minecraft.world.Containers;
import net.minecraft.server.level.ServerPlayer;
import passplease.advancedRocketry.GUI.LandingPadMenu;

/**
 * 着陆台方块。
 *
 * <p>1.21.1 中 {@code hasTileEntity} 与 {@code createTileEntity} 已从 {@link net.minecraft.world.level.block.Block}
 * 删除：带方块实体改由实现 {@link EntityBlock} 表达（{@code state.hasBlockEntity()} 即
 * {@code block instanceof EntityBlock}），实际创建则由 {@link EntityBlock#newBlockEntity(BlockPos, BlockState)}
 * 负责，方块实体仍需在本类中构造。{@code BlockEntityType} 的注册另行提供存档 id 与 ticker。
 *
 * <p>旧版通过 {@code player.openGui} 打开模块化界面，1.21.1 已无该入口，改为向方块实体索取
 * {@link MenuProvider}（{@link BaseEntityBlock#getMenuProvider} 会在方块实体实现该接口时自动返回它）。
 */
public class BlockLandingPad extends BaseEntityBlock {

	public static final MapCodec<BlockLandingPad> CODEC = simpleCodec(BlockLandingPad::new);

	public BlockLandingPad(Properties properties) {
		super(properties);
	}

	@Override
	public MapCodec<? extends BlockLandingPad> codec() {
		return CODEC;
	}

	/**
	 * 1.21.1 中 {@code createTileEntity} 的接替者，方块实体的实际创建点。
	 */
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TileLandingPad(pos, state);
	}

	/**
	 * {@link BaseEntityBlock} 默认不渲染模型，这里恢复成普通方块模型。
	 */
	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	/**
	 * 放置后向空间站登记该着陆点。方块实体需要提供
	 * {@code registerTileWithStation(Level, BlockPos)}。
	 */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if(level.getBlockEntity(pos) instanceof TileLandingPad tile) {
			tile.registerTileWithStation(level, pos);
		}
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if(level.isClientSide) {
			return InteractionResult.SUCCESS;
		}

		MenuProvider menuProvider = getMenuProvider(state, level, pos);
		if(menuProvider == null) {
			return InteractionResult.PASS;
		}

		if (!(player instanceof ServerPlayer serverPlayer)
				|| !(level.getBlockEntity(pos) instanceof TileLandingPad tile)) return InteractionResult.PASS;
		serverPlayer.openMenu(menuProvider, buffer -> {
			buffer.writeBlockPos(pos);
			buffer.writeUtf(tile.getPadName(), LandingPadMenu.MAX_NAME_LENGTH);
		});
		return InteractionResult.CONSUME;
	}

	/**
	 * 拆除时向空间站注销该着陆点。方块实体需要提供
	 * {@code unregisterTileWithStation(Level, BlockPos)}。
	 */
	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if(!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TileLandingPad tile) {
			tile.unregisterTileWithStation(level, pos);
            if (level instanceof net.minecraft.server.level.ServerLevel server) tile.disconnectPorts(server);
			if (!level.isClientSide) {
				Containers.dropContents(level, pos, tile);
				level.updateNeighbourForOutputSignal(pos, this);
			}
		}
        passplease.advancedRocketry.multiblock.MultiblockBindings.memberRemoved(level, pos, state, newState);
		super.onRemove(state, level, pos, newState, movedByPiston);
	}
}
