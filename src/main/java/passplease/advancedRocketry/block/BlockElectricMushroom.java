package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.sounds.SoundSource;
import passplease.advancedRocketry.atmosphere.Combustion;
import passplease.advancedRocketry.client.VentEffects;
import passplease.advancedRocketry.entity.fx.FxSystemElectricArc;
import passplease.advancedRocketry.world.biome.BiomeRegister;
import passplease.advancedRocketry.api.ARConfiguration;

/** 电蘑菇不自然扩散，也不实现 BonemealableBlock，因此不接受骨粉。 */
public class BlockElectricMushroom extends BushBlock {
    public static final MapCodec<BlockElectricMushroom> CODEC = simpleCodec(BlockElectricMushroom::new);

    public BlockElectricMushroom(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
        return soil.is(BlockTags.MUSHROOM_GROW_BLOCK) || soil.isSolidRender(level, pos);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return false;
        BlockPos below = pos.below();
        var soil = level.getBlockState(below);
        var decision = soil.canSustainPlant(level, below, Direction.UP, state);
        return decision.isDefault() ? mayPlaceOn(soil, level, below) : decision.isTrue();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.isRaining() || !isStormland(level, pos)
                || !ARConfiguration.getCurrentConfig().electricPlantsSpawnLightning
                || !Combustion.allowsLightning(level)) return;
        BlockPos strike = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING,
                pos.offset(random.nextInt(24) - 12, 0, random.nextInt(24) - 12));
        var lightning = EntityType.LIGHTNING_BOLT.create(level);
        if (lightning != null) {
            lightning.moveTo(strike.getX(), strike.getY(), strike.getZ());
            // 旧构造函数 effectOnly=true：保留闪电效果，不造成伤害或点火。
            lightning.setVisualOnly(true);
            level.addFreshEntity(lightning);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.getGameTime() % 100 == 0 && isStormland(level, pos)) {
            playElectricEffects(level, pos);
        }
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (level instanceof Level world && world.isClientSide) playElectricEffects(world, pos);
    }

    public static boolean isStormland(LevelReader level, BlockPos pos) {
        return level.getBiome(pos).is(BiomeRegister.STORMLAND);
    }

    private static void playElectricEffects(Level level, BlockPos pos) {
        FxSystemElectricArc.spawnArc(level, pos.getCenter(), .3, 7);
        level.playLocalSound(pos, VentEffects.ELECTRIC_SHOCK_SMALL.get(), SoundSource.BLOCKS,
                .7f, .975f + level.random.nextFloat() * .05f, false);
    }
}
