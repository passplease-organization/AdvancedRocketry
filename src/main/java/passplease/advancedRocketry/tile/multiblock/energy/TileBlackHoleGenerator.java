package passplease.advancedRocketry.tile.multiblock.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.stations.SpaceStation;

public class TileBlackHoleGenerator extends InputPowerProducer {
    private long burnUntil;

    @Override protected boolean hideMember(BlockPos pos) {
        return false;
    }

    public TileBlackHoleGenerator(BlockPos pos, BlockState state) {
        super(BlockRegister.BLACK_HOLE_GENERATOR_ENTITY.get(), pos, state);
    }

    protected boolean isAroundBlackHole(ServerLevel level) {
        return SpaceStation.at(level, worldPosition).map(SpaceStation::isOrbitingBlackHole).orElse(false);
    }

    static int duration(ItemStack stack, ARConfiguration config) {
        for (var entry : config.blackHoleGeneratorBlocks.entrySet()) {
            if (ItemStack.isSameItemSameComponents(stack, entry.getKey())) return entry.getValue();
        }
        return config.defaultItemTimeBlackHole;
    }

    @Override protected int generate(ServerLevel level) {
        if (!isAroundBlackHole(level)) return 0;
        return burn(level.getGameTime(), ARConfiguration.getCurrentConfig());
    }

    int burn(long now, ARConfiguration config) {
        // Switching off prevents a new injection. It does not cancel an existing one.
        if (isEnabled() && burnUntil <= now && !isEnergyFull()) {
            for (int slot = 0; slot < inputs.getSlots(); slot++) {
                var fuel = inputs.extractItem(slot, 1, false);
                if (!fuel.isEmpty()) {
                    burnUntil = now + duration(fuel, config);
                    setChanged();
                    break;
                }
            }
        }
        return burnUntil > now ? Math.max(0, (int) (500f * config.blackHolePowerMultiplier)) : 0;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("burn_until", burnUntil);
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        burnUntil = tag.getLong("burn_until");
    }
}
