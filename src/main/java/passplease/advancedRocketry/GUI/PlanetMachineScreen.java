package passplease.advancedRocketry.GUI;

import java.util.Locale;
import passplease.advancedRocketry.tile.multiblock.TileBiomeScanner;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.multiblock.TileAtmosphereTerraformer.Status;

public final class PlanetMachineScreen extends AbstractContainerScreen<PlanetMachineMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button toggle, mode;

    public PlanetMachineScreen(PlanetMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 178;
        inventoryLabelY = 86;
    }

    private Component text(String key, Object... args) {
        return Component.translatable("gui.advancedrocketry.planet_machine." + key, args);
    }

    private Button button(int id, int x, int y, int width, Component label) {
        return addRenderableWidget(Button.builder(label, b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, width, 18).build());
    }

    @Override protected void init() {
        super.init();
        if (menu.getType() == GUIRegister.BIOME_SCANNER.get()) {
            button(2, 8, 56, 24, Component.literal("<"));
            button(3, 144, 56, 24, Component.literal(">"));
        }
        if (menu.getType() == GUIRegister.TERRAFORMER.get()) mode = button(1, 30, 64, 82, Component.empty());
        if (mode != null || menu.getType() == GUIRegister.BEACON.get()) toggle = button(0, 116, 64, 52, Component.empty());
        containerTick();
    }

    @Override protected void containerTick() {
        if (toggle != null) toggle.setMessage(Component.translatable(menu.value(0) == 1 ? "options.on" : "options.off"));
        if (mode != null) mode.setMessage(text(menu.value(3) == 1 ? "decrease" : "increase"));
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        g.blit(BACKGROUND, leftPos, topPos, 0, 0, 176, 17);
        g.fill(leftPos, topPos + 17, leftPos + 176, topPos + 83, 0xffc6c6c6);
        g.blit(BACKGROUND, leftPos, topPos + 83, 0, 126, 176, 95);
        int count = mode != null ? 1 : menu.getType() == GUIRegister.WARP_CORE.get() ? 9 : 0;
        if (count > 0) g.blit(BACKGROUND, leftPos + 7, topPos + 64, 7, 17, count * 18, 18);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        int value = menu.value(1);
        if (mode != null) {
            var status = Status.values()[menu.value(2)].name().toLowerCase(Locale.ROOT);
            g.drawString(font, text(status), 8, 18, 0x404040, false);
            g.drawString(font, text("pressure", value, menu.value(4)), 8, 29, 0x404040, false);
            g.drawString(font, "N₂ " + menu.value(5) + "  O₂ " + menu.value(6) + " mB", 8, 40, 0x404040, false);
            g.drawString(font, (menu.value(7) | menu.value(8) << 15) + " FE", 8, 51, 0x404040, false);
        } else if (menu.getType() == GUIRegister.BIOME_SCANNER.get()) {
            if (value != 0 || menu.value(2) == 0) {
                String reason = value == 0 ? "empty" : TileBiomeScanner.Status.values()[value].name().toLowerCase(Locale.ROOT);
                g.drawString(font, text(reason), 8, 30, 0x404040, false);
            } else {
                var registry = minecraft.level.registryAccess().registryOrThrow(Registries.BIOME);
                var biome = registry.byId(menu.value(4));
                if (biome != null) {
                    var key = registry.getKey(biome);
                    g.drawWordWrap(font, Component.translatableWithFallback(key.toLanguageKey("biome"), key.toString()), 8, 24, 158, 0x404040);
                }
                g.drawCenteredString(font, (menu.value(3) + 1) + " / " + menu.value(2), 88, 61, 0xffffff);
            }
        } else if (menu.getType() == GUIRegister.WARP_CORE.get()) {
            g.drawString(font, value < 0 ? text("orbit") : text("fuel", value), 8, 28, 0x404040, false);
        } else g.drawString(font, text(value < 0 ? "planet" : menu.value(0) == 1 ? "active" : "off"), 8, 28, 0x404040, false);
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        super.render(graphics, x, y, partial);
        renderTooltip(graphics, x, y);
    }
}
