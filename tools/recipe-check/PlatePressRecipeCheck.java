import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import passplease.advancedRocketry.recipe.PlatePressRecipe;
import passplease.advancedRocketry.recipe.PlatePressRecipe.PlatePressRecipeInput;

/** 隔离 JVM 中运行真实配方代码；不启动游戏，不加载第三方模组。 */
public class PlatePressRecipeCheck {
    private static int checks;
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }
    public static void main(String[] args) throws Exception {
        // 真实 Loader 的空模组列表，仅用于无游戏的配方单元检查；不代表第三方模组已加载。
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(),
                java.util.List.of(), java.util.List.of(), java.util.Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // 游戏通常由 RegistryManager 配置同步元数据；隔离测试仅补齐此启动前提。
        var setSync = net.neoforged.neoforge.registries.BaseMappedRegistry.class
                .getDeclaredMethod("setSync", boolean.class);
        setSync.setAccessible(true);
        setSync.invoke(BuiltInRegistries.ITEM, true);
        setSync.invoke(BuiltInRegistries.DATA_COMPONENT_TYPE, true);
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var ops = RegistryOps.create(JsonOps.INSTANCE, registries);
        var serializer = PlatePressRecipe.serializer();
        // 仅在测试进程解冻并注册两个条目；不模拟 FML 事件总线或完整模组加载。
        var typeRegistry = (net.minecraft.core.MappedRegistry<net.minecraft.world.item.crafting.RecipeType<?>>) BuiltInRegistries.RECIPE_TYPE;
        var serializerRegistry = (net.minecraft.core.MappedRegistry<net.minecraft.world.item.crafting.RecipeSerializer<?>>) BuiltInRegistries.RECIPE_SERIALIZER;
        typeRegistry.unfreeze();
        serializerRegistry.unfreeze();
        var type = net.minecraft.core.Registry.register(typeRegistry,
                passplease.advancedRocketry.recipe.RecipeRegister.PRESS_RECIPE.getId(),
                new net.minecraft.world.item.crafting.RecipeType<PlatePressRecipe>() {});
        net.minecraft.core.Registry.register(serializerRegistry,
                passplease.advancedRocketry.recipe.RecipeRegister.PRESS_SERIALIZER.getId(), serializer);
        typeRegistry.freeze();
        serializerRegistry.freeze();
        check(serializer == PlatePressRecipe.serializer(), "serializer must be a singleton");
        var result = new ItemStack(Items.IRON_INGOT, 4);
        result.set(DataComponents.CUSTOM_NAME, Component.literal("component round trip"));
        var recipe = new PlatePressRecipe(Ingredient.of(Items.IRON_BLOCK), result);
        var input = new PlatePressRecipeInput(new ItemStack(Items.IRON_BLOCK));
        check(input.size() == 1, "input size");
        check(recipe.matches(input, null), "matching input");
        check(!recipe.matches(new PlatePressRecipeInput(new ItemStack(Items.GOLD_BLOCK)), null), "wrong input");
        check(!recipe.matches(new PlatePressRecipeInput(ItemStack.EMPTY), null), "empty input");
        try { input.getItem(1); throw new AssertionError("invalid slot accepted"); }
        catch (IllegalArgumentException expected) { checks++; }
        result.setCount(1);
        check(recipe.assemble(input, registries).getCount() == 4, "constructor result ownership");
        var output = recipe.assemble(input, registries);
        output.setCount(1);
        check(recipe.assemble(input, registries).getCount() == 4, "assembled result ownership");
        check(recipe.getIngredients().size() == 1, "ingredient exposed");
        var json = serializer.codec().codec().encodeStart(ops, recipe).getOrThrow();
        var decoded = serializer.codec().codec().parse(ops, json).getOrThrow();
        var fullJson = json.getAsJsonObject().deepCopy();
        fullJson.addProperty("type", "advancedrocketry:plate_press");
        var loaded = net.minecraft.world.item.crafting.Recipe.CODEC.parse(ops, fullJson).getOrThrow();
        check(loaded.getType() == type && loaded.getSerializer() == serializer, "registered recipe dispatch");
        var manager = new net.minecraft.world.item.crafting.RecipeManager(registries);
        var recipeId = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("advancedrocketry", "test/plate_press");
        manager.replaceRecipes(java.util.List.of(new net.minecraft.world.item.crafting.RecipeHolder<>(recipeId, loaded)));
        check(manager.getRecipeFor(type, input, null).isPresent(), "RecipeManager positive query");
        check(manager.getRecipeFor(type, new PlatePressRecipeInput(new ItemStack(Items.GOLD_BLOCK)), null).isEmpty(), "RecipeManager negative query");
        check(decoded.matches(input, null), "JSON input round trip");
        check(ItemStack.matches(decoded.assemble(input, registries), recipe.assemble(input, registries)), "JSON count and component round trip");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            serializer.streamCodec().encode(buffer, recipe);
            var networkRecipe = serializer.streamCodec().decode(buffer);
            check(networkRecipe.matches(input, null), "network input round trip");
            check(ItemStack.matches(networkRecipe.assemble(input, registries), recipe.assemble(input, registries)), "network count and component round trip");
            check(buffer.readableBytes() == 0, "network consumes full message");
        } finally { buffer.release(); }
        check(serializer.codec().codec().parse(ops, JsonParser.parseString("{\"ingredient\":{\"item\":\"minecraft:iron_block\"}}" )).error().isPresent(), "missing result rejected");
        // 原版 ItemStack.CODEC 对无效 count 使用默认值 1，保持原版语义。
        var defaultCount = serializer.codec().codec().parse(ops, JsonParser.parseString("{\"ingredient\":{\"item\":\"minecraft:iron_block\"},\"result\":{\"id\":\"minecraft:iron_ingot\",\"count\":0}}" )).getOrThrow();
        check(defaultCount.getResultItem(registries).getCount() == 1, "vanilla count fallback");
        System.out.println("PASS: " + checks + " plate press checks");
    }
}
