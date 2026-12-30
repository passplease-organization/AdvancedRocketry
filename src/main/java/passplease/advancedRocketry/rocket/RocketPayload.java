package passplease.advancedRocketry.rocket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.stations.StationModule;

/** Only explicitly loaded cargo is deployed. Never search ordinary chests for launchable items. */
public final class RocketPayload {
    private RocketPayload() {}
    public static final String KEY = "advancedrocketry:satellite";

    private static CompoundTag satellite(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
    }

    public static ItemStack assemble(ResourceLocation type, int generation, int capacity, int dataCapacity) {
        var stack = ItemRegister.SATELLITE.get().getDefaultInstance();
        var data = new CompoundTag();
        data.putString("type", type.toString());
        data.putInt("generation", generation);
        data.putInt("capacity", capacity);
        data.putInt("data_capacity", dataCapacity);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, data));
        return stack;
    }

    /** The satellite ID lives in the orbit registry, never in recovered cargo. */
    public static ItemStack recover(ServerLevel level, Planet planet, PoweredSatellite satellite) {
        if (planet.getSatellite(satellite.getId()) != satellite || satellite.isRemoved()) return ItemStack.EMPTY;
        var stack = assemble(satellite.getType(), satellite.getPowerPerTick(),
                satellite.getEnergyCapacity(), satellite.getDataCapacity());
        var state = satellite.serializeNBT(level.registryAccess()).copy();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.getCompound(KEY).put("state", state));
        return planet.removeSatellite(satellite.getId()) == satellite ? stack : ItemStack.EMPTY;
    }

    public static boolean valid(ItemStack stack) {
        if (stack.getCount() != 1) return false;
        if (!stack.is(ItemRegister.SATELLITE.get()))
            return StationModule.read(stack, DimensionManager.SPACE_STATION).isPresent();
        var data = satellite(stack);
        return data.contains("type", Tag.TAG_STRING) && ResourceLocation.tryParse(data.getString("type")) != null
                && nonnegative(data, "generation") && nonnegative(data, "capacity") && nonnegative(data, "data_capacity");
    }

    private static boolean nonnegative(CompoundTag data, String key) {
        return data.contains(key, Tag.TAG_INT) && data.getInt(key) >= 0;
    }

    /** Returns the assigned ID only after the owning manager accepts the payload. */
    public static long deploy(ServerLevel level, Planet planet, ItemStack stack) {
        return deploy(level, planet, stack, null);
    }

    public static long deploy(ServerLevel level, Planet planet, ItemStack stack, java.util.UUID operator) {
        if (!valid(stack)) return -1;
        var manager = DimensionManager.get(level);
        if (stack.is(ItemRegister.SATELLITE.get())) {
            var data = satellite(stack);
            var type = ResourceLocation.parse(data.getString("type"));
            PoweredSatellite powered;
            try {
                if (!(manager.createSatellite(type) instanceof PoweredSatellite satellite)) return -1;
                powered = satellite;
            } catch (IllegalArgumentException unknownType) {
                return -1;
            }
            if (data.contains("state", Tag.TAG_COMPOUND)) {
                powered.deserializeNBT(level.registryAccess(), data.getCompound("state"));
            } else {
                powered.configure(data.getInt("generation"), data.getInt("capacity"), data.getInt("data_capacity"));
                powered.launchedBy(operator);
            }
            planet.addSatellite(powered);
            return powered.getId();
        }
        var space = level.getServer().getLevel(DimensionManager.SPACE_STATION);
        if (space == null) return -1;
        return manager.getStationManager().create(space, planet, stack).map(s -> (long)s.getId()).orElse(-1L);
    }
}
