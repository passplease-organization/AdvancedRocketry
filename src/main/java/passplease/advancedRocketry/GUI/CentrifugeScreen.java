package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CentrifugeScreen extends PrecisionMachineScreen {
    public CentrifugeScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void renderProgress(GuiGraphics graphics, int x, int y) {
        graphics.blit(PROGRESS, x + 78, y + 17, 0, 0, 31, 66);
        int filled = menu.getProgress() * 49 / 1000;
        if (filled > 0) graphics.blit(PROGRESS, x + 82, y + 83 - filled, 31, 49 - filled, 23, filled);
        for (int i = 0; i < 8; i++) {
            int left = x + tankX(i);
            int height = 40 * menu.fluidAmount(i) / passplease.advancedRocketry.multiblock.MachineFluids.CAPACITY;
            graphics.fill(left, y + 34, left + 7, y + 76, 0xff404040);
            graphics.fill(left + 1, y + 75 - height, left + 6, y + 75, i == 0 ? 0xff50c1ef : 0xffe39843);
        }
    }

    private static int tankX(int i) { return i == 0 ? 31 : 110 + (i - 1) * 8; }

    @Override protected boolean overProgress(int mouseX, int mouseY) {
        return isHovering(78, 17, 31, 66, mouseX, mouseY);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < 8; i++) {
            if (!isHovering(tankX(i), 34, 7, 42, mouseX, mouseY)) continue;
            var label = Component.translatable(i == 0 ? "gui.advancedrocketry.chemicalreactor.input"
                    : "gui.advancedrocketry.chemicalreactor.output", Math.max(1, i), menu.fluidAmount(i));
            if (menu.fluidAmount(i) > 0) label.append(" ").append(menu.tankFluid(i).getFluidType().getDescription());
            graphics.renderTooltip(font, label, mouseX, mouseY);
        }
    }
}
