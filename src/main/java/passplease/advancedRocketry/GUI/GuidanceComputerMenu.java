package passplease.advancedRocketry.GUI;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.entity.RocketEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import passplease.advancedRocketry.rocket.FlightPlan;

/** 旧 IModularInventory 的单槽界面；物品同步交给原版菜单。 */
public class GuidanceComputerMenu extends AbstractContainerMenu {
    private final Predicate<Player> validity;
    private passplease.advancedRocketry.tile.RocketComputer source;
    private Onboard onboard;

    record Onboard(RocketEntity rocket, BlockPos part) {
        boolean valid(Player player) { return rocket.canEditNavigation(player, part); }
    }

    public static boolean openOnboard(ServerPlayer player, RocketEntity rocket, BlockPos part) {
        var computer = new Onboard(rocket, part);
        if (!computer.valid(player)) return false;
        return player.openMenu(new SimpleMenuProvider((id, inv, p) -> {
            var menu = new GuidanceComputerMenu(id, inv, rocket.navigation(), computer::valid);
            menu.onboard = computer;
            return menu;
        }, BlockRegister.GUIDANCE_COMPUTER.get().getName())).isPresent();
    }

    public GuidanceComputerMenu source(passplease.advancedRocketry.tile.RocketComputer source) {
        this.source = source;
        return this;
    }
    @Override public boolean clickMenuButton(Player player, int button) {
        return button == 0 && player instanceof net.minecraft.server.level.ServerPlayer server
                && player.containerMenu == this && stillValid(player)
                && (onboard == null ? ChartMenu.open(server, source) : ChartMenu.openOnboard(server, onboard));
    }

    public GuidanceComputerMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new ItemStackHandler(1) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(passplease.advancedRocketry.item.ItemRegister.PLANET_CHIP.get()) || FlightPlan.accepts(stack);
            }
        }, player -> true);
    }

    public GuidanceComputerMenu(int containerId, Inventory inventory, IItemHandler handler,
                                  Predicate<Player> validity) {
        super(GUIRegister.GUIDANCE_COMPUTER.get(), containerId);
        if (handler.getSlots() != 1) throw new IllegalArgumentException("Expected one guidance slot");
        this.validity = validity;
        addSlot(new SlotItemHandler(handler, 0, 8, 18));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return validity.test(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index == 0
                ? moveItemStackTo(stack, 1, 37, true)
                : moveItemStackTo(stack, 0, 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
