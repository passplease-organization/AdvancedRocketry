package passplease.advancedRocketry.integration.viewer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.recipe.*;

/** Shared between recipe screens and the authoritative server transfer. */
record Inputs(Ingredient ingredient, int count, int slot, boolean catalyst, Predicate<ItemStack> filter) {
    boolean matches(ItemStack stack) { return !stack.isEmpty() && (ingredient == Ingredient.EMPTY || ingredient.test(stack)) && filter.test(stack); }

    static boolean armor(ItemStack stack, boolean chest) {
        return AirtightSeal.canSeal(stack) && (AirtightSeal.slot(stack) == EquipmentSlot.CHEST) == chest;
    }

    static List<Inputs> forRecipe(Recipe<?> recipe, boolean chest) {
        List<Inputs> needs = new ArrayList<>();
        switch (recipe) {
            case ChemicalReactorRecipe r when r.sealing() -> {
                // No registry enumeration on the server. The armor predicate tests the actual stack.
                needs.add(new Inputs(Ingredient.EMPTY, 1, 0, false, s -> armor(s, chest)));
                add(needs, Ingredient.of(BlockRegister.PIPE_SEAL.get()), 1);
                add(needs, Ingredient.of(AirtightSeal.SHEETS), 4);
                if (chest) add(needs, Ingredient.of(ItemRegister.SUPER_HIGH_PRESSURE_TANK.get()), 1);
            }
            case ChemicalReactorRecipe r -> r.item().ifPresent(i ->
                    needs.add(new Inputs(i.ingredient(), 1, 0, false, i::matches)));
            case PrecisionLaserEtcherRecipe r -> {
                materials(needs, r.ingredients());
                needs.add(new Inputs(r.catalyst(), 1, PrecisionLaserEtcherRecipe.LENS_SLOT, true,
                        stack -> stack.is(ItemRegister.ETCHER_LENSES)));
            }
            case PrecisionAssemblerRecipe r -> materials(needs, r.ingredients());
            case ElectricArcFurnaceRecipe r -> materials(needs, r.ingredients());
            case RollingMachineRecipe r -> add(needs, r.ingredient(), r.count());
            default -> recipe.getIngredients().forEach(i -> add(needs, i, 1));
        }
        return needs;
    }

    private static void materials(List<Inputs> needs, List<MachineMaterial> materials) {
        for (var m : materials) add(needs, m.ingredient(), m.count());
    }

    private static void add(List<Inputs> needs, Ingredient ingredient, int count) {
        needs.add(new Inputs(ingredient, count, needs.size(), false, stack -> true));
    }
}
