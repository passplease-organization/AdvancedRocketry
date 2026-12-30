package passplease.advancedRocketry.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.Constants;

import java.util.Objects;

/** 单个材料方块对应的物品输入换取一个产物堆；黑曜石底座和活塞动作由机器负责。 */
public class PlatePressRecipe implements Recipe<PlatePressRecipe.PlatePressRecipeInput> {
    private static final PlatePressRecipeSerializer SERIALIZER = new PlatePressRecipeSerializer();

    private final Ingredient ingredient;
    private final ItemStack result;

    public PlatePressRecipe(Ingredient ingredient, ItemStack result) {
        this.ingredient = Objects.requireNonNull(ingredient, "ingredient");
        Objects.requireNonNull(result, "result");
        if (ingredient.isEmpty()) throw new IllegalArgumentException("Plate press ingredient must not be empty");
        if (result.isEmpty() || result.getCount() > result.getMaxStackSize()) {
            throw new IllegalArgumentException("Plate press result must be a nonempty stack within its stack limit");
        }
        this.result = result.copy();
    }

    @Override
    public boolean matches(PlatePressRecipeInput input, Level level) {
        return !input.getItem(0).isEmpty() && ingredient.test(input.getItem(0));
    }

    @Override
    public ItemStack assemble(PlatePressRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 1 && height >= 1;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(ingredient);
        return ingredients;
    }

    @Override
    public RecipeSerializer<PlatePressRecipe> getSerializer() {
        return RecipeRegister.PRESS_SERIALIZER.get();
    }

    public static PlatePressRecipeSerializer serializer(){
        return SERIALIZER;
    }

    @Override
    public RecipeType<PlatePressRecipe> getType() {
        return RecipeRegister.PRESS_RECIPE.get();
    }

    public static class PlatePressRecipeInput implements RecipeInput{
        private final ItemStack input;

        public PlatePressRecipeInput(ItemStack input) {
            this.input = Objects.requireNonNull(input, "input").copy();
        }

        @Override
        public ItemStack getItem(int index) {
            if (index != 0) throw new IllegalArgumentException("Plate press has only input slot 0, got " + index);
            return input;
        }

        @Override
        public int size() {
            return 1;
        }
    }

    public static class PlatePressRecipeSerializer implements RecipeSerializer<PlatePressRecipe>{
        private static final MapCodec<PlatePressRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, PlatePressRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, PlatePressRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.ingredient,
                ItemStack.STREAM_CODEC, recipe -> recipe.result,
                PlatePressRecipe::new
        );

        @Override
        public MapCodec<PlatePressRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, PlatePressRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }

    /**
     * 小型压板机（advancedrocketry:plate_press）的机器配方生成器。
     *
     * <p>规则来自 1.16.5 分支的 {@code data/advancedrocketry/recipes/autogen/crusher_*.json}：
     * 材料块 → 4 张 plate，矿石 → 2 份 dust。输入沿用 1.21 的 {@code c:} 公共标签，
     * 产物取 plate / dust 在 1.21 的等价物品。产物来自其它模组时附加 {@code neoforge:item_exists}，
     * 目标模组未安装时该配方不会被加载，也不会引用不存在的物品 ID。
     *
     * 外部物品存在时优先使用它，否则由同一输入的本地配方接替。
     */
    public static final class PlatePressRecipeProvider {
        public static void buildRecipes(RecipeOutput output, HolderLookup.Provider registries) {
            HolderLookup<Item> items = registries.lookupOrThrow(Registries.ITEM);

            for (String metal : java.util.List.of("iron", "gold", "copper", "tin", "steel", "titanium",
                    "aluminum", "iridium", "titanium_aluminide", "titanium_iridium")) {
                String preferred = switch (metal) {
                    case "iron", "copper" -> "create:" + metal + "_sheet";
                    case "gold" -> "create:golden_sheet";
                    case "titanium" -> "anvilcraft:titanium_pressure_plate";
                    default -> null;
                };
                press(output, items, "block_" + metal, "storage_blocks/" + metal, metal + "_plate", 4, preferred);
            }
            for (String metal : java.util.List.of("iron", "gold", "copper"))
                press(output, items, "ore_" + metal, "ores/" + metal, metal + "_dust", 2, "mekanism:dust_" + metal);
            for (String metal : java.util.List.of("tin", "aluminum", "iridium"))
                press(output, items, "ore_" + metal, "ores/" + metal, metal + "_dust", 2, null);
            press(output, items, "ore_dilithium", "ores/dilithium", "dilithium_dust", 2, null);
            press(output, items, "ore_rutile", "ores/rutile", "titanium_dust", 2, null);
        }

        private static void press(RecipeOutput output, HolderLookup<Item> items, String name, String tag,
                           String local, int count, String preferred) {
            Ingredient input = Ingredient.of(common(tag));
            Item fallback = items.getOrThrow(ResourceKey.create(Registries.ITEM,
                    ResourceLocation.fromNamespaceAndPath(Constants.MODID, local))).value();
            if (preferred != null) {
                ResourceLocation id = ResourceLocation.parse(preferred);
                // External IDs live in main resources so datagen without the optional mods
                // cannot erase the preferred recipes from the distributed pack.
                var exists = new net.neoforged.neoforge.common.conditions.ItemExistsCondition(id);
                output = output.withConditions(new net.neoforged.neoforge.common.conditions.NotCondition(exists));
                name += "_fallback";
            }
            output.accept(recipeId(name), new PlatePressRecipe(input, new ItemStack(fallback, count)), null);
        }

        private static ResourceLocation recipeId(String name) {
            return ResourceLocation.fromNamespaceAndPath(Constants.MODID, "plate_press/" + name);
        }

        private static TagKey<Item> common(String path) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
        }
    }
}
