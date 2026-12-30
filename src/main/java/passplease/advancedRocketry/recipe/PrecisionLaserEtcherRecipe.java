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
import passplease.advancedRocketry.item.ItemRegister;

public record PrecisionLaserEtcherRecipe(List<MachineMaterial> ingredients, Ingredient catalyst, ItemStack result,
                                         int ticks, int energyPerTick) implements Recipe<PrecisionLaserEtcherRecipe.Input> {
    public static final int LENS_SLOT = 3;
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public PrecisionLaserEtcherRecipe {
        ingredients = List.copyOf(ingredients);
        if (ingredients.isEmpty() || ingredients.size() > LENS_SLOT || catalyst.isEmpty() || result.isEmpty()
                || result.getCount() > result.getMaxStackSize() || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000)
            throw new IllegalArgumentException("Invalid etcher recipe");
        result = result.copy();
    }

    public record Input(ItemStack first, ItemStack second, ItemStack third, ItemStack lens) implements RecipeInput {
        @Override public int size() { return LENS_SLOT + 1; }
        @Override public ItemStack getItem(int index) {
            return switch (index) {
                case 0 -> first;
                case 1 -> second;
                case 2 -> third;
                case LENS_SLOT -> lens;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }
    }

    public int[] costs(Input input) {
        if (!input.lens().is(ItemRegister.ETCHER_LENSES) || !catalyst.test(input.lens())) return null;
        for (int i = 0; i < LENS_SLOT; i++) {
            if (input.getItem(i).is(ItemRegister.ETCHER_LENSES)) return null;
        }
        return MachineMaterial.costs(ingredients, input, LENS_SLOT);
    }

    @Override public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        var list = net.minecraft.core.NonNullList.<Ingredient>create();
        for (var material : ingredients) list.add(material.ingredient());
        list.add(catalyst);
        return list;
    }

    @Override public ItemStack result() { return result.copy(); }
    @Override public boolean matches(Input input, Level level) { return costs(input) != null; }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= ingredients.size() + 1; }
    @Override public RecipeSerializer<PrecisionLaserEtcherRecipe> getSerializer() { return RecipeRegister.PRECISION_LASER_ETCHER_SERIALIZER.get(); }
    @Override public RecipeType<PrecisionLaserEtcherRecipe> getType() { return RecipeRegister.PRECISION_LASER_ETCHER_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<PrecisionLaserEtcherRecipe> {
        private static final MapCodec<PrecisionLaserEtcherRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                MachineMaterial.CODEC.listOf(1, LENS_SLOT).fieldOf("ingredients").forGetter(PrecisionLaserEtcherRecipe::ingredients),
                Ingredient.CODEC_NONEMPTY.fieldOf("catalyst").forGetter(PrecisionLaserEtcherRecipe::catalyst),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(PrecisionLaserEtcherRecipe::result),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ticks").forGetter(PrecisionLaserEtcherRecipe::ticks),
                Codec.intRange(1, 100000).fieldOf("energy_per_tick").forGetter(PrecisionLaserEtcherRecipe::energyPerTick)
        ).apply(instance, PrecisionLaserEtcherRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, PrecisionLaserEtcherRecipe> STREAM = StreamCodec.composite(
                MachineMaterial.STREAM.apply(ByteBufCodecs.list(LENS_SLOT)), PrecisionLaserEtcherRecipe::ingredients,
                Ingredient.CONTENTS_STREAM_CODEC, PrecisionLaserEtcherRecipe::catalyst,
                ItemStack.STREAM_CODEC, PrecisionLaserEtcherRecipe::result,
                ByteBufCodecs.VAR_INT, PrecisionLaserEtcherRecipe::ticks,
                ByteBufCodecs.VAR_INT, PrecisionLaserEtcherRecipe::energyPerTick, PrecisionLaserEtcherRecipe::new);
        @Override public MapCodec<PrecisionLaserEtcherRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, PrecisionLaserEtcherRecipe> streamCodec() { return STREAM; }
    }
}
