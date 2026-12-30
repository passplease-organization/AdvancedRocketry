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

public record CuttingMachineRecipe(Ingredient ingredient, ItemStack result, int ticks, int energyPerTick, boolean vanillaWood)
        implements Recipe<CuttingMachineRecipe.Input> {
    private static final Serializer SERIALIZER = new Serializer();

    public static Serializer serializer() { return SERIALIZER; }

    public CuttingMachineRecipe {
        if (ingredient.isEmpty() || result.isEmpty() || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000) {
            throw new IllegalArgumentException("Invalid cuttingmachine recipe");
        }
        result = result.copy();
    }

    @Override
    public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, ingredient);
    }

    @Override public ItemStack result() { return result.copy(); }
    @Override public boolean matches(Input input, Level level) {
        return ingredient.test(input.stack()) && (!vanillaWood ||
                passplease.advancedRocketry.api.ARConfiguration.getCurrentConfig().allowSawmillVanillaWood);
    }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width > 0 && height > 0; }
    @Override public RecipeSerializer<CuttingMachineRecipe> getSerializer() { return RecipeRegister.CUTTING_MACHINE_SERIALIZER.get(); }
    @Override public RecipeType<CuttingMachineRecipe> getType() { return RecipeRegister.CUTTING_MACHINE_RECIPE.get(); }

    public record Input(ItemStack stack) implements RecipeInput {
        @Override public int size() { return 1; }
        @Override public ItemStack getItem(int index) {
            if (index != 0) throw new IndexOutOfBoundsException(index);
            return stack;
        }
    }

    public static final class Serializer implements RecipeSerializer<CuttingMachineRecipe> {
        private static final MapCodec<CuttingMachineRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(CuttingMachineRecipe::ingredient),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CuttingMachineRecipe::result),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ticks", 80).forGetter(CuttingMachineRecipe::ticks),
                Codec.intRange(1, 100000).optionalFieldOf("energy_per_tick", 10).forGetter(CuttingMachineRecipe::energyPerTick),
                Codec.BOOL.optionalFieldOf("vanilla_wood", false).forGetter(CuttingMachineRecipe::vanillaWood)
        ).apply(instance, CuttingMachineRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, CuttingMachineRecipe> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, CuttingMachineRecipe::ingredient,
                ItemStack.STREAM_CODEC, CuttingMachineRecipe::result,
                ByteBufCodecs.VAR_INT, CuttingMachineRecipe::ticks,
                ByteBufCodecs.VAR_INT, CuttingMachineRecipe::energyPerTick,
                ByteBufCodecs.BOOL, CuttingMachineRecipe::vanillaWood, CuttingMachineRecipe::new
        );

        @Override public MapCodec<CuttingMachineRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, CuttingMachineRecipe> streamCodec() { return STREAM; }
    }
}
