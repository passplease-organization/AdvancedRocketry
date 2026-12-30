package passplease.advancedRocketry.tile.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;

public final class TileBeacon extends PlanetMachine {
    public TileBeacon(BlockPos pos, BlockState state) {
        super(BlockRegister.BEACON_ENTITY.get(), pos, state, 0);
    }

    private void publish(ServerLevel level, boolean enabled) {
        DimensionManager.getPlanet(level).ifPresent(planet -> {
            if (enabled) planet.addBeaconLocation(worldPosition);
            else planet.removeBeaconLocation(worldPosition);
        });
    }

    @Override public void toggleEnabled() {
        super.toggleEnabled();
        if (level instanceof ServerLevel server && constructed()) publish(server, isEnabled());
    }

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        publish(level, isEnabled());
    }

    @Override public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
        publish(level, false);
        super.onDeconstruct(level, pos, state);
    }

    @Override public void clientTick() {
        if (!isActive() || level == null) return;
        var center = worldPosition.relative(structureFacing().getOpposite());
        level.addParticle(net.minecraft.core.particles.DustParticleOptions.REDSTONE,
                center.getX() + level.random.nextDouble(), center.getY() + 5 - level.random.nextDouble(),
                center.getZ() + level.random.nextDouble(), 0, 0, 0);
    }

    @Override protected boolean runMachine(ServerLevel level) {
        return isEnabled() && DimensionManager.getPlanet(level).isPresent();
    }
}
