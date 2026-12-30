package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.tile.multiblock.machine.ProcessingMachine;

public abstract class PrecisionMachineScreen extends AbstractContainerScreen<LatheMenu> {
    private static final ResourceLocation BACKGROUND = texture("maingui");
    private static final ResourceLocation ON = texture("switchon");
    private static final ResourceLocation OFF = texture("switchoff");

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/gui/etcher/" + name + ".png");
    }
    protected static final ResourceLocation PROGRESS = ResourceLocation.fromNamespaceAndPath(
            "advancedrocketry", "textures/gui/progressbars/progressbars.png");
    private Button toggle;

    public PrecisionMachineScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 171;
    }

    @Override
    protected void init() {
        super.init();
        toggle = addRenderableWidget(new Button(leftPos + 160, topPos + 5, 11, 26, toggleLabel(), button -> {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, LatheMenu.TOGGLE_BUTTON);
            }
        }, label -> label.get()) {
            @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                graphics.blit(menu.isEnabled() ? ON : OFF, getX(), getY(), 0, 0, 11, 26, 12, 27);
            }
        });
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
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 6, 0x404040, false);
    }

    protected abstract void renderProgress(GuiGraphics graphics, int x, int y);

    protected abstract boolean overProgress(int mouseX, int mouseY);

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.blit(BACKGROUND, x, y, 0, 0, imageWidth, imageHeight);
        for (int i = 0; i < menu.machineSlots(); i++) {
            var slot = menu.getSlot(i);
            graphics.blit(BACKGROUND, x + slot.x - 1, y + slot.y - 1, 7, 88, 18, 18);
        }
        graphics.blit(BACKGROUND, x + 18, y + 20, 176, 18, 8, 40);
        graphics.blit(BACKGROUND, x + 20, y + 63, 15, 171, 4, 9);
        int empty = 38 - 38 * menu.getEnergy() / ProcessingMachine.ENERGY_CAPACITY;
        graphics.blit(BACKGROUND, x + 19, y + 21 + empty, 0, 171 + empty, 6, 38 - empty);
        renderProgress(graphics, x, y);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (toggle.isHovered()) {
            graphics.renderTooltip(font, toggleLabel(), mouseX, mouseY);
        } else if (isHovering(18, 20, 8, 40, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.advancedrocketry.lathe.energy",
                    menu.getEnergy(), ProcessingMachine.ENERGY_CAPACITY), mouseX, mouseY);
        } else if (overProgress(mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.advancedrocketry.lathe.progress",
                    menu.getProgress() / 10), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && overProgress((int) mouseX, (int) mouseY)
                && passplease.advancedRocketry.integration.viewer.ViewerClick.open(menu)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
