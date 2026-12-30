package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.Facility;

public final class BiomeChangerScreen extends AbstractContainerScreen<BiomeChangerMenu> {
    public BiomeChangerScreen(BiomeChangerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 220;
        imageHeight = 184;
    }
    private Button button(int id, int x, int y, int width, Component text) {
        return addRenderableWidget(Button.builder(text, b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, width, 18).build());
    }
    @Override protected void init() {
        super.init();
        for (int i = 0; i < menu.choices.size(); i++) {
            var key = menu.choices.get(i);
            var label = Component.translatableWithFallback(key.toLanguageKey("biome"), key.toString());
            var row = button(i, 10, 30 + i * 20, 200, label);
            row.active = !key.equals(menu.selected);
            row.setTooltip(Tooltip.create(Component.literal(key.toString())));
        }
        int n = BiomeChangerMenu.ROWS;
        button(n, 40, 156, 140, Facility.text("biome_scan"));
        button(n + 1, 10, 156, 26, Component.literal("<")).active = menu.page > 0;
        button(n + 2, 184, 156, 26, Component.literal(">")).active = menu.page + 1 < menu.pages;
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff1c2836);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 10, 10, 0xffffffff);
        var page = (menu.page + 1) + "/" + menu.pages;
        g.drawString(font, page, imageWidth - 10 - font.width(page), 10, 0xff88deff);
    }
}
