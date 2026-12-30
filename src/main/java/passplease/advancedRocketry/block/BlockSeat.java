package passplease.advancedRocketry.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import passplease.advancedRocketry.entity.EntityDummy;

import java.util.List;

/** 地面座椅；火箭内部座位仍由火箭实体管理乘客。 */
public class BlockSeat extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 2, 16);

    public BlockSeat(Properties properties) {
        super(properties.noOcclusion().noCollission());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        // 保留旧版底面可支撑的规则，不因无碰撞而丢失底面支撑。
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hitResult) {
        if (player.isSpectator() || player.isPassenger()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        for (EntityDummy dummy : seatsAt(level, pos)) {
            if (!dummy.getPassengers().isEmpty()) return InteractionResult.CONSUME;
            dummy.setPos(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5);
            return player.startRiding(dummy) ? InteractionResult.CONSUME : InteractionResult.FAIL;
        }

        EntityDummy dummy = new EntityDummy(level, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5);
        if (!level.addFreshEntity(dummy)) return InteractionResult.FAIL;
        if (!player.startRiding(dummy)) {
            dummy.discard();
            return InteractionResult.FAIL;
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()) {
            seatsAt(level, pos).forEach(EntityDummy::discard);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static List<EntityDummy> seatsAt(Level level, BlockPos pos) {
        return level.getEntitiesOfClass(EntityDummy.class, new AABB(pos),
                dummy -> !dummy.isRemoved() && dummy.blockPosition().equals(pos));
    }
}
