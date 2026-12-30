package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.multiblock.energy.PowerProducer;

public class PowerProducerScreen extends AbstractContainerScreen<PowerProducerMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    public PowerProducerScreen(PowerProducerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageHeight = 166; inventoryLabelY = 74;
    }
    private Button toggle;
    private Component label() { return Component.translatable(menu.enabled() ? "options.on" : "options.off"); }
    @Override protected void init() {
        super.init();
        toggle = addRenderableWidget(Button.builder(label(), button ->
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                .bounds(leftPos + 119, topPos + 21, 49, 20).build());
    }
    @Override protected void containerTick() { toggle.setMessage(label()); }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 70, 0xffc6c6c6);
        graphics.fill(leftPos + 18, topPos + 20, leftPos + 30, topPos + 46, 0xff373737);
        if (menu.hasInputs()) graphics.blit(BACKGROUND, leftPos + 7, topPos + 52, 7, 17, 162, 18);
        int height = 26 * Math.clamp(menu.getEnergy(), 0, PowerProducer.CAPACITY) / PowerProducer.CAPACITY;
        graphics.fill(leftPos + 19, topPos + 46 - height, leftPos + 29, topPos + 46, 0xffdb3f2f);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, Component.translatable("gui.advancedrocketry.solar.rate", menu.getRate()), 35, 27, 0xff404040, false);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick); renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(18,20,12,26,mouseX,mouseY)) graphics.renderTooltip(font,
                Component.translatable("gui.advancedrocketry.solar.energy", menu.getEnergy(), PowerProducer.CAPACITY), mouseX, mouseY);
    }
}
