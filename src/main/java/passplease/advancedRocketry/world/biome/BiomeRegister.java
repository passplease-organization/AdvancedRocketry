package passplease.advancedRocketry.world.biome;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.*;
import javax.annotation.Nullable;
import net.minecraft.data.worldgen.BiomeDefaultFeatures;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.dimension.PlanetBiome.Temperature;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.dimension.PlanetBiome;

/** 数据生成负责注册实际群系，服务端按当前存档构建行星适配表。 */
public final class BiomeRegister {
    public static final TagKey<Biome> COLD = Tags.Biomes.IS_COLD;
    public static final TagKey<Biome> HOT = Tags.Biomes.IS_HOT;
    public static final TagKey<Biome> OCEAN = BiomeTags.IS_OCEAN;
    public static final ResourceKey<Biome> SPACE = key("space");
    public static final ResourceKey<Biome> MOON = key("moon");
    public static final ResourceKey<Biome> MOON_DARK = key("moondark");
    public static final ResourceKey<Biome> ALIEN_FOREST = key("alien_forest");
    public static final ResourceKey<Biome> HOT_DRY_ROCK = key("hotdryrock");
    public static final ResourceKey<Biome> STORMLAND = key("stormland");
    public static final ResourceKey<Biome> CRYSTAL_CHASMS = key("crystalchasms");
    public static final ResourceKey<Biome> DEEP_SWAMP = key("deepswamp");
    public static final ResourceKey<Biome> MARSH = key("marsh");
    public static final ResourceKey<Biome> OCEAN_SPIRES = key("oceanspires");
    public static final ResourceKey<Biome> VOLCANIC = key("volcanic");
    public static final ResourceKey<Biome> VOLCANIC_BARREN = key("volcanicbarren");
    private static final Set<ResourceKey<Biome>> EXCLUDED =
            Set.of(SPACE, Biomes.THE_VOID, HOT_DRY_ROCK, VOLCANIC);
    private static final Map<ResourceKey<Biome>, PlanetBiome> CODE = new LinkedHashMap<>();

    public record Rules(Set<String> blacklist, Set<String> single, Set<String> highPressure,
                        boolean excludeVanilla, int maximum) {
        public Rules {
            blacklist = Set.copyOf(blacklist);
            single = Set.copyOf(single);
            highPressure = Set.copyOf(highPressure);
        }
    }

    private record State(Registry<Biome> registry, Map<ResourceKey<Biome>, PlanetBiome> entries,
                         Rules rules) {}
    private static volatile State active;
    private static volatile long revision;

    public static long revision() { return revision; }
    private static Map<ResourceLocation, JsonElement> data = Map.of();

    private BiomeRegister() {}

    private static ResourceKey<Biome> key(String path) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Constants.MODID, path));
    }

    private static final List<BuiltinPlanetBiome> BUILTINS = List.of(
            new BiomeGenSpace(),
            new BuiltinPlanetBiome(MOON, Temperature.COLD, .3f, 0, false, false),
            new BuiltinPlanetBiome(MOON_DARK, Temperature.COLD, .3f, 0, false, false),
            new BuiltinPlanetBiome(ALIEN_FOREST, Temperature.NORMAL, .5f, .5f, true, false),
            new BuiltinPlanetBiome(HOT_DRY_ROCK, Temperature.HOT, .9f, 0, false, false),
            new BuiltinPlanetBiome(STORMLAND, Temperature.HOT, .9f, .9f, false, true),
            new BuiltinPlanetBiome(CRYSTAL_CHASMS, Temperature.COLD, .1f, .2f, true, false),
            new BuiltinPlanetBiome(DEEP_SWAMP, Temperature.HOT, .9f, .9f, false, true),
            new BuiltinPlanetBiome(MARSH, Temperature.HOT, .5f, .5f, false, false),
            new BuiltinPlanetBiome(OCEAN_SPIRES, Temperature.NORMAL, .5f, .5f, false, false),
            new BuiltinPlanetBiome(VOLCANIC, Temperature.HOT, 1f, 0, false, false),
            new BuiltinPlanetBiome(VOLCANIC_BARREN, Temperature.HOT, 1f, 0, true, false));

    public static void registerToData(RegistrySetBuilder builder) {
        builder.add(Registries.BIOME, context -> {
            var features = new BiomeGenerationSettings.Builder(context.lookup(Registries.PLACED_FEATURE),
                    context.lookup(Registries.CONFIGURED_CARVER));
            BiomeDefaultFeatures.addDefaultOres(features);
            var ores = features.build();
            for (var biome : BUILTINS)
                context.register(biome.getBiome(), biome.getBiome().equals(SPACE) ? biome.createBiome() : biome.createBiome(ores));
        });
    }

    /** 在 DimensionManager 之前接入服务端事件，行星初始化时即可使用群系规则。 */
    public static void register() {
        BUILTINS.forEach(BiomeRegister::registerEach);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> {
            var registry = event.getRegistryAccess().registryOrThrow(Registries.BIOME);
            event.addListener(new SimpleJsonResourceReloadListener(new Gson(), "advancedrocketry/planet_biomes") {
                @Override
                protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
                    data = Map.copyOf(files);
                    if (active != null) loadFromData(registry, data, currentRules());
                }
            });
        });
        // 初次加载等服务器确定最终注册表，后续重载在 apply 中更新。
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent event) ->
                loadFromData(event.getServer().registryAccess().registryOrThrow(Registries.BIOME), data, currentRules()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            active = null;
            revision++;
            data = Map.of();
        });
    }

    /** 附属在模组初始化阶段注册。数据包不能替换代码对象。 */
    public static synchronized void registerEach(PlanetBiome biome) {
        if (active != null) throw new IllegalStateException("Register planet biomes before server startup");
        if (CODE.putIfAbsent(biome.getBiome(), biome) != null)
            throw new IllegalArgumentException("Duplicate planet biome " + biome.getBiome().location());
        revision++;
    }

    private static Rules currentRules() {
        var config = ARConfiguration.getCurrentConfig();
        return new Rules(
                new HashSet<>(Arrays.asList(config.biomeBlackList)),
                new HashSet<>(Arrays.asList(config.biomeSingle)),
                new HashSet<>(Arrays.asList(config.biomeHighPressure)),
                config.blackListAllVanillaBiomes, config.maxBiomesPerPlanet);
    }

    /** data/<群系命名空间>/advancedrocketry/planet_biomes/<群系路径>.json */
    static synchronized void loadFromData(Registry<Biome> registry, Map<ResourceLocation, JsonElement> files, Rules rules) {
        Map<ResourceKey<Biome>, PlanetBiome> next = new LinkedHashMap<>();
        for (var id : files.keySet())
            if (!registry.containsKey(id)) LogUtils.getLogger().warn("Unknown planet biome {}", id);
        for (var id : registry.keySet().stream().sorted().toList()) {
            var key = ResourceKey.create(Registries.BIOME, id);
            var code = CODE.get(key);
            if (code != null) {
                next.put(key, code);
                continue;
            }
            boolean single = rules.single.contains(id.toString());
            boolean high = rules.highPressure.contains(id.toString());
            try {
                JsonObject json = files.containsKey(id) ? files.get(id).getAsJsonObject() : new JsonObject();
                next.put(key, new DataPlanetBiome(key, json, single, high));
            } catch (RuntimeException ex) {
                LogUtils.getLogger().error("Invalid planet biome {}, excluding it", id, ex);
            }
        }
        active = new State(registry, Collections.unmodifiableMap(next), rules);
        revision++;
    }

    public static List<ResourceKey<Biome>> getAllBiomes() {
        State state = active;
        return List.copyOf((state == null ? CODE : state.entries).keySet());
    }

    public static @Nullable PlanetBiome getDetails(ResourceKey<Biome> biome) {
        State state = active;
        return (state == null ? CODE : state.entries).get(biome);
    }

    public static boolean hasTag(ResourceKey<Biome> biome, TagKey<Biome> tag) {
        State state = active;
        return state != null && state.registry.getHolder(biome).map(holder -> holder.is(tag)).orElse(false);
    }

    public static boolean isExcluded(ResourceKey<Biome> key) {
        State state = active;
        return EXCLUDED.contains(key) || state != null && (state.rules.blacklist.contains(key.location().toString())
                || state.rules.excludeVanilla && key.location().getNamespace().equals("minecraft"));
    }

    public static int maximum() {
        State state = active;
        return state == null ? -1 : state.rules.maximum;
    }
}
