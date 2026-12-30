package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import passplease.advancedRocketry.network.PacketMachine;
import passplease.advancedRocketry.tile.station.TileDockingPort;

public class DockingPortScreen extends AbstractContainerScreen<DockingPortMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private EditBox myId;
    private EditBox targetId;
    private boolean filling;

    public DockingPortScreen(DockingPortMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        String ownDraft = myId == null ? menu.getMyId() : myId.getValue();
        String targetDraft = targetId == null ? menu.getTargetId() : targetId.getValue();
        boolean ownFocus = myId != null && myId.isFocused();
        boolean targetFocus = targetId != null && targetId.isFocused();
        super.init();
        myId = createBox(30, "msg.dockingport.me", ownDraft, (byte) 0);
        targetId = createBox(60, "msg.dockingport.target", targetDraft, (byte) 1);
        if (ownFocus) setFocused(myId); else if (targetFocus) setFocused(targetId);
    }

    private EditBox createBox(int y, String key, String value, byte id) {
        EditBox box = new EditBox(font, leftPos + 20, topPos + y, 100, 12, Component.translatable(key));
        box.setMaxLength(TileDockingPort.MAX_ID_LENGTH);
        box.setValue(value);
        box.setResponder(text -> {
            if (!filling) PacketDistributor.sendToServer(PacketMachine.create(menu.getMachineDimension(),
                    menu.getMachinePos(), id, buffer -> buffer.writeUtf(text, TileDockingPort.MAX_ID_LENGTH)));
        });
        return addRenderableWidget(box);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        filling = true;
        try {
            if (!myId.isFocused() && !myId.getValue().equals(menu.getMyId())) myId.setValue(menu.getMyId());
            if (!targetId.isFocused() && !targetId.getValue().equals(menu.getTargetId())) targetId.setValue(menu.getTargetId());
        } finally {
            filling = false;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        EditBox focused = myId.isFocused() ? myId : targetId.isFocused() ? targetId : null;
        if (focused != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                setFocused(null);
                focused.setFocused(false);
                return true;
            }
            if (focused.keyPressed(keyCode, scanCode, modifiers) || focused.canConsumeInput()) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, Component.translatable("msg.dockingport.me"), 20, 20, 0x404040, false);
        graphics.drawString(font, Component.translatable("msg.dockingport.target"), 20, 50, 0x404040, false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 74, 0xFFC6C6C6);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
