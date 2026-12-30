package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class LaserDrillScreen extends AbstractContainerScreen<LaserDrillMenu> {
    private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button retry;

    public LaserDrillScreen(LaserDrillMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = 216;
        inventoryLabelY = 123;
    }
    @Override protected void init() {
        super.init();
        retry = addRenderableWidget(Button.builder(Component.translatable("spacelaser.advancedrocketry.reset"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                .bounds(leftPos + 112, topPos + 22, 56, 18).build());
        containerTick();
    }
    @Override protected void containerTick() { retry.active = menu.status() == 2; }
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        g.blit(BG, leftPos, topPos, 0, 0, 176, 120);
        g.blit(BG, leftPos, topPos + 120, 0, 126, 176, 96);
        g.fill(leftPos + 6, topPos + 17, leftPos + 170, topPos + 120, 0xffc6c6c6);
        g.blit(BG, leftPos + 7, topPos + 22, 7, 17, 18, 18);
        g.blit(BG, leftPos + 7, topPos + 70, 7, 17, 162, 36);
        g.fill(leftPos + 7, topPos + 59, leftPos + 169, topPos + 65, 0xff363636);
        g.fill(leftPos + 8, topPos + 60, leftPos + 8 + menu.energyWidth(), topPos + 64, 0xffb03232);
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        String status = switch (menu.status()) { case 1 -> "active"; case 2 -> "jammed"; default -> "idle"; };
        g.drawString(font, Component.translatable("spacelaser.advancedrocketry." + status), 31, 27, 0x404040, false);
        g.drawString(font, menu.energy() + " FE", 8, 46, 0x404040, false);
    }
    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }
}
