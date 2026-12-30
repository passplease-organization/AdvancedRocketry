package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.multiblock.machine.ProcessingMachine;

public class LatheScreen extends AbstractContainerScreen<LatheMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation PROGRESS = ResourceLocation.fromNamespaceAndPath(
            "advancedrocketry", "textures/gui/progressbars/progressbars.png");
    private Button toggle;

    public LatheScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        toggle = addRenderableWidget(Button.builder(toggleLabel(), button -> {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, LatheMenu.TOGGLE_BUTTON);
            }
        }).bounds(leftPos + 111, topPos + 6, 58, 20).build());
    }

    private Component toggleLabel() {
        return Component.translatable(menu.isEnabled() ? "gui.advancedrocketry.lathe.pause" : "gui.advancedrocketry.lathe.resume");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        toggle.setMessage(toggleLabel());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 70, 0xffc6c6c6);
        if (menu.hasTanks()) {
            graphics.blit(BACKGROUND, leftPos + 35, topPos + 34, 7, 17, 18, 18);
            var line = menu.status() == 0
                    ? Component.translatable("gui.advancedrocketry.crystallizer.tanks", menu.fluidAmount(0), menu.fluidAmount(1))
                    : Component.translatable(menu.status() == 1 ? "gui.advancedrocketry.crystallizer.gravity"
                            : "gui.advancedrocketry.crystallizer.unknown");
            graphics.drawString(font, line, leftPos + 34, topPos + 58, menu.status() == 0 ? 0x303030 : 0x990000, false);
        }
        if (menu.inputTankOnly()) {
            graphics.drawString(font, Component.translatable("gui.advancedrocketry.rollingmachine.tank", menu.fluidAmount(0)),
                    leftPos + 35, topPos + 58, 0x303030, false);
        }
        if (menu.fluidOnly()) {
            graphics.drawString(font, "mB", leftPos + 80, topPos + 25, 0x303030, false);
            for (int i = 0; i < 3; i++) {
                int x = leftPos + (i == 0 ? 34 : 110);
                int y = topPos + (i == 0 ? 38 : i == 1 ? 28 : 48);
                graphics.drawString(font, Component.translatable("gui.advancedrocketry.electrolyser.tank_" + i,
                        menu.fluidAmount(i)), x, y, 0x303030, false);
            }
        } else {
            graphics.blit(BACKGROUND, leftPos + 55, topPos + 34, 7, 17, 18, 18);
            graphics.blit(BACKGROUND, leftPos + 115, topPos + 34, 7, 17, 18, 18);
        }
        graphics.blit(PROGRESS, leftPos + 83, topPos + 41, 185, 24, 23, 4);
        int progressWidth = 23 * menu.getProgress() / 1000;
        if (progressWidth > 0) {
            graphics.blit(PROGRESS, leftPos + 83, topPos + 41, 185, 28, progressWidth, 4);
        }
        graphics.fill(leftPos + 17, topPos + 22, leftPos + 29, topPos + 66, 0xff373737);
        int energyHeight = 42 * menu.getEnergy() / ProcessingMachine.ENERGY_CAPACITY;
        graphics.fill(leftPos + 18, topPos + 65 - energyHeight, leftPos + 28, topPos + 65, 0xffdb3f2f);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(17, 22, 12, 44, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.advancedrocketry.lathe.energy",
                    menu.getEnergy(), ProcessingMachine.ENERGY_CAPACITY), mouseX, mouseY);
        } else if (isHovering(83, 38, 23, 10, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.advancedrocketry.lathe.progress",
                    menu.getProgress() / 10).append(" · ").append(Component.translatable(
                            "gui.advancedrocketry.lathe.speed", menu.speed())), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isHovering(83, 38, 23, 10, mouseX, mouseY)
                && passplease.advancedRocketry.integration.viewer.ViewerClick.open(menu)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
