package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.multiblock.MachineFluids;

public record ElectrolyserRecipe(FluidStack input, FluidStack first, FluidStack second, int ticks, int energyPerTick)
        implements Recipe<ElectrolyserRecipe.Input> {
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public ElectrolyserRecipe {
        input = checked(input);
        first = checked(first);
        second = checked(second);
        if (ticks < 1 || energyPerTick < 1 || energyPerTick > 100000)
            throw new IllegalArgumentException("Invalid electrolyser duration or power");
    }

    private static FluidStack checked(FluidStack stack) {
        if (stack.isEmpty() || stack.getAmount() > MachineFluids.CAPACITY)
            throw new IllegalArgumentException("Invalid electrolyser fluid amount");
        return stack.copy();
    }

    public record Input(FluidStack fluid) implements RecipeInput {
        @Override public int size() { return 0; }
        @Override public boolean isEmpty() { return fluid.isEmpty(); }
        @Override public ItemStack getItem(int slot) { throw new IndexOutOfBoundsException(slot); }
    }

    @Override public FluidStack input() { return input.copy(); }
    @Override public FluidStack first() { return first.copy(); }
    @Override public FluidStack second() { return second.copy(); }
    @Override public boolean matches(Input contents, Level level) {
        return contents.fluid().getAmount() >= input.getAmount()
                && FluidStack.isSameFluidSameComponents(input, contents.fluid());
    }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean isIncomplete() { return false; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    // The processor transfers both fluid products directly. There is no item result.
    @Override public ItemStack assemble(Input contents, HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public RecipeSerializer<ElectrolyserRecipe> getSerializer() { return RecipeRegister.ELECTROLYSER_SERIALIZER.get(); }
    @Override public RecipeType<ElectrolyserRecipe> getType() { return RecipeRegister.ELECTROLYSER_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<ElectrolyserRecipe> {
        // Bare names follow the same cross-mod resolution as the gas registry.
        private static final Codec<FluidStack> NAMED = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.comapFlatMap(name -> FluidsRegister.findRegisteredFluid(name)
                        .map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown fluid " + name)),
                        fluid -> net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString())
                        .fieldOf("fluid").forGetter(FluidStack::getFluid),
                Codec.intRange(1, MachineFluids.CAPACITY).fieldOf("amount").forGetter(FluidStack::getAmount)
        ).apply(instance, FluidStack::new));
        private static final Codec<FluidStack> STACK = FluidStack.CODEC.validate(stack ->
                stack.getAmount() <= MachineFluids.CAPACITY ? DataResult.success(stack)
                        : DataResult.error(() -> "Fluid exceeds tank capacity"));
        private static final Codec<FluidStack> PRODUCT = Codec.withAlternative(STACK, NAMED);
        private static final MapCodec<ElectrolyserRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                STACK.fieldOf("input").forGetter(ElectrolyserRecipe::input),
                PRODUCT.fieldOf("first").forGetter(ElectrolyserRecipe::first),
                PRODUCT.fieldOf("second").forGetter(ElectrolyserRecipe::second),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ticks").forGetter(ElectrolyserRecipe::ticks),
                Codec.intRange(1, 100000).fieldOf("energy_per_tick").forGetter(ElectrolyserRecipe::energyPerTick)
        ).apply(instance, ElectrolyserRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ElectrolyserRecipe> STREAM = StreamCodec.composite(
                FluidStack.STREAM_CODEC, ElectrolyserRecipe::input,
                FluidStack.STREAM_CODEC, ElectrolyserRecipe::first,
                FluidStack.STREAM_CODEC, ElectrolyserRecipe::second,
                ByteBufCodecs.VAR_INT, ElectrolyserRecipe::ticks,
                ByteBufCodecs.VAR_INT, ElectrolyserRecipe::energyPerTick, ElectrolyserRecipe::new);
        @Override public MapCodec<ElectrolyserRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ElectrolyserRecipe> streamCodec() { return STREAM; }
    }
}
