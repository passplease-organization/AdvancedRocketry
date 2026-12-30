package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import passplease.advancedRocketry.GUI.AtmosphereDetectorMenu;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereDetector;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.AtmosphereType;

/** 无方块实体的大气检测机；目标预设由 BlockState 保存，红石查询读取当前位置环境。 */
public class BlockRedstoneEmitter extends Block implements IAtmosphereDetector {
    public static final MapCodec<BlockRedstoneEmitter> CODEC = simpleCodec(BlockRedstoneEmitter::new);
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");
    public static final IntegerProperty TARGET = IntegerProperty.create("target", 0, 12);

    public BlockRedstoneEmitter(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false).setValue(TARGET, 0));
    }
    @Override protected MapCodec<? extends BlockRedstoneEmitter> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(POWERED, TARGET); }

    public static boolean matches(BlockState state, IAtmosphere.IAtmosphereHolder atmosphere) {
        if (atmosphere == null) return false;
        var target = AtmosphereType.presets().get(state.getValue(TARGET));
        return atmosphere instanceof AtmosphereType.Holder holder && holder.samePreset(target);
    }

    @Override protected boolean isSignalSource(BlockState state) { return true; }
    @Override protected int getSignal(BlockState state, BlockGetter world, BlockPos pos, Direction side) {
        if (!(world instanceof Level level)) return state.getValue(POWERED) ? 15 : 0;
        return matches(state, AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(level, pos)).orElse(null)) ? 15 : 0;
    }
    @Override protected int getDirectSignal(BlockState state, BlockGetter world, BlockPos pos, Direction side) {
        return getSignal(state, world, pos, side);
    }

    @Override public boolean requiresAtmosphereSubscription() { return true; }

    @Override public void atmosphereChange(AtmospherePosition position, IAtmosphere.IAtmosphereHolder previous,
                                            IAtmosphere.IAtmosphereHolder target) {
        Level level = position.level();
        if (level.isClientSide || !level.hasChunkAt(position.pos())) return;
        BlockState state = level.getBlockState(position.pos());
        if (!state.is(this)) return;
        boolean active = matches(state, target);
        if (state.getValue(POWERED) != active)
            level.setBlock(position.pos(), state.setValue(POWERED, active), Block.UPDATE_ALL);
    }

    /** 仅在区块加载时由原版调度器执行一次，不重新调度、不周期扫描。 */
    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
                                  net.minecraft.util.RandomSource random) {
        var position = new AtmospherePosition(level, pos);
        AtmosphereHandler.registerDetector(new Entry(position, this));
        var atmosphere = AtmosphereHandler.getEffectiveAtmosphere(position).orElse(null);
        atmosphereChange(position, atmosphere, atmosphere);
    }

    public void setTarget(Level level, BlockPos pos, int target) {
        if (level.isClientSide || target < 0 || target >= AtmosphereType.presets().size() || !level.hasChunkAt(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) return;
        BlockState selected = state.setValue(TARGET, target);
        var atmosphere = AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(level, pos)).orElse(null);
        level.setBlock(pos, selected.setValue(POWERED, matches(selected, atmosphere)), Block.UPDATE_ALL);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && !oldState.is(this))
            AtmosphereHandler.registerDetector(new Entry(new AtmospherePosition(level, pos), this));
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide && !next.is(this))
            AtmosphereHandler.unregisterDetector(new Entry(new AtmospherePosition(level, pos), this));
        super.onRemove(state, level, pos, next, moved);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof ServerPlayer serverPlayer)
            serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, viewer) ->
                    new AtmosphereDetectorMenu(id, inventory, pos), getName()), buffer -> buffer.writeBlockPos(pos));
        return InteractionResult.CONSUME;
    }
}
