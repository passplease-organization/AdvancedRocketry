package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** 单槽和玩家背包；旧制导计算机没有额外按钮或文本输入。 */
public class GuidanceComputerScreen extends AbstractContainerScreen<GuidanceComputerMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace(
            "textures/gui/container/generic_54.png");

    @Override protected void init() {
        super.init();
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("facility.ar.chart"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                .bounds(leftPos + 32, topPos + 18, 132, 18).build());
    }
    public GuidanceComputerScreen(GuidanceComputerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = 74;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 69, 0xFFC6C6C6);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 25, topPos + 35, 0xFF373737);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + 25, topPos + 35, 0xFFFFFFFF);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + 24, topPos + 34, 0xFF8B8B8B);
    }

    @Override protected void renderLabels(GuiGraphics g, int x, int y) {
        super.renderLabels(g, x, y);
        var stack = menu.getSlot(0).getItem();
        var plan = passplease.advancedRocketry.rocket.FlightPlan.read(stack.getOrDefault(
                net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY)
                .copyTag().getCompound(passplease.advancedRocketry.rocket.FlightPlan.KEY));
        var line = plan.map(p -> Component.literal(p.station() > 0 ? "#" + p.station()
                : p.target() + "  X " + p.x() + "  Z " + p.z())).orElseGet(() -> Component.literal(
                        stack.isEmpty() ? Component.translatable("facility.ar.planet_chip").getString() : stack.getHoverName().getString()));
        if (stack.is(passplease.advancedRocketry.item.ItemRegister.SATELLITE_CHIP.get())) {
            var id = stack.get(passplease.advancedRocketry.item.ItemRegister.SATELLITE_ID.get());
            if (id != null) line = Component.translatable("facility.ar.recover", id);
        }
        g.drawWordWrap(font, line, 9, 40, 158, 0x303030);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
