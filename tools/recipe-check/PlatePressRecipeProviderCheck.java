import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.WithConditions;
import passplease.advancedRocketry.recipe.PlatePressRecipe;
import passplease.advancedRocketry.recipe.PlatePressRecipe.PlatePressRecipeInput;
import passplease.advancedRocketry.recipe.PlatePressRecipe.PlatePressRecipeProvider;
import passplease.advancedRocketry.recipe.RecipeRegister;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 隔离 JVM 中校验压板机配方的数据生成与查询链路：
 * provider 产出的 JSON、配方类型分派、输入标签匹配、产物数量与条件。
 */
public class PlatePressRecipeProviderCheck {
    private static int checks;

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, id(namespace, path));
    }

    private static Holder.Reference<Item> registerItem(MappedRegistry<Item> registry, String namespace, String path) {
        return Registry.registerForHolder(registry, id(namespace, path), new Item(new Item.Properties()));
    }

    private static Holder.Reference<Item> holder(Item item) {
        return BuiltInRegistries.ITEM.getHolderOrThrow(BuiltInRegistries.ITEM.getResourceKey(item).orElseThrow());
    }

    /** 暴露 provider 的受保护入口，让检查器调用与 datagen 相同的 buildRecipes。 */
    static class TestProvider extends PlatePressRecipeProvider {
        TestProvider(PackOutput output, java.util.concurrent.CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        Map<ResourceLocation, JsonElement> generate(RecipeOutput output, HolderLookup.Provider registries) {
            var generated = new LinkedHashMap<ResourceLocation, JsonElement>();
            buildRecipes(new RecipeOutput() {
                @Override
                public void accept(ResourceLocation recipeId, Recipe<?> recipe,
                                   net.minecraft.advancements.AdvancementHolder advancement, ICondition... conditions) {
                    generated.put(recipeId, Recipe.CONDITIONAL_CODEC.encodeStart(ops,
                            Optional.of(new WithConditions<>(recipe, conditions))).getOrThrow());
                }

                @Override
                public net.minecraft.advancements.Advancement.Builder advancement() {
                    return net.minecraft.advancements.Advancement.Builder.recipeAdvancement();
                }
            }, registries);
            return generated;
        }
    }

    private static RegistryOps<JsonElement> ops;

    public static void main(String[] args) throws Exception {
        net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        // 条件解码会查询已加载模组，隔离环境里没有目标模组，条件判定为不成立
        net.neoforged.fml.ModList.of(List.of(), List.of());
        var setLoadedMods = net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods", List.class);
        setLoadedMods.setAccessible(true);
        setLoadedMods.invoke(net.neoforged.fml.ModList.get(), List.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var setSync = net.neoforged.neoforge.registries.BaseMappedRegistry.class
                .getDeclaredMethod("setSync", boolean.class);
        setSync.setAccessible(true);
        setSync.invoke(BuiltInRegistries.ITEM, true);
        setSync.invoke(BuiltInRegistries.DATA_COMPONENT_TYPE, true);

        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        ops = RegistryOps.create(JsonOps.INSTANCE, registries);

        // 注册配方类型与序列化器
        var typeRegistry = (MappedRegistry<RecipeType<?>>) BuiltInRegistries.RECIPE_TYPE;
        var serializerRegistry = (MappedRegistry<RecipeSerializer<?>>) BuiltInRegistries.RECIPE_SERIALIZER;
        typeRegistry.unfreeze();
        serializerRegistry.unfreeze();
        var type = Registry.register(typeRegistry, RecipeRegister.PRESS_RECIPE.getId(),
                new RecipeType<PlatePressRecipe>() {});
        Registry.register(serializerRegistry, RecipeRegister.PRESS_SERIALIZER.getId(), PlatePressRecipe.serializer());
        typeRegistry.freeze();
        serializerRegistry.freeze();
        check(type == RecipeRegister.PRESS_RECIPE.get(), "registered type matches holder");

        // 隔离环境不会触发 NeoForge 的注册事件，这里补上条件编解码器表与 mod_loaded 条件
        var rootRegistry = (MappedRegistry<Registry<?>>) BuiltInRegistries.REGISTRY;
        rootRegistry.unfreeze();
        ((net.minecraft.core.WritableRegistry) rootRegistry).register(
                net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.CONDITION_CODECS,
                net.neoforged.neoforge.registries.NeoForgeRegistries.CONDITION_SERIALIZERS,
                net.minecraft.core.RegistrationInfo.BUILT_IN);
        rootRegistry.freeze();

        var conditionRegistry = (MappedRegistry<MapCodec<? extends ICondition>>)
                net.neoforged.neoforge.registries.NeoForgeRegistries.CONDITION_SERIALIZERS;
        conditionRegistry.unfreeze();
        ((net.minecraft.core.WritableRegistry) conditionRegistry).register(
                ResourceKey.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.CONDITION_CODECS,
                        id("neoforge", "mod_loaded")),
                net.neoforged.neoforge.common.conditions.ModLoadedCondition.CODEC,
                net.minecraft.core.RegistrationInfo.BUILT_IN);
        conditionRegistry.freeze();

        // 产物来自 create / mekanism / anvilcraft，这里注册占位物品代替它们已加载的情形
        var itemRegistry = (MappedRegistry<Item>) BuiltInRegistries.ITEM;
        itemRegistry.unfreeze();
        var ironSheet = registerItem(itemRegistry, "create", "iron_sheet");
        var goldenSheet = registerItem(itemRegistry, "create", "golden_sheet");
        var copperSheet = registerItem(itemRegistry, "create", "copper_sheet");
        var ironDust = registerItem(itemRegistry, "mekanism", "dust_iron");
        var goldDust = registerItem(itemRegistry, "mekanism", "dust_gold");
        var copperDust = registerItem(itemRegistry, "mekanism", "dust_copper");
        itemRegistry.freeze();

        // 输入标签按 c:storage_blocks/* 与 c:ores/* 的实际内容绑定
        itemRegistry.bindTags(Map.of(
                tag("c", "storage_blocks/iron"), List.of(holder(Items.IRON_BLOCK)),
                tag("c", "storage_blocks/gold"), List.of(holder(Items.GOLD_BLOCK)),
                tag("c", "storage_blocks/copper"), List.of(holder(Items.COPPER_BLOCK)),
                tag("c", "ores/iron"), List.of(holder(Items.IRON_ORE)),
                tag("c", "ores/gold"), List.of(holder(Items.GOLD_ORE)),
                tag("c", "ores/copper"), List.of(holder(Items.COPPER_ORE))
        ));

        var provider = new TestProvider(new PackOutput(Path.of("build", "plate-recipe-check", "empty")),
                java.util.concurrent.CompletableFuture.completedFuture(registries));

        // 第一轮：anvilcraft 未加载，钛配方因产物物品不存在而不生成
        var generated = provider.generate(null, registries);
        check(generated.size() == 6, "provider generated 6 recipes without anvilcraft, got " + generated.size());
        check(!generated.containsKey(id("advancedrocketry", "plate_press/block_titanium")),
                "titanium recipe skipped when anvilcraft is absent");
        check(generated.containsKey(id("advancedrocketry", "plate_press/block_iron")), "block_iron present");
        check(generated.containsKey(id("advancedrocketry", "plate_press/ore_copper")), "ore_copper present");

        // JSON 结构核对
        var ironJson = generated.get(id("advancedrocketry", "plate_press/block_iron")).getAsJsonObject();
        check(ironJson.get("type").getAsString().equals("advancedrocketry:plate_press"), "json type field");
        check(ironJson.getAsJsonObject("ingredient").get("tag").getAsString().equals("c:storage_blocks/iron"),
                "json ingredient tag");
        check(ironJson.getAsJsonObject("result").get("id").getAsString().equals("create:iron_sheet"),
                "json result id");
        check(ironJson.getAsJsonObject("result").get("count").getAsInt() == 4, "json result count");
        var conditions = ironJson.getAsJsonArray("neoforge:conditions");
        check(conditions.size() == 1, "json condition count");
        check(conditions.get(0).getAsJsonObject().get("modid").getAsString().equals("create"), "json condition modid");
        check(conditions.get(0).getAsJsonObject().get("type").getAsString().equals("neoforge:mod_loaded"),
                "json condition type");

        var copperOreJson = generated.get(id("advancedrocketry", "plate_press/ore_copper")).getAsJsonObject();
        check(copperOreJson.getAsJsonObject("result").get("count").getAsInt() == 2, "ore recipe yields 2");
        var goldJson = generated.get(id("advancedrocketry", "plate_press/block_gold")).getAsJsonObject();
        check(goldJson.getAsJsonObject("result").get("id").getAsString().equals("create:golden_sheet"),
                "gold result id");
        var copperJson = generated.get(id("advancedrocketry", "plate_press/block_copper")).getAsJsonObject();
        check(copperJson.getAsJsonObject("result").get("id").getAsString().equals("create:copper_sheet"),
                "copper result id");

        // 反序列化回配方并放进 RecipeManager 查询
        var holders = new ArrayList<RecipeHolder<?>>();
        for (var entry : generated.entrySet()) {
            // 目标模组未安装时，带条件的解码会丢弃该配方
            check(Recipe.CONDITIONAL_CODEC.parse(ops, entry.getValue()).getOrThrow().isEmpty(),
                    "conditional decode drops recipe without target mod " + entry.getKey());
            // 配方本体单独解码
            var recipe = Recipe.CODEC.parse(ops, entry.getValue()).getOrThrow();
            check(recipe.getType() == type, "decoded type dispatch " + entry.getKey());
            check(recipe.getSerializer() == PlatePressRecipe.serializer(), "decoded serializer " + entry.getKey());
            // 条件内容单独解码，不做成立判断
            var decodedConditions = ICondition.LIST_CODEC.parse(ops,
                    entry.getValue().getAsJsonObject().getAsJsonArray("neoforge:conditions")).getOrThrow();
            check(decodedConditions.size() == 1, "decoded condition count " + entry.getKey());
            check(decodedConditions.get(0) instanceof net.neoforged.neoforge.common.conditions.ModLoadedCondition,
                    "decoded condition type " + entry.getKey());
            holders.add(new RecipeHolder<>(entry.getKey(), recipe));
        }

        var manager = new RecipeManager(registries);
        manager.replaceRecipes(holders);

        var ironPress = manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.IRON_BLOCK)), null);
        check(ironPress.isPresent(), "iron block matches a recipe");
        var ironResult = ironPress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(Items.IRON_BLOCK)), registries);
        check(ironResult.getItem() == ironSheet.value(), "iron block yields iron sheet");
        check(ironResult.getCount() == 4, "iron block yields 4 sheets");

        var orePress = manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.IRON_ORE)), null);
        check(orePress.isPresent(), "iron ore matches a recipe");
        var oreResult = orePress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(Items.IRON_ORE)), registries);
        check(oreResult.getItem() == ironDust.value(), "iron ore yields iron dust");
        check(oreResult.getCount() == 2, "iron ore yields 2 dust");

        var goldPress = manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.GOLD_BLOCK)), null);
        check(goldPress.isPresent() && goldPress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(Items.GOLD_BLOCK)), registries).getItem() == goldenSheet.value(),
                "gold block yields golden sheet");
        var copperPress = manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.COPPER_BLOCK)), null);
        check(copperPress.isPresent() && copperPress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(Items.COPPER_BLOCK)), registries).getItem() == copperSheet.value(),
                "copper block yields copper sheet");
        var goldOrePress = manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.GOLD_ORE)), null);
        check(goldOrePress.isPresent() && goldOrePress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(Items.GOLD_ORE)), registries).getItem() == goldDust.value(),
                "gold ore yields gold dust");
        var copperOrePress = manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.COPPER_ORE)), null);
        check(copperOrePress.isPresent() && copperOrePress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(Items.COPPER_ORE)), registries).getItem() == copperDust.value(),
                "copper ore yields copper dust");

        // 不匹配的输入
        check(manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.DIRT)), null).isEmpty(),
                "dirt does not match");
        check(manager.getRecipeFor(type, new PlatePressRecipeInput(ItemStack.EMPTY), null).isEmpty(),
                "empty input does not match");

        // 配方模板不被修改
        var template = new PlatePressRecipe(net.minecraft.world.item.crafting.Ingredient.of(ironSheet.value()),
                new ItemStack(ironSheet.value(), 4));
        var input = new PlatePressRecipeInput(new ItemStack(Items.IRON_BLOCK));
        template.assemble(input, registries).setCount(1);
        check(template.getResultItem(registries).getCount() == 4, "template count unchanged");
        check(template.assemble(input, registries).getCount() == 4, "assembled count stable");

        // 第二轮：anvilcraft 加载后，钛配方生成并能匹配
        itemRegistry.unfreeze();
        var titaniumPlate = registerItem(itemRegistry, "anvilcraft", "titanium_pressure_plate");
        var titaniumBlock = registerItem(itemRegistry, "anvilcraft", "titanium_block");
        itemRegistry.freeze();
        itemRegistry.bindTags(Map.of(tag("c", "storage_blocks/titanium"), List.of(titaniumBlock)));

        var withAnvilcraft = provider.generate(null, registries);
        check(withAnvilcraft.size() == 7, "provider generated 7 recipes with anvilcraft, got " + withAnvilcraft.size());
        var titaniumJson = withAnvilcraft.get(id("advancedrocketry", "plate_press/block_titanium")).getAsJsonObject();
        check(titaniumJson.getAsJsonObject("ingredient").get("tag").getAsString().equals("c:storage_blocks/titanium"),
                "titanium ingredient tag");
        check(titaniumJson.getAsJsonArray("neoforge:conditions").get(0).getAsJsonObject()
                .get("modid").getAsString().equals("anvilcraft"), "titanium condition modid");

        var titaniumHolders = new ArrayList<RecipeHolder<?>>();
        for (var entry : withAnvilcraft.entrySet()) {
            titaniumHolders.add(new RecipeHolder<>(entry.getKey(),
                    Recipe.CODEC.parse(ops, entry.getValue()).getOrThrow()));
        }
        var titaniumManager = new RecipeManager(registries);
        titaniumManager.replaceRecipes(titaniumHolders);
        var titaniumPress = titaniumManager.getRecipeFor(type,
                new PlatePressRecipeInput(new ItemStack(titaniumBlock.value())), null);
        check(titaniumPress.isPresent(), "titanium block matches a recipe");
        check(titaniumPress.get().value().assemble(
                new PlatePressRecipeInput(new ItemStack(titaniumBlock.value())), registries).getItem()
                == titaniumPlate.value(), "titanium block yields titanium plate");

        // 用 provider 自己的 run 路径落盘，输出格式与 runData 一致
        var datagenProvider = new PlatePressRecipeProvider(
                new PackOutput(Path.of("src", "generated", "resources")),
                java.util.concurrent.CompletableFuture.completedFuture(registries));
        datagenProvider.run(net.minecraft.data.CachedOutput.NO_CACHE).join();
        for (String name : List.of("block_iron", "block_gold", "block_copper", "block_titanium",
                "ore_iron", "ore_gold", "ore_copper")) {
            var file = Path.of("src", "generated", "resources", "data", "advancedrocketry", "recipe",
                    "plate_press", name + ".json");
            check(java.nio.file.Files.exists(file), "generated file " + file);
        }

        System.out.println("PASS: " + checks + " plate press provider checks");
    }
}
