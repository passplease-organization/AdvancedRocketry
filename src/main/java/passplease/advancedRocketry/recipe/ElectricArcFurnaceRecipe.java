package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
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

public record ElectricArcFurnaceRecipe(List<MachineMaterial> ingredients, ItemStack result,
                                       int ticks, int energyPerTick) implements Recipe<ElectricArcFurnaceRecipe.Input> {
    public static final int INPUTS = 2;
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public ElectricArcFurnaceRecipe {
        ingredients = List.copyOf(ingredients);
        if (ingredients.isEmpty() || ingredients.size() > INPUTS || result.isEmpty()
                || result.getCount() > result.getMaxStackSize() || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000)
            throw new IllegalArgumentException("Invalid arc furnace recipe");
        result = result.copy();
    }

    public record Input(ItemStack first, ItemStack second) implements RecipeInput {
        @Override public int size() { return INPUTS; }
        @Override public ItemStack getItem(int index) {
            return switch (index) {
                case 0 -> first;
                case 1 -> second;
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
    @Override public RecipeSerializer<ElectricArcFurnaceRecipe> getSerializer() { return RecipeRegister.ELECTRIC_ARC_FURNACE_SERIALIZER.get(); }
    @Override public RecipeType<ElectricArcFurnaceRecipe> getType() { return RecipeRegister.ELECTRIC_ARC_FURNACE_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<ElectricArcFurnaceRecipe> {
        private static final MapCodec<ElectricArcFurnaceRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                MachineMaterial.CODEC.listOf(1, INPUTS).fieldOf("ingredients").forGetter(ElectricArcFurnaceRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ElectricArcFurnaceRecipe::result),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ticks").forGetter(ElectricArcFurnaceRecipe::ticks),
                Codec.intRange(1, 100000).fieldOf("energy_per_tick").forGetter(ElectricArcFurnaceRecipe::energyPerTick)
        ).apply(instance, ElectricArcFurnaceRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ElectricArcFurnaceRecipe> STREAM = StreamCodec.composite(
                MachineMaterial.STREAM.apply(ByteBufCodecs.list(INPUTS)), ElectricArcFurnaceRecipe::ingredients,
                ItemStack.STREAM_CODEC, ElectricArcFurnaceRecipe::result,
                ByteBufCodecs.VAR_INT, ElectricArcFurnaceRecipe::ticks,
                ByteBufCodecs.VAR_INT, ElectricArcFurnaceRecipe::energyPerTick, ElectricArcFurnaceRecipe::new);
        @Override public MapCodec<ElectricArcFurnaceRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ElectricArcFurnaceRecipe> streamCodec() { return STREAM; }
    }

}
