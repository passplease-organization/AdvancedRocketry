package passplease.advancedRocketry.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import passplease.advancedRocketry.material.Materials;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.tags.BlockTags;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.body.Planet;

/** 服务端绑定时把行星矿表解析为不可变的原版矿脉配置。每个矿种按岩层各选一个方块，同一条矿脉共用尝试次数。 */
final class PlanetOres {
    record Entry(ResourceLocation tag, int min, int max, int size, int attempts) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("tag").forGetter(Entry::tag),
                Codec.intRange(0, 319).fieldOf("min_y").forGetter(Entry::min),
                Codec.intRange(1, 320).fieldOf("max_y").forGetter(Entry::max),
                Codec.intRange(1, 64).fieldOf("size").forGetter(Entry::size),
                Codec.intRange(0, 256).fieldOf("attempts").forGetter(Entry::attempts)
        ).apply(i, Entry::new));

        Entry {
            if (min >= max) throw new IllegalArgumentException("Expected min_y < max_y for " + tag);
        }
    }

    record Table(Optional<Planet.AtmosphereTypes> pressure, Optional<Planet.Temps> temperature,
                 boolean replace, List<Entry> ores) {
        static final Codec<Table> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(s -> Planet.AtmosphereTypes.valueOf(s.toUpperCase(Locale.ROOT)), Enum::name)
                        .optionalFieldOf("pressure").forGetter(Table::pressure),
                Codec.STRING.xmap(s -> Planet.Temps.valueOf(s.toUpperCase(Locale.ROOT)), Enum::name)
                        .optionalFieldOf("temperature").forGetter(Table::temperature),
                Codec.BOOL.optionalFieldOf("replace", true).forGetter(Table::replace),
                Entry.CODEC.listOf().fieldOf("ores").forGetter(Table::ores)
        ).apply(i, Table::new));
    }

    record Vein(OreConfiguration config, int min, int max, int attempts, ResourceLocation fallback) {}

    static Table select(Planet planet, Map<ResourceLocation, Table> tables) {
        var pressure = Planet.AtmosphereTypes.getAtmosphereTypeFromValue(planet.getOriginalAtmosphereDensity());
        var temp = Planet.Temps.getTempFromValue(planet.getAverageTemp());
        Table best = null;
        int priority = 0;
        for (var entry : tables.entrySet()) {
            var table = entry.getValue();
            if (table.pressure.orElse(pressure) != pressure || table.temperature.orElse(temp) != temp) continue;
            int score = (table.pressure.isPresent() ? 1 : 0) + (table.temperature.isPresent() ? 1 : 0);
            if (score == 0 && entry.getKey().equals(planet.getId())) return table;
            if (score > priority) {
                priority = score;
                best = table;
            }
        }
        return best;
    }

    static List<Vein> resolve(boolean vacuum, PlanetGeneration settings, Table table) {
        Block host = BuiltInRegistries.BLOCK.getOptional(settings.stone()).orElseThrow();
        RuleTest stone = host.defaultBlockState().is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)
                ? null : new BlockMatchTest(host);
        return resolve(stone, vacuum, table);
    }

    static List<Vein> overworld() {
        return resolve(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), false, null);
    }

    private static List<Vein> resolve(RuleTest stone, boolean vacuum, Table table) {
        var deep = new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
        var entries = new ArrayList<Entry>();
        if (table == null || !table.replace) {
            var c = ARConfiguration.getCurrentConfig();
            if (c.generateCopper) add(entries, "copper", c.copperClumpSize, c.copperPerChunk);
            if (c.generateTin) add(entries, "tin", c.tinClumpSize, c.tinPerChunk);
            if (c.generateRutile) add(entries, "rutile", c.rutileClumpSize, c.rutilePerChunk);
            if (c.generateAluminum) add(entries, "aluminum", c.aluminumClumpSize, c.aluminumPerChunk);
            if (c.generateIridium) add(entries, "iridium", c.IridiumClumpSize, c.IridiumPerChunk);
            if (c.generateDilithium) add(entries, "dilithium", c.dilithiumClumpSize,
                    vacuum ? c.dilithiumPerChunkMoon : c.dilithiumPerChunk);
        }
        int defaults = entries.size();
        if (table != null) entries.addAll(table.ores);
        var result = new ArrayList<Vein>();
        for (int i = 0; i < entries.size(); i++) {
            var rule = entries.get(i);
            if (rule.attempts == 0) continue;
            var targets = new ArrayList<OreConfiguration.TargetBlockState>(2);
            if (stone != null) addTarget(targets, rule.tag, Materials.Ground.STONE, stone);
            addTarget(targets, rule.tag, Materials.Ground.DEEPSLATE, deep);
            if (targets.isEmpty()) continue;
            result.add(new Vein(new OreConfiguration(targets, rule.size), rule.min, rule.max,
                    rule.attempts, i < defaults ? rule.tag : null));
        }
        return List.copyOf(result);
    }

    private static void addTarget(List<OreConfiguration.TargetBlockState> targets, ResourceLocation tag,
                                  Materials.Ground ground, RuleTest host) {
        var candidates = Materials.ores(tag, ground);
        if (!candidates.isEmpty())
            targets.add(OreConfiguration.target(host, candidates.getFirst().value().defaultBlockState()));
    }

    private static void add(List<Entry> entries, String name, int size, int attempts) {
        if (size > 0 && attempts > 0) entries.add(new Entry(ResourceLocation.parse("c:ores/" + name),
                0, 64, Math.min(64, size), Math.min(256, attempts)));
    }

    static boolean place(WorldGenLevel level, ChunkGenerator generator, ChunkPos chunk,
                      List<Vein> veins, RandomSource random) {
        boolean placed = false;
        for (var vein : veins) {
            for (int i = 0; i < vein.attempts; i++) {
                var pos = chunk.getBlockAt(random.nextInt(16), vein.min + random.nextInt(vein.max - vein.min), random.nextInt(16));
                placed |= Feature.ORE.place(vein.config, level, generator, random, pos);
            }
        }
        return placed;
    }
}
