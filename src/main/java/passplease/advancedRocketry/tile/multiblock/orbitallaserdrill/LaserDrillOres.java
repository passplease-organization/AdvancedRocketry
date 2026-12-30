package passplease.advancedRocketry.tile.multiblock.orbitallaserdrill;

import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Collections;
import passplease.advancedRocketry.dimension.OreSources;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.*;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import passplease.advancedRocketry.dimension.PlanetChunkGenerator;

/** Expected vein volume, without generating chunks or advancing the world's RNG. */
public final class LaserDrillOres {
    private LaserDrillOres() {}
    private record Cached(Set<?> biomes, Distribution distribution) {}
    private static final Map<ServerLevel, Cached> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    public static void tagsUpdated(TagsUpdatedEvent event) { CACHE.clear(); OreSources.clear(); }

    /** Relative weights before the space laser loot table and block drops. */
    public static Map<Block, Double> weights(ServerLevel level) {
        var pool = distribution(level);
        var weights = new java.util.LinkedHashMap<Block, Double>();
        double previous = 0;
        for (int i = 0; i < pool.states.size(); i++) {
            double next = pool.cumulative.get(i);
            weights.merge(pool.states.get(i).getBlock(), (next - previous) / pool.total, Double::sum);
            previous = next;
        }
        return weights;
    }

    public static Set<Block> find(ServerLevel level) {
        return distribution(level).states.stream().map(BlockState::getBlock)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    static Distribution distribution(ServerLevel level) {
        var biomes = level.getChunkSource().getGenerator().getBiomeSource().possibleBiomes();
        return CACHE.compute(level, (key, old) -> old != null && old.biomes == biomes
                ? old : new Cached(biomes, scan(key))).distribution;
    }

    static final class Distribution {
        private final List<BlockState> states = new ArrayList<>();
        private final List<Double> cumulative = new ArrayList<>();
        private double total;

        void add(OreConfiguration vein, double attempts, boolean explicit) {
            var targets = vein.targetStates.stream().map(target -> target.state)
                    .filter(state -> explicit || state.is(Tags.Blocks.ORES) || state.getTags().anyMatch(tag -> tag.location().getNamespace().equals("c") && tag.location().getPath().startsWith("ores/"))).distinct().toList();
            if (targets.isEmpty() || attempts <= 0 || vein.size <= 0) return;
            // Alternative replacement targets share one vein's weight.
            double weight = attempts * vein.size / targets.size();
            for (var state : targets) {
                states.add(state);
                cumulative.add(total += weight);
            }
        }

        Optional<BlockState> pick(RandomSource random) {
            if (states.isEmpty()) return Optional.empty();
            double roll = random.nextDouble() * total;
            int lo = 0, hi = states.size() - 1;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (roll < cumulative.get(mid)) hi = mid;
                else lo = mid + 1;
            }
            return Optional.of(states.get(lo));
        }
    }

    private static Distribution scan(ServerLevel level) {
        var result = new Distribution();
        var generator = level.getChunkSource().getGenerator();
        if (generator instanceof PlanetChunkGenerator planet) {
            planet.forEachPlanetVein(level, (config, count) -> result.add(config, count, true));
        }
        else OreSources.forEachFallback(level, (config, count) -> result.add(config, count, true));
        for (var source : OreSources.active(level)) result.add(source.ore(), source.attempts(), false);
        return result;
    }

    public static double attempts(PlacedFeature feature) {
        double count = 1;
        for (var modifier : feature.placement()) {
            // Vanilla exposes these parameters through codecs, without public accessors.
            if (modifier instanceof CountPlacement placement) {
                var data = CountPlacement.CODEC.codec().encodeStart(JsonOps.INSTANCE, placement).getOrThrow();
                var provider = IntProvider.CODEC.parse(JsonOps.INSTANCE, data.getAsJsonObject().get("count")).getOrThrow();
                if (provider.getMinValue() == provider.getMaxValue()) count *= provider.getMinValue();
                else {
                    var random = RandomSource.create(0);
                    double sum = 0;
                    for (int i = 0; i < 1024; i++) sum += provider.sample(random);
                    count *= sum / 1024;
                }
            } else if (modifier instanceof RarityFilter rarity) {
                var data = RarityFilter.CODEC.codec().encodeStart(JsonOps.INSTANCE, rarity).getOrThrow();
                count /= data.getAsJsonObject().get("chance").getAsInt();
            }
        }
        return count;
    }
}
