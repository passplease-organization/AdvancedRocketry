package passplease.advancedRocketry.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.recipe.PlatePressRecipe;
import passplease.advancedRocketry.recipe.RecipeRegister;

import java.util.List;

/** 向下压制的非黏性活塞；按配方类型加工下方方块，活塞头对自定义基座的识别由 PistonHeadMixin 处理。 */
public class BlockSmallPlatePress extends PistonBaseBlock {
    public BlockSmallPlatePress(Properties properties) {
        super(false, properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(EXTENDED, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        // 不调用父类：父类会绕过压制配方条件直接触发普通活塞伸出。
        if (!oldState.is(this) && !level.isClientSide && level.getBlockEntity(pos) == null) {
            checkForMove(level, pos, state);
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide) checkForMove(level, pos, state);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   BlockPos fromPos, boolean isMoving) {
        if (!level.isClientSide) checkForMove(level, pos, state);
    }

    private void checkForMove(Level level, BlockPos pos, BlockState state) {
        if (state.getValue(EXTENDED)) {
            // AT 开放调用，保留原版的回缩及短脉冲事件调度，不复制活塞内部实现。
            super.checkIfExtend(level, pos, state);
        } else if (getNeighborSignal(level, pos, Direction.DOWN) && !getRecipe(level, pos).isEmpty()) {
            // 输入方块在提交伸出事件时才移除，不能在排队阶段提前消耗。
            level.blockEvent(pos, this, TRIGGER_EXTEND, Direction.DOWN.get3DDataValue());
        }
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        if (id != TRIGGER_EXTEND || level.isClientSide) {
            return super.triggerEvent(state, level, pos, id, param);
        }
        // 事件可能已过期，提交前重新核对供电、状态和配方。
        if (!level.getBlockState(pos).is(this) || state.getValue(EXTENDED)
                || !getNeighborSignal(level, pos, Direction.DOWN)) return false;
        ItemStack output = getRecipe(level, pos);
        if (output.isEmpty()) return false;

        BlockPos inputPos = pos.below();
        BlockState inputState = level.getBlockState(inputPos);
        if (!level.setBlock(inputPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS)) return false;
        boolean extended = super.triggerEvent(state, level, pos, id, param);
        if (!extended) {
            // 原版移动检查失败或 NeoForge 活塞事件取消时恢复输入，不提前生成产物。
            if (level.getBlockState(inputPos).isAir()) level.setBlock(inputPos, inputState, Block.UPDATE_ALL);
            return false;
        }
        level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() - 0.5,
                pos.getZ() + 0.5, output.copy()));
        return true;
    }

    /**
     * 用下方方块查小型压板机配方：命中则返回产物堆，未命中返回空。
     * 配方类型由 {@link RecipeRegister#PRESS_RECIPE} 注册，数据由 {@code PlatePressRecipeProvider} 生成。
     * 不沿用旧 metadata 和 LibVulpes IRecipe 列表。
     */
    private ItemStack getRecipe(Level level, BlockPos pos) {
        if (!level.getBlockState(pos.below(2)).is(Blocks.OBSIDIAN)) return ItemStack.EMPTY;
        BlockState inputState = level.getBlockState(pos.below());
        if (inputState.isAir()) return ItemStack.EMPTY;
        ItemStack input = new ItemStack(inputState.getBlock().asItem());
        if (input.isEmpty()) return ItemStack.EMPTY;

        PlatePressRecipe.PlatePressRecipeInput recipeInput = new PlatePressRecipe.PlatePressRecipeInput(input);
        return level.getRecipeManager()
                .getRecipeFor(RecipeRegister.PRESS_RECIPE.get(), recipeInput, level)
                .map(holder -> holder.value().assemble(recipeInput, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("machine.tooltip.smallplatepress")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state;
    }

    @Override
    public BlockState rotate(BlockState state, LevelAccessor world, BlockPos pos, Rotation direction) {
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }
}
