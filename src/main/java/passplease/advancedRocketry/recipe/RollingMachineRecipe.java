package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluids;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.item.ItemRegister;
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
import passplease.advancedRocketry.material.Materials;

public record RollingMachineRecipe(Ingredient ingredient, int count, FluidStack fluid, ItemStack result,
                                   int ticks, int energyPerTick)
        implements Recipe<RollingMachineRecipe.Input> {
    private static final Serializer SERIALIZER = new Serializer();

    public static Serializer serializer() { return SERIALIZER; }

    public RollingMachineRecipe {
        if (ingredient.isEmpty() || count < 1 || count > 64 || fluid.isEmpty() || fluid.getAmount() > MachineFluids.CAPACITY
                || result.isEmpty() || result.getCount() > result.getMaxStackSize() || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000) {
            throw new IllegalArgumentException("Invalid rollingmachine recipe");
        }
        result = result.copy();
        fluid = fluid.copy();
    }

    @Override
    public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, ingredient);
    }

    @Override public FluidStack fluid() { return fluid.copy(); }
    @Override public ItemStack result() { return result.copy(); }
    @Override public boolean matches(Input input, Level level) {
        return input.stack().getCount() >= count && ingredient.test(input.stack())
                && input.fluid().getAmount() >= fluid.getAmount()
                && FluidStack.isSameFluidSameComponents(input.fluid(), fluid);
    }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return result(); }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return result(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return width > 0 && height > 0; }
    @Override public RecipeSerializer<RollingMachineRecipe> getSerializer() { return RecipeRegister.ROLLING_MACHINE_SERIALIZER.get(); }
    @Override public RecipeType<RollingMachineRecipe> getType() { return RecipeRegister.ROLLING_MACHINE_RECIPE.get(); }

    public record Input(ItemStack stack, FluidStack fluid) implements RecipeInput {
        @Override public int size() { return 1; }
        @Override public ItemStack getItem(int index) {
            if (index != 0) throw new IndexOutOfBoundsException(index);
            return stack;
        }
    }

    /** Legacy opt-in for foreign metals. Explicit data-pack recipes always win. */
    @org.jetbrains.annotations.Nullable
    public static RollingMachineRecipe externalPlate(Input input) {
        if (!ARConfiguration.getCurrentConfig().allowMakingItemsForOtherMods
                || input.fluid().getAmount() < 100 || !input.fluid().is(Fluids.WATER)) return null;
        for (var tag : input.stack().getTags().toList()) {
            var id = tag.location();
            if (!id.getNamespace().equals("c") || !id.getPath().startsWith("ingots/")) continue;
            String metal = id.getPath().substring("ingots/".length());
            if (ItemRegister.ROLLED_METALS.stream().anyMatch(product -> product.metal().equals(metal))) continue;
            var plates = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "plates/" + metal));
            var plate = Materials.item(plates);
            if (plate.isEmpty()) continue;
            var recipe = new RollingMachineRecipe(Ingredient.of(tag), 1, new FluidStack(Fluids.WATER, 100),
                    new ItemStack(plate.get()), 300, 20);
            if (recipe.matches(input, null)) return recipe;
        }
        return null;
    }

    public static final class Serializer implements RecipeSerializer<RollingMachineRecipe> {
        private static final MapCodec<RollingMachineRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(RollingMachineRecipe::ingredient),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(RollingMachineRecipe::count),
                FluidStack.CODEC.fieldOf("fluid").forGetter(RollingMachineRecipe::fluid),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(RollingMachineRecipe::result),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ticks", 300).forGetter(RollingMachineRecipe::ticks),
                Codec.intRange(1, 100000).optionalFieldOf("energy_per_tick", 20).forGetter(RollingMachineRecipe::energyPerTick)
        ).apply(instance, RollingMachineRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, RollingMachineRecipe> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, RollingMachineRecipe::ingredient,
                ByteBufCodecs.VAR_INT, RollingMachineRecipe::count,
                FluidStack.STREAM_CODEC, RollingMachineRecipe::fluid,
                ItemStack.STREAM_CODEC, RollingMachineRecipe::result,
                ByteBufCodecs.VAR_INT, RollingMachineRecipe::ticks,
                ByteBufCodecs.VAR_INT, RollingMachineRecipe::energyPerTick,
                RollingMachineRecipe::new
        );

        @Override public MapCodec<RollingMachineRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, RollingMachineRecipe> streamCodec() { return STREAM; }
    }
}
