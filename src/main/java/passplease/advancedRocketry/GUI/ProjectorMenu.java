package passplease.advancedRocketry.GUI;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.item.ItemProjector;
import passplease.advancedRocketry.multiblock.Projection;

public final class ProjectorMenu extends AbstractContainerMenu {
    final List<ResourceLocation> machines;
    private final ItemStack stack;
    public ProjectorMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readList(b -> b.readResourceLocation()));
    }
    public ProjectorMenu(int id, Inventory inv, List<ResourceLocation> machines) {
        super(GUIRegister.PROJECTOR.get(), id);
        this.machines = List.copyOf(machines);
        stack = inv.player.getMainHandItem();
    }
    @Override public boolean stillValid(Player player) {
        return player.getMainHandItem() == stack && ItemProjector.is(stack);
    }
    @Override public boolean clickMenuButton(Player player, int index) {
        if (!(player instanceof ServerPlayer server) || player.containerMenu != this || !stillValid(player)
                || index < 0 || index >= machines.size()) return false;
        var plan = Projection.build(machines.get(index));
        if (plan == null) {
            player.displayClientMessage(Component.translatable("gui.advancedrocketry.projector.missing"), true);
            return false;
        }
        ItemProjector.select(server, stack, plan);
        player.getInventory().setChanged();
        player.closeContainer();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
