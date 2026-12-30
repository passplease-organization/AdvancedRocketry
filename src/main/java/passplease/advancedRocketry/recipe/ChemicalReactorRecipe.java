package passplease.advancedRocketry.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.block.BlockRegister;
import net.minecraft.world.entity.EquipmentSlot;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MachineFluids;

public record ChemicalReactorRecipe(Optional<Reactant> item, List<Liquid> fluids, List<ItemStack> results,
                                    List<Liquid> products, int ticks, int energyPerTick, boolean sealing)
        implements Recipe<ChemicalReactorRecipe.Input> {
    private static final Serializer SERIALIZER = new Serializer();
    public static Serializer serializer() { return SERIALIZER; }

    public ChemicalReactorRecipe(Optional<Reactant> item, List<Liquid> fluids, List<ItemStack> results,
                                 List<Liquid> products, int ticks, int energyPerTick) {
        this(item, fluids, results, products, ticks, energyPerTick, false);
    }

    public ChemicalReactorRecipe {
        if ((sealing ? item.isPresent() || !fluids.isEmpty() || !results.isEmpty() || !products.isEmpty()
                : (item.isEmpty() && fluids.isEmpty()) || (results.isEmpty() && products.isEmpty()))
                || fluids.size() > 2 || results.size() > 2 || products.size() > 2
                || ticks < 1 || energyPerTick < 1 || energyPerTick > 100000
                || results.stream().anyMatch(s -> s.isEmpty() || s.getCount() > s.getMaxStackSize()))
            throw new IllegalArgumentException("Invalid chemical reactor recipe");
        fluids = List.copyOf(fluids);
        products = List.copyOf(products);
        results = results.stream().map(ItemStack::copy).toList();
    }

    public record Input(List<ItemStack> stacks, FluidStack first, FluidStack second) implements RecipeInput {
        public Input {
            stacks = List.copyOf(stacks);
            if (stacks.size() != 4) throw new IllegalArgumentException("Expected four reactor inputs");
        }
        public Input(ItemStack stack, FluidStack first, FluidStack second) {
            this(List.of(stack, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY), first, second);
        }
        @Override public int size() { return stacks.size(); }
        @Override public ItemStack getItem(int index) { return stacks.get(index); }
        @Override public boolean isEmpty() { return first.isEmpty() && second.isEmpty() && stacks.stream().allMatch(ItemStack::isEmpty); }
        int armorSlot() {
            for (int i = 0; i < size(); i++) if (AirtightSeal.canSeal(getItem(i))) return i;
            return -1;
        }
    }

    public int[] itemCosts(Input input) {
        var costs = new int[input.size()];
        if (!sealing) {
            if (item.isEmpty()) return costs;
            for (int i = 0; i < input.size(); i++) {
                if (item.get().matches(input.getItem(i))) {
                    costs[i] = 1;
                    return costs;
                }
            }
            return null;
        }
        int armor = input.armorSlot();
        if (armor < 0) return null;
        int pipe = -1, sheets = -1, tank = -1;
        for (int i = 0; i < input.size(); i++) {
            if (i == armor) continue;
            var stack = input.getItem(i);
            if (stack.is(BlockRegister.PIPE_SEAL.get().asItem())) pipe = i;
            else if (stack.is(AirtightSeal.SHEETS) && stack.getCount() >= 4) sheets = i;
            else if (stack.is(ItemRegister.SUPER_HIGH_PRESSURE_TANK.get())) tank = i;
        }
        if (pipe < 0 || sheets < 0) return null;
        if (AirtightSeal.slot(input.getItem(armor)) == EquipmentSlot.CHEST) {
            if (tank < 0) return null;
            costs[tank] = 1;
        }
        costs[armor] = costs[pipe] = 1;
        costs[sheets] = 4;
        return costs;
    }

    public record Reactant(Ingredient ingredient, Optional<Integer> damage) {
        static final Codec<Reactant> CODEC = RecordCodecBuilder.create(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Reactant::ingredient),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("damage").forGetter(Reactant::damage)
        ).apply(i, Reactant::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Reactant> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, Reactant::ingredient,
                ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), Reactant::damage, Reactant::new);
        public Reactant {
            if (ingredient.isEmpty() || damage.orElse(0) < 0) throw new IllegalArgumentException("Invalid reactant");
        }
        public boolean matches(ItemStack stack) {
            return ingredient.test(stack) && (damage.isEmpty() || damage.get() == stack.getDamageValue());
        }
    }

    // Keep bare gas names in data packs. Send the server's resolved fluid identity over the network.
    public static final class Liquid {
        private final String name;
        private final FluidStack stack;
        static final Codec<Liquid> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("fluid").forGetter((Liquid l) -> l.name),
                Codec.intRange(1, MachineFluids.CAPACITY).fieldOf("amount").forGetter(l -> l.stack.getAmount())
        ).apply(i, Liquid::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, Liquid> STREAM = FluidStack.STREAM_CODEC.map(
                s -> new Liquid(BuiltInRegistries.FLUID.getKey(s.getFluid()).toString(), s), Liquid::stack);

        public Liquid(String name, int amount) {
            this(name, new FluidStack(FluidsRegister.findRegisteredFluid(name)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown reactor fluid " + name)), amount));
        }

        private Liquid(String name, FluidStack stack) {
            if (stack.isEmpty() || stack.getAmount() > MachineFluids.CAPACITY)
                throw new IllegalArgumentException("Invalid reactor fluid amount");
            this.name = name;
            this.stack = stack.copy();
        }
        public FluidStack stack() { return stack.copy(); }
        boolean matches(FluidStack input) {
            return input.getAmount() >= stack.getAmount() && FluidStack.isSameFluidSameComponents(stack, input);
        }
    }

    private boolean accepts(FluidStack a, FluidStack b) {
        return (fluids.isEmpty() || fluids.getFirst().matches(a))
                && (fluids.size() < 2 || fluids.get(1).matches(b));
    }

    @Override public boolean matches(Input input, Level level) {
        return itemCosts(input) != null
                && (accepts(input.first(), input.second()) || accepts(input.second(), input.first()));
    }

    public FluidStack[] costs(Input input) {
        FluidStack a = fluids.isEmpty() ? FluidStack.EMPTY : fluids.getFirst().stack();
        FluidStack b = fluids.size() < 2 ? FluidStack.EMPTY : fluids.get(1).stack();
        return accepts(input.first(), input.second()) ? new FluidStack[]{a, b} : new FluidStack[]{b, a};
    }

    public FluidStack[] fluidOutputs() {
        return new FluidStack[]{products.isEmpty() ? FluidStack.EMPTY : products.getFirst().stack(),
                products.size() < 2 ? FluidStack.EMPTY : products.get(1).stack()};
    }

    @Override public List<ItemStack> results() { return results.stream().map(ItemStack::copy).toList(); }
    @Override public NonNullList<Ingredient> getIngredients() {
        var list = NonNullList.<Ingredient>create();
        item.ifPresent(r -> list.add(r.ingredient()));
        return list;
    }
    @Override public boolean isSpecial() { return true; }
    @Override public boolean isIncomplete() { return item.isPresent() && item.get().ingredient().getItems().length == 0; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        if (!sealing) return getResultItem(registries);
        return itemCosts(input) == null ? ItemStack.EMPTY : AirtightSeal.apply(input.getItem(input.armorSlot()), registries);
    }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) {
        return results.isEmpty() ? ItemStack.EMPTY : results.getFirst().copy();
    }
    @Override public RecipeSerializer<ChemicalReactorRecipe> getSerializer() { return RecipeRegister.CHEMICAL_REACTOR_SERIALIZER.get(); }
    @Override public RecipeType<ChemicalReactorRecipe> getType() { return RecipeRegister.CHEMICAL_REACTOR_RECIPE.get(); }

    public static final class Serializer implements RecipeSerializer<ChemicalReactorRecipe> {
        private static final MapCodec<ChemicalReactorRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Reactant.CODEC.optionalFieldOf("item").forGetter(ChemicalReactorRecipe::item),
                Liquid.CODEC.listOf(0, 2).optionalFieldOf("fluids", List.of()).forGetter(ChemicalReactorRecipe::fluids),
                ItemStack.STRICT_CODEC.listOf(0, 2).optionalFieldOf("results", List.of()).forGetter(ChemicalReactorRecipe::results),
                Liquid.CODEC.listOf(0, 2).optionalFieldOf("products", List.of()).forGetter(ChemicalReactorRecipe::products),
                Codec.intRange(1, Integer.MAX_VALUE).fieldOf("ticks").forGetter(ChemicalReactorRecipe::ticks),
                Codec.intRange(1, 100000).fieldOf("energy_per_tick").forGetter(ChemicalReactorRecipe::energyPerTick),
                Codec.BOOL.optionalFieldOf("sealing", false).forGetter(ChemicalReactorRecipe::sealing)
        ).apply(i, ChemicalReactorRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ChemicalReactorRecipe> STREAM = StreamCodec.of(
                (buf, recipe) -> {
                    buf.writeBoolean(recipe.sealing);
                    ByteBufCodecs.optional(Reactant.STREAM).encode(buf, recipe.item);
                    Liquid.STREAM.apply(ByteBufCodecs.list(2)).encode(buf, recipe.fluids);
                    ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(2)).encode(buf, recipe.results);
                    Liquid.STREAM.apply(ByteBufCodecs.list(2)).encode(buf, recipe.products);
                    buf.writeVarInt(recipe.ticks);
                    buf.writeVarInt(recipe.energyPerTick);
                }, buf -> {
                    boolean sealing = buf.readBoolean();
                    return new ChemicalReactorRecipe(ByteBufCodecs.optional(Reactant.STREAM).decode(buf),
                            Liquid.STREAM.apply(ByteBufCodecs.list(2)).decode(buf),
                            ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list(2)).decode(buf),
                            Liquid.STREAM.apply(ByteBufCodecs.list(2)).decode(buf), buf.readVarInt(), buf.readVarInt(), sealing);
                });
        @Override public MapCodec<ChemicalReactorRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ChemicalReactorRecipe> streamCodec() { return STREAM; }
    }

    public static void generate(RecipeOutput output) {
        output.accept(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "chemicalreactor/airtight"),
                new ChemicalReactorRecipe(Optional.empty(), List.of(), List.of(), List.of(), 100, 10, true), null);
        var cartridge = ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get();
        output.accept(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "chemicalreactor/rocketfuel"),
                new ChemicalReactorRecipe(Optional.empty(), List.of(new Liquid("oxygen", 10), new Liquid("hydrogen", 10)),
                        List.of(), List.of(new Liquid("rocket_fuel", 20)), 100, 10), null);
        output.accept(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "chemicalreactor/bonemeal_chem"),
                new ChemicalReactorRecipe(Optional.of(new Reactant(Ingredient.of(Items.BONE), Optional.empty())),
                        List.of(new Liquid("nitrogen", 10)), List.of(new ItemStack(Items.BONE_MEAL, 8)), List.of(), 100, 1), null);
        output.accept(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "chemicalreactor/carboncartridgerefresh"),
                new ChemicalReactorRecipe(Optional.of(new Reactant(Ingredient.of(cartridge), Optional.of(32766))),
                        List.of(), List.of(new ItemStack(cartridge), new ItemStack(Items.CHARCOAL)), List.of(), 40, 20), null);
    }
}
