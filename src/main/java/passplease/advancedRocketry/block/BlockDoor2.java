package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import passplease.advancedRocketry.api.atmosphere.ISealableBlock;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;

/** 原版铁门行为及旧气密门的方向/墙体密封规则；无方块实体。 */
public class BlockDoor2 extends DoorBlock implements ISealableBlock {
    public static final MapCodec<BlockDoor2> CODEC = simpleCodec(BlockDoor2::new);
    // 相邻门可互相查询。只在一次调用链中保留访问集合，结束后释放。
    private static final ThreadLocal<Set<AtmospherePosition>> CHECKING = ThreadLocal.withInitial(HashSet::new);

    public BlockDoor2(Properties properties) {
        super(BlockSetType.IRON, properties);
    }

    @Override
    public MapCodec<BlockDoor2> codec() { return CODEC; }

    @Override
    public boolean isBlockSealed(AtmospherePosition position) {
        Level level = position.level();
        BlockPos pos = position.pos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) return false;
        BlockPos otherPos = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos.above();
        if (!level.hasChunkAt(otherPos) || level.isOutsideBuildHeight(otherPos)) return false;
        BlockState other = level.getBlockState(otherPos);
        if (!other.is(this) || other.getValue(HALF) == state.getValue(HALF)) return false;
        Set<AtmospherePosition> checking = CHECKING.get();
        if (!checking.add(position)) return true; // 沿用旧版相邻门递归闭环处理。
        try {
            BlockState lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? state : other;
            Direction facing = lower.getValue(FACING);
            if (state.getValue(OPEN)) {
                return sealed(level, pos.relative(facing)) && sealed(level, pos.relative(facing.getOpposite()));
            }
            Direction left = facing.getCounterClockWise();
            Direction right = facing.getClockWise();
            if (sealed(level, pos.relative(left)) && sealed(level, pos.relative(right))) return true;
            // 旧版 issue #89：门装在墙边，检查门后方两侧墙体。
            return sealed(level, pos.relative(left).relative(facing.getOpposite()))
                    && sealed(level, pos.relative(right).relative(facing.getOpposite()));
        } finally {
            checking.remove(position);
            if (checking.isEmpty()) CHECKING.remove();
        }
    }

    private static boolean sealed(Level level, BlockPos pos) {
        return SealableBlockHandler.isBlockSealed(level, pos);
    }

    private void notifyAtmosphere(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) return;
        AtmosphereHandler.onBlockChanged(level, pos);
        AtmosphereHandler.onBlockChanged(level, state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, neighbor, fromPos, moving);
        // 原版已提交 OPEN/POWERED 后再通知，避免对旧状态作密封判断。
        notifyAtmosphere(level, pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this)) notifyAtmosphere(level, pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this)) notifyAtmosphere(level, pos, state);
    }
}
