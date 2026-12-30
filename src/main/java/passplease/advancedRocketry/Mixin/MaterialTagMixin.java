package passplease.advancedRocketry.Mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import passplease.advancedRocketry.material.Materials;

@Mixin(ReloadableServerResources.class)
public abstract class MaterialTagMixin {
    @ModifyArg(method = "updateRegistryTags(Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/tags/TagManager$LoadResult;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;bindTags(Ljava/util/Map;)V"), index = 0)
    private static Map<TagKey<Item>, List<Holder<Item>>> advancedRocketry$hideDuplicates(Map<TagKey<Item>, List<Holder<Item>>> tags) {
        if (tags.isEmpty() || !tags.keySet().iterator().next().registry().equals(Registries.ITEM)) return tags;
        return Materials.itemTags(tags);
    }
}
