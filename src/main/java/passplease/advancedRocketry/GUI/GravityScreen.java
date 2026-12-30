package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.multiblock.TileAreaGravityController;

public final class GravityScreen extends AbstractContainerScreen<GravityMenu> {
    private final Button[] buttons = new Button[8];
    private Setting radius, power;

    public GravityScreen(GravityMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 216;
        imageHeight = 198;
    }

    private Component label(int id) {
        if (id == GravityMenu.TOGGLE) return Component.translatable(menu.enabled() ? "options.on" : "options.off");
        if (id == GravityMenu.REDSTONE) return text("redstone." + menu.redstone());
        int side = id - GravityMenu.SIDE;
        return text("side", text(Direction.values()[side].getName()), text("mode." + menu.mode(side)));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gravity.advancedrocketry." + key, args);
    }
    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    @Override protected void init() {
        super.init();
        for (int i = 0; i < buttons.length; i++) {
            int id = i;
            buttons[i] = addRenderableWidget(Button.builder(label(i), b -> send(id))
                    .bounds(leftPos + 10 + (i % 2) * 100, topPos + 22 + (i / 2) * 22, 96, 20).build());
        }
        radius = addRenderableWidget(new Setting(113, GravityMenu.RADIUS,
                TileAreaGravityController.MIN_RADIUS, TileAreaGravityController.MAX_RADIUS));
        power = addRenderableWidget(new Setting(136, GravityMenu.POWER,
                TileAreaGravityController.MIN_PERCENT, TileAreaGravityController.MAX_PERCENT));
    }

    @Override protected void containerTick() {
        for (int i = 0; i < buttons.length; i++) buttons[i].setMessage(label(i));
        radius.sync(menu.radius());
        power.sync(menu.percent());
    }

    private final class Setting extends AbstractSliderButton {
        private final int base, min, range;
        Setting(int y, int base, int min, int max) {
            super(GravityScreen.this.leftPos + 10, GravityScreen.this.topPos + y, 196, 20, Component.empty(), 0);
            this.base = base;
            this.min = min;
            this.range = max - min;
            updateMessage();
        }
        void sync(int actual) {
            if (!GravityScreen.this.isDragging() && actual >= min) {
                value = (actual - min) / (double) range;
                updateMessage();
            }
        }
        private int offset() { return (int) Math.round(value * range); }
        @Override protected void updateMessage() {
            setMessage(text(base == GravityMenu.RADIUS ? "radius" : "power", min + offset()));
        }
        @Override protected void applyValue() { send(base + offset()); }
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff141923);
        g.fill(leftPos + 1, topPos + 1, leftPos + 215, topPos + 197, 0xff344253);
        g.fill(leftPos + 10, topPos + 185, leftPos + 206, topPos + 191, 0xff162031);
        g.fill(leftPos + 10, topPos + 185, leftPos + 10 + menu.energy() * 196 / TileAreaGravityController.CAPACITY,
                topPos + 191, 0xff61d5dc);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 10, 8, 0xffffffff);
        g.drawString(font, text("current", menu.strength() / 10.0), 10, 161, 0xffffffff);
        g.drawString(font, Component.translatable("gui.advancedrocketry.solar.energy", menu.energy(),
                TileAreaGravityController.CAPACITY), 10, 174, 0xff8eeaf1);
    }
}
