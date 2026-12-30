package passplease.advancedRocketry.dimension;

import passplease.advancedRocketry.api.ARConfiguration;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.material.Materials;

/** 在服务端绑定行星时解析标签，区块线程只读取不可变矿物表。 */
final class GeodeOres {

    private GeodeOres() {}

    static List<BlockState> resolve(ResourceLocation planet, boolean blacklist) {
        return resolve(planet, blacklist, ARConfiguration.getCurrentConfig().standardGeodeOres);
    }

    static List<BlockState> resolve(ResourceLocation planet, boolean blacklist, List<String> names) {
        var configured = new LinkedHashSet<Block>();
        for (String value : names) {
            String name = value.trim();
            if (name.startsWith("ore") && name.length() > 3 && Character.isUpperCase(name.charAt(3))) {
                String material = com.google.common.base.CaseFormat.UPPER_CAMEL.to(
                        com.google.common.base.CaseFormat.LOWER_UNDERSCORE, name.substring(3));
                addTag(configured, ResourceLocation.tryParse("c:ores/" + material));
            } else if (name.startsWith("#")) {
                addTag(configured, ResourceLocation.tryParse(name.substring(1)));
            } else {
                var id = ResourceLocation.tryParse(name);
                if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(configured::add);
            }
        }
        var ores = new LinkedHashSet<Block>();
        if (blacklist) {
            addTag(ores, ResourceLocation.parse("c:ores"));
            ores.removeAll(configured);
        } else ores.addAll(configured);
        if (planet != null) addTag(ores, planet.withPrefix("geode_ores/"));
        return ores.stream().map(block -> {
            var tag = block.builtInRegistryHolder().tags().map(TagKey::location)
                    .filter(id -> id.getNamespace().equals("c") && id.getPath().startsWith("ores/"))
                    .sorted().findFirst().orElse(null);
            if (tag == null) return block;
            return Materials.ores(tag, Materials.ground(block)).stream().map(net.minecraft.core.Holder::value)
                    .filter(ores::contains).findFirst().orElse(block);
        }).distinct().map(Block::defaultBlockState)
                .filter(state -> !state.isAir() && state.getFluidState().isEmpty()).toList();
    }

    private static void addTag(Set<Block> output, ResourceLocation id) {
        if (id == null) return;
        if (id.getNamespace().equals("c") && id.getPath().startsWith("ores/")) {
            for (var ground : List.of(Materials.Ground.STONE, Materials.Ground.DEEPSLATE))
                Materials.ores(id, ground).forEach(h -> output.add(h.value()));
            return;
        }
        var registry = BuiltInRegistries.BLOCK;
        registry.getTag(TagKey.create(Registries.BLOCK, id)).ifPresent(tag -> tag.stream()
                .map(holder -> holder.value()).sorted(Comparator.comparing(registry::getKey)).forEach(output::add));
    }
}
