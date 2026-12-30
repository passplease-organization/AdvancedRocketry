package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

public class FluidTankScreen extends AbstractContainerScreen<FluidTankMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    public FluidTankScreen(FluidTankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageHeight = 166; inventoryLabelY = 74;
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 70);
        graphics.blit(BACKGROUND, leftPos, topPos + 70, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 7, topPos + 17, leftPos + 169, topPos + 73, 0xffc6c6c6);
        for (int y : new int[]{18, 54}) {
            graphics.fill(leftPos + 44, topPos + y - 1, leftPos + 62, topPos + y + 17, 0xff373737);
            graphics.fill(leftPos + 45, topPos + y, leftPos + 61, topPos + y + 16, 0xff8b8b8b);
        }
        graphics.fill(leftPos + 26, topPos + 18, leftPos + 39, topPos + 72, 0xff373737);
        var fluid = menu.getFluid();
        if (!fluid.isEmpty() && menu.getCapacity() > 0) {
            int height = (int) (54L * Math.clamp(menu.getAmount(), 0, menu.getCapacity()) / menu.getCapacity());
            int color = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid);
            graphics.fill(leftPos + 27, topPos + 72 - height, leftPos + 38, topPos + 72, color | 0xff000000);
        }
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick); renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(26, 18, 13, 54, mouseX, mouseY)) {
            var fluid = menu.getFluid();
            Component text = Component.translatable("gui.advancedrocketry.fluid_tank.amount", menu.getAmount(), menu.getCapacity());
            if (!fluid.isEmpty()) text = fluid.getHoverName().copy().append(": ").append(text);
            graphics.renderTooltip(font, text, mouseX, mouseY);
        }
    }
}
