package passplease.advancedRocketry.GUI;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.util.Asteroid;
import passplease.advancedRocketry.util.AsteroidDefinition;

public final class ResearchScreen extends AbstractContainerScreen<ResearchMenu> {
    private final Button[] controls = new Button[9];
    private List<ResourceLocation> results = List.of();
    private List<Asteroid.StackEntry> prediction = List.of();
    private long seed = -1;
    private int range, lastIndex = -1, accuracy = -1;

    public ResearchScreen(ResearchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 206;
        imageHeight = 215;
    }

    private Component text(String key, Object... args) {
        return Component.translatable("gui.advancedrocketry.research." + key, args);
    }

    private void button(int id, int x, int y, int width, Component label) {
        controls[id] = addRenderableWidget(Button.builder(label,
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, width, 17).build());
    }

    @Override protected void init() {
        super.init();
        if (menu.size != 9) button(0, 148, 5, 51, text("start"));
        if (menu.size != 5) {
            button(1, 8, 74, 17, Component.literal("<"));
            button(2, 181, 74, 17, Component.literal(">"));
            button(3, 8, 53, 54, text(menu.size == 9 ? "build" : "scan"));
            button(4, 144, 53, 54, text("write"));
        }
        if (menu.size == 9) button(5, 173, 3, 28, text("ids"));
        else for (int i = 0; i < 3; i++)
            button(i + 6, menu.size == 3 ? 66 + 36 * i : 31 + 44 * i, menu.size == 3 ? 29 : 53,
                    menu.size == 3 ? 35 : 42, text("type" + i));
    }

    private void line(GuiGraphics g, Component message, int x, int y, int width) {
        g.drawString(font, font.plainSubstrByWidth(message.getString(), width), x, y, 0xffe3f6ff, false);
    }

    private void prediction(GuiGraphics g) {
        if (seed != menu.selected() || range != menu.value(7)) {
            seed = menu.selected();
            range = menu.value(7);
            results = AsteroidDefinition.search(minecraft.level, seed, range);
            lastIndex = -1;
        }
        int index = menu.value(10);
        if (index < 0 || index >= results.size()) return;
        var id = results.get(index);
        line(g, Component.literal((index + 1) + "/" + results.size() + " " + id.getPath()), 29, 79, 150);
        int points = menu.value(5) + menu.value(6);
        if (index != lastIndex || points != accuracy) {
            lastIndex = index;
            accuracy = points;
            var asteroid = minecraft.level.registryAccess().registryOrThrow(AsteroidDefinition.KEY).get(id);
            // Legacy preview uses the button ID. The actual chip stores only the search seed.
            prediction = asteroid.resolve(id).getHarvest(seed + 100 + index, 1 - points / 4000f);
        }
        for (int i = 0; i < Math.min(4, prediction.size()); i++) {
            var entry = prediction.get(i);
            int x = 8 + (i % 2) * 96, y = 103 + (i / 2) * 12;
            line(g, Component.literal(entry.midpoint + "±" + entry.variablility + " ").append(entry.stack.getHoverName()), x, y, 94);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        line(g, title, 8, 6, 136);
        int energy = menu.value(0) + (menu.value(1) << 15);
        line(g, Component.literal(energy + " FE"), 8, 17, 95);
        if (menu.size != 9) controls[0].setMessage(text(menu.value(3) == 0 ? "start" : "stop"));
        if (menu.size != 5) {
            controls[1].active = controls[2].active = menu.value(9) > 1;
            controls[4].active = menu.value(9) > 0;
        }
        if (menu.size == 9) {
            line(g, Component.literal(menu.value(2) + " / 100"), 71, 58, 70);
            if (menu.value(9) == 0) line(g, text(menu.value(11) == 0 ? "select" : "none"), 29, 79, 150);
            else {
                long id = menu.selected();
                line(g, Component.literal("#" + id), 29, 79, 150);
                for (var planet : DimensionManager.client().getPlanets()) {
                    var satellite = planet.getSatellite(id);
                    if (satellite != null) {
                        line(g, Component.literal(planet.getName() + " / " + satellite.getType().getPath()), 9, 96, 188);
                        break;
                    }
                }
            }
            line(g, text("parts"), 9, 115, 188);
        } else if (menu.size == 3) {
            line(g, text(menu.value(8) == 0 ? "closed" : "open", menu.value(7)), 70, 58, 72);
            line(g, Component.literal(menu.value(2) + "/1000"), 95, 17, 60);
            for (int i = 0; i < 3; i++) line(g, text("type" + i).copy().append(" " + menu.value(4 + i)), 8 + 64 * i, 92, 63);
            prediction(g);
        } else {
            for (int i = 0; i < 3; i++)
                line(g, Component.literal((menu.value(7) & (1 << i)) == 0 ? "–" : menu.value(4 + i) + "/20"), 39 + 44 * i, 77, 42);
            line(g, text("research"), 9, 101, 188);
        }
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff203141);
        g.fill(leftPos + 5, topPos + 127, leftPos + 201, topPos + 128, 0xff5398a2);
        for (var slot : menu.slots) {
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 1, y - 1, x + 17, y + 17, slot.index == menu.size - 1 ? 0xff57ab92 : 0xff54718b);
            g.fill(x, y, x + 16, y + 16, 0xff122130);
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }
}
