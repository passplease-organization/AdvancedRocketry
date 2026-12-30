package passplease.advancedRocketry.GUI;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.satellite.orbit.PoweredSatellite;
import passplease.advancedRocketry.tile.multiblock.*;
import passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder;
import passplease.advancedRocketry.util.AsteroidDefinition;

public final class ResearchMenu extends AbstractContainerMenu {
    private final ResearchMachine machine;
    private final SimpleContainerData data = new SimpleContainerData(16);
    private List<Long> satellites = List.of();
    private List<ResourceLocation> results = List.of();
    private int index;
    private long searchSeed = -1;
    private int searchRange;
    final int size;

    public ResearchMenu(int id, Inventory inventory, ResearchMachine machine) {
        this(id, inventory, machine instanceof TileSatelliteBuilder ? GUIRegister.SATELLITE_BUILDER.get()
                : machine instanceof TileObservatory ? GUIRegister.OBSERVATORY.get() : GUIRegister.PLANET_ANALYSER.get(), machine);
    }

    ResearchMenu(int id, Inventory inventory, MenuType<?> type, ResearchMachine machine) {
        super(type, id);
        this.machine = machine;
        size = type == GUIRegister.SATELLITE_BUILDER.get() ? 9 : type == GUIRegister.OBSERVATORY.get() ? 3 : 5;
        var items = machine == null ? new ItemStackHandler(size) : machine.getItemHandler();
        for (int i = 0; i < size; i++) {
            int x = 10 + 19 * i;
            int y = 30;
            if (i == size - 1) x = 180;
            else if (size == 9 && i == 7) x = 148;
            else if (size == 5 && i > 0) x = 43 + 44 * (i - 1);
            else if (size == 3 && i == 1) x = 45;
            addSlot(new SlotItemHandler(items, i, x, y));
        }
        for (int i = 0; i < 36; i++)
            addSlot(new Slot(inventory, (i + 9) % 36, 23 + 18 * (i % 9), i < 27 ? 133 + i / 9 * 18 : 191));
        refresh();
        addDataSlots(data);
    }

    int value(int i) { return data.get(i); }
    long selected() {
        long result = 0;
        for (int i = 0; i < 4; i++) result |= (long)(value(12 + i) & 65535) << (16 * i);
        return result;
    }

    private void refresh() {
        if (machine == null) return;
        var energy = machine.getEnergyHandler().getEnergyStored();
        data.set(0, energy & 32767);
        data.set(1, energy >>> 15);
        data.set(2, machine.progress());
        data.set(3, machine.isEnabled() ? 1 : 0);
        long choice = -1;
        if (machine instanceof TileObservatory scope) {
            if (searchSeed != scope.seed() || searchRange != scope.range()) {
                searchSeed = scope.seed();
                searchRange = scope.range();
                results = AsteroidDefinition.search(scope.getLevel(), searchSeed, searchRange);
                index = 0;
            }
            for (int i = 0; i < 3; i++) data.set(4 + i, scope.points(i));
            data.set(7, searchRange);
            data.set(8, scope.isActive() ? 1 : 0);
            data.set(9, results.size());
            choice = searchSeed;
        } else if (machine instanceof TileAstrobodyDataProcessor processor) {
            for (int i = 0; i < 3; i++) data.set(4 + i, processor.ticks(i));
            data.set(7, processor.channels());
        } else {
            data.set(9, satellites.size());
            if (!satellites.isEmpty()) choice = satellites.get(index);
        }
        data.set(10, index);
        for (int i = 0; i < 4; i++) data.set(12 + i, (short)(choice >>> (16 * i)));
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (machine == null || player.containerMenu != this || !stillValid(player)) return false;
        if (button == 0 && !(machine instanceof TileSatelliteBuilder)) machine.toggleEnabled();
        else if (button == 1 || button == 2) {
            if (value(9) <= 0) return false;
            index = Math.floorMod(index + (button == 1 ? -1 : 1), value(9));
        } else if (machine instanceof TileSatelliteBuilder builder) {
            if (button == 3) return builder.start(player, -1);
            if (button == 4 && !satellites.isEmpty()) return builder.start(player, satellites.get(index));
            if (button != 5) return false;
            satellites = DimensionManager.get(player).getPlanets().stream()
                    .flatMap(p -> p.getAllSatellites().stream())
                    .filter(s -> s instanceof PoweredSatellite sat && sat.belongsTo(player.getUUID()))
                    .map(s -> s.getId()).sorted().toList();
            index = 0;
            data.set(11, 1);
        } else if (machine instanceof TileObservatory scope) {
            if (button == 3) return scope.refresh();
            if (button == 4 && !results.isEmpty()) return scope.write(searchSeed, index, results.get(index));
            return scope.transfer(button - 6);
        } else if (machine instanceof TileAstrobodyDataProcessor processor && button >= 6 && button <= 8)
            processor.toggle(button - 6);
        else return false;
        refresh();
        return true;
    }

    @Override public boolean stillValid(Player player) { return machine == null || machine.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        var stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        var original = stack.copy();
        if (!(index < size ? moveItemStackTo(stack, size, slots.size(), true)
                : moveItemStackTo(stack, 0, size - 1, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
