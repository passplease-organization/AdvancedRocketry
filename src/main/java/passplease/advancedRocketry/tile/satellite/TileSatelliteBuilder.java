package passplease.advancedRocketry.tile.satellite;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemData;
import passplease.advancedRocketry.rocket.RocketPayload;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.tile.multiblock.ResearchMachine;

import static passplease.advancedRocketry.item.ItemRegister.*;
import static passplease.advancedRocketry.satellite.orbit.BuiltinSatellites.*;

public final class TileSatelliteBuilder extends ResearchMachine {
    public static final int DURATION = 100;
    private boolean building;
    private long binding = -1;
    private java.util.UUID requester;

    public TileSatelliteBuilder(BlockPos pos, BlockState state) {
        super(BlockRegister.SATELLITE_BUILDER_ENTITY.get(), pos, state, 8);
    }

    @Override protected boolean hideMember(BlockPos pos) { return false; }
    @Override protected boolean hideController() { return false; }

    public static ResourceLocation function(ItemStack stack) {
        if (stack.is(OPTICAL_SENSOR.get())) return OPTICAL;
        if (stack.is(COMPOSITION_SENSOR.get())) return COMPOSITION;
        if (stack.is(MASS_DETECTOR.get())) return MASS;
        if (stack.is(MICROWAVE_TRANSMITTER.get())) return SOLAR_ENERGY;
        if (stack.is(ORE_MAPPER.get())) return ORE_SCANNER;
        if (stack.is(BIOME_CHANGER_SATELLITE.get())) return BIOME_CHANGER;
        return null;
    }

    @Override protected boolean accepts(int slot, ItemStack stack) {
        if (slot == 0) return function(stack) != null;
        if (slot == 7) return stack.is(SATELLITE_CHIP.get()) || stack.is(ORE_SCANNER_TOOL.get()) || stack.is(BIOME_CHANGER_REMOTE.get());
        return stack.is(BASIC_SOLAR_PANEL.get()) || stack.is(LARGE_SOLAR_PANEL.get())
                || stack.is(BASIC_BATTERY.get()) || stack.is(ADVANCED_BATTERY.get())
                || stack.is(DATA_UNIT.get()) && DATA_UNIT.get().getDataType(stack).isEmpty();
    }

    private ItemStack assemble() {
        var type = function(items.getStackInSlot(0));
        if (type == null) return ItemStack.EMPTY;
        int power = 0, battery = 0, data = 0;
        for (int i = 1; i <= 6; i++) {
            var stack = items.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            if (!accepts(i, stack)) return ItemStack.EMPTY;
            if (stack.is(BASIC_SOLAR_PANEL.get())) power += 4;
            else if (stack.is(LARGE_SOLAR_PANEL.get())) power += 40;
            else if (stack.is(BASIC_BATTERY.get())) battery += 10000;
            else if (stack.is(ADVANCED_BATTERY.get())) battery += 40000;
            else data += ItemData.CAPACITY;
        }
        if (power == 0 || data > 0 && (type.equals(SOLAR_ENERGY) || type.equals(BIOME_CHANGER)))
            return ItemStack.EMPTY;
        return RocketPayload.assemble(type, power, battery, data);
    }

    private boolean owned(ServerLevel level, long id, java.util.UUID player) {
        return DimensionManager.get(level).getSatellite(id).orElse(null) instanceof PoweredSatellite satellite
                && satellite.belongsTo(player)
                && (!items.getStackInSlot(7).is(BIOME_CHANGER_REMOTE.get()) || satellite instanceof passplease.advancedRocketry.satellite.SatelliteBiomeChanger)
                && (!items.getStackInSlot(7).is(ORE_SCANNER_TOOL.get())
                    || satellite instanceof passplease.advancedRocketry.satellite.orbit.OreMappingSatellite);
    }

    public boolean start(Player player, long id) {
        if (!(level instanceof ServerLevel server) || !stillValid(player) || building || !items.getStackInSlot(output).isEmpty())
            return false;
        if (id == -1 ? assemble().isEmpty() : id < 0 || !accepts(7, items.getStackInSlot(7))
                || !owned(server, id, player.getUUID())) return false;
        binding = id;
        requester = player.getUUID();
        building = true;
        setChanged();
        return true;
    }

    @Override protected void inventoryChanged(int slot) {
        if (building && (binding < 0 ? slot < 7 : slot == 7)) cancel();
    }

    private void cancel() {
        building = false;
        progress = 0;
        setChanged();
    }

    @Override protected boolean runMachine(ServerLevel level) {
        if (!building || !items.getStackInSlot(output).isEmpty()) return false;
        if (!pay(10)) return false;
        setChanged();
        if (++progress < DURATION) return true;
        cancel();
        if (binding >= 0) {
            if (!accepts(7, items.getStackInSlot(7)) || !owned(level, binding, requester)) return false;
            var bound = items.extractItem(7, 1, false);
            bound.set(SATELLITE_ID.get(), binding);
            items.setStackInSlot(output, bound);
        } else {
            var result = assemble();
            if (result.isEmpty()) return false;
            for (int i = 0; i < 7; i++) items.extractItem(i, 1, false);
            items.setStackInSlot(output, result);
        }
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (building) {
            tag.putUUID("requester", requester);
            tag.putLong("binding", binding);
        }
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        building = tag.hasUUID("requester");
        if (building) {
            requester = tag.getUUID("requester");
            binding = tag.getLong("binding");
        }
    }
}
