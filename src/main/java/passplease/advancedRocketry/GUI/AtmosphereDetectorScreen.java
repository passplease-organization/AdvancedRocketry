package passplease.advancedRocketry.GUI;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.atmosphere.AtmosphereType;

/** 原无库存滚动列表改为分页预设列表；只发送原版菜单按钮操作。 */
public class AtmosphereDetectorScreen extends AbstractContainerScreen<AtmosphereDetectorMenu> {
    private final List<Button> options = new ArrayList<>();
    private int page;
    public AtmosphereDetectorScreen(AtmosphereDetectorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 190;
        imageHeight = 166;
    }
    @Override protected void init() {
        super.init();
        options.clear();
        for (int row = 0; row < 5; row++) {
            int index = row;
            options.add(addRenderableWidget(Button.builder(Component.empty(), button -> {
                int target = page * 5 + index;
                if (minecraft != null && minecraft.gameMode != null)
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, target);
            }).bounds(leftPos + 8, topPos + 25 + row * 23, 174, 20).build()));
        }
        addRenderableWidget(Button.builder(Component.literal("<"), button -> {
            page = Math.max(0, page - 1); refresh();
        }).bounds(leftPos + 8, topPos + 143, 30, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            page = Math.min((AtmosphereType.presets().size() - 1) / 5, page + 1); refresh();
        }).bounds(leftPos + 152, topPos + 143, 30, 18).build());
        refresh();
    }
    private void refresh() {
        for (int row = 0; row < options.size(); row++) {
            int index = page * 5 + row;
            Button button = options.get(row);
            button.visible = index < AtmosphereType.presets().size();
            button.active = button.visible && index != menu.getTarget();
            if (button.visible) button.setMessage(Component.translatable("atmosphere." + AtmosphereType.presets().get(index).getUnlocalizedName()));
        }
    }
    @Override protected void containerTick() { super.containerTick(); refresh(); }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF303044);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 8, 0xFFFFFF, false);
        graphics.drawCenteredString(font, Component.literal((page + 1) + " / " + ((AtmosphereType.presets().size() + 4) / 5)), imageWidth / 2, 148, 0xFFFFFF);
    }
}
