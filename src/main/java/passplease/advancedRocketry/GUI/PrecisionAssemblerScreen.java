package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class PrecisionAssemblerScreen extends PrecisionMachineScreen {
    public PrecisionAssemblerScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void renderProgress(GuiGraphics graphics, int x, int y) {
        graphics.blit(PROGRESS, x + 65, y + 16, 132, 0, 53, 66);
        int progress = menu.getProgress() * 3;
        int first = Math.clamp(progress, 0, 1000) * 15 / 1000;
        int second = Math.clamp(progress - 1000, 0, 1000) * 15 / 1000;
        int third = Math.clamp(progress - 2000, 0, 1000) * 21 / 1000;
        if (first > 0) graphics.blit(PROGRESS, x + 100, y + 38, 54, 42, 13, first);
        if (second > 0) graphics.blit(PROGRESS, x + 101, y + 57, 67, 42, 11, second);
        if (third > 0) graphics.blit(PROGRESS, x + 96, y + 78, 90, 42, third, 3);
    }

    @Override protected boolean overProgress(int mouseX, int mouseY) {
        return isHovering(65, 16, 53, 66, mouseX, mouseY);
    }
}
