package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class PrecisionLaserEtcherScreen extends PrecisionMachineScreen {
    public PrecisionLaserEtcherScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, Component.translatable("item.advancedrocketry.lens"), 75, 21, 0x404040, false);
        for (int i = 0; i < 2; i++) {
            int y = 36 + 20 * i;
            var label = Component.translatable(i == 0 ? "gui.advancedrocketry.etcher.speed" : "gui.advancedrocketry.etcher.power");
            graphics.drawCenteredString(font, label, 148, y, 0xffffff);
            graphics.drawCenteredString(font, "1.00x", 148, y + 9, 0xffffff);
        }
    }

    @Override protected void renderProgress(GuiGraphics graphics, int x, int y) {
        graphics.blit(PROGRESS, x + 100, y + 40, 185, 24, 23, 4);
        graphics.blit(PROGRESS, x + 100, y + 40, 185, 28, 23 * menu.getProgress() / 1000, 4);
    }

    @Override protected boolean overProgress(int mouseX, int mouseY) {
        return isHovering(100, 38, 23, 10, mouseX, mouseY);
    }
}
