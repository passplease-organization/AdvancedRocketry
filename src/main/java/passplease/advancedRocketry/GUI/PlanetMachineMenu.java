package passplease.advancedRocketry.GUI;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.*;

public final class PlanetMachineMenu extends AbstractContainerMenu {
    private final PlanetMachine controller;
    private final int inputs;
    private final SimpleContainerData data = new SimpleContainerData(9);
    private int index;

    public PlanetMachineMenu(int id, Inventory inv, PlanetMachine machine) {
        this(id, inv, switch (machine) {
            case TileBeacon b -> GUIRegister.BEACON.get();
            case TileBiomeScanner s -> GUIRegister.BIOME_SCANNER.get();
            case TileWarpCore w -> GUIRegister.WARP_CORE.get();
            case TileAtmosphereTerraformer t -> GUIRegister.TERRAFORMER.get();
            default -> throw new IllegalArgumentException("Unknown planet machine");
        }, machine);
    }

    PlanetMachineMenu(int id, Inventory inventory, MenuType<?> type, PlanetMachine machine) {
        super(type, id);
        controller = machine;
        inputs = type == GUIRegister.WARP_CORE.get() ? 9 : type == GUIRegister.TERRAFORMER.get() ? 1 : 0;
        var items = machine == null ? new ItemStackHandler(inputs) : machine.getItemHandler();
        for (int i = 0; i < inputs; i++) addSlot(new SlotItemHandler(items, i, 8 + i * 18, 65));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++)
            addSlot(new Slot(inventory, row * 9 + col + 9, 8 + col * 18, 96 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 154));
        addDataSlots(data);
        refresh();
    }

    int value(int slot) { return data.get(slot); }

    private void refresh() {
        if (controller == null || !(controller.getLevel() instanceof ServerLevel level)) return;
        data.set(0, controller.isEnabled() ? 1 : 0);
        if (controller instanceof TileBiomeScanner scanner) {
            var scan = scanner.scan(level);
            int size = scan.biomes().size();
            index = Math.clamp(index, 0, Math.max(0, size - 1));
            data.set(1, scan.status().ordinal());
            data.set(2, size);
            data.set(3, index);
            data.set(4, size == 0 ? -1 : scan.biomes().get(index));
        } else if (controller instanceof TileWarpCore) {
            data.set(1, SpaceStation.at(level, controller.getBlockPos()).map(SpaceStation::getFuelAmount).orElse(-1));
        } else {
            data.set(1, DimensionManager.getPlanet(level).map(p -> p.getAtmosphereDensity()).orElse(-1));
            if (controller instanceof TileAtmosphereTerraformer t) {
                data.set(2, t.status().ordinal());
                data.set(3, t.decreasing() ? 1 : 0);
                data.set(4, t.percent());
                data.set(5, t.getFluidHandler().getFluidInTank(0).getAmount());
                data.set(6, t.getFluidHandler().getFluidInTank(1).getAmount());
                int energy = t.getEnergyHandler().getEnergyStored();
                data.set(7, energy & 32767);
                data.set(8, energy >>> 15);
            }
        }
    }

    @Override public void broadcastChanges() {
        if (!(controller instanceof TileBiomeScanner) || controller.getLevel().getGameTime() % 20 == 0) refresh();
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (controller == null || !stillValid(player)) return false;
        if (controller instanceof TileBiomeScanner && (button == 2 || button == 3)) index += button == 2 ? -1 : 1;
        else if (button == 0 && (controller instanceof TileBeacon || controller instanceof TileAtmosphereTerraformer))
            controller.toggleEnabled();
        else if (button == 1 && controller instanceof TileAtmosphereTerraformer t) t.reverse();
        else return false;
        refresh();
        return true;
    }

    @Override public boolean stillValid(Player player) { return controller == null || controller.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        boolean moved = inputs > 0
                ? (index < inputs ? moveItemStackTo(stack, inputs, slots.size(), true) : moveItemStackTo(stack, 0, inputs, false))
                : (index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false));
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return original;
    }
}
