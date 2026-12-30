package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.conditions.NotCondition;
import net.neoforged.neoforge.common.conditions.TagEmptyCondition;
import passplease.advancedRocketry.item.ItemRegister;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public record PrecisionAssemblerRecipe(List<MachineMaterial> ingredients, ItemStack result,
                                       int ticks, int energyPerTick) implements Recipe<PrecisionAssemblerRecipe.Input> {
    public static final int INPUTS = 5;
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public PrecisionAssemblerRecipe {
        ingredients = List.copyOf(ingredients);
        if (ingredients.isEmpty() || ingredients.size() > INPUTS || result.isEmpty()
                || result.getCount() > result.getMaxStackSize() || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000)
            throw new IllegalArgumentException("Invalid assembler recipe");
        result = result.copy();
    }

    public record Input(ItemStack first, ItemStack second, ItemStack third, ItemStack fourth, ItemStack fifth) implements RecipeInput {
        public Input(ItemStack first, ItemStack second, ItemStack third) {
            this(first, second, third, ItemStack.EMPTY, ItemStack.EMPTY);
        }
        @Override public int size() { return INPUTS; }
        @Override public ItemStack getItem(int index) {
            return switch (index) {
                case 0 -> first;
                case 1 -> second;
                case 2 -> third;
                case 3 -> fourth;
                case 4 -> fifth;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }
    }

    public int[] costs(Input input) {
        return MachineMaterial.costs(ingredients, input, INPUTS);
    }

    @Override public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        var list = net.minecraft.core.NonNullList.<Ingredient>create();
        for (var material : ingredients) list.add(material.ingredient());
        return list;
    }

    @Override public ItemStack result() { return result.copy(); }
    @Override public boolean matches(Input input, Level level) { return costs(input) != null; }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= ingredients.size(); }
    @Override public RecipeSerializer<PrecisionAssemblerRecipe> getSerializer() { return RecipeRegister.PRECISION_ASSEMBLER_SERIALIZER.get(); }
    @Override public RecipeType<PrecisionAssemblerRecipe> getType() { return RecipeRegister.PRECISION_ASSEMBLER_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<PrecisionAssemblerRecipe> {
        private static final MapCodec<PrecisionAssemblerRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                MachineMaterial.CODEC.listOf(1, INPUTS).fieldOf("ingredients").forGetter(PrecisionAssemblerRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(PrecisionAssemblerRecipe::result),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ticks").forGetter(PrecisionAssemblerRecipe::ticks),
                Codec.intRange(1, 100000).fieldOf("energy_per_tick").forGetter(PrecisionAssemblerRecipe::energyPerTick)
        ).apply(instance, PrecisionAssemblerRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, PrecisionAssemblerRecipe> STREAM = StreamCodec.composite(
                MachineMaterial.STREAM.apply(ByteBufCodecs.list(INPUTS)), PrecisionAssemblerRecipe::ingredients,
                ItemStack.STREAM_CODEC, PrecisionAssemblerRecipe::result,
                ByteBufCodecs.VAR_INT, PrecisionAssemblerRecipe::ticks,
                ByteBufCodecs.VAR_INT, PrecisionAssemblerRecipe::energyPerTick, PrecisionAssemblerRecipe::new);
        @Override public MapCodec<PrecisionAssemblerRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, PrecisionAssemblerRecipe> streamCodec() { return STREAM; }
    }

    public static void generate(RecipeOutput output) {
        output.accept(ResourceLocation.parse("advancedrocketry:precisionassembler/beaconfinder"),
                new PrecisionAssemblerRecipe(List.of(
                        new MachineMaterial(Ingredient.of(ItemRegister.TRACKING_CIRCUIT.get()), 1),
                        new MachineMaterial(Ingredient.of(ItemRegister.ANTI_FOG_VISOR.get()), 1)),
                        new ItemStack(ItemRegister.BEACON_FINDER.get()), 100, 1), null);
        output.withConditions(new NotCondition(new TagEmptyCondition(tag("rods/copper"))),
                        new NotCondition(new TagEmptyCondition(tag("rods/titanium"))))
                .accept(ResourceLocation.parse("advancedrocketry:precisionassembler/biome_changer_satellite"),
                new PrecisionAssemblerRecipe(List.of(
                        new MachineMaterial(common("rods/copper"), 2),
                        new MachineMaterial(common("rods/titanium"), 1),
                        new MachineMaterial(Ingredient.of(ItemRegister.ADVANCED_CIRCUIT.get()), 1),
                        new MachineMaterial(Ingredient.of(ItemRegister.WAFER.get()), 2)),
                        new ItemStack(ItemRegister.BIOME_CHANGER_SATELLITE.get()), 1000, 1), null);
        output.accept(ResourceLocation.parse("advancedrocketry:precisionassembler/biomechanger"),
                new PrecisionAssemblerRecipe(List.of(
                        new MachineMaterial(common("batteries/basic"), 1),
                        new MachineMaterial(Ingredient.of(ItemRegister.ADVANCED_CIRCUIT.get()), 1),
                        new MachineMaterial(common("user_interfaces"), 1),
                        new MachineMaterial(Ingredient.of(ItemRegister.TRACKING_CIRCUIT.get()), 1),
                        new MachineMaterial(common("plates/tin"), 1)),
                        new ItemStack(ItemRegister.BIOME_CHANGER_REMOTE.get()), 1000, 1), null);
    }

    private static Ingredient common(String path) {
        return Ingredient.of(tag(path));
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
