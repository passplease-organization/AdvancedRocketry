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
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.multiblock.MachineFluids;

public record CrystallizerRecipe(List<Ingredient> ingredients, ItemStack result, FluidStack fluidInput,
                                 FluidStack fluidOutput, int ticks, int energyPerTick)
        implements Recipe<CrystallizerRecipe.Input> {
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public CrystallizerRecipe {
        ingredients = List.copyOf(ingredients);
        if (ingredients.isEmpty() || ingredients.size() > 2 || ingredients.stream().anyMatch(Ingredient::isEmpty)
                || result.isEmpty() || result.getCount() > result.getMaxStackSize() || ticks < 1
                || energyPerTick < 1 || energyPerTick > 100000 || fluidInput.getAmount() > MachineFluids.CAPACITY
                || fluidOutput.getAmount() > MachineFluids.CAPACITY) {
            throw new IllegalArgumentException("Invalid crystallizer recipe");
        }
        result = result.copy();
        fluidInput = fluidInput.copy();
        fluidOutput = fluidOutput.copy();
    }

    @Override public ItemStack result() { return result.copy(); }
    @Override public FluidStack fluidInput() { return fluidInput.copy(); }
    @Override public FluidStack fluidOutput() { return fluidOutput.copy(); }
    @Override public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        var list = net.minecraft.core.NonNullList.<Ingredient>create();
        list.addAll(ingredients);
        return list;
    }

    public record Input(ItemStack first, ItemStack second, FluidStack fluid) implements RecipeInput {
        @Override public int size() { return 2; }
        @Override public ItemStack getItem(int slot) {
            return switch (slot) {
                case 0 -> first;
                case 1 -> second;
                default -> throw new IndexOutOfBoundsException(slot);
            };
        }
    }

    // A single-ingredient recipe may use either slot but never consumes an unrelated stack.
    public int inputMask(Input input) {
        if (!fluidInput.isEmpty() && (input.fluid().getAmount() < fluidInput.getAmount()
                || !FluidStack.isSameFluidSameComponents(input.fluid(), fluidInput))) return 0;
        var first = ingredients.getFirst();
        if (ingredients.size() == 1) {
            if (input.second().isEmpty() && first.test(input.first())) return 1;
            if (input.first().isEmpty() && first.test(input.second())) return 2;
            return 0;
        }
        var second = ingredients.getLast();
        return (first.test(input.first()) && second.test(input.second()))
                || (first.test(input.second()) && second.test(input.first())) ? 3 : 0;
    }

    @Override public boolean matches(Input input, Level level) { return inputMask(input) != 0; }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= ingredients.size(); }
    @Override public RecipeSerializer<CrystallizerRecipe> getSerializer() { return RecipeRegister.CRYSTALLIZER_SERIALIZER.get(); }
    @Override public RecipeType<CrystallizerRecipe> getType() { return RecipeRegister.CRYSTALLIZER_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<CrystallizerRecipe> {
        private static final MapCodec<CrystallizerRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.listOf(1, 2).fieldOf("ingredients").forGetter(CrystallizerRecipe::ingredients),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(CrystallizerRecipe::result),
                FluidStack.CODEC.optionalFieldOf("fluid_input", FluidStack.EMPTY).forGetter(CrystallizerRecipe::fluidInput),
                FluidStack.CODEC.optionalFieldOf("fluid_output", FluidStack.EMPTY).forGetter(CrystallizerRecipe::fluidOutput),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ticks", 300).forGetter(CrystallizerRecipe::ticks),
                Codec.intRange(1, 100000).optionalFieldOf("energy_per_tick", 20).forGetter(CrystallizerRecipe::energyPerTick)
        ).apply(instance, CrystallizerRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, CrystallizerRecipe> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list(2)), CrystallizerRecipe::ingredients,
                ItemStack.STREAM_CODEC, CrystallizerRecipe::result,
                FluidStack.OPTIONAL_STREAM_CODEC, CrystallizerRecipe::fluidInput,
                FluidStack.OPTIONAL_STREAM_CODEC, CrystallizerRecipe::fluidOutput,
                ByteBufCodecs.VAR_INT, CrystallizerRecipe::ticks,
                ByteBufCodecs.VAR_INT, CrystallizerRecipe::energyPerTick, CrystallizerRecipe::new
        );
        @Override public MapCodec<CrystallizerRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, CrystallizerRecipe> streamCodec() { return STREAM; }
    }
}
