package passplease.advancedRocketry.material;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import passplease.advancedRocketry.api.Constants;

/** Each form is independent. A plate provider cannot suppress rods or sheets. */
public final class Materials {
    private Materials() {}

    private static final Set<String> METALS = Set.of("iron", "gold", "silicon", "copper", "tin", "steel", "titanium",
            "aluminum", "iridium", "titanium_aluminide", "titanium_iridium", "rutile", "dilithium");
    private static final Map<String, String> FORMS = Map.ofEntries(
            Map.entry("block", "storage_blocks"), Map.entry("ore", "ores"), Map.entry("ingot", "ingots"),
            Map.entry("nugget", "nuggets"), Map.entry("dust", "dusts"), Map.entry("plate", "plates"),
            Map.entry("sheet", "sheets"), Map.entry("rod", "rods"), Map.entry("gear", "gears"),
            Map.entry("fan", "fans"), Map.entry("coil", "coils"), Map.entry("gem", "gems"), Map.entry("boule", "boules"));

    // Preserve the existing plate press integrations for all other outputs of these forms.
    private static final Set<String> PREFERRED = Set.of("create:copper_sheet", "create:golden_sheet", "create:iron_sheet",
            "anvilcraft:titanium_pressure_plate", "mekanism:dust_copper", "mekanism:dust_gold", "mekanism:dust_iron");

    public static final Comparator<ResourceLocation> ORDER = Comparator
            .comparing((ResourceLocation id) -> id.getNamespace().equals(Constants.MODID))
            .thenComparing(id -> !PREFERRED.contains(id.toString()))
            .thenComparing(ResourceLocation::getNamespace).thenComparing(ResourceLocation::getPath);

    public static ResourceLocation tag(ResourceLocation item) {
        if (!item.getNamespace().equals(Constants.MODID) && !item.getNamespace().equals("minecraft")) return null;
        String path = item.getPath();
        if (path.startsWith("deepslate_") && path.endsWith("_ore")) path = path.substring("deepslate_".length());
        int split = path.lastIndexOf('_');
        if (split < 1) return null;
        String metal = path.substring(0, split);
        String form = FORMS.get(path.substring(split + 1));
        if (form == null || !METALS.contains(metal)) return null;
        return ResourceLocation.fromNamespaceAndPath("c", form + "/" + metal);
    }

    public static List<ResourceLocation> aliases(ResourceLocation tag) {
        if (!tag.getNamespace().equals("c")) return List.of(tag);
        String path = tag.getPath();
        if (path.equals("ores/rutile") || path.equals("ores/titanium"))
            return List.of(ResourceLocation.parse("c:ores/rutile"), ResourceLocation.parse("c:ores/titanium"));
        if (path.endsWith("/aluminum")) return List.of(tag, tag.withPath(path.replace("/aluminum", "/aluminium")));
        if (path.endsWith("/aluminium")) return List.of(tag, tag.withPath(path.replace("/aluminium", "/aluminum")));
        return List.of(tag);
    }

    public enum Ground { STONE, DEEPSLATE, OTHER }

    // 部分模组只声明矿种标签。先看岩层标签，缺失时兼容常见的注册名。
    private static Ground ground(ResourceLocation id, boolean deep, boolean stone, boolean nether) {
        if (deep) return Ground.DEEPSLATE;
        if (stone) return Ground.STONE;
        if (nether) return Ground.OTHER;
        String path = id.getPath();
        if (path.contains("deepslate")) return Ground.DEEPSLATE;
        return path.startsWith("nether_") || path.contains("netherrack") ? Ground.OTHER : Ground.STONE;
    }

    public static Ground ground(Block block) {
        var holder = block.builtInRegistryHolder();
        return ground(BuiltInRegistries.BLOCK.getKey(block), holder.is(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE),
                holder.is(Tags.Blocks.ORES_IN_GROUND_STONE), holder.is(Tags.Blocks.ORES_IN_GROUND_NETHERRACK));
    }

    private static boolean oreTag(ResourceLocation tag) {
        return tag.getNamespace().equals("c") && tag.getPath().startsWith("ores/");
    }

    private static Ground requestedGround(ResourceLocation tag, ResourceLocation local) {
        if (!oreTag(tag)) return null;
        return local != null && local.getPath().startsWith("deepslate_") ? Ground.DEEPSLATE : Ground.STONE;
    }

    private static Collection<Holder<Item>> boundItems(TagKey<Item> tag) {
        return BuiltInRegistries.ITEM.getTag(tag).map(set -> set.stream().toList()).orElse(List.of());
    }

    // 所有候选先按用途筛选，再统一按外部优先、已有兼容项、完整注册名排序。
    private static <T> Stream<T> ranked(Stream<T> candidates, Function<T, ResourceLocation> id) {
        return candidates.filter(value -> !id.apply(value).equals(ResourceLocation.withDefaultNamespace("air")))
                .sorted(Comparator.comparing(id, ORDER));
    }

    /** 配方重载、同步隐藏列表和游戏内查找各自提供本轮标签，不能在重载时读上一次的绑定。 */
    static Optional<ResourceLocation> selectItem(ResourceLocation tag, ResourceLocation local,
            Function<TagKey<Item>, Collection<Holder<Item>>> tags) {
        Ground requested = requestedGround(tag, local);
        var members = aliases(tag).stream().flatMap(key -> tags.apply(TagKey.create(Registries.ITEM, key)).stream());
        if (requested != null) {
            var deep = tags.apply(Tags.Items.ORES_IN_GROUND_DEEPSLATE);
            var stone = tags.apply(Tags.Items.ORES_IN_GROUND_STONE);
            var nether = tags.apply(Tags.Items.ORES_IN_GROUND_NETHERRACK);
            members = members.filter(h -> ground(BuiltInRegistries.ITEM.getKey(h.value()),
                    deep.contains(h), stone.contains(h), nether.contains(h)) == requested);
        }
        var ids = members.map(h -> BuiltInRegistries.ITEM.getKey(h.value()))
                .filter(id -> local == null || !id.getNamespace().equals(Constants.MODID) || id.equals(local));
        return ranked(ids, Function.identity()).findFirst();
    }

    public static Optional<Item> item(TagKey<Item> tag) {
        return selectItem(tag.location(), null, Materials::boundItems).map(BuiltInRegistries.ITEM::get);
    }

    public static Item replacement(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (!id.getNamespace().equals(Constants.MODID)) return item;
        var key = tag(id);
        if (key == null) return item;
        return selectItem(key, id, Materials::boundItems).map(BuiltInRegistries.ITEM::get).orElse(item);
    }

    public static Optional<Block> preferredBlock(Collection<Holder<Block>> blocks) {
        return ranked(blocks.stream().map(Holder::value), BuiltInRegistries.BLOCK::getKey).findFirst();
    }

    /** 普通矿与深层矿分别查重，不用另一岩层的候选填空。 */
    public static List<Holder<Block>> ores(ResourceLocation tag, Ground ground) {
        var blocks = new LinkedHashSet<Holder<Block>>();
        for (var alias : aliases(tag)) {
            BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, alias)).forEach(blocks::add);
            if (oreTag(alias))
                for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, alias)))
                    blocks.add(Block.byItem(item.value()).builtInRegistryHolder());
        }
        var candidates = blocks.stream().filter(h -> h.value().defaultBlockState().getFluidState().isEmpty()
                && ground(h.value()) == ground);
        return ranked(candidates, h -> BuiltInRegistries.BLOCK.getKey(h.value())).toList();
    }

    public static List<Holder<Block>> ores(ResourceLocation tag) {
        return ores(tag, Ground.STONE);
    }

    /** Merge on the server before bindTags, so clients receive exactly the same hidden entries. */
    public static Map<TagKey<Item>, List<Holder<Item>>> itemTags(Map<TagKey<Item>, List<Holder<Item>>> input) {
        var result = new HashMap<>(input);
        var hidden = new LinkedHashSet<>(input.getOrDefault(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS, List.of()));
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            var id = entry.getKey().location();
            if (!id.getNamespace().equals(Constants.MODID)) continue;
            var key = tag(id);
            if (key == null) continue;
            var members = new LinkedHashSet<Holder<Item>>();
            for (var alias : aliases(key)) members.addAll(input.getOrDefault(TagKey.create(Registries.ITEM, alias), List.of()));
            if (members.isEmpty()) continue;
            if (selectItem(key, id, k -> input.getOrDefault(k, List.of()))
                    .filter(candidate -> !candidate.equals(id)).isPresent())
                hidden.add(entry.getValue().builtInRegistryHolder());
            result.put(TagKey.create(Registries.ITEM, key), List.copyOf(members));
        }
        result.put(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS, List.copyOf(hidden));
        return result;
    }
}
