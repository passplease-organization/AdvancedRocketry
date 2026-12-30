package passplease.advancedRocketry.material;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.neoforged.neoforge.common.conditions.ICondition;
import passplease.advancedRocketry.api.Constants;

/** Resolve only our own recipes against this reload's tag snapshot, before recipe and network codecs run. */
public final class MaterialRecipes {
    private MaterialRecipes() {}

    public static Map<ResourceLocation, JsonElement> resolve(Map<ResourceLocation, JsonElement> files, ICondition.IContext tags) {
        var result = new LinkedHashMap<>(files);
        files.forEach((id, file) -> {
            if (!id.getNamespace().equals(Constants.MODID) || !file.isJsonObject()) return;
            var recipe = file.getAsJsonObject().deepCopy();
            for (String field : new String[]{"key", "ingredient", "ingredients", "base", "addition"})
                ingredients(recipe.get(field), tags);
            output(recipe.get("result"), tags);
            output(recipe.get("results"), tags);
            result.put(id, recipe);
        });
        return result;
    }

    private static void ingredients(JsonElement node, ICondition.IContext tags) {
        if (node == null) return;
        if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(child -> ingredients(child, tags));
        } else if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            if (object.size() == 1 && object.has("item") && object.get("item").isJsonPrimitive()) {
                var id = ResourceLocation.tryParse(object.get("item").getAsString());
                var tag = id == null ? null : Materials.tag(id);
                if (tag != null && tags.getTag(TagKey.create(Registries.ITEM, tag)).stream()
                        .anyMatch(h -> h.unwrapKey().orElseThrow().location().equals(id))) {
                    object.remove("item");
                    object.addProperty("tag", tag.toString());
                }
            } else if (!object.has("type")) {
                object.entrySet().forEach(e -> ingredients(e.getValue(), tags));
            }
        }
    }

    private static void output(JsonElement node, ICondition.IContext tags) {
        if (node == null) return;
        if (node.isJsonArray()) {
            node.getAsJsonArray().forEach(child -> output(child, tags));
            return;
        }
        if (!node.isJsonObject()) return;
        var stack = node.getAsJsonObject();
        if (!stack.has("id") || !stack.get("id").isJsonPrimitive() || stack.has("components")) return;
        var id = ResourceLocation.tryParse(stack.get("id").getAsString());
        if (id == null || !id.getNamespace().equals(Constants.MODID)) return;
        var tag = Materials.tag(id);
        if (tag == null) return;
        Materials.selectItem(tag, id, tags::getTag).ifPresent(preferred -> stack.addProperty("id", preferred.toString()));
    }
}
