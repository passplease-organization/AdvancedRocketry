package passplease.advancedRocketry.integration.viewer;

import java.util.*;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.*;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import passplease.advancedRocketry.GUI.LatheMenu;

@JeiPlugin
public final class JeiIntegration implements IModPlugin {
    private final Map<Process, Category> categories = new EnumMap<>(Process.class);
    private final Map<Process, List<Page>> registered = new EnumMap<>(Process.class);
    private IJeiRuntime runtime;
    private net.minecraft.nbt.CompoundTag snapshot;

    @Override public ResourceLocation getPluginUid() { return ResourceLocation.parse("advancedrocketry:machines"); }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        for (Process process : Process.values()) {
            var category = new Category(process, new RecipeType<>(process.id, Page.class), gui.createDrawableItemStack(process.icon()));
            categories.put(process, category);
            registration.addRecipeCategories(category);
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        categories.forEach((process, category) -> registration.addRecipeCatalyst(process.icon(), category.type));
    }

    private List<Page> pages() {
        var level = Minecraft.getInstance().level;
        var result = SpecialPages.all();
        if (level != null) result.addAll(Page.machines(level.getRecipeManager().getRecipes()));
        return result;
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        snapshot = GuideSync.current;
        var pages = pages();
        categories.forEach((process, category) -> {
            var list = pages.stream().filter(p -> p.process == process).toList();
            registered.put(process, list);
            registration.addRecipes(category.type, list);
        });
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        this.runtime = runtime;
        var ingredients = runtime.getIngredientManager();
        var hidden = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK).stream().filter(Page::hidden).toList();
        if (!hidden.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
        ViewerClick.jei = process -> runtime.getGuiRuntime().getRecipesGui().showTypes(List.of(categories.get(process).type));
        GuideSync.refreshJei = this::refresh;
        refresh();
    }

    private void refresh() {
        if (runtime == null || snapshot == GuideSync.current) return;
        var previous = snapshot;
        snapshot = GuideSync.current;
        var manager = runtime.getRecipeManager();
        var changed = EnumSet.noneOf(Process.class);
        if (!Objects.equals(previous.get("wood"), snapshot.get("wood"))) changed.add(Process.CUTTING_MACHINE);
        if (!Objects.equals(previous.get("gravity"), snapshot.get("gravity"))) changed.add(Process.CRYSTALLIZER);
        if (!Objects.equals(previous.get("fuels"), snapshot.get("fuels"))) changed.add(Process.FUEL);
        if (!Objects.equals(previous.get("warp"), snapshot.get("warp"))) changed.add(Process.WARP);
        for (String key : List.of("burn", "default", "power"))
            if (!Objects.equals(previous.get(key), snapshot.get(key))) changed.add(Process.BLACK_HOLE);
        if (!Objects.equals(previous.get("ores"), snapshot.get("ores"))) changed.add(Process.LASER);
        if (!Objects.equals(previous.get("gases"), snapshot.get("gases"))) changed.add(Process.GAS);
        if (changed.isEmpty()) return;
        var pages = SpecialPages.all();
        var level = Minecraft.getInstance().level;
        if (level != null) pages.addAll(Page.machines(level.getRecipeManager().getRecipes(), changed));
        for (var process : changed) {
            var type = categories.get(process).type;
            var list = pages.stream().filter(p -> p.process == process).toList();
            manager.hideRecipes(type, registered.getOrDefault(process, List.of()));
            manager.addRecipes(type, list);
            registered.put(process, list);
        }
    }

    @Override public void onRuntimeUnavailable() {
        runtime = null;
        ViewerClick.jei = null;
        GuideSync.refreshJei = () -> {};
        registered.clear();
    }

    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        categories.forEach((process, category) -> {
            if (process.menu != null && process != Process.CENTRIFUGE && process != Process.ELECTROLYSER)
                registration.addRecipeTransferHandler(new Transfer(category, registration.getTransferHelper()), category.type);
        });
    }

    private record Transfer(Category category, IRecipeTransferHandlerHelper helper)
            implements IRecipeTransferHandler<LatheMenu, Page> {
        @Override public Class<LatheMenu> getContainerClass() { return LatheMenu.class; }
        @Override public Optional<MenuType<LatheMenu>> getMenuType() { return Optional.of(category.process.menu.get()); }
        @Override public RecipeType<Page> getRecipeType() { return category.type; }
        @Override public IRecipeTransferError transferRecipe(IRecipeTransferContext<Page, LatheMenu> context,
                                                             boolean transfer) {
            return fill(context.getContainer(), context.getRecipe(), context.getPlayer(), context.isMaxTransfer(), transfer);
        }

        // Still abstract in the pinned JEI version, even with the context overload implemented.
        @SuppressWarnings("removal")
        @Override public IRecipeTransferError transferRecipe(LatheMenu menu, Page page, IRecipeSlotsView slots,
                                                             Player player, boolean max, boolean transfer) {
            return fill(menu, page, player, max, transfer);
        }

        private IRecipeTransferError fill(LatheMenu menu, Page page, Player player, boolean max, boolean transfer) {
            if (!page.fillable() || !page.process.accepts(menu)) return helper.createInternalError();
            if (page.fill(menu, player, max ? 64 : 1, transfer)) return null;
            return helper.createUserErrorWithTooltip(Page.text("missing"));
        }
    }

    private record Category(Process process, RecipeType<Page> type, IDrawable icon) implements IRecipeCategory<Page> {
        @Override public RecipeType<Page> getRecipeType() { return type; }
        @Override public Component getTitle() { return process.title(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return Page.WIDTH; }
        @Override public int getHeight() { return Page.HEIGHT; }
        @Override public ResourceLocation getRegistryName(Page page) { return page.id; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Page page, IFocusGroup focuses) {
            List<IRecipeSlotBuilder> linked = new ArrayList<>();
            page.layout((part, out, x, y) -> {
                var role = out ? RecipeIngredientRole.OUTPUT : part.catalyst() ? RecipeIngredientRole.CATALYST : RecipeIngredientRole.INPUT;
                var slot = layout.addSlot(role, x + 1, y + 1).setStandardSlotBackground();
                if (!part.fluid().isEmpty()) slot.addFluidStack(part.fluid().getFluid(), part.count(), part.fluid().getComponentsPatch())
                        .setFluidRenderer(part.count(), false, 16, 16);
                else slot.addItemStacks(part.items());
                if (part.hint() != null) slot.addRichTooltipCallback((view, tip) -> tip.add(part.hint()));
                if (page.sealing() && (out || page.inputs.getFirst() == part)) linked.add(slot);
            });
            if (linked.size() == 2) layout.createFocusLink(linked.getFirst(), linked.getLast());
        }
        @Override public void draw(Page page, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            page.draw(graphics);
        }
    }
}
