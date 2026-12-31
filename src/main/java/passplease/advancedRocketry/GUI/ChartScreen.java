package passplease.advancedRocketry.GUI;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.client.render.planet.PlanetRenderer;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.network.ChartAction;
import passplease.advancedRocketry.rocket.StarChart;
import passplease.advancedRocketry.tile.Facility;

public final class ChartScreen extends AbstractContainerScreen<ChartMenu> {
    private static final ResourceLocation SKY = ResourceLocation.parse("advancedrocketry:textures/gui/starrybg.png");
    private static final ResourceLocation SUN = ResourceLocation.parse("advancedrocketry:textures/env/sun.png");
    private static final int HERE = 0xffff5959;
    private static final int LIST_TOP = 44;
    private IOrbitable focus, selected;
    private List<StarChart.Node> nodes = List.of();
    private EditBox xField, zField;
    private double zoom = 1, dx, dy;
    private int panel, offset;
    private Button confirm;
    private boolean initialized;

    public ChartScreen(ChartMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    public static ResourceLocation icon(IOrbitable body) {
        return body instanceof Planet planet ? PlanetRenderer.getPlanetIcon(planet) : SUN;
    }
    private void focus(IOrbitable body) {
        selected = focus = body;
        zoom = 1;
        dx = dy = offset = 0;
    }
    private EditBox coordinate(String axis, int x, int value) {
        var field = new EditBox(font, x, height - 54, 58, 16, Component.literal(axis));
        field.setMaxLength(9);
        field.setFilter(s -> s.matches("-?[0-9]{0,8}"));
        field.setValue(Integer.toString(value));
        return addRenderableWidget(field);
    }
    @Override protected void init() {
        imageWidth = width;
        imageHeight = height;
        super.init();
        panel = width - 154;
        var manager = DimensionManager.get(minecraft.level);
        if (!initialized) {
            initialized = true;
            var current = manager.getEffectiveBody(minecraft.level.dimension(), menu.pos).orElse(null);
            focus(current instanceof Planet ? StarChart.visibleParent(minecraft.level, menu.pos, current) : current);
            if (menu.previous != null) manager.getOrbitable(menu.previous).filter(b -> StarChart.visible(minecraft.level, menu.pos, b))
                    .ifPresent(b -> { focus(StarChart.visibleParent(minecraft.level, menu.pos, b)); selected = b; });
        }
        addRenderableWidget(Button.builder(Facility.text("back"), b -> focus(StarChart.visibleParent(minecraft.level, menu.pos, focus))).bounds(8, 7, 58, 18).build());
        addRenderableWidget(Button.builder(Facility.text("stars"), b -> focus(null)).bounds(70, 7, 76, 18).build());
        if (menu.mode == ChartMenu.Mode.NAVIGATION) {
            xField = coordinate("X", panel + 13, menu.pos.getX());
            zField = coordinate("Z", panel + 83, menu.pos.getZ());
        }
        confirm = addRenderableWidget(Button.builder(Facility.text("choose." + menu.mode.name()), b -> {
            if (selected == null) return;
            try {
                int x = xField == null ? 0 : Integer.parseInt(xField.getValue());
                int z = zField == null ? 0 : Integer.parseInt(zField.getValue());
                PacketDistributor.sendToServer(new ChartAction(menu.containerId, menu.pos, selected.getId(), x, z));
            } catch (NumberFormatException ignored) { }
        }).bounds(panel + 10, height - 28, 134, 20).build());
    }

    private double radius() { return Math.max(32, Math.min(panel - 30, height - 56) * .46) * zoom; }
    private int cx() { return (int)(panel / 2d + dx); }
    private int cy() { return (int)(height / 2d + dy); }
    private int x(StarChart.Node n) { return cx() + (int)(radius() * n.x()); }
    private int y(StarChart.Node n) { return cy() + (int)(radius() * n.z()); }
    private int rows() { return Math.max(1, (height - LIST_TOP - 125) / 14); }
    private int pick(double mx, double my) {
        if (mx >= panel) {
            int index = (int)((my - LIST_TOP) / 14);
            return my >= LIST_TOP && index < rows() && index + offset < nodes.size() ? index + offset : -1;
        }
        int best = -1;
        double distance = 13;
        for (int i = 0; i < nodes.size(); i++) {
            var n = nodes.get(i);
            double d = Math.hypot(mx - x(n), my - y(n));
            if (d < distance) { best = i; distance = d; }
        }
        return best;
    }
    @Override protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        var current = DimensionManager.get(minecraft.level).getEffectiveBody(minecraft.level.dimension(), menu.pos).orElse(null);
        nodes = StarChart.nodes(minecraft.level, menu.pos, focus == null ? null : focus.getId());
        offset = Math.clamp(offset, 0, Math.max(0, nodes.size() - rows()));
        confirm.active = selected != null && nodes.stream().anyMatch(n -> n.body() == selected)
                && (xField == null || selected instanceof Planet p && p.hasSurface()
                && xField.getValue().matches("-?[0-9]+") && zField.getValue().matches("-?[0-9]+"));
        g.blit(SKY, 0, 0, panel, height, 0, 0, 256, 256, 256, 256);
        g.fill(0, 0, panel, height, 0x70010c1a);
        g.enableScissor(0, 0, panel, height);
        int hover = pick(mx, my);
        if (focus != null) for (var node : nodes) {
            int r = (int)(radius() * Math.hypot(node.x(), node.z()));
            if (r == 0) continue;
            for (int i = 0; i < 180; ++i) {
                double a = i * Math.PI / 90;
                int x = cx() + (int)(Math.cos(a) * r), y = cy() + (int)(Math.sin(a) * r);
                g.fill(x, y, x + 1, y + 1, 0x8852a1c3);
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            var node = nodes.get(i);
            int x = x(node), y = y(node);
            boolean here = node.body() == current;
            boolean highlight = node.body() == selected || i == hover;
            int size = node.body() == focus ? 30 : node.body() instanceof Planet ? 16 : 22;
            if (highlight) g.renderOutline(x - size/2 - 2, y - size/2 - 2, size + 4, size + 4, 0xff70eafa);
            if (here) g.renderOutline(x - size/2 - 4, y - size/2 - 4, size + 8, size + 8, HERE);
            g.blit(icon(node.body()), x - size/2, y - size/2, size, size, 0, 0, 32, 32, 32, 32);
            if (here || highlight || nodes.size() < 9)
                g.drawCenteredString(font, node.body().getName(), x, y + size/2 + 6, here ? HERE : highlight ? 0xffecae : 0xbfdeef);
        }
        g.disableScissor();
        g.fill(panel, 0, width, height, 0xff0a1727);
        g.fill(panel, 0, panel + 1, height, 0xff376077);
        g.drawString(font, font.plainSubstrByWidth(focus == null ? title.getString() : focus.getName(), 132), panel + 10, 12, 0x82e8ff);
        if (current != null) {
            var location = Facility.text("chart_here", current.getName());
            g.drawString(font, font.plainSubstrByWidth(location.getString(), 134), panel + 10, 26, HERE);
        }
        for (int i = 0; i < rows() && offset + i < nodes.size(); i++) {
            var body = nodes.get(offset + i).body();
            int y = LIST_TOP + i * 14;
            if (body == selected || offset + i == hover) g.fill(panel + 6, y - 2, width - 6, y + 11, 0xff20465c);
            g.drawString(font, font.plainSubstrByWidth(body.getName(), 132), panel + 11, y, body == current ? HERE : body == selected ? 0xffdc91 : 0xd3eaf2);
        }
        if (selected != null) {
            g.drawString(font, font.plainSubstrByWidth(selected.getName(), 134), panel + 10, height - 117, selected == current ? HERE : 0xffdc91);
            if (selected instanceof Planet p)
                g.drawWordWrap(font, Facility.text("planet_info", Math.round(100*p.getGravitationalMultiplier()), p.getOrbitalDist()),
                        panel + 10, height - 103, 132, 0xe2eef2);
        }
        if (xField != null) g.drawString(font, "X                Z", panel + 13, height - 66, 0x84caed);
        g.drawString(font, font.plainSubstrByWidth(Facility.text("chart_help").getString(), panel - 12), 7, height - 13, 0xa0bbc6);
    }
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && (x >= panel && y < height - 120 || x < panel && y > 26)) {
            int i = pick(x, y);
            if (i >= 0) {
                var body = nodes.get(i).body();
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        passplease.advancedRocketry.client.VentEffects.CHART.get(), 1f));
                if (selected == body) focus(body);
                else selected = body;
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x < panel) zoom = Math.clamp(zoom * Math.pow(1.16, vertical), .35, 6);
        else offset = Math.clamp(offset - (int)Math.signum(vertical), 0, Math.max(0, nodes.size()-rows()));
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double moveX, double moveY) {
        if (x < panel && button == 0) { dx += moveX; dy += moveY; return true; }
        return super.mouseDragged(x, y, button, moveX, moveY);
    }
}
