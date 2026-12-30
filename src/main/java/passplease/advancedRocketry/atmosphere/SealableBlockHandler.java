package passplease.advancedRocketry.atmosphere;

import passplease.advancedRocketry.api.ARConfiguration;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import passplease.advancedRocketry.block.BlockRegister;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.atmosphere.ISealableBlock;
import passplease.advancedRocketry.api.Constants;

/** 新大气系统的整格密封判断；不依赖旧 Material 或旧门方块。 */
public final class SealableBlockHandler {
    public static final TagKey<Block> SEALABLE = tag("sealable");
    public static final TagKey<Block> UNSEALABLE = tag("unsealable");

    private SealableBlockHandler() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere/" + path));
    }

    public enum SealResult {
        SEALED, UNSEALABLE, INCOMPLETE_SHAPE, FLUID, OTHER, UNAVAILABLE
    }

    public static boolean isBlockSealed(Level level, BlockPos pos) {
        return checkSeal(level, pos) == SealResult.SEALED;
    }

    /** 与大气遍历共用判断顺序，未加载的位置不读取方块。 */
    public static SealResult checkSeal(Level level, BlockPos pos) {
        // 边界判断必须先于读取，避免密封检查引起区块加载。
        if (!available(level, pos)) return SealResult.UNAVAILABLE;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        AtmosphereTraversal.observeBlock(new AtmospherePosition(level, pos), state);
        // 存档覆盖优先于密封管、标签、方块接口和默认形状。
        var rules = SealRules.get(level);
        if (rules != null) {
            var rule = rules.rule(BuiltInRegistries.BLOCK.getKey(block));
            if (rule == SealRules.Rule.ALLOW) return SealResult.SEALED;
            if (rule == SealRules.Rule.DENY) return SealResult.UNSEALABLE;
        }
        var config = ARConfiguration.getCurrentConfig();
        if (config.unsealableBlocks.contains(block)) return SealResult.UNSEALABLE;
        if (config.sealableBlocks.contains(block)) return SealResult.SEALED;
        if (isPipeSealed(level, pos)) return SealResult.SEALED;
        if (state.is(SEALABLE)) return SealResult.SEALED;
        if (state.is(UNSEALABLE)) return SealResult.UNSEALABLE;
        // 行为接口负责动态规则；显式覆盖和数据包标签仍可覆盖方块默认行为。
        if (block instanceof ISealableBlock sealable) {
            return sealable.isBlockSealed(new AtmospherePosition(level, pos))
                    ? SealResult.SEALED : SealResult.OTHER;
        }
        if (state.isAir()) return SealResult.OTHER;
        if (Block.isShapeFullBlock(state.getCollisionShape(level, pos))) return SealResult.SEALED;
        // 含水方块仍按自身碰撞形状报告，只有流体本身才提示流体泄漏。
        var fluid = state.getFluidState();
        if (!fluid.isEmpty() && fluid.createLegacyBlock().is(block)) return SealResult.FLUID;
        return SealResult.INCOMPLETE_SHAPE;
    }

    /** 中心内容不限；任意平面的两对相反方向都是密封管即可。 */
    public static boolean isPipeSealed(Level level, BlockPos center) {
        if (!available(level, center)) return false;
        boolean x = pipeAt(level, center.east()) && pipeAt(level, center.west());
        boolean y = pipeAt(level, center.above()) && pipeAt(level, center.below());
        if (x && y) return true;
        boolean z = pipeAt(level, center.north()) && pipeAt(level, center.south());
        return z && (x || y);
    }

    /** 某一框边变化时，仅检查另外三边；拆除后也能识别受影响中心。 */
    static boolean pipeSealFrameAffected(Level level, BlockPos center, Direction changedSide) {
        if (!available(level, center) || !pipeAt(level, center.relative(changedSide.getOpposite()))) return false;
        for (Direction axis : List.of(Direction.UP, Direction.EAST, Direction.NORTH)) {
            if (axis.getAxis() != changedSide.getAxis()
                    && pipeAt(level, center.relative(axis)) && pipeAt(level, center.relative(axis.getOpposite()))) return true;
        }
        return false;
    }

    private static boolean available(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos) && level.hasChunkAt(pos);
    }

    private static boolean pipeAt(Level level, BlockPos pos) {
        return available(level, pos) && level.getBlockState(pos).is(BlockRegister.PIPE_SEAL.get());
    }

    public static boolean isBlockSealed(AtmospherePosition position) {
        return isBlockSealed(position.level(), position.pos());
    }
}
