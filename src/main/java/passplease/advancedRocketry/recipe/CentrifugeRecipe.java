package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.recipe.ChemicalReactorRecipe.Liquid;
import passplease.advancedRocketry.material.Materials;

/** Each recipe owns its entire weighted pool. Resolve tags after reload, never during datagen. */
public record CentrifugeRecipe(Liquid input, List<Liquid> fluidOutputs, int rolls, List<Output> outputs,
                               int ticks, int energyPerTick) implements Recipe<CentrifugeRecipe.Input> {
    public static final int SLOTS = 4;
    public static final int TANKS = 7;
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public CentrifugeRecipe {
        fluidOutputs = List.copyOf(fluidOutputs);
        outputs = List.copyOf(outputs);
        if (rolls < 1 || rolls > SLOTS || fluidOutputs.size() > TANKS || outputs.isEmpty()
                || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000)
            throw new IllegalArgumentException("Invalid centrifuge recipe");
    }

    public record Input(FluidStack fluid) implements RecipeInput {
        @Override public int size() { return 0; }
        @Override public ItemStack getItem(int index) { throw new IndexOutOfBoundsException(index); }
        @Override public boolean isEmpty() { return fluid.isEmpty(); }
    }

    public record Output(TagKey<Item> tag, int weight) {
        private static final Codec<Output> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.ITEM).fieldOf("tag").forGetter(Output::tag),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("weight").forGetter(Output::weight)
        ).apply(i, Output::new));

        public Output {
            if (weight <= 0) throw new IllegalArgumentException("Nonpositive centrifuge weight");
        }

        public ItemStack representative() {
            return Materials.item(tag).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }
    }

    @Override public boolean matches(Input supplied, Level level) {
        return input.matches(supplied.fluid()) && !isIncomplete();
    }

    // Each available material contributes its weight once regardless of the number of providers.
    public ItemStack[] roll(RandomSource random) {
        var items = new ArrayList<ItemStack>();
        long[] cumulative = new long[outputs.size()];
        long total = 0;
        for (Output output : outputs) {
            ItemStack item = output.representative();
            if (item.isEmpty()) continue;
            total += output.weight();
            cumulative[items.size()] = total;
            items.add(item);
        }
        if (items.isEmpty()) return new ItemStack[0];
        ItemStack[] results = new ItemStack[rolls];
        for (int i = 0; i < rolls; i++) {
            double draw = random.nextDouble() * total;
            int index = 0;
            while (index < items.size() - 1 && draw >= cumulative[index]) index++;
            results[i] = items.get(index).copy();
        }
        return results;
    }

    public FluidStack[] products() {
        var stacks = new FluidStack[TANKS];
        Arrays.fill(stacks, FluidStack.EMPTY);
        for (int i = 0; i < fluidOutputs.size(); i++) stacks[i] = fluidOutputs.get(i).stack();
        return stacks;
    }

    @Override public ItemStack getResultItem(HolderLookup.Provider registries) {
        for (var output : outputs) {
            var stack = output.representative();
            if (!stack.isEmpty()) return stack;
        }
        return ItemStack.EMPTY;
    }

    @Override public boolean isIncomplete() { return outputs.stream().allMatch(o -> o.representative().isEmpty()); }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return getResultItem(registries); }
    @Override public RecipeSerializer<CentrifugeRecipe> getSerializer() { return RecipeRegister.CENTRIFUGE_SERIALIZER.get(); }
    @Override public RecipeType<CentrifugeRecipe> getType() { return RecipeRegister.CENTRIFUGE_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<CentrifugeRecipe> {
        private static final MapCodec<CentrifugeRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Liquid.CODEC.fieldOf("input").forGetter(CentrifugeRecipe::input),
                Liquid.CODEC.listOf(0, TANKS).fieldOf("fluid_outputs").forGetter(CentrifugeRecipe::fluidOutputs),
                Codec.intRange(1, SLOTS).fieldOf("rolls").forGetter(CentrifugeRecipe::rolls),
                Output.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("outputs").forGetter(CentrifugeRecipe::outputs),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ticks").forGetter(CentrifugeRecipe::ticks),
                Codec.intRange(1, 100000).fieldOf("energy_per_tick").forGetter(CentrifugeRecipe::energyPerTick)
        ).apply(i, CentrifugeRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, CentrifugeRecipe> STREAM =
                ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());
        @Override public MapCodec<CentrifugeRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, CentrifugeRecipe> streamCodec() { return STREAM; }
    }

    private static Output nugget(String name, int weight) {
        return new Output(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets/" + name)), weight);
    }

    public static void generate(RecipeOutput output) {
        output.accept(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "centrifuge/enriched_lava"),
                new CentrifugeRecipe(new Liquid("enriched_lava", 1000), List.of(new Liquid("minecraft:lava", 1000)), 4,
                        List.of(nugget("copper", 100), nugget("iron", 100), nugget("tin", 100),
                                nugget("lead", 100), nugget("silver", 100), nugget("gold", 75),
                                nugget("diamond", 10), nugget("uranium", 10), nugget("iridium", 1)), 200, 10), null);
    }
}
