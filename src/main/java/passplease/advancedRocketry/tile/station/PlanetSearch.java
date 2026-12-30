package passplease.advancedRocketry.tile.station;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.rocket.StarChart;
import passplease.advancedRocketry.stations.SpaceStation;
import static passplease.advancedRocketry.tile.Facility.text;

final class PlanetSearch {
    private static final Research[] TYPES = {Research.DISTANCE, Research.MASS, Research.COMPOSITION};
    private static final int TIME = 1000, COST = 100, CAPACITY = 10000;
    private final int[] points = new int[3];
    private int remaining;

    int transfer(Research type, int limit, boolean load) {
        if (limit <= 0) return 0;
        for (int i = 0; i < TYPES.length; i++) {
            if (TYPES[i] != type) continue;
            int available = load ? CAPACITY - points[i] : Math.max(0, points[i] - (running() ? COST : 0));
            int moved = Math.min(limit, available);
            points[i] += load ? moved : -moved;
            return moved;
        }
        return 0;
    }

    boolean accepts(int slot, ItemStack stack) {
        if (slot < 5) return true;
        if (slot == 8) return stack.is(ItemRegister.PLANET_CHIP.get());
        return stack.is(ItemRegister.DATA_UNIT.get()) && ItemRegister.DATA_UNIT.get().getDataType(stack)
                .map(TYPES[slot - 5].getId()::equals).orElse(true);
    }
    boolean press(int button, ItemStackHandler items, SpaceStation station, ServerLevel world) {
        var chip = items.getStackInSlot(8);
        if (button == 4 || button == 5) {
            var unit = ItemRegister.DATA_UNIT.get();
            for (int i = 0; i < 3; i++) {
                var stack = items.getStackInSlot(5 + i);
                if (!stack.is(unit)) continue;
                if (button == 4) points[i] += unit.removeData(stack, CAPACITY - points[i], TYPES[i]);
                else points[i] -= unit.addData(stack, Math.max(0, points[i] - (remaining > 0 ? COST : 0)), TYPES[i]);
            }
            return true;
        }
        if (remaining != 0 || !chip.is(ItemRegister.PLANET_CHIP.get())) return false;
        var data = chip.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (button == 6 && !data.contains(FlightPlan.KEY)) {
            if (!ARConfiguration.getCurrentConfig().planetsMustBeDiscovered) return false;
            for (int amount : points) if (amount < COST) return false;
            remaining = TIME;
            return true;
        }
        if (button == 7) return FlightPlan.read(data.getCompound(FlightPlan.KEY)).filter(plan -> plan.station() == 0)
                .flatMap(plan -> DimensionManager.get(world).getPlanet(plan.target())).map(station::discoverPlanet).orElse(false);
        return false;
    }

    boolean tick(ServerLevel world, SpaceStation station, ItemStackHandler items, List<ItemStack> artifacts) {
        if (remaining == 0 || station == null || station.isWarping()
                || !ARConfiguration.getCurrentConfig().planetsMustBeDiscovered) return false;
        var chip = items.getStackInSlot(8);
        if (!chip.is(ItemRegister.PLANET_CHIP.get()) || chip.getOrDefault(DataComponents.CUSTOM_DATA,
                CustomData.EMPTY).copyTag().contains(FlightPlan.KEY)) return false;
        if (--remaining > 0) return true;
        for (int i = 0; i < 3; i++) points[i] -= COST;
        if (world.random.nextInt(Math.max(1, ARConfiguration.getCurrentConfig().planetDiscoveryChance)) != 0) return true;
        var special = new ArrayList<Planet>();
        var normal = new ArrayList<Planet>();
        for (var planet : DimensionManager.get(world).getPlanets()) {
            if (station.isPlanetKnown(planet) || planet == station.getOrbitingBody()) continue;
            if (planet.getRequiredArtifacts().isEmpty()) normal.add(planet);
            else if (planet.getRequiredArtifacts().stream().allMatch(required -> artifacts.stream().anyMatch(
                    stack -> stack.getCount() >= required.getCount() && ItemStack.isSameItemSameComponents(stack, required))))
                special.add(planet);
        }
        var choices = special.isEmpty() ? normal : special;
        if (!choices.isEmpty()) {
            var planet = choices.get(world.random.nextInt(choices.size()));
            if (station.discoverPlanet(planet)) StarChart.write(chip, planet, 0, 0);
        }
        return true;
    }

    boolean running() { return remaining > 0; }
    Component status() { return text("search", points[0], points[1], points[2], remaining); }
    void save(CompoundTag tag) {
        // IntArrayTag 持有传入数组，后续导出或重载不能改写已保存的点数。
        tag.putIntArray("research", points.clone());
        tag.putInt("search", remaining);
    }
    void load(CompoundTag tag) {
        var values = tag.getIntArray("research");
        if (values.length == 3) for (int i = 0; i < 3; i++) points[i] = Math.clamp(values[i], 0, CAPACITY);
        remaining = Math.clamp(tag.getInt("search"), 0, TIME);
        for (int amount : points) if (amount < COST) remaining = 0;
    }
}
