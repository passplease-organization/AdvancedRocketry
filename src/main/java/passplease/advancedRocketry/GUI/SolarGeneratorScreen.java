package passplease.advancedRocketry.GUI;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.TileSolarPanel;

public class SolarGeneratorScreen extends AbstractContainerScreen<SolarGeneratorMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    public SolarGeneratorScreen(SolarGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageHeight = 166; inventoryLabelY = 74;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 70, 0xffc6c6c6);
        graphics.fill(leftPos + 18, topPos + 20, leftPos + 30, topPos + 68, 0xff373737);
        int height = 48 * Math.clamp(menu.getEnergy(), 0, TileSolarPanel.CAPACITY) / TileSolarPanel.CAPACITY;
        graphics.fill(leftPos + 19, topPos + 68 - height, leftPos + 29, topPos + 68, 0xffdb3f2f);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawWordWrap(font, Component.translatable("gui.advancedrocketry.solar.status." + menu.getStatus().name().toLowerCase(Locale.ROOT)), 40, 20, 124, 0xff404040);
        graphics.drawString(font, Component.translatable("gui.advancedrocketry.solar.rate", menu.getRate()), 40, 55, 0xff404040, false);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick); renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(18,20,12,48,mouseX,mouseY)) graphics.renderTooltip(font,
                Component.translatable("gui.advancedrocketry.solar.energy", menu.getEnergy(), TileSolarPanel.CAPACITY), mouseX, mouseY);
    }
}
