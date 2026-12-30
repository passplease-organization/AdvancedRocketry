package passplease.advancedRocketry.dimension;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import passplease.advancedRocketry.material.Materials;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.LaserDrillOres;

/** Scan the actual per-dimension biome features, not every registered configured feature. */
public final class OreSources {
    private OreSources() {}
    public record Source(OreConfiguration ore, double attempts) {}
    private record Snapshot(Set<?> biomes, List<Source> sources, List<PlanetOres.Vein> veins) {}
    private static final Map<ServerLevel, Snapshot> CACHE = new WeakHashMap<>();

    public static synchronized void clear() { CACHE.clear(); }

    private static synchronized Snapshot snapshot(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        var biomes = generator.getBiomeSource().possibleBiomes();
        var old = CACHE.get(level);
        if (old != null && old.biomes == biomes) return old;
        var sources = new java.util.ArrayList<Source>();
        Set<PlacedFeature> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        var stone = generator instanceof PlanetChunkGenerator planet
                ? BuiltInRegistries.BLOCK.get(planet.generation().stone()) : null;
        boolean fallback = false;
        for (var biome : biomes) {
            for (var step : generator.getBiomeGenerationSettings(biome).features()) {
                for (var holder : step) {
                    var placed = holder.value();
                    if (!seen.add(placed)) continue;
                    if (placed.feature().value().feature() instanceof passplease.advancedRocketry.world.ore.OreGenerator) {
                        fallback = true;
                        continue;
                    }
                    var candidates = placed.getFeatures().map(f -> configuration(f.config())).filter(java.util.Objects::nonNull).toList();
                    if (candidates.isEmpty() || !enabled(level, placed)) continue;
                    double attempts = LaserDrillOres.attempts(placed);
                    for (var ore : candidates) {
                        if (ore.size <= 0 || attempts <= 0) continue;
                        var targets = ore.targetStates.stream().filter(t -> stone == null ||
                                t.target.test(stone.defaultBlockState(), RandomSource.create(0))
                                || t.target.test(net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState(), RandomSource.create(0))).toList();
                        if (!targets.isEmpty())
                            sources.add(new Source(new OreConfiguration(targets, ore.size, ore.discardChanceOnAirExposure), attempts));
                    }
                }
            }
        }
        List<PlanetOres.Vein> rules = List.of();
        if (generator instanceof PlanetChunkGenerator planet) rules = planet.configuredVeins();
        else if (fallback && level.dimension().equals(Level.OVERWORLD)) rules = PlanetOres.overworld();
        var extra = rules.stream().map(v -> missingTargets(v, sources))
                .flatMap(Optional::stream).toList();
        var result = new Snapshot(biomes, List.copyOf(sources), extra);
        CACHE.put(level, result);
        return result;
    }

    // 已挂载的普通矿脉只抑制普通补矿，深层矿脉同理。显式矿表不参与补矿去重。
    private static Optional<PlanetOres.Vein> missingTargets(PlanetOres.Vein vein, List<Source> sources) {
        if (vein.fallback() == null) return Optional.of(vein);
        var missing = vein.config().targetStates.stream().filter(target -> {
            var options = Materials.ores(vein.fallback(), Materials.ground(target.state.getBlock()));
            return sources.stream().noneMatch(source -> source.ore.targetStates.stream()
                    .anyMatch(t -> options.stream().anyMatch(h -> t.state.is(h.value()))));
        }).toList();
        if (missing.isEmpty()) return Optional.empty();
        if (missing.size() == vein.config().targetStates.size()) return Optional.of(vein);
        var config = new OreConfiguration(missing, vein.config().size, vein.config().discardChanceOnAirExposure);
        return Optional.of(new PlanetOres.Vein(config, vein.min(), vein.max(), vein.attempts(), vein.fallback()));
    }

    static List<PlanetOres.Vein> veins(ServerLevel level) { return snapshot(level).veins; }
    public static List<Source> active(ServerLevel level) { return snapshot(level).sources; }

    public static boolean placeOverworld(net.minecraft.world.level.WorldGenLevel level, net.minecraft.world.level.chunk.ChunkGenerator generator,
                                         net.minecraft.world.level.ChunkPos pos, RandomSource random) {
        return PlanetOres.place(level, generator, pos, veins(level.getLevel()), random);
    }

    public static void forEachFallback(ServerLevel level, java.util.function.BiConsumer<OreConfiguration, Integer> consumer) {
        for (var vein : veins(level)) consumer.accept(vein.config(), vein.attempts());
    }

    static boolean isOre(PlacedFeature placed) {
        return placed.getFeatures().anyMatch(feature -> feature.config() instanceof OreConfiguration
                || feature.config().getClass().getName().equals(MEKANISM_ORE));
    }

    private static final String MEKANISM_ORE = "mekanism.common.world.ResizableOreFeatureConfig";

    private static boolean enabled(ServerLevel level, PlacedFeature placed) {
        for (var modifier : placed.placement()) {
            var id = BuiltInRegistries.PLACEMENT_MODIFIER_TYPE.getKey(modifier.type());
            // Only evaluate an actual config switch. Sampling rarity or biome filters at one point is not evidence.
            if (ResourceLocation.parse("mekanism:disableable").equals(id)
                    && modifier.getPositions(new PlacementContext(level, level.getChunkSource().getGenerator(), Optional.of(placed)),
                            RandomSource.create(0), BlockPos.ZERO).findAny().isEmpty()) return false;
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    private static OreConfiguration configuration(Object config) {
        if (config instanceof OreConfiguration ore) return ore;
        // Mekanism is runtimeOnly. Its resizable veins expose the current configured size and vanilla target states.
        var type = config.getClass();
        if (!type.getName().equals(MEKANISM_ORE)) return null;
        try {
            int size = ((IntSupplier) type.getMethod("size").invoke(config)).getAsInt();
            return new OreConfiguration((List<OreConfiguration.TargetBlockState>) type.getMethod("targetStates").invoke(config), size);
        } catch (ReflectiveOperationException | ClassCastException failure) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not read Mekanism ore configuration", failure);
            return null;
        }
    }
}
