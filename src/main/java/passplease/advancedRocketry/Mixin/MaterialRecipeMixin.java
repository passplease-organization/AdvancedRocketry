package passplease.advancedRocketry.Mixin;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import passplease.advancedRocketry.material.MaterialRecipes;

@Mixin(RecipeManager.class)
public abstract class MaterialRecipeMixin extends SimpleJsonResourceReloadListener {
    protected MaterialRecipeMixin(Gson gson, String path) { super(gson, path); }

    @ModifyVariable(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"), argsOnly = true)
    private Map<ResourceLocation, JsonElement> advancedRocketry$materials(Map<ResourceLocation, JsonElement> files) {
        return MaterialRecipes.resolve(files, getContext());
    }
}
