package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class RailgunScreen extends AbstractContainerScreen<RailgunMenu> {
    private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button toggle, redstone, unlink, minus, plus;

    public RailgunScreen(RailgunMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = 216;
        inventoryLabelY = 123;
    }
    private Button button(int x, int y, int width, String label, java.util.function.IntSupplier action) {
        return addRenderableWidget(Button.builder(Component.literal(label),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, action.getAsInt()))
                .bounds(leftPos + x, topPos + y, width, 18).build());
    }
    @Override protected void init() {
        super.init();
        toggle = button(7, 18, 46, "", () -> 0);
        redstone = button(55, 18, 114, "", () -> 1);
        unlink = button(7, 39, 64, "", () -> 2);
        minus = button(74, 39, 16, "-", () -> menu.minimum() + 1);
        plus = button(153, 39, 16, "+", () -> menu.minimum() + 3);
        containerTick();
    }
    @Override protected void containerTick() {
        toggle.setMessage(Component.translatable(menu.enabled() ? "options.on" : "options.off"));
        redstone.setMessage(Component.translatable("gravity.advancedrocketry.redstone." + menu.redstone()));
        unlink.setMessage(Component.translatable(menu.linked() ? "railgun.advancedrocketry.unlink" : "railgun.advancedrocketry.unbound"));
        unlink.active = menu.linked();
        minus.active = menu.minimum() > 1;
        plus.active = menu.minimum() < 64;
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        g.blit(BG, leftPos, topPos, 0, 0, 176, 120);
        g.blit(BG, leftPos, topPos + 120, 0, 126, 176, 96);
        g.fill(leftPos + 6, topPos + 17, leftPos + 170, topPos + 120, 0xffc6c6c6);
        for (int row : new int[]{70, 100}) g.blit(BG, leftPos + 7, topPos + row, 7, 17, 162, 18);
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        String energy = menu.energy() + " FE";
        g.drawString(font, energy, 168 - font.width(energy), 6, 0xff404040, false);
        g.drawString(font, Component.translatable("railgun.advancedrocketry.minimum", menu.minimum()), 94, 44, 0xff404040, false);
        g.drawString(font, Component.translatable("railgun.advancedrocketry.send"), 8, 60, 0xff404040, false);
        g.drawString(font, Component.translatable("railgun.advancedrocketry.receive"), 8, 90, 0xff404040, false);
    }
    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        renderTooltip(g, x, y);
    }
}
