package passplease.advancedRocketry.block;

import com.mojang.serialization.MapCodec;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.conditions.ICondition;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.material.Materials;

/** Tags load after registration. Keep the fallback ID stable for existing worlds. */
public final class SteelBlocks {
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/steel"));
    public static final TagKey<Item> ITEMS = TagKey.create(Registries.ITEM, BLOCKS.location());
    public static final TagKey<Item> INGOTS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "ingots/steel"));

    private SteelBlocks() {}

    private static boolean hasExternal(Collection<Holder<Block>> blocks) {
        return Materials.preferredBlock(blocks)
                .filter(block -> !Constants.MODID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace())).isPresent();
    }

    public static boolean useFallback() {
        return !hasExternal(BuiltInRegistries.BLOCK.getTag(BLOCKS).map(set -> set.stream().toList()).orElse(List.of()));
    }

    public enum FallbackCondition implements ICondition {
        INSTANCE;
        public static final MapCodec<FallbackCondition> CODEC = MapCodec.unit(INSTANCE);
        @Override public boolean test(IContext context) { return !hasExternal(context.getTag(BLOCKS)); }
        @Override public MapCodec<FallbackCondition> codec() { return CODEC; }
    }
}
