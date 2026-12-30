package passplease.advancedRocketry.atmosphere;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;

public final class Combustion {
    private Combustion() {}
    public static final TagKey<Block> MAGMA_STONES = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere/magma_stones"));

    public static boolean canBurn(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel) || !AtmosphereHandler.isLevelSupported(level)) return true;
        return AtmosphereHandler.getEffectiveAtmosphere(new AtmospherePosition(level, pos))
                .map(Combustion::canBurn).orElse(true);
    }

    private static boolean canBurn(IAtmosphere.IAtmosphereHolder air) {
        return !(air instanceof AtmosphereType.Holder holder) || holder.allowsCombustion();
    }

    public static boolean suppressFire(Entity entity) {
        return !entity.fireImmune() && (entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof Projectile)
                && !canBurn(entity.level(), entity.blockPosition());
    }

    public static boolean isTorch(BlockState state) {
        return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH);
    }

    public static boolean usesFlame(BlockState state) {
        return state.is(Blocks.CAMPFIRE) || state.is(net.minecraft.tags.BlockTags.CANDLES)
                || state.is(net.minecraft.tags.BlockTags.CANDLE_CAKES);
    }

    public static void review(AtmospherePosition point, BlockState state, IAtmosphere.IAtmosphereHolder air) {
        if (canBurn(air) || !(point.level() instanceof ServerLevel level)) return;
        var pos = point.pos();
        if (isTorch(state)) {
            var target = state.is(Blocks.TORCH) ? BlockRegister.UNLIT_TORCH : BlockRegister.UNLIT_WALL_TORCH;
            level.setBlockAndUpdate(pos, target.get().withPropertiesOf(state));
        } else if (state.is(Blocks.LANTERN)) {
            level.setBlockAndUpdate(pos, BlockRegister.UNLIT_LANTERN.get().withPropertiesOf(state));
        } else if (state.is(Blocks.FIRE)) {
            level.removeBlock(pos, false);
        } else if (AbstractCandleBlock.isLit(state)) {
            AbstractCandleBlock.extinguish(null, state, level, pos);
        } else if ((state.is(Blocks.CAMPFIRE) || state.is(Blocks.JACK_O_LANTERN))
                && state.getValue(BlockStateProperties.LIT)) {
            if (state.is(Blocks.CAMPFIRE)) CampfireBlock.dowse(null, level, pos, state);
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
        }
    }

    public static boolean heatStone(Level level, BlockPos stone, BlockPos air) {
        if (level.isClientSide || !level.hasChunkAt(stone) || !level.getBlockState(stone).is(MAGMA_STONES)
                || canBurn(level, air)) return false;
        return level.setBlockAndUpdate(stone, Blocks.MAGMA_BLOCK.defaultBlockState());
    }

    static void onTool(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() == net.neoforged.neoforge.common.ItemAbilities.FIRESTARTER_LIGHT
                && event.getLevel() instanceof ServerLevel level && usesFlame(event.getState())
                && !canBurn(level, event.getPos())) event.setCanceled(true);
    }

    static void onFluidFire(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getNewState().is(Blocks.FIRE)
                && !canBurn(level, event.getPos())) {
            event.setCanceled(true);
            if (level.getFluidState(event.getLiquidPos()).is(net.minecraft.tags.FluidTags.LAVA))
                heatStone(level, event.getPos().below(), event.getPos());
        }
    }

    /** 行星天气限制独立于生存用的氧气开关，也适用于纯效果闪电。 */
    public static boolean allowsLightning(ServerLevel level) {
        if (level.dimension().equals(DimensionManager.SPACE_STATION)) return false;
        var planet = DimensionManager.surfacePlanet(level);
        return planet == null || planet.allowsLightning();
    }

    static void onLightning(EntityJoinLevelEvent event) {
        if (event.getEntity().getType() == EntityType.LIGHTNING_BOLT
                && event.getLevel() instanceof ServerLevel level && !allowsLightning(level))
            event.setCanceled(true);
    }
}
