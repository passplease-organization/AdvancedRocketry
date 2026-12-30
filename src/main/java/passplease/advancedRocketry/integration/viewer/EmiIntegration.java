package passplease.advancedRocketry.integration.viewer;

import java.util.*;
import dev.emi.emi.api.*;
import dev.emi.emi.api.recipe.*;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import passplease.advancedRocketry.GUI.LatheMenu;

@EmiEntrypoint
public final class EmiIntegration implements EmiPlugin {
    @Override public void register(EmiRegistry registry) {
        var snapshot = GuideSync.current;
        var categories = new EnumMap<Process, EmiRecipeCategory>(Process.class);
        for (Process process : Process.values()) {
            var icon = EmiStack.of(process.icon());
            var category = new EmiRecipeCategory(process.id, icon) {
                @Override public Component getName() { return process.title(); }
            };
            categories.put(process, category);
            registry.addCategory(category);
            registry.addWorkstation(category, icon);
            if (process.menu != null && process != Process.CENTRIFUGE && process != Process.ELECTROLYSER)
                registry.addRecipeHandler(process.menu.get(), new Handler(process));
        }
        registry.removeEmiStacks(s -> Page.hidden(s.getItemStack()));
        var pages = SpecialPages.all();
        pages.addAll(Page.machines(registry.getRecipeManager().getRecipes()));
        for (var page : pages) registry.addRecipe(new Display(page, categories.get(page.process)));
        ViewerClick.emi = process -> EmiApi.displayRecipeCategory(categories.get(process));
        // EMI's registry is immutable after registration. Rebuild when chart visibility changes.
        GuideSync.refreshEmi = EmiReloadManager::reload;
        if (GuideSync.current != snapshot) Minecraft.getInstance().execute(EmiReloadManager::reload);
    }

    private static List<EmiStack> stacks(Page.Part part) {
        if (!part.fluid().isEmpty()) return List.of(EmiStack.of(part.fluid().getFluid(),
                part.fluid().getComponentsPatch(), part.count()));
        return part.items().stream().map(stack -> EmiStack.of(stack, stack.getCount())).toList();
    }

    private static EmiIngredient ingredient(Page.Part part) {
        var stacks = stacks(part);
        return stacks.size() == 1 ? stacks.getFirst() : EmiIngredient.of(stacks, part.count());
    }

    private static final class Display implements EmiRecipe {
        private final Page page;
        private final EmiRecipeCategory category;
        private final List<EmiIngredient> inputs, catalysts;
        private final List<EmiStack> outputs;

        Display(Page page, EmiRecipeCategory category) {
            this.page = page;
            this.category = category;
            inputs = page.inputs.stream().filter(p -> !p.catalyst()).map(EmiIntegration::ingredient).toList();
            catalysts = page.inputs.stream().filter(Page.Part::catalyst).map(EmiIntegration::ingredient).toList();
            outputs = page.outputs.stream().flatMap(p -> stacks(p).stream()).toList();
        }

        @Override public EmiRecipeCategory getCategory() { return category; }
        @Override public ResourceLocation getId() { return page.id; }
        @Override public RecipeHolder<?> getBackingRecipe() { return page.holder; }
        @Override public List<EmiIngredient> getInputs() { return inputs; }
        @Override public List<EmiIngredient> getCatalysts() { return catalysts; }
        @Override public List<EmiStack> getOutputs() { return outputs; }
        @Override public boolean supportsRecipeTree() { return page.tree; }
        @Override public boolean hideCraftable() { return !page.tree; }
        @Override public int getDisplayWidth() { return Page.WIDTH; }
        @Override public int getDisplayHeight() { return Page.HEIGHT; }

        @Override public void addWidgets(WidgetHolder widgets) {
            widgets.addDrawable(0, 0, Page.WIDTH, Page.HEIGHT, (graphics, mx, my, delta) -> page.draw(graphics));
            page.layout((part, output, x, y) -> {
                SlotWidget slot;
                if (page.sealing() && (output || part == page.inputs.getFirst())) {
                    var choices = stacks(part);
                    slot = widgets.add(new SlotWidget(choices.getFirst(), x, y) {
                        @Override public EmiIngredient getStack() {
                            return choices.get((int) (Util.getMillis() / 1500 % choices.size()));
                        }
                    });
                } else slot = widgets.addSlot(ingredient(part), x, y);
                if (output) slot.recipeContext(this);
                if (part.catalyst()) slot.catalyst(true);
                if (part.hint() != null) slot.appendTooltip(part.hint());
            });
        }
    }

    private record Handler(Process process) implements EmiRecipeHandler<LatheMenu> {
        @Override public EmiPlayerInventory getInventory(AbstractContainerScreen<LatheMenu> screen) {
            var menu = screen.getMenu();
            var stacks = new ArrayList<EmiStack>();
            for (int i = 0; i < menu.slots.size(); i++) {
                if (i >= menu.inputSlots() && i < menu.machineSlots()) continue;
                var stack = menu.getSlot(i).getItem();
                if (!stack.isEmpty()) stacks.add(EmiStack.of(stack));
            }
            return new EmiPlayerInventory(stacks);
        }
        @Override public boolean supportsRecipe(EmiRecipe recipe) {
            return recipe instanceof Display d && d.page.process == process && d.page.fillable();
        }
        private boolean fill(EmiRecipe recipe, EmiCraftContext<LatheMenu> context, boolean execute) {
            var player = Minecraft.getInstance().player;
            return player != null && supportsRecipe(recipe) && ((Display) recipe).page.fill(
                    context.getScreenHandler(), player, context.getAmount(), execute);
        }
        @Override public boolean canCraft(EmiRecipe recipe, EmiCraftContext<LatheMenu> context) {
            return fill(recipe, context, false);
        }
        @Override public boolean craft(EmiRecipe recipe, EmiCraftContext<LatheMenu> context) {
            if (!fill(recipe, context, true)) return false;
            Minecraft.getInstance().setScreen(context.getScreen());
            return true;
        }
        private static ClientTooltipComponent tip(Component text) { return ClientTooltipComponent.create(text.getVisualOrderText()); }
        @Override public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<LatheMenu> context) {
            if (!canCraft(recipe, context)) return List.of(tip(Page.text("missing")));
            var fluid = ((Display) recipe).page.missingFluid(context.getScreenHandler());
            var action = tip(Page.text("fill"));
            return fluid == null ? List.of(action) : List.of(action, tip(fluid));
        }
    }
}
