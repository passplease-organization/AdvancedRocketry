package passplease.advancedRocketry.tile.multiblock;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.stations.SpaceStation;

public final class TileWarpCore extends PlanetMachine {
    private static final TagKey<Item> FUEL = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:gems/dilithium"));

    public TileWarpCore(BlockPos pos, BlockState state) {
        super(BlockRegister.WARP_CORE_ENTITY.get(), pos, state, 9);
    }

    @Override protected boolean hideMember(BlockPos pos) { return false; }

    @Override protected boolean accepts(ItemStack stack) { return stack.is(FUEL); }

    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ITEM_INPUT);
    }

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        SpaceStation.at(level, worldPosition).ifPresent(station -> station.registerWarpCore(worldPosition));
    }

    @Override public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
        SpaceStation.at(level, worldPosition).ifPresent(station -> station.unregisterWarpCore(worldPosition));
        super.onDeconstruct(level, pos, state);
    }

    @Override protected boolean runMachine(ServerLevel level) {
        var station = SpaceStation.at(level, worldPosition).orElse(null);
        if (station == null) return false;
        int points = ARConfiguration.getCurrentConfig().fuelPointsPerDilithium;
        if (points <= 0 || station.getMaxFuelAmount() - station.getFuelAmount() < points) return station.getFuelAmount() > 50;
        for (int i = 0; i < inputs.getSlots(); i++) {
            if (accepts(inputs.getStackInSlot(i)) && station.addFuel(points) == points) {
                inputs.extractItem(i, 1, false);
                break;
            }
        }
        return station.getFuelAmount() > 50;
    }
}
