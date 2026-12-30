package passplease.advancedRocketry.GUI;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;

public final class RocketBuilderMenu extends AbstractContainerMenu {
    private static final int COUNT = 12;
    private final TileRocketBuilder builder;
    private final ContainerData data;

    public RocketBuilderMenu(int id, Inventory inventory) { this(id, inventory, null); }

    public RocketBuilderMenu(int id, Inventory inventory, TileRocketBuilder builder) {
        super(GUIRegister.ROCKET_BUILDER.get(), id);
        this.builder = builder;
        data = builder == null ? new SimpleContainerData(COUNT) : new ContainerData() {
            public int get(int i) { return builder.display(i); }
            public int getCount() { return COUNT; }
            public void set(int i, int value) {}
        };
        addDataSlots(data);
    }

    int value(int index) { return data.get(index); }
    int number(int index) { return value(index) | value(index + 1) << 15; }
    @Override public boolean stillValid(Player player) {
        return builder == null || player instanceof ServerPlayer server && builder.access(server);
    }
    @Override public boolean clickMenuButton(Player player, int id) {
        return builder != null && player instanceof ServerPlayer server && player.containerMenu == this
                && builder.begin(server, id);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
