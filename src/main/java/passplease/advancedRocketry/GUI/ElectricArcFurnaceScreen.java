package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ElectricArcFurnaceScreen extends PrecisionMachineScreen {
    public ElectricArcFurnaceScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void renderProgress(GuiGraphics graphics, int x, int y) {
        graphics.blit(PROGRESS, x + 80, y + 20, 0, 66, 42, 42);
        int filled = menu.getProgress() * 42 / 1000;
        if (filled > 0) graphics.blit(PROGRESS, x + 80, y + 62 - filled, 42, 108 - filled, 42, filled);
    }

    @Override protected boolean overProgress(int mouseX, int mouseY) {
        return isHovering(80, 20, 42, 42, mouseX, mouseY);
    }
}
