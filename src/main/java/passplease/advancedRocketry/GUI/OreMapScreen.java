package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.network.OreMapData;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.Facility;

public final class OreMapScreen extends AbstractContainerScreen<OreMapMenu> {
    private OreMapData rendered;
    private ResourceLocation image;

    private void releaseImage() {
        if (image != null) minecraft.getTextureManager().release(image);
        image = null;
        rendered = null;
    }
    @Override public void removed() {
        releaseImage();
        super.removed();
    }
    private void upload(OreMapData map) {
        releaseImage();
        int n = map.radius() * 2;
        var texture = new DynamicTexture(n, n, true);
        var pixels = texture.getPixels();
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
            int value = Byte.toUnsignedInt(map.pixels()[x + n*z]);
            int heat = Math.min(255, 40 + 3 * value);
            if (value > 0) pixels.setPixelRGBA(x, z, 0xff000000 | (255 - heat) << 16 | (255 - heat/2) << 8 | heat);
        }
        texture.upload();
        image = minecraft.getTextureManager().register("advancedrocketry_ore_map", texture);
        rendered = map;
    }

    public OreMapScreen(OreMapMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 296;
        imageHeight = 214;
    }
    private void button(int id, int x, int y, int w, Component name) {
        addRenderableWidget(Button.builder(name, b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, w, 18).build());
    }
    @Override protected void init() {
        super.init();
        button(0, 183, 146, 103, Facility.text("button.scan"));
        String[] labels = {"+", "−", "←", "→", "↑", "↓"};
        for (int i = 0; i < 6; i++) button(i + 1, 183 + (i % 2) * 53, 66 + (i / 2) * 19, 50, Component.literal(labels[i]));
        button(7, 183, 123, 103, Facility.text("center"));
        if (menu.canFilter) button(10, 183, 182, 103, Facility.text("all_ores"));
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff0c1828);
        g.fill(leftPos + 10, topPos + 25, leftPos + 170, topPos + 185, 0xff182e40);
    }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 10, 8, 0x9edfff);
        var map = menu.map;
        if (map == null) return;
        int n = map.radius() * 2;
        if (map.state() == 2) {
            if (map != rendered) upload(map);
            g.blit(image, 10, 25, 160, 160, 0, 0, n, n, n, n);
        }
        int px = mx - leftPos - 10, pz = my - topPos - 25;
        if (px >= 0 && pz >= 0 && px < 160 && pz < 160) {
            int x = map.x() - map.radius() + px * n / 160, z = map.z() - map.radius() + pz * n / 160;
            g.drawString(font, "X " + x + "   Z " + z, 10, 192, 0xffffff);
        }
        g.drawString(font, "X " + map.x(), 184, 11, 0xffffff);
        g.drawString(font, "Z " + map.z(), 184, 23, 0xffffff);
        g.drawString(font, n + " × " + n, 184, 35, 0x8adfff);
        if (map.state() != 2) g.drawWordWrap(font, Facility.text("scan." + map.state()), 18, 84, 144, 0xffffff);
        if (map.filter() >= 0) {
            g.drawString(font, "# " + (map.filter() + 1), 184, 48, 0xffd195);
            g.renderItem(minecraft.player.getInventory().getItem(map.filter()), 220, 45);
        }
        if (menu.canFilter) g.drawString(font, Facility.text("sample"), 184, 169, 0x8adfff);
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (menu.canFilter && key >= 49 && key <= 57) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, key - 49 + 11);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
