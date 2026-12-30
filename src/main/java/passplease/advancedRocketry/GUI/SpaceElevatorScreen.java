package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class SpaceElevatorScreen extends AbstractContainerScreen<SpaceElevatorMenu> {
    private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button toggle, summon;

    public SpaceElevatorScreen(SpaceElevatorMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override protected void init() {
        super.init();
        toggle = addRenderableWidget(Button.builder(Component.empty(),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                .bounds(leftPos + 7, topPos + 49, 46, 18).build());
        summon = addRenderableWidget(Button.builder(Component.translatable("msg.spaceElevator.button.summon"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1))
                .bounds(leftPos + 56, topPos + 49, 113, 18).build());
        containerTick();
    }
    @Override protected void containerTick() {
        toggle.setMessage(Component.translatable(menu.enabled() ? "options.on" : "options.off"));
        summon.active = menu.connected();
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        g.blit(BG, leftPos, topPos, 0, 0, 176, 70);
        g.blit(BG, leftPos, topPos + 70, 0, 126, 176, 96);
        g.fill(leftPos + 6, topPos + 17, leftPos + 170, topPos + 70, 0xffc6c6c6);
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        String key = "msg.spaceElevator.warning.";
        g.drawString(font, Component.translatable(key + (menu.connected() ? "anchored0" : "unanchored")), 8, 17, 0x404040, false);
        if (menu.connected()) g.drawString(font, Component.translatable(key + "anchored1"), 8, 27, 0x404040, false);
        g.drawString(font, menu.energy() + " FE", 8, 38, 0x404040, false);
    }
    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }
}
