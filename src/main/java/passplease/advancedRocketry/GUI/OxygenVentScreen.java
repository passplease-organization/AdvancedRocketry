package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.network.PacketMachine;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

public class OxygenVentScreen extends AbstractContainerScreen<OxygenVentMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private Button redstone;
    private Button trace;

    public OxygenVentScreen(OxygenVentMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        super.init();
        redstone = addRenderableWidget(Button.builder(modeLabel(), button -> {
            int mode = (menu.getMode() + 1) % TileOxygenVent.RedstoneMode.values().length;
            PacketDistributor.sendToServer(PacketMachine.create(menu.getMachineDimension(), menu.getMachinePos(),
                    TileOxygenVent.PACKET_REDSTONE_ID, buffer -> buffer.writeByte(mode)));
        }).bounds(leftPos + 80, topPos + 20, 88, 20).build());
        trace = addRenderableWidget(Button.builder(traceLabel(), button ->
                PacketDistributor.sendToServer(PacketMachine.create(menu.getMachineDimension(), menu.getMachinePos(),
                        TileOxygenVent.PACKET_TRACE_ID, buffer -> buffer.writeBoolean(!menu.isTraceAllowed()))))
                .bounds(leftPos + 80, topPos + 44, 88, 20).build());
    }

    private Component traceLabel() {
        return Component.translatable("msg.vent.trace").append(": ")
                .append(Component.translatable(menu.isTraceAllowed() ? "options.on" : "options.off"));
    }

    private Component modeLabel() {
        String suffix = switch (menu.getMode()) { case 1 -> "ignore"; case 2 -> "low"; default -> "high"; };
        return Component.translatable("gui.advancedrocketry.oxygenvent.redstone_" + suffix);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        redstone.setMessage(modeLabel());
        trace.setMessage(traceLabel());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 74, 0xFFC6C6C6);
        drawSlot(graphics, 52, 20);
        drawSlot(graphics, 52, 57);
        drawGauge(graphics, 18, menu.getEnergy(), TileOxygenVent.ENERGY_CAPACITY, 0xFFDB3F2F);
        drawGauge(graphics, 32, menu.getOxygen(), TileOxygenVent.TANK_CAPACITY, 0xFF6CE2FF);
    }

    private void drawSlot(GuiGraphics graphics, int x, int y) {
        graphics.fill(leftPos + x - 1, topPos + y - 1, leftPos + x + 17, topPos + y + 17, 0xFF373737);
        graphics.fill(leftPos + x, topPos + y, leftPos + x + 17, topPos + y + 17, 0xFFFFFFFF);
        graphics.fill(leftPos + x, topPos + y, leftPos + x + 16, topPos + y + 16, 0xFF8B8B8B);
    }

    private void drawGauge(GuiGraphics graphics, int x, int amount, int capacity, int color) {
        int height = (int) (48L * Math.clamp(amount, 0, capacity) / capacity);
        graphics.fill(leftPos + x, topPos + 20, leftPos + x + 10, topPos + 68, 0xFF373737);
        graphics.fill(leftPos + x, topPos + 68 - height, leftPos + x + 10, topPos + 68, color);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(18, 20, 10, 48, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.advancedrocketry.oxygenvent.energy",
                    menu.getEnergy(), TileOxygenVent.ENERGY_CAPACITY), mouseX, mouseY);
        } else if (isHovering(32, 20, 10, 48, mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.advancedrocketry.oxygenvent.oxygen",
                    menu.getOxygen(), TileOxygenVent.TANK_CAPACITY), mouseX, mouseY);
        }
    }
}
