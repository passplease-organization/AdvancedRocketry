package passplease.advancedRocketry.recipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;

public final class RecipeRegister {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPE = DeferredRegister.create(Registries.RECIPE_TYPE, Constants.MODID);

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZER = DeferredRegister.create(Registries.RECIPE_SERIALIZER,Constants.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<PlatePressRecipe>> PRESS_RECIPE = registerType("plate_press");

    public static final DeferredHolder<RecipeSerializer<?>,RecipeSerializer<PlatePressRecipe>> PRESS_SERIALIZER = registerSerializer("plate_press",PlatePressRecipe.serializer());

    public static final DeferredHolder<RecipeType<?>, RecipeType<ElectricArcFurnaceRecipe>> ELECTRIC_ARC_FURNACE_RECIPE =
            registerType("electricarcfurnace");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ElectricArcFurnaceRecipe>> ELECTRIC_ARC_FURNACE_SERIALIZER =
            registerSerializer("electricarcfurnace", ElectricArcFurnaceRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<LatheRecipe>> LATHE_RECIPE = registerType("lathe");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<LatheRecipe>> LATHE_SERIALIZER = registerSerializer("lathe", LatheRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<CuttingMachineRecipe>> CUTTING_MACHINE_RECIPE = registerType("cuttingmachine");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CuttingMachineRecipe>> CUTTING_MACHINE_SERIALIZER = registerSerializer("cuttingmachine", CuttingMachineRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<CrystallizerRecipe>> CRYSTALLIZER_RECIPE = registerType("crystallizer");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CrystallizerRecipe>> CRYSTALLIZER_SERIALIZER = registerSerializer("crystallizer", CrystallizerRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<ElectrolyserRecipe>> ELECTROLYSER_RECIPE = registerType("electrolyser");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ElectrolyserRecipe>> ELECTROLYSER_SERIALIZER = registerSerializer("electrolyser", ElectrolyserRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<ChemicalReactorRecipe>> CHEMICAL_REACTOR_RECIPE = registerType("chemicalreactor");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ChemicalReactorRecipe>> CHEMICAL_REACTOR_SERIALIZER = registerSerializer("chemicalreactor", ChemicalReactorRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<CentrifugeRecipe>> CENTRIFUGE_RECIPE = registerType("centrifuge");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CentrifugeRecipe>> CENTRIFUGE_SERIALIZER = registerSerializer("centrifuge", CentrifugeRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<RollingMachineRecipe>> ROLLING_MACHINE_RECIPE = registerType("rollingmachine");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RollingMachineRecipe>> ROLLING_MACHINE_SERIALIZER = registerSerializer("rollingmachine", RollingMachineRecipe.serializer());
    public static final DeferredHolder<RecipeType<?>, RecipeType<PrecisionLaserEtcherRecipe>> PRECISION_LASER_ETCHER_RECIPE = registerType("precisionlaseretcher");
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PrecisionLaserEtcherRecipe>> PRECISION_LASER_ETCHER_SERIALIZER = registerSerializer("precisionlaseretcher", PrecisionLaserEtcherRecipe.serializer());

    public static final ResourceLocation PRECISION_ASSEMBLER_ID = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "precisionassembler");
    public static final DeferredHolder<RecipeType<?>, RecipeType<PrecisionAssemblerRecipe>> PRECISION_ASSEMBLER_RECIPE =
            registerType(PRECISION_ASSEMBLER_ID.getPath());
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PrecisionAssemblerRecipe>> PRECISION_ASSEMBLER_SERIALIZER =
            registerSerializer(PRECISION_ASSEMBLER_ID.getPath(), PrecisionAssemblerRecipe.serializer());

    private static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.conditions.ICondition>>
            CONDITIONS = DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.CONDITION_CODECS, Constants.MODID);

    static {
        CONDITIONS.register("steel_fallback", () -> passplease.advancedRocketry.block.SteelBlocks.FallbackCondition.CODEC);
    }

    public static void register(IEventBus modBus){
        CONDITIONS.register(modBus);
        RECIPE_TYPE.register(modBus);
        RECIPE_SERIALIZER.register(modBus);
    }

    private static <T extends Recipe<?>> DeferredHolder<RecipeType<?>, RecipeType<T>> registerType(final String name){
        return RECIPE_TYPE.register(name,() -> new RecipeType<T>(){});
    }

    private static <T extends Recipe<?>> DeferredHolder<RecipeSerializer<?>,RecipeSerializer<T>> registerSerializer(final String name,RecipeSerializer<T> t){
        return RECIPE_SERIALIZER.register(name,() -> t);
    }
}
