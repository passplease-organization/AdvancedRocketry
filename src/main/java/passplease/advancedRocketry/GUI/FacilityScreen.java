package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.Facility;

public final class FacilityScreen extends AbstractContainerScreen<FacilityMenu> {
    private boolean binding;
    private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    public FacilityScreen(FacilityMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 220;
        imageHeight = 216;
    }
    private void row(int y, int start, String... labels) {
        int width = 204 / labels.length;
        for (int i = 0; i < labels.length; ++i) {
            int id = start + i;
            var label = labels[i].startsWith(".") ? Facility.text("button" + labels[i]) : Component.literal(labels[i]);
            addRenderableWidget(Button.builder(label, b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                    .bounds(leftPos + 8 + i * width, topPos + y, width - 1, 18).build());
        }
    }
    @Override protected void init() {
        super.init();
        switch (menu.kind) {
            case ALTITUDE, GRAVITY -> row(72, 0, "-10", "-1", "+1", "+10", ".mode");
            case ORIENTATION -> row(72, 0, "X−", "X+", "Y−", "Y+", "Z−", "Z+", "0");
            case WARP -> {
                row(52, 0, "◀", "▶", ".warp", ".chart");
                row(72, 4, ".load", ".store", ".search", ".learn");
            }
            case WIRELESS -> row(72, 0, ".direction", ".power_toggle");
            case DATA_BUS -> row(72, 0, ".load", ".store");
            case TERMINAL -> row(72, 0, ".connect", ".store", ".destroy");
            case HOLO -> {
                row(52, 0, "−", "+", ".mode");
                row(72, 3, ".back", ".stars", ".chart");
            }
            case GAS_BUILDER -> {
                row(52, 0, "◀", "▶");
                row(72, 2, ".scan", ".assemble");
            }
            case BUILDER -> {
                for (int i = 0; i < 2; i++) {
                    boolean chipPage = i == 1;
                    var label = Facility.text(chipPage ? "button.chips" : "button.modules");
                    addRenderableWidget(Button.builder(label, b -> {
                        binding = chipPage;
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, binding ? 3 : 2);
                        rebuildWidgets();
                    }).bounds(leftPos + 8 + i * 102, topPos + 52, 101, 18).build()).active = binding != chipPage;
                }
                if (binding) row(72, 4, "◀", "▶", ".bind");
                else row(72, 0, ".scan", ".pack");
            }
            case FUEL -> row(72, 1, ".output");
            case MONITOR -> row(72, 0, ".launch", ".input");
            case GUIDANCE -> {
                row(52, 0, ".eject", ".output");
                row(72, 2, ".auto", ".planet", ".station", ".asteroid", ".satellite");
            }
            case LOAD, UNLOAD, FILL, DRAIN -> {
                row(52, 0, ".input", ".output");
                row(72, 2, ".down", ".up", ".north", ".south", ".west", ".east");
            }
            default -> { }
        }
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff373737);
        g.fill(leftPos + 2, topPos + 2, leftPos + 218, topPos + 214, 0xffc6c6c6);
        g.blit(BG, leftPos + 21, topPos + 120, 0, 126, 176, 96);
        for (int i = 0; i < menu.kind.slots; i++)
            g.blit(BG, leftPos + FacilityMenu.slotX(menu.kind, i) - 1, topPos + 93, 7, 17, 18, 18);
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        g.drawString(font, title, 8, 6, 0x303030, false);
        int yOffset = 19;
        for (var line : font.split(menu.status, 204)) {
            if (yOffset + font.lineHeight > (menu.kind.transfer() || menu.kind == Facility.Kind.GUIDANCE || menu.kind == Facility.Kind.WARP || menu.kind == Facility.Kind.HOLO || menu.kind == Facility.Kind.BUILDER ? 52 : 72)) break;
            g.drawString(font, line, 8, yOffset, 0x303030, false);
            yOffset += font.lineHeight;
        }
        g.drawString(font, playerInventoryTitle, 29, 121, 0x303030, false);
    }
    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < menu.kind.slots
                && (menu.kind == Facility.Kind.WARP || menu.kind == Facility.Kind.TERMINAL)) {
            int i = hoveredSlot.index;
            String key = menu.kind == Facility.Kind.TERMINAL ? (i == 0 ? "sat_chip" : "unit")
                    : i < 5 ? "artifact" : i == 8 ? "planet_chip" : "unit" + (i - 5);
            g.renderTooltip(font, Facility.text(key), x, y);
        } else renderTooltip(g, x, y);
    }
}
