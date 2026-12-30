package passplease.advancedRocketry.dimension;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.body.Planet;

/** 随机维度仅序列化资源标识。主世界存档就绪后才构造实际地层与群系分布。 */
public final class PlanetChunkGenerator extends ChunkGenerator {
    public static final MapCodec<PlanetChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            RegistryOps.<Biome, PlanetChunkGenerator>retrieveGetter(Registries.BIOME),
            PlanetGeneration.CODEC.optionalFieldOf("generation").forGetter(g -> g.fixed),
            ResourceLocation.CODEC.optionalFieldOf("random_dimension").forGetter(g -> g.randomDimension),
            BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("surface", Blocks.STONE).forGetter(g -> g.surface)
    ).apply(i, (biomes, fixed, id, surface) -> new PlanetChunkGenerator(new PlanetBiomes(biomes), fixed, id, surface)));

    static void register(IEventBus bus) {
        var types = DeferredRegister.create(Registries.CHUNK_GENERATOR, Constants.MODID);
        types.register("planet", () -> CODEC);
        types.register(bus);
        var sources = DeferredRegister.create(Registries.BIOME_SOURCE, Constants.MODID);
        sources.register("planet", () -> PlanetBiomes.CODEC);
        sources.register(bus);
    }

    private final Optional<PlanetGeneration> fixed;
    private final Optional<ResourceLocation> randomDimension;
    private final Block surface;
    private final PlanetBiomes source;

    private PlanetChunkGenerator(PlanetBiomes source, Optional<PlanetGeneration> fixed,
                                 Optional<ResourceLocation> randomDimension, Block surface) {
        super(source, source::features);
        if (fixed.isPresent() == randomDimension.isPresent())
            throw new IllegalArgumentException("Specify exactly one of generation or random_dimension");
        this.fixed = fixed;
        this.randomDimension = randomDimension;
        this.surface = surface;
        this.source = source;
        fixed.ifPresent(settings -> source.initialize(settings, surface));
    }

    void bind(PlanetDimension binding) { bind(binding, null); }

    void bind(PlanetDimension binding, PlanetOres.Table table) {
        source.planetId = binding.planet().getId();
        source.asteroids = binding.planet().isAsteroid();
        source.replaceOres = table != null && table.replace();
        if (fixed.isPresent()) {
            binding.planet().bindGeneration(fixed.get());
            source.publish(fixed.get(), surface, false);
        } else {
            ResourceLocation dimension = binding.levelKey().location();
            checkDimension(dimension);
            var settings = binding.planet().getGeneration().orElseThrow(
                    () -> new IllegalStateException("Missing generation for " + dimension));
            source.initialize(settings, surface);
        }
        source.oreTable = table;
        source.vacuum = Planet.AtmosphereTypes.getAtmosphereTypeFromValue(binding.planet().getOriginalAtmosphereDensity())
                == Planet.AtmosphereTypes.NONE;
        source.filtered.clear();
        OreSources.clear();
        refreshFeaturesPerStep();
    }

    void refreshEnvironment(Planet planet) {
        var current = source.require();
        var settings = planet.currentGeneration();
        if (current.settings().equals(settings)) return;
        source.publish(settings, surface, false);
        OreSources.clear();
        refreshFeaturesPerStep();
    }

    /** 数据包减少名额后，仍由原版加载的空闲维度沿用此前的平原石质地表。 */
    void initializeUnused(ResourceLocation dimension) {
        if (source.terrain != null) return;
        checkDimension(dimension);
        source.initialize(new PlanetGeneration(0, 63, ResourceLocation.withDefaultNamespace("air"),
                BuiltInRegistries.BLOCK.getKey(Blocks.STONE), false, false, false, false, 1, 1, 1,
                Map.of(Biomes.PLAINS.location(), 1), 0, false, false, false), surface, true);
        refreshFeaturesPerStep();
    }

    private void checkDimension(ResourceLocation dimension) {
        if (!randomDimension.orElseThrow().equals(dimension))
            throw new IllegalArgumentException("Mismatched random dimension " + dimension);
    }

    private record Choice(Holder<Biome> biome, long limit) {}
    private record Terrain(PlanetGeneration settings, List<Choice> choices, Set<Holder<Biome>> possible,
                           PlanetTerrain land, Optional<Holder<Biome>> river, boolean unused) {}

    /** 绑定后一次发布不可变快照，工作线程无需访问 Planet 或服务器管理器。 */
    private static final class PlanetBiomes extends BiomeSource {
        static final MapCodec<PlanetBiomes> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                RegistryOps.retrieveGetter(Registries.BIOME),
                PlanetGeneration.CODEC.fieldOf("generation").forGetter(s -> s.require().settings())
        ).apply(i, (biomes, settings) -> new PlanetBiomes(biomes, settings)));

        private final HolderGetter<Biome> registry;
        private volatile Terrain terrain;
        private long worldSeed;
        private ResourceLocation planetId;
        private boolean asteroids, replaceOres;
        private PlanetOres.Table oreTable;
        private boolean vacuum;
        private final Map<Holder<Biome>, BiomeGenerationSettings> filtered = new java.util.concurrent.ConcurrentHashMap<>();

        BiomeGenerationSettings features(Holder<Biome> biome) {
            if (asteroids) return BiomeGenerationSettings.EMPTY;
            if (!replaceOres) return biome.value().getGenerationSettings();
            return filtered.computeIfAbsent(biome, key -> {
                var original = key.value().getGenerationSettings();
                var result = new BiomeGenerationSettings.PlainBuilder();
                for (var stage : original.getCarvingStages())
                    original.getCarvers(stage).forEach(carver -> result.addCarver(stage, carver));
                for (int i = 0; i < original.features().size(); i++) {
                    for (var placed : original.features().get(i)) {
                        if (!OreSources.isOre(placed.value())) result.addFeature(i, placed);
                    }
                }
                return result.build();
            });
        }

        PlanetBiomes(HolderGetter<Biome> registry) { this.registry = registry; }

        PlanetBiomes(HolderGetter<Biome> registry, PlanetGeneration settings) {
            this(registry);
            initialize(settings, Blocks.STONE);
        }

        void initialize(PlanetGeneration settings, Block surface) {
            initialize(settings, surface, false);
        }

        synchronized void initialize(PlanetGeneration settings, Block surface, boolean unused) {
            if (terrain != null) {
                if (terrain.settings().equals(settings)) return;
                throw new IllegalStateException("Planet generator already initialized with different settings");
            }
            publish(settings, surface, unused);
        }

        synchronized void publish(PlanetGeneration settings, Block surface, boolean unused) {
            var choices = new ArrayList<Choice>();
            long total = 0;
            // NBT 和 Map.copyOf 不保证原顺序。排序使相同种子重载后保持一致。
            for (var entry : new TreeMap<>(settings.biomes()).entrySet()) {
                var biome = registry.getOrThrow(ResourceKey.create(Registries.BIOME, entry.getKey()));
                total += entry.getValue();
                choices.add(new Choice(biome, total));
            }
            if (choices.isEmpty()) throw new IllegalArgumentException("Planet has no biome candidates");
            var possible = new java.util.LinkedHashSet<Holder<Biome>>();
            choices.forEach(c -> possible.add(c.biome()));
            Optional<Holder<Biome>> river = settings.rivers() ? registry.get(Biomes.RIVER).map(h -> h) : Optional.empty();
            river.ifPresent(possible::add);
            // 装饰阶段可能同时访问改造前后的相邻区块。
            if (terrain != null) possible.addAll(terrain.possible());
            terrain = new Terrain(settings, List.copyOf(choices), Set.copyOf(possible),
                    new PlanetTerrain(settings, surface, worldSeed, unused, planetId, asteroids), river, unused);
        }

        synchronized void seed(long worldSeed, Block surface) {
            this.worldSeed = worldSeed;
            var t = require();
            terrain = new Terrain(t.settings(), t.choices(), t.possible(),
                    new PlanetTerrain(t.settings(), surface, worldSeed, t.unused(), planetId, asteroids), t.river(), t.unused());
        }

        Terrain require() {
            var current = terrain;
            if (current == null) throw new IllegalStateException("Planet generation requested before binding");
            return current;
        }

        @Override
        protected MapCodec<PlanetBiomes> codec() { return CODEC; }

        // 原版会记忆第一次查询结果。启动校验期间的空集合不能永久缓存。
        @Override
        public Set<Holder<Biome>> possibleBiomes() {
            var current = terrain;
            return current == null ? Set.of() : current.possible();
        }

        @Override
        protected Stream<Holder<Biome>> collectPossibleBiomes() { return possibleBiomes().stream(); }

        @Override
        public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
            return biome(require(), x, z);
        }

        private static Holder<Biome> biome(Terrain current, int x, int z) {
            if (current.river().isPresent() && current.land().river(QuartPos.toBlock(x), QuartPos.toBlock(z)))
                return current.river().get();
            var choices = current.choices();
            if (choices.size() == 1) return choices.getFirst().biome();
            // 群系坐标以四格为单位。选取相邻网格内最近的随机中心，按中心的种子抽取群系。
            double nearest = Double.POSITIVE_INFINITY;
            long selection = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int cx = Math.floorDiv(x, 32) + dx;
                    int cz = Math.floorDiv(z, 32) + dz;
                    long cell = net.minecraft.world.level.ChunkPos.asLong(cx, cz) ^ current.settings().seedOffset();
                    long bits = it.unimi.dsi.fastutil.HashCommon.murmurHash3(cell);
                    double rx = cx * 32.0 + 8 + (bits & 15) - x;
                    double rz = cz * 32.0 + 8 + ((bits >>> 4) & 15) - z;
                    double distance = rx * rx + rz * rz;
                    if (distance < nearest) {
                        nearest = distance;
                        selection = (bits >>> 8) % choices.getLast().limit();
                    }
                }
            }
            for (var choice : choices) if (selection < choice.limit()) return choice.biome();
            throw new IllegalStateException("Invalid biome weights");
        }
    }

    public PlanetGeneration generation() { return source.require().settings(); }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState state, long seed) {
        source.seed(seed, surface);
        if (!source.asteroids && generation().structures() && ARConfiguration.getCurrentConfig().generateVanillaStructures)
            return super.createState(sets, state, seed);
        return ChunkGeneratorStructureState.createForFlat(state, seed, source, Stream.empty());
    }

    @Override
    public int getSeaLevel() { return source.terrain == null ? 63 : generation().seaLevel(); }
    @Override
    public int getMinY() { return 0; }
    @Override
    public int getGenDepth() { return PlanetTerrain.DEPTH; }

    /** 只采样基础地形，不访问世界或执行结构、植被等装饰。 */
    public NoiseColumn environmentColumn(int x, int z, Holder<Biome> biome) {
        return new NoiseColumn(getMinY(), source.require().land().column(x, z, biome));
    }

    private BlockState[] column(int x, int z) {
        return column(source.require(), x, z);
    }

    private static BlockState[] column(Terrain snapshot, int x, int z) {
        var biome = PlanetBiomes.biome(snapshot, QuartPos.fromBlock(x), QuartPos.fromBlock(z));
        return snapshot.land().column(x, z, biome);
    }

    @Override
    public int getBaseHeight(int x, int z, Types type, LevelHeightAccessor level, RandomState state) {
        var blocks = column(x, z);
        for (int y = Math.min(level.getHeight(), blocks.length) - 1; y >= 0; y--)
            if (type.isOpaque().test(blocks[y])) return level.getMinBuildHeight() + y + 1;
        return level.getMinBuildHeight();
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState state) {
        return new NoiseColumn(level.getMinBuildHeight(), column(x, z));
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState state,
                                                         StructureManager structures, ChunkAccess chunk) {
        var snapshot = source.require();
        var pos = new BlockPos.MutableBlockPos();
        var floor = chunk.getOrCreateHeightmapUnprimed(Types.OCEAN_FLOOR_WG);
        var top = chunk.getOrCreateHeightmapUnprimed(Types.WORLD_SURFACE_WG);
        int base = chunk.getMinBuildHeight();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = chunk.getPos().getBlockX(dx);
                int z = chunk.getPos().getBlockZ(dz);
                var blocks = column(snapshot, x, z);
                for (int y = 0; y < Math.min(chunk.getHeight(), blocks.length); y++) {
                    var block = blocks[y];
                    if (block.isAir()) continue;
                    pos.set(x, base + y, z);
                    chunk.setBlockState(pos, block, false);
                    floor.update(dx, base + y, dz, block);
                    top.update(dx, base + y, dz, block);
                    if (!block.getFluidState().isEmpty() && (y + 1 == blocks.length || blocks[y + 1] != block))
                        chunk.markPosForPostprocessing(pos.immutable());
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    // 列采样包含洞穴与地表，保证结构选址、高度查询和区块实际方块一致。
    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState state, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {}

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState state, ChunkAccess chunk) {}

    List<PlanetOres.Vein> configuredVeins() {
        if (source.planetId == null || source.require().unused()) return List.of();
        return PlanetOres.resolve(source.vacuum, generation(), source.oreTable);
    }

    /** Same resolved veins and decoration gates as applyBiomeDecoration. */
    public void forEachPlanetVein(net.minecraft.server.level.ServerLevel level, java.util.function.BiConsumer<
            net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration, Integer> consumer) {
        if (source.planetId != null && !source.require().unused())
            OreSources.veins(level).forEach(vein -> consumer.accept(vein.config(), vein.attempts()));
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        if (!source.asteroids) super.applyBiomeDecoration(level, chunk, structures);
        if (source.planetId == null || source.require().unused()) return;
        var pos = chunk.getPos();
        var random = new WorldgenRandom(new XoroshiroRandomSource(0));
        long seed = random.setDecorationSeed(level.getSeed() + generation().seedOffset(),
                pos.getMinBlockX(), pos.getMinBlockZ());
        PlanetOres.place(level, this, pos, OreSources.veins(level.getLevel()), random);
        if (!source.asteroids) PlanetDecorations.place(level, pos, source.planetId, seed, generation().seaLevel());
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        if (!source.asteroids && region.getServer().isSpawningAnimals()) {
            var center = region.getCenter();
            var biome = region.getBiome(center.getWorldPosition().atY(region.getMaxBuildHeight() - 1));
            var random = new WorldgenRandom(new XoroshiroRandomSource(0));
            random.setDecorationSeed(region.getSeed() + generation().seedOffset(), center.getMinBlockX(), center.getMinBlockZ());
            NaturalSpawner.spawnMobsForChunkGeneration(region, biome, center, random);
        }
    }

    @Override
    public void addDebugScreenInfo(List<String> lines, RandomState state, BlockPos pos) {
        lines.add("Planet sea level " + getSeaLevel() + " / " + randomDimension.map(Object::toString).orElse("fixed"));
    }

    @Override
    protected MapCodec<PlanetChunkGenerator> codec() { return CODEC; }
}
