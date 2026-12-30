package passplease.advancedRocketry.integration.viewer;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.material.Materials;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.recipe.*;

/** Viewer-neutral client model. A slot contains alternatives, never a list of simultaneous inputs. */
final class Page {
    private static final ResourceLocation PROGRESS = ResourceLocation.parse("advancedrocketry:textures/gui/progressbars/progressbars.png");
    static final int WIDTH = 166, HEIGHT = 102;
    record Part(List<ItemStack> items, FluidStack fluid, boolean catalyst, Component hint) {
        int count() { return items.isEmpty() ? fluid.getAmount() : items.getFirst().getCount(); }
        static Part of(List<ItemStack> stacks, boolean tool, Component hint) {
            return new Part(stacks, FluidStack.EMPTY, tool, hint);
        }
    }
    final Process process;
    final ResourceLocation id;
    final RecipeHolder<?> holder;
    final boolean chest;
    final List<Part> inputs = new ArrayList<>(), outputs = new ArrayList<>();
    final List<Component> notes = new ArrayList<>();
    int ticks, power;
    boolean tree;

    Page(Process process, ResourceLocation id, RecipeHolder<?> holder, boolean chest) {
        this.process = process;
        this.id = id;
        this.holder = holder;
        this.chest = chest;
        tree = holder != null && process != Process.CENTRIFUGE;
    }

    static Component text(String key, Object... args) {
        return Component.translatable("viewer.advancedrocketry." + key, args);
    }

    static boolean hidden(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (Materials.replacement(stack.getItem()) != stack.getItem()) return true;
        if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("advancedrocketry")) return false;
        if (stack.has(ItemRegister.SATELLITE_ID.get()) || stack.has(ItemRegister.SUIT_OXYGEN.get())
                || stack.has(ItemRegister.FLUID_CONTENT.get())) return true;
        boolean dynamic = stack.is(ItemRegister.SATELLITE.get()) || stack.is(ItemRegister.STATION_MODULE.get())
                || stack.is(ItemRegister.STATION_CHIP.get()) || stack.is(ItemRegister.PLANET_CHIP.get())
                || stack.is(ItemRegister.SPACE_ELEVATOR_CHIP.get()) || stack.is(ItemRegister.ASTEROID_CHIP.get())
                || stack.is(ItemRegister.DATA_UNIT.get()) || stack.is(ItemRegister.JETPACK.get());
        return dynamic && !ItemStack.isSameItemSameComponents(stack, stack.getItem().getDefaultInstance());
    }

    Page note(Component note) { notes.add(note); return this; }
    Page tool(ItemLike item) { inputs.add(Part.of(List.of(new ItemStack(item)), true, text("tool"))); return this; }
    Page input(ItemLike item) { inputs.add(Part.of(List.of(new ItemStack(item)), false, null)); return this; }
    Page output(ItemStack stack, Component hint) {
        if (!stack.isEmpty()) outputs.add(Part.of(List.of(stack), false, hint));
        return this;
    }

    void fluid(FluidStack stack, boolean output) {
        if (!stack.isEmpty()) (output ? outputs : inputs).add(new Part(List.of(), stack, false,
                Component.literal(stack.getAmount() + " mB")));
    }

    private void cost(int time, int fe) { ticks = time; power = fe; }

    static List<Page> machines(Collection<RecipeHolder<?>> recipes) {
        return machines(recipes, EnumSet.allOf(Process.class));
    }

    static List<Page> machines(Collection<RecipeHolder<?>> recipes, Set<Process> requested) {
        var pages = new ArrayList<Page>();
        var level = Minecraft.getInstance().level;
        if (level == null) return pages;
        var info = GuideSync.current;
        for (var holder : recipes) {
            var recipe = holder.value();
            var process = Process.of(recipe.getType());
            if (process == null || !requested.contains(process) || recipe.isIncomplete()) continue;
            if (recipe instanceof CuttingMachineRecipe r && r.vanillaWood() && info.contains("wood") && !info.getBoolean("wood")) continue;
            boolean sealing = recipe instanceof ChemicalReactorRecipe r && r.sealing();
            for (int n = 0; n < (sealing ? 2 : 1); n++) {
                boolean chest = n == 1;
                var page = new Page(process, sealing ? holder.id().withSuffix(chest ? "/chest" : "/other") : holder.id(), holder, chest);
                for (var need : Inputs.forRecipe(recipe, chest)) {
                    List<ItemStack> examples;
                    if (sealing && need.slot() == 0) {
                        examples = BuiltInRegistries.ITEM.stream().map(item -> item.getDefaultInstance())
                                .filter(need::matches).toList();
                        page.outputs.add(Part.of(examples.stream().map(s -> AirtightSeal.apply(s, level.registryAccess())).toList(), false, text("seal")));
                        page.tree = false;
                    } else {
                        examples = Arrays.stream(need.ingredient().getItems()).map(s -> {
                            var copy = s.copyWithCount(need.count());
                            if (recipe instanceof ChemicalReactorRecipe r) r.item().flatMap(ChemicalReactorRecipe.Reactant::damage).ifPresent(copy::setDamageValue);
                            return copy;
                        }).filter(need::matches).toList();
                    }
                    page.inputs.add(Part.of(examples, need.catalyst(), need.catalyst() ? text("tool") : null));
                }
                if (page.inputs.stream().anyMatch(p -> p.items.isEmpty())) continue;
                switch (recipe) {
                    case PlatePressRecipe r -> page.tool(Items.OBSIDIAN).note(text("press"));
                    case LatheRecipe r -> page.cost(r.ticks(), r.energyPerTick());
                    case CuttingMachineRecipe r -> page.cost(r.ticks(), r.energyPerTick());
                    case ElectricArcFurnaceRecipe r -> page.cost(r.ticks(), r.energyPerTick());
                    case PrecisionAssemblerRecipe r -> page.cost(r.ticks(), r.energyPerTick());
                    case PrecisionLaserEtcherRecipe r -> page.cost(r.ticks(), r.energyPerTick());
                    case RollingMachineRecipe r -> {
                        page.cost(r.ticks(), r.energyPerTick());
                        page.fluid(r.fluid(), false);
                    }
                    case ElectrolyserRecipe r -> {
                        page.cost(r.ticks(), r.energyPerTick());
                        page.fluid(r.input(), false);
                        page.fluid(r.first(), true);
                        page.fluid(r.second(), true);
                    }
                    case CrystallizerRecipe r -> {
                        page.cost(r.ticks(), r.energyPerTick());
                        page.fluid(r.fluidInput(), false);
                        page.fluid(r.fluidOutput(), true);
                        if (info.getFloat("gravity") != 0) page.note(text("gravity", info.getFloat("gravity")));
                    }
                    case ChemicalReactorRecipe r -> {
                        page.cost(r.ticks(), r.energyPerTick());
                        r.fluids().forEach(f -> page.fluid(f.stack(), false));
                        r.products().forEach(f -> page.fluid(f.stack(), true));
                        r.results().forEach(s -> page.output(s, null));
                        if (sealing) page.note(text("seal"));
                    }
                    case CentrifugeRecipe r -> {
                        page.cost(r.ticks(), r.energyPerTick());
                        page.fluid(r.input().stack(), false);
                        r.fluidOutputs().forEach(f -> page.fluid(f.stack(), true));
                        var pool = r.outputs().stream().filter(o -> !o.representative().isEmpty()).toList();
                        long total = pool.stream().mapToLong(CentrifugeRecipe.Output::weight).sum();
                        for (var o : pool) {
                            double probability = (double) o.weight() / total;
                            page.output(o.representative(), text("chance", percent(probability),
                                    String.format(Locale.ROOT, "%.3f", probability * r.rolls()),
                                    percent(1 - Math.pow(1 - probability, r.rolls()))));
                        }
                        page.note(text("rolls", r.rolls()));
                    }
                    default -> { continue; }
                }
                if (page.outputs.isEmpty()) page.output(recipe.getResultItem(level.registryAccess()), null);
                if (!page.outputs.isEmpty()) page.append(pages);
            }
        }
        return pages;
    }

    static String percent(double p) { return String.format(Locale.ROOT, "%.2f%%", 100 * p); }

    void append(List<Page> pages) {
        if (outputs.size() <= 12) { pages.add(this); return; }
        for (int i = 0; i < outputs.size(); i += 12) {
            var part = new Page(process, id.withSuffix("/page_" + i / 12), holder, chest);
            part.cost(ticks, power);
            part.tree = false;
            part.notes.addAll(notes);
            part.inputs.addAll(inputs);
            part.outputs.addAll(outputs.subList(i, Math.min(i + 12, outputs.size())));
            pages.add(part);
        }
    }

    boolean sealing() { return holder != null && holder.value() instanceof ChemicalReactorRecipe r && r.sealing(); }

    boolean fillable() {
        return process.menu != null && inputs.stream().anyMatch(p -> !p.items.isEmpty());
    }

    Component missingFluid(LatheMenu menu) {
        int mask = 0;
        for (var part : inputs) {
            if (part.fluid.isEmpty()) continue;
            boolean found = false;
            for (int i = 0; i < (process == Process.CHEMICAL_REACTOR ? 2 : 1); i++) {
                if ((mask & (1 << i)) == 0 && menu.tankFluid(i) == part.fluid.getFluid()
                        && menu.fluidAmount(i) >= part.count()) {
                    mask |= 1 << i;
                    found = true;
                    break;
                }
            }
            if (!found) return text("fluid", part.fluid.getHoverName(), part.count());
        }
        return null;
    }

    boolean fill(LatheMenu menu, Player player, int amount, boolean execute) {
        if (!fillable() || holder == null || FillMachine.plan(menu, holder, chest, player, 1) == null) return false;
        if (execute) {
            PacketDistributor.sendToServer(new FillMachine(menu.containerId, holder.id(), chest, Math.clamp(amount, 1, 64)));
            var message = missingFluid(menu);
            if (message != null) player.displayClientMessage(message, true);
        }
        return true;
    }

    interface Placement { void slot(Part part, boolean output, int x, int y); }

    void layout(Placement view) {
        for (var list : List.of(inputs, outputs)) {
            boolean out = list == outputs;
            int cols = out ? 4 : 3;
            for (int i = 0; i < list.size(); i++) {
                int row = i / cols;
                int width = Math.min(cols, list.size() - row * cols);
                int center = inputs.isEmpty() || outputs.isEmpty() ? WIDTH / 2 : out ? 126 : 30;
                int x = center - width * 10 + (i % cols) * 20;
                int y = 31 - Math.ceilDiv(list.size(), cols) * 10 + row * 20;
                view.slot(list.get(i), out, x, y);
            }
        }
    }

    void draw(GuiGraphics graphics) {
        if (!inputs.isEmpty() && !outputs.isEmpty()) {
            graphics.blit(PROGRESS, 61, 29, 185, 24, 23, 4);
            int width = ticks == 0 ? 23 : (int) (23 * (net.minecraft.Util.getMillis() % 2000) / 2000);
            if (width > 0) graphics.blit(PROGRESS, 61, 29, 185, 28, width, 4);
        }
        int y = 64;
        if (ticks > 0) {
            line(graphics, Component.literal(ticks + " t  ·  " + power + " FE/t  ·  " + (long) ticks * power + " FE"), y);
            y += 11;
        }
        for (var note : notes) { line(graphics, note, y); y += 11; }
        var player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof LatheMenu menu && process.accepts(menu)) {
            var missing = missingFluid(menu);
            if (missing != null) line(graphics, missing, y);
        }
    }

    private static void line(GuiGraphics graphics, Component text, int y) {
        var font = Minecraft.getInstance().font;
        float scale = Math.min(1f, (WIDTH - 4f) / Math.max(1, font.width(text)));
        graphics.pose().pushPose();
        graphics.pose().translate(2, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, 0xff383838, false);
        graphics.pose().popPose();
    }
}
