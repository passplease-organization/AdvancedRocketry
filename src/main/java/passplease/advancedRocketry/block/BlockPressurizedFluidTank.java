package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import passplease.advancedRocketry.tile.TileFluidTank;
import java.util.List;

public class BlockPressurizedFluidTank extends BaseBlockEntityHolder {
    public static final MapCodec<BlockPressurizedFluidTank> CODEC = simpleCodec(BlockPressurizedFluidTank::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    public BlockPressurizedFluidTank(Properties properties) { super(properties, () -> BlockRegister.FLUID_TANK_ENTITY.get()); }
    @Override protected MapCodec<BlockPressurizedFluidTank> codec() { return CODEC; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                       Player player, InteractionHand hand, BlockHitResult hit) {
        if (FluidUtil.getFluidHandler(stack).isPresent()) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (level.getBlockEntity(pos) instanceof TileFluidTank tank
                    && FluidUtil.interactWithFluidHandler(player, hand, tank)) return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof TileFluidTank tank) tank.settleColumn();
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 1);
    }
    @Override public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target,
                                                net.minecraft.world.level.LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        if (level.getBlockEntity(pos) instanceof TileFluidTank tank) tank.saveToItem(stack, level.registryAccess());
        return stack;
    }
    @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        FluidTank tank = new FluidTank(TileFluidTank.capacity());
        if (context.registries() != null) tank.readFromNBT(context.registries(),
                stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag().getCompound("tank"));
        tooltip.add(Component.translatable("gui.advancedrocketry.fluid_tank.amount", tank.getFluidAmount(), tank.getCapacity()));
        if (!tank.isEmpty()) tooltip.add(tank.getFluid().getHoverName());
    }
}
