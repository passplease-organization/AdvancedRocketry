package passplease.advancedRocketry.tile.multiblock.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.orbit.MicrowaveSatellite;
import passplease.advancedRocketry.block.BlockRegister;

public class TileMicrowaveReciever extends InputPowerProducer {
    @Override protected boolean hideMember(BlockPos pos) {
        return true;
    }

    public TileMicrowaveReciever(BlockPos pos, BlockState state) {
        super(BlockRegister.MICROWAVE_RECEIVER_ENTITY.get(), pos, state);
    }

    protected interface Source {
        double insolation();
        int transmitFromChip(ItemStack chip);
    }

    protected Source source(ServerLevel level) {
        var planet = DimensionManager.getEffectivePlanet(level, worldPosition).orElse(null);
        if (planet == null) return null;
        return new Source() {
            @Override public double insolation() {
                return planet.getPeakInsolationMultiplierWithoutAtmosphere();
            }
            @Override public int transmitFromChip(ItemStack chip) {
                return ItemRegister.satelliteOn(planet, chip) instanceof MicrowaveSatellite satellite
                        ? satellite.transmitEnergy(planet, false) : 0;
            }
        };
    }

    @Override protected int generate(ServerLevel level) {
        if (getPowerMadeLastTick() > 0 && level.getGameTime() % 100 == 0) irradiate(level);
        if (!isEnabled()) return 0;
        return receive(source(level));
    }

    int receive(Source source) {
        if (source == null) return 0;
        long total = 0;
        for (int i = 0; i < inputs.getSlots(); i++) {
            var stack = inputs.getStackInSlot(i);
            if (!stack.isEmpty()) total += Math.max(0, source.transmitFromChip(stack));
        }
        return Math.max(0, (int) (total * 2d * source.insolation()));
    }

    // Preserve the legacy extra obstruction check. Open sky above the top block prevents removal.
    private void irradiate(ServerLevel level) {
        var beam = new AABB(worldPosition.getX() - 2, worldPosition.getY(), worldPosition.getZ() - 2,
                worldPosition.getX() + 3, level.getMaxBuildHeight(), worldPosition.getZ() + 3);
        for (Entity entity : level.getEntitiesOfClass(Entity.class, beam))
            entity.igniteForSeconds(getPowerMadeLastTick() / 10);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                var top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                        worldPosition.offset(x, 0, z)).below();
                if (top.getY() > worldPosition.getY() && !level.isEmptyBlock(top.above())) {
                    level.removeBlock(top, false);
                    level.playSound(null, top, net.minecraft.sounds.SoundEvents.FIRE_AMBIENT,
                            net.minecraft.sounds.SoundSource.BLOCKS, 1f, 3f);
                }
            }
        }
    }
}
