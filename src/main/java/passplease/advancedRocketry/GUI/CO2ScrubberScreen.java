package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** 单槽和玩家背包；洗涤器没有额外按钮或文本输入。 */
public class CO2ScrubberScreen extends AbstractContainerScreen<CO2ScrubberMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace(
            "textures/gui/container/generic_54.png");

    public CO2ScrubberScreen(CO2ScrubberMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 69, 0xFFC6C6C6);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 25, topPos + 35, 0xFF373737);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + 25, topPos + 35, 0xFFFFFFFF);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + 24, topPos + 34, 0xFF8B8B8B);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
