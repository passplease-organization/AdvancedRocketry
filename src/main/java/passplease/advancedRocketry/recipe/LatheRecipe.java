package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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

public record LatheRecipe(Ingredient ingredient, ItemStack result, int ticks, int energyPerTick)
        implements Recipe<LatheRecipe.Input> {
    private static final Serializer SERIALIZER = new Serializer();

    public static Serializer serializer() { return SERIALIZER; }

    public LatheRecipe {
        if (ingredient.isEmpty() || result.isEmpty() || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000) {
            throw new IllegalArgumentException("Invalid lathe recipe");
        }
        result = result.copy();
    }

    @Override public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, ingredient);
    }
    @Override public ItemStack result() { return result.copy(); }
    @Override public boolean matches(Input input, Level level) { return ingredient.test(input.stack()); }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width > 0 && height > 0; }
    @Override public RecipeSerializer<LatheRecipe> getSerializer() { return RecipeRegister.LATHE_SERIALIZER.get(); }
    @Override public RecipeType<LatheRecipe> getType() { return RecipeRegister.LATHE_RECIPE.get(); }

    public record Input(ItemStack stack) implements RecipeInput {
        @Override public int size() { return 1; }
        @Override public ItemStack getItem(int index) {
            if (index != 0) throw new IndexOutOfBoundsException(index);
            return stack;
        }
    }

    public static final class Serializer implements RecipeSerializer<LatheRecipe> {
        private static final MapCodec<LatheRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(LatheRecipe::ingredient),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(LatheRecipe::result),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ticks", 300).forGetter(LatheRecipe::ticks),
                Codec.intRange(1, 100000).optionalFieldOf("energy_per_tick", 20).forGetter(LatheRecipe::energyPerTick)
        ).apply(instance, LatheRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, LatheRecipe> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, LatheRecipe::ingredient,
                ItemStack.STREAM_CODEC, LatheRecipe::result,
                ByteBufCodecs.VAR_INT, LatheRecipe::ticks,
                ByteBufCodecs.VAR_INT, LatheRecipe::energyPerTick, LatheRecipe::new
        );

        @Override public MapCodec<LatheRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, LatheRecipe> streamCodec() { return STREAM; }
    }
}
