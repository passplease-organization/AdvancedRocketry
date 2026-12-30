package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.network.PacketMachine;

/** 客户端界面；方块实体不持有控件，也不需要 IGuiCallback。 */
public class LandingPadScreen extends AbstractContainerScreen<LandingPadMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace(
            "textures/gui/container/generic_54.png");
    private EditBox nameBox;
    private boolean fillingName;

    public LandingPadScreen(LandingPadMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        String draft = nameBox == null ? menu.getPadName() : nameBox.getValue();
        boolean focused = nameBox != null && nameBox.isFocused();
        super.init();
        nameBox = new EditBox(font, leftPos + 40, topPos + 30, 100, 12,
                Component.translatable("msg.label.name"));
        nameBox.setMaxLength(LandingPadMenu.MAX_NAME_LENGTH);
        nameBox.setValue(draft);
        nameBox.setResponder(name -> {
            if (!fillingName) {
                PacketDistributor.sendToServer(PacketMachine.create(menu.getMachineDimension(),
                        menu.getMachinePos(), (byte) 0,
                        buffer -> buffer.writeUtf(name, LandingPadMenu.MAX_NAME_LENGTH)));
            }
        });
        addRenderableWidget(nameBox);
        if (focused) setFocused(nameBox);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        // 编辑时保留草稿；失焦后显示服务端同步值，回填不反向发包。
        if (!nameBox.isFocused() && !nameBox.getValue().equals(menu.getPadName())) {
            fillingName = true;
            try {
                nameBox.setValue(menu.getPadName());
            } finally {
                fillingName = false;
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                nameBox.setFocused(false);
                return true;
            }
            if (nameBox.keyPressed(keyCode, scanCode, modifiers) || nameBox.canConsumeInput()) {
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, Component.translatable("msg.label.name"), 40, 20, 0x404040, false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        // 覆盖通用箱子背景中的额外槽位，只保留降落台的单槽。
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 69, 0xFFC6C6C6);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 25, topPos + 35, 0xFF373737);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + 25, topPos + 35, 0xFFFFFFFF);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + 24, topPos + 34, 0xFF8B8B8B);
    }
}
