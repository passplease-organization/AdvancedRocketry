package passplease.advancedRocketry.GUI;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ChemicalReactorScreen extends PrecisionMachineScreen {
    public ChemicalReactorScreen(LatheMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void renderProgress(GuiGraphics graphics, int x, int y) {
        graphics.blit(PROGRESS, x + 84, y + 17, 0, 0, 31, 66);
        int filled = menu.getProgress() * 49 / 1000;
        if (filled > 0) graphics.blit(PROGRESS, x + 88, y + 83 - filled, 31, 49 - filled, 23, filled);
        for (int i = 0; i < 4; i++) {
            int left = x + tankX(i);
            int height = 40 * menu.fluidAmount(i) / passplease.advancedRocketry.multiblock.MachineFluids.CAPACITY;
            graphics.fill(left, y + 21, left + 7, y + 63, 0xff404040);
            graphics.fill(left + 1, y + 62 - height, left + 6, y + 62, i < 2 ? 0xff50c1ef : 0xffe39843);
        }
    }

    private static int tankX(int i) { return (i < 2 ? 28 + (i % 2) * 48 : 139 + (i % 2) * 10); }

    @Override protected boolean overProgress(int mouseX, int mouseY) {
        return isHovering(84, 17, 31, 66, mouseX, mouseY);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < 4; i++) {
            if (!isHovering(tankX(i), 21, 7, 42, mouseX, mouseY)) continue;
            var label = Component.translatable(i < 2 ? "gui.advancedrocketry.chemicalreactor.input"
                    : "gui.advancedrocketry.chemicalreactor.output", 1 + i % 2, menu.fluidAmount(i));
            if (menu.fluidAmount(i) > 0) label.append(" ").append(menu.tankFluid(i).getFluidType().getDescription());
            graphics.renderTooltip(font, label, mouseX, mouseY);
        }
    }
}
