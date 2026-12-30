package passplease.advancedRocketry.GUI;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import passplease.advancedRocketry.item.ItemProjector;

public final class ProjectorScreen extends AbstractContainerScreen<ProjectorMenu> {
    private static final String KEY = "gui.advancedrocketry.projector.";
    private final List<FormattedCharSequence> materials = new ArrayList<>();
    private int page;
    private boolean listing;

    public ProjectorScreen(ProjectorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 228;
        imageHeight = 207;
    }

    @Override protected void init() {
        super.init();
        readMaterials();
        if (materials.isEmpty()) listing = false;
        showPage(0);
    }

    // Group identical sets even if different preview roles put different items first.
    private void readMaterials() {
        materials.clear();
        var tag = ItemProjector.data(minecraft.player.getMainHandItem());
        var palette = tag.getList("accepted", Tag.TAG_LIST);
        var choices = new ArrayList<Set<ResourceLocation>>();
        for (int i = 0; i < palette.size(); i++) {
            var group = new TreeSet<ResourceLocation>();
            for (var name : palette.getList(i)) {
                var id = ResourceLocation.tryParse(name.getAsString());
                if (id != null) BuiltInRegistries.BLOCK.getOptional(id).filter(b -> !b.defaultBlockState().isAir())
                        .ifPresent(b -> group.add(id));
            }
            choices.add(group);
        }
        var totals = new LinkedHashMap<Set<ResourceLocation>,Integer>();
        for (var entry : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            int index = ((net.minecraft.nbt.CompoundTag) entry).getInt("state");
            if (index >= 0 && index < choices.size() && !choices.get(index).isEmpty())
                totals.merge(choices.get(index), 1, Integer::sum);
        }
        totals.forEach((group, count) -> {
            var line = Component.literal(count + " × ").withColor(0xffd485);
            boolean first = true;
            for (var id : group) {
                if (!first) line.append(Component.literal(" / ").withColor(0x84b0c9));
                line.append(BuiltInRegistries.BLOCK.get(id).getName().copy().withColor(0xffffff));
                first = false;
            }
            materials.addAll(font.split(line, 206));
        });
    }

    private int pages() {
        return Math.max(1, listing ? (materials.size()+10)/11 : (menu.machines.size()+6)/7);
    }

    private void showPage(int delta) {
        clearWidgets();
        page = Math.clamp(page + delta, 0, pages()-1);
        if (!listing) for (int i = 0; i < 7 && page*7+i < menu.machines.size(); i++) {
            int index = page*7+i;
            var name = Component.translatable(menu.machines.get(index).toLanguageKey("block"));
            addRenderableWidget(Button.builder(name, b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId,index))
                    .bounds(leftPos+10,topPos+24+22*i,208,20).build());
        }
        addRenderableWidget(Button.builder(Component.literal("<"), b -> showPage(-1))
                .bounds(leftPos+10,topPos+180,32,20).build()).active = page > 0;
        addRenderableWidget(Button.builder(Component.literal(">"), b -> showPage(1))
                .bounds(leftPos+186,topPos+180,32,20).build()).active = page+1 < pages();
        if (!materials.isEmpty()) {
            addRenderableWidget(Button.builder(Component.translatable(KEY + (listing ? "machines" : "materials")), b -> {
                listing = !listing;
                page = 0;
                showPage(0);
            }).bounds(leftPos+46,topPos+180,90,20).build());
        }
    }

    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawCenteredString(font,listing ? Component.translatable(KEY+"materials") : title,114,9,0xffb6e9ff);
        g.drawCenteredString(font,(page+1)+" / "+pages(),materials.isEmpty() ? 114 : 161,186,0xffffffff);
        if (!listing) return;
        g.drawCenteredString(font,Component.translatable(KEY+"choice"),114,24,0xffa8deaf);
        for (int i=0; i<11 && page*11+i<materials.size(); i++)
            g.drawString(font,materials.get(page*11+i),11,41+i*12,0xffffffff);
    }

    @Override protected void renderBg(GuiGraphics g,float tick,int x,int y) {
        g.fill(leftPos,topPos,leftPos+228,topPos+207,0xff182838);
    }
}
