package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class RocketBuilderScreen extends AbstractContainerScreen<RocketBuilderMenu> {
    private Button scan, build, cancel, launch, abort;
    public RocketBuilderScreen(RocketBuilderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 220;
        imageHeight = 150;
    }

    private static Component label(String key, Object... values) {
        return Component.translatable("gui.advancedrocketry.builder." + key, values);
    }
    private Button action(String key, int id) {
        return addRenderableWidget(Button.builder(label(key), b ->
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + (id == 0 ? 12 : 113), topPos + 119, 95, 20).build());
    }
    @Override protected void init() {
        super.init();
        scan = action("scan", 0);
        build = action("build", 1);
        launch = action("launch", 3);
        abort = action("abort", 4);
        cancel = addRenderableWidget(Button.builder(net.minecraft.network.chat.CommonComponents.GUI_CANCEL,
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 2))
                .bounds(leftPos + 12, topPos + 119, 196, 20).build());
        containerTick();
    }
    @Override protected void containerTick() {
        int launchState = menu.value(12);
        cancel.visible = menu.value(2) != 0;
        scan.visible = !cancel.visible;
        scan.active = launchState <= 0;
        build.visible = !cancel.visible && launchState == 0;
        launch.visible = !cancel.visible && launchState < 0;
        abort.visible = !cancel.visible && launchState > 0;
    }
    @Override protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x+220, y+150, 0xff788795);
        g.fill(x+1, y+1, x+219, y+149, 0xff192531);
        g.fill(x+12, y+41, x+208, y+46, 0xff080d14);
        g.fill(x+12, y+41, x+12+196*menu.number(0)/100000, y+46, 0xffec9856);
        g.fill(x+12, y+106, x+208, y+111, 0xff080d14);
        g.fill(x+12, y+106, x+12+196*menu.value(3)/1000, y+111, 0xff5fe4d2);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 12, 10, 0xffffff, false);
        g.drawString(font, menu.number(0) + " / 100000 FE   ·   100 FE/t", 12, 28, 0xffc889, false);
        g.drawString(font, menu.value(4) == 0 ? Component.translatable("message.advancedrocketry.pad_invalid")
                : label("size", menu.value(4), menu.value(5), menu.value(6)), 12, 54, 0xc2d6e5, false);
        if (menu.value(11) != 0)
            g.drawString(font, label("stats", menu.number(7), menu.number(9)), 12, 70, 0xc2d6e5, false);
        int job = menu.value(2);
        Component status = job == 0 ? label(switch (menu.value(11)) {
            case 1 -> "ready"; case 2 -> "invalid"; case 3 -> "occupied"; default -> "idle";
        }) : label(menu.number(0) < 100 ? "paused" : job == 1 ? "scan" : "build")
                .copy().append("  " + menu.value(3)/10 + "%");
        if (menu.value(12) > 0)
            status = Component.translatable("message.advancedrocketry.flight.countdown", menu.value(12));
        else if (menu.value(12) < 0) status = label("ground_launch");
        g.drawString(font, status, 12, 91, menu.value(11) == 2 ? 0xff897b : 0x79efde, false);
    }
}
