package passplease.advancedRocketry.dimension;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import passplease.advancedRocketry.network.SyncState;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.dimension.ICelestialBody;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.api.satellite.ISatellite;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.network.PlanetUpdatePayload;
import passplease.advancedRocketry.satellite.orbit.BuiltinSatellites;

/** 维度定义供数据生成共用。逻辑双端各自持有星系，独立构建的实例不参与运行时选端。 */
public final class DimensionManager {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final ResourceLocation PLANET_EFFECTS = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "planet");
    public static final ResourceLocation SOL = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "sol");
    public static final ResourceLocation EARTH = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "earth");
    public static final ResourceLocation LUNA = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "luna");

    public static final ResourceKey<Level> SPACE_STATION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "station_space"));
    public static final ResourceKey<DimensionType> SPACE_STATION_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, SPACE_STATION.location());

    private static final List<Consumer<DimensionManager>> REGISTRARS = new ArrayList<>();
    private record ActiveServer(MinecraftServer server, DimensionManager manager) {}
    private static volatile ActiveServer active;
    private static volatile Thread clientThread;

    private static volatile DimensionManager client;
    private final CelestialDefinitions definitions;
    private CelestialLifecycle lifecycle;
    private final java.util.Set<ResourceLocation> codeBodies = new java.util.HashSet<>();
    boolean codeBody(ResourceLocation id) { return codeBodies.contains(id); }
    CelestialDefinitions definitions() { return definitions; }
    public static CelestialLifecycle lifecycle(MinecraftServer server) {
        var manager = activeManager(server);
        return manager == null ? null : manager.lifecycle;
    }
    public boolean pending(ResourceLocation id) { return lifecycle != null && lifecycle.pending(id); }
    private PlanetSavedData savedData;
    private HolderLookup.Provider registries;
    private final Set<ResourceLocation> generatedIds = new LinkedHashSet<>();
    private final SyncState<ServerGamePacketListenerImpl, ResourceLocation> sync = new SyncState<>();

    private final StationManager stations;
    private final Map<ResourceKey<Level>, PlanetDimension> dimensions = new LinkedHashMap<>();
    private final Map<Planet, PlanetChunkGenerator> generators = new IdentityHashMap<>();
    private final Map<ResourceLocation, PlanetDimension> byPlanet = new LinkedHashMap<>();
    private final LinkedHashMap<ResourceLocation, ICelestialBody> bodies = new LinkedHashMap<>();
    private final Map<ResourceLocation, LongFunction<? extends ISatellite>> satelliteTypes = new LinkedHashMap<>();

    public static void register(IEventBus modBus) {
        PlanetChunkGenerator.register(modBus);
        EntityGravity.register(modBus);
        NeoForge.EVENT_BUS.addListener(DimensionManager::start);
        NeoForge.EVENT_BUS.addListener(DimensionManager::load);
        NeoForge.EVENT_BUS.addListener(DimensionManager::tick);
        NeoForge.EVENT_BUS.addListener(StationBoundary::onPiston);
        if (StationBoundary.SABLE) StationPhysics.register();
        NeoForge.EVENT_BUS.addListener(StationPlayerMovement::onSection);
        NeoForge.EVENT_BUS.addListener(StationPlayerMovement::onDamage);
        NeoForge.EVENT_BUS.addListener(CelestialLifecycle::onLogin);
        NeoForge.EVENT_BUS.addListener(CelestialLifecycle::onTravel);
        NeoForge.EVENT_BUS.addListener(CelestialLifecycle::logout);
        NeoForge.EVENT_BUS.addListener(DimensionManager::finishEnvironment);
        NeoForge.EVENT_BUS.addListener(CelestialLifecycle::stopping);
        NeoForge.EVENT_BUS.addListener(DimensionManager::stop);
    }

    /** 在数据包加载前注册代码天体。数据生成、服务端和客户端各自建表，每次回调应新建实例。 */
    public static synchronized void addRegistrar(Consumer<DimensionManager> registrar) {
        REGISTRARS.add(java.util.Objects.requireNonNull(registrar));
    }

    private static synchronized List<Consumer<DimensionManager>> registrars() {
        return List.copyOf(REGISTRARS);
    }

    // 固定行星维度由数据包独立提供。这里保留太空对象维度的生成回调。
    public static void registerToData(RegistrySetBuilder builder) {
        new DimensionManager().stations.registerToData(builder);
    }

    /** 仅读取启动时已生效的资源，/reload 不替换正在使用的天体对象。 */
    private static synchronized void start(ServerAboutToStartEvent event) {
        var server = event.getServer();
        CelestialLifecycle lifecycle;
        try {
            lifecycle = new CelestialLifecycle(server);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Cannot read world deletion plans", e);
        }
        var manager = new DimensionManager(m -> lifecycle.filter(CelestialDefinitions.load(
                server.getResourceManager(), m, server.registryAccess())));
        manager.lifecycle = lifecycle;
        if (active != null) throw new IllegalStateException("Planet manager already running");
        manager.stations.prepareStorage(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT));
        active = new ActiveServer(server, manager);
    }

    /** 主世界的存档已就绪，其他 Level 尚未创建。仅读取已注册的 LevelStem。 */
    private static void load(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) return;
        var server = level.getServer();
        var manager = get(server);
        if (manager.savedData != null) return;
        manager.attach(level.getDataStorage().computeIfAbsent(PlanetSavedData.FACTORY, Constants.MODID + "_planets"),
                server.registryAccess());
        manager.stations.attach(level.getDataStorage().computeIfAbsent(StationSavedData.FACTORY, Constants.MODID + "_stations"),
                server.registryAccess());
        var ores = CelestialDefinitions.read(server.getResourceManager(), com.mojang.serialization.JsonOps.INSTANCE,
                "planet_ores", PlanetOres.Table.CODEC, id -> false);
        manager.bindGenerators(server.registryAccess().registryOrThrow(Registries.LEVEL_STEM), ores);
    }

    void bindGenerators(Registry<LevelStem> stems, Map<ResourceLocation, PlanetOres.Table> ores) {
        for (var binding : dimensions.values()) {
            ResourceLocation dimension = binding.levelKey().location();
            var stem = stems.get(dimension);
            if (stem == null) {
                LOGGER.warn("Missing dimension {} for planet {}", dimension, binding.planet().getId());
            } else if (stem.generator() instanceof PlanetChunkGenerator generator) {
                generator.bind(binding, PlanetOres.select(binding.planet(), ores));
                generators.put(binding.planet(), generator);
                generator.refreshEnvironment(binding.planet());
            }
        }
        for (var entry : stems.entrySet()) {
            if (entry.getValue().generator() instanceof PlanetChunkGenerator generator)
                generator.initializeUnused(entry.getKey().location());
        }
    }

    void attach(PlanetSavedData data, HolderLookup.Provider provider) {
        // 全部天体关系建立后才恢复动态状态，避免将存档气压作为初始气压。
        FluidsRegister.loadGasGiantConfig();
        var generated = data.generatedPlanets();
        boolean upgraded = restoreSystems(generated);
        int restored = generated.size();
        generateMissingSystems(generated, new Random());
        if (upgraded || generated.size() != restored) data.storeGeneratedPlanets(generated);
        var changes = data.stars.snapshot();
        StarChanges.apply(this, changes);
        savedData = data;
        registries = provider;
        getPlanets().forEach(this::bind);
    }

    private void bind(Planet planet) {
        if (savedData == null) return;
        savedData.restore(planet, registries);
        savedData.bindEnvironment(planet);
        planet.setUpdateListener(() -> {
            var generator = generators.get(planet);
            if (generator != null) generator.refreshEnvironment(planet);
            savedData.update(planet, registries);
            broadcast(planet);
        });
    }

    private static synchronized void stop(ServerStoppedEvent event) {
        var manager = activeManager(event.getServer());
        if (manager == null) return;
        active = null;
        manager.detach();
    }

    void detach() {
        stations.detach();
        getPlanets().forEach(planet -> planet.setUpdateListener(null));
        generators.clear();
        savedData = null;
        registries = null;
    }

    /** 客户端使用独立的注册实例，单人游戏也不共享服务端对象。 */
    public static DimensionManager client() {
        if (client == null) client = new DimensionManager();
        return client;
    }

    /** 由客户端在主线程初始化时调用，专用服务端无需加载客户端类。 */
    public static void bindClientThread() {
        clientThread = Thread.currentThread();
    }

    public static void clearClient() {
        client = null;
    }

    /** 客户端应用动态状态，不回调服务端的保存和同步逻辑。 */
    public static void receive(PlanetUpdatePayload packet, HolderLookup.Provider provider) {
        if (!packet.delta() && packet.state().contains("celestialDefinitions", Tag.TAG_COMPOUND)) {
            var definitions = CelestialDefinitions.CODEC.parse(
                    provider == null ? NbtOps.INSTANCE : provider.createSerializationContext(NbtOps.INSTANCE),
                    packet.state().getCompound("celestialDefinitions")).getOrThrow();
            client = new DimensionManager(manager -> definitions);
            client.stations.getSpaceDimension(SPACE_STATION).orElseThrow().useLayout(
                    new passplease.advancedRocketry.stations.SpaceLayout(packet.state().getInt("stationLayoutSize")));
        }
        if (!packet.delta() && packet.state().contains("generatedPlanets", Tag.TAG_LIST))
            client().restoreSystems(packet.state().getList("generatedPlanets", Tag.TAG_COMPOUND));
        if (!packet.delta() && packet.state().contains(StarChanges.KEY, Tag.TAG_COMPOUND)) {
            StarChanges.apply(client(), packet.state().getCompound(StarChanges.KEY));
            if (!packet.state().contains("celestialDefinitions")) return;
        }
        client().getPlanet(packet.id()).ifPresent(planet -> {
            if (!packet.delta() && packet.state().contains("generation", Tag.TAG_COMPOUND))
                planet.bindGeneration(PlanetGeneration.load(packet.state().getCompound("generation")));
            var state = packet.state().copy();
            if (!packet.delta()) {
                state.remove(StarChanges.KEY);
                state.remove("celestialDefinitions");
                state.remove("stationLayoutSize");
                state.remove("generatedPlanets");
                state.remove("generation");
            }
            planet.readSyncData(provider, client().sync.receive(packet.id(), state, packet.delta()));
        });
    }

    public static void syncTo(ServerPlayer player) {
        var manager = get(player);
        var planets = manager.getPlanets();
        if (planets.isEmpty() && !manager.bodies.isEmpty()) {
            // 纯恒星系统没有行星首包，仍须先同步定义，才能解析站点轨道。
            var packet = new PlanetUpdatePayload(manager.bodies.firstEntry().getKey(), false, new CompoundTag());
            manager.addDefinitions(packet.state());
            PacketDistributor.sendToPlayer(player, packet);
        }
        for (Planet planet : planets)
            manager.send(player, planet, planet.writeSyncData(manager.registries), true, planet == planets.getFirst());
        manager.stations.syncTo(player);
    }

    private void addDefinitions(CompoundTag state) {
        state.putInt("stationLayoutSize", stations.getSpaceDimension(SPACE_STATION).orElseThrow().layout().size());
        state.put("celestialDefinitions", CelestialDefinitions.CODEC.encodeStart(
                registries == null ? NbtOps.INSTANCE : registries.createSerializationContext(NbtOps.INSTANCE),
                definitions).getOrThrow());
        state.put(StarChanges.KEY, savedData.stars.snapshot());
        state.put("generatedPlanets", savedData.generatedPlanets());
    }

    /** 登录首包先建立天体关系，后续只发送动态状态。 */
    private PlanetUpdatePayload loginPayload(Planet planet, CompoundTag state, boolean first) {
        var packet = new PlanetUpdatePayload(planet.getId(), false, state);
        if (!generatedIds.contains(planet.getId()) && byPlanet.containsKey(planet.getId()))
            planet.getGeneration().ifPresent(settings -> packet.state().put("generation", settings.save()));
        if (first) addDefinitions(packet.state());
        return packet;
    }

    private void send(ServerPlayer player, Planet planet, CompoundTag state, boolean initial, boolean first) {
        sync.send(player.connection, planet.getId(), state, initial,
                full -> planet.sendUpdate(player, initial ? loginPayload(planet, full, first)
                        : new PlanetUpdatePayload(planet.getId(), false, full)),
                delta -> planet.sendUpdate(player, new PlanetUpdatePayload(planet.getId(), true, delta)));
    }

    List<ServerPlayer> onlinePlayers() {
        var current = active;
        return current != null && current.manager() == this
                ? current.server().getPlayerList().getPlayers() : List.of();
    }

    private void broadcast(Planet planet) {
        var players = onlinePlayers();
        if (players.isEmpty()) return;
        var state = planet.writeSyncData(registries);
        for (var player : players) send(player, planet, state, false, false);
    }

    boolean isActiveServer() {
        var current = active;
        return current != null && current.manager() == this;
    }

    private static DimensionManager activeManager(MinecraftServer server) {
        var current = active;
        return current != null && current.server() == server ? current.manager() : null;
    }

    /** 仅主线程可以省略上下文。异步任务应显式传入世界，并在所属主线程修改数据。 */
    public static DimensionManager get() {
        var current = active;
        if (current != null && current.server().isSameThread()) return current.manager();
        if (Thread.currentThread() == clientThread) return client();
        throw new IllegalStateException("Cannot infer logical side, supply a Level or Entity");
    }

    public static DimensionManager get(Entity entity) {
        return get(entity.level());
    }

    public static DimensionManager get(Level level) {
        return level.isClientSide() ? client() : get(level.getServer());
    }

    public static DimensionManager get(MinecraftServer server) {
        var manager = activeManager(server);
        if (manager == null) throw new IllegalStateException("No active planet manager for this server");
        return manager;
    }

    private static void finishEnvironment(ServerStoppingEvent event) {
        var server = event.getServer();
        var manager = activeManager(server);
        if (manager == null) return;
        for (var binding : manager.dimensions.values()) {
            var level = server.getLevel(binding.levelKey());
            var planet = binding.planet();
            if (level != null) planet.environment().finish(planet, level);
        }
    }

    private static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var manager = get(server);
        manager.updateOrbits(server.overworld().getGameTime());
        manager.stations.tickWarps();
        for (var body : manager.bodies.values())
            if (body instanceof Planet planet) planet.tickSatellites();
        for (var binding : manager.dimensions.values()) {
            var planet = binding.planet();
            if (planet.environment().size() == 0) continue;
            var level = server.getLevel(binding.levelKey());
            if (level != null) planet.environment().tick(planet, level);
        }
    }

    private long gameTime;

    /** 主世界游戏时间也用于没有独立 Level 的在轨设备。 */
    public MinecraftServer missionServer() {
        var current = active;
        return current != null && current.manager() == this ? current.server() : null;
    }

    public long getGameTime() { return gameTime; }

    void updateOrbits(long gameTime) {
        this.gameTime = gameTime;
        for (var body : bodies.values()) {
            if (body instanceof Planet planet && planet.getStar() != null) planet.updateOrbit(gameTime);
        }
    }

    /** 数据生成、独立测试和登录前的客户端预览。 */
    DimensionManager() {
        this(manager -> CelestialDataProvider.defaults());
    }

    DimensionManager(Function<DimensionManager, CelestialDefinitions> source) {
        BuiltinSatellites.register(this);
        stations = new StationManager(this);
        registrars().forEach(registrar -> registrar.accept(this));
        codeBodies.addAll(bodies.keySet());
        definitions = source.apply(this).excludingRegistered(this);
        definitions.apply(this);
    }

    /** 先恢复存档，再补充新星系或增加的名额。减少数量不删除已有天体。 */
    private void generateMissingSystems(ListTag generated, Random random) {
        var generator = new PlanetGenerator(random);
        definitions.stars().forEach((id, preset) -> {
            var star = getStar(id).orElseThrow();
            var parents = new ArrayList<Planet>();
            var missing = new ArrayList<Integer>();
            // remaining 是尚未生成的母星最多能承载的卫星数。仅在容量不足时约束新母星重力。
            long remaining = 0;
            for (int i = -preset.giants(); i < preset.planets(); i++) {
                var key = PlanetGenerator.id(star, i < 0 ? i + preset.giants() : i, i < 0);
                var existing = getPlanet(key).orElse(null);
                if (existing != null) {
                    if (existing.getStar() == star && !existing.isMoon()) parents.add(existing);
                } else if (!bodies.containsKey(key)) {
                    missing.add(i);
                    remaining += i < 0 ? 7 : 3;
                }
            }
            var moons = new ArrayList<ResourceLocation>();
            for (int i = 0; i < preset.moons(); i++) {
                var key = PlanetGenerator.moonId(id, i);
                if (!bodies.containsKey(key) && !dimensions.containsKey(ResourceKey.create(Registries.DIMENSION, key)))
                    moons.add(key);
            }
            long capacity = parents.stream().mapToLong(PlanetGenerator::capacity).sum();
            for (int i : missing) {
                boolean giant = i < 0;
                remaining -= giant ? 7 : 3;
                var planet = generator.planet(star, giant ? i + preset.giants() : i, giant,
                        capacity + remaining < moons.size());
                registerGenerated(planet, planet.getId());
                generated.add(GeneratedPlanet.write(planet));
                parents.add(planet);
                capacity += PlanetGenerator.capacity(planet);
            }
            for (var key : moons) {
                var moon = generator.moon(key, parents, this);
                if (moon == null) {
                    LOGGER.warn("Existing planets of {} cannot host all {} requested moons", id, preset.moons());
                    break;
                }
                registerGenerated(moon, key);
                generated.add(GeneratedPlanet.write(moon));
            }
        });
    }

    private void registerGenerated(Planet planet, ResourceLocation dimension) {
        if (planet.hasSurface())
            register(PlanetDimension.existing(ResourceKey.create(Registries.DIMENSION, dimension), planet));
        else registerPlanet(planet);
        generatedIds.add(planet.getId());
    }

    /** 初始定义按母星在前、卫星在后的顺序保存，重复登录同步不替换已有实例。 */
    private boolean restoreSystems(ListTag definitions) {
        boolean upgraded = false;
        var legacyMoons = new LinkedHashMap<ResourceLocation, Integer>();
        for (int i = 0; i < definitions.size(); i++) {
            var tag = definitions.getCompound(i);
            var id = ResourceLocation.parse(tag.getString("id"));
            // 数据包暂时移除时保留原始存档，避免将卫星挂到不存在的母星。
            if (getStar(ResourceLocation.parse(tag.getString("star"))).isEmpty()) continue;
            if (tag.contains("parent") && getPlanet(ResourceLocation.parse(tag.getString("parent"))).isEmpty()) continue;
            if (bodies.containsKey(id)) continue;
            boolean oldSurface = !tag.contains("gases") && (!tag.getCompound("generation").contains("pressure")
                    || !tag.getCompound("generation").contains("rivers"));
            var planet = GeneratedPlanet.read(this, tag);
            var key = id;
            if (planet.isMoon() && id.getPath().startsWith(planet.getParentPlanet().getPath() + "/moon_")) {
                // 旧天然卫星 ID 包含母星路径。保留 ID 和动态数据，仅为它分配独立的世界键。
                if (tag.contains("dimension", Tag.TAG_STRING)) {
                    key = ResourceLocation.parse(tag.getString("dimension"));
                } else {
                    var star = planet.getStarId();
                    int index = legacyMoons.getOrDefault(star, 0);
                    do {
                        key = PlanetGenerator.moonId(star, index++);
                    } while (dimensions.containsKey(ResourceKey.create(Registries.DIMENSION, key)));
                    legacyMoons.put(star, index);
                    tag.putString("dimension", key.toString());
                    upgraded = true;
                }
            }
            registerGenerated(planet, key);
            if (planet.hasSurface() && oldSurface) {
                tag.put("generation", planet.getGeneration().orElseThrow().save());
                upgraded = true;
            }
        }
        return upgraded;
    }

    public StationManager getStationManager() { return stations; }

    static Optional<StationManager> activeStations(MinecraftServer server) {
        return Optional.ofNullable(activeManager(server)).map(DimensionManager::getStationManager);
    }

    // 兼容已有注册回调和查询调用，站点状态由 StationManager 统一维护。
    public void register(SpaceObjectDimension space) { stations.register(space); }
    public void register(ISpaceObject object) { stations.register(object); }
    public List<SpaceObjectDimension> getSpaceDimensions() { return stations.getSpaceDimensions(); }

    public Optional<SpaceObjectDimension> getSpaceDimension(ResourceKey<Level> level) {
        return stations.getSpaceDimension(level);
    }

    public Optional<ISpaceObject> getSpaceObject(ResourceKey<Level> level, BlockPos pos) {
        return stations.getSpaceObject(level, pos);
    }

    public Optional<IOrbitable> getEffectiveBody(ResourceKey<Level> level, BlockPos pos) {
        return stations.isSpaceDimension(level) ? stations.getOrbitingBody(level, pos)
                : getPlanet(level).map(IOrbitable.class::cast);
    }

    public Optional<Planet> getEffectivePlanet(ResourceKey<Level> level, BlockPos pos) {
        return getEffectiveBody(level, pos).filter(Planet.class::isInstance).map(Planet.class::cast);
    }

    public static Optional<ISpaceObject> getSpaceObject(ServerLevel level, BlockPos pos) {
        return StationManager.getSpaceObject(level, pos);
    }

    /** 同一颗行星和环绕它的对象使用同一昼夜。无实体世界时也不触发维度加载。 */
    public boolean isDay(MinecraftServer server, Planet planet) {
        var surface = getDimension(planet).flatMap(binding -> binding.getLevel(server));
        if (surface.isPresent() && planet.rotationalPeriod == 24000) return surface.get().isDay();
        return planet.isDay(surface.orElseGet(server::overworld).getDayTime());
    }

    /** 实体物理也会在登录同步前及世界卸载期间调用，不能因此创建客户端星系。 */
    @javax.annotation.Nullable
    public static Planet surfacePlanet(Level level) {
        var manager = level instanceof ServerLevel server ? activeManager(server.getServer())
                : level != null && level.isClientSide ? client : null;
        if (manager == null) return null;
        var binding = manager.dimensions.get(level.dimension());
        return binding == null ? null : binding.planet();
    }

    /** 查询实际世界的重力。太空对象使用自身重力，普通维度由绑定行星提供默认值。 */
    public static float getGravityMultiplier(Level level, BlockPos pos) {
        var manager = get(level);
        if (manager.stations.isSpaceDimension(level.dimension()))
            return manager.stations.getGravityMultiplier(level, pos);
        var surface = manager.dimensions.get(level.dimension());
        return surface == null ? 1f : surface.getGravityMultiplier(level, pos);
    }

    public static boolean canReceiveSunlight(ServerLevel level, BlockPos pos, Direction direction) {
        var manager = get(level.getServer());
        if (manager.stations.isSpaceDimension(level.dimension()))
            return manager.stations.canReceiveSunlight(level, pos, direction);
        if (direction != Direction.UP) return false;
        var planet = manager.getPlanet(level.dimension()).orElse(null);
        return (planet == null ? level.isDay() : manager.isDay(level.getServer(), planet))
                && level.canSeeSky(pos.above());
    }

    /** 仅查询辐照度。未注册世界沿用倍率 1，太空隔离区和未占用区域无日照。 */
    public static double getInsolationMultiplier(ServerLevel level, BlockPos pos) {
        var manager = get(level.getServer());
        if (manager.stations.isSpaceDimension(level.dimension()))
            return manager.stations.getInsolationMultiplier(level.dimension(), pos);
        return manager.getPlanet(level.dimension()).map(Planet::getPeakInsolationMultiplier).orElse(1d);
    }

    public static Optional<Planet> getEffectivePlanet(ServerLevel level, BlockPos pos) {
        return get(level.getServer()).getEffectivePlanet(level.dimension(), pos);
    }

    /** 在 addRegistrar 回调中注册。工厂使用给定编号创建全新实例，读档不分配新编号。 */
    public void registerSatellite(ResourceLocation type, LongFunction<? extends ISatellite> factory) {
        if (satelliteTypes.putIfAbsent(Objects.requireNonNull(type), Objects.requireNonNull(factory)) != null)
            throw new IllegalArgumentException("Duplicate satellite type " + type);
    }

    public long getNextSatelliteId() {
        if (savedData == null) throw new IllegalStateException("Satellite IDs require an attached server");
        return savedData.nextSatelliteId();
    }

    public ISatellite createSatellite(ResourceLocation type) {
        if (!satelliteTypes.containsKey(type)) throw new IllegalArgumentException("Unknown satellite " + type);
        return restoreSatellite(type, getNextSatelliteId()).orElseThrow();
    }

    public Optional<ISatellite> restoreSatellite(ResourceLocation type, long id) {
        var factory = satelliteTypes.get(type);
        if (factory == null) return Optional.empty();
        var satellite = Objects.requireNonNull(factory.apply(id));
        if (satellite.getId() != id || !type.equals(satellite.getType()))
            throw new IllegalStateException("Satellite factory returned wrong identity for " + type + "/" + id);
        return Optional.of(satellite);
    }

    public void validateSatellite(ISatellite satellite) {
        if (!satelliteTypes.containsKey(satellite.getType()))
            throw new IllegalArgumentException("Unknown satellite " + satellite.getType());
        long id = satellite.getId();
        for (var body : bodies.values())
            if (body instanceof Planet planet && planet.hasSatelliteId(id))
                throw new IllegalArgumentException("Duplicate satellite ID " + id);
        if (savedData != null) savedData.reserveSatelliteId(id);
    }

    public Optional<ISatellite> getSatellite(long id) {
        for (var body : bodies.values()) {
            if (!(body instanceof Planet planet)) continue;
            var satellite = planet.getSatellite(id);
            if (satellite != null) return Optional.of(satellite);
        }
        return Optional.empty();
    }

    /** 数据包、生成器和扩展使用同一个天体 ID 空间。 */
    public void registerBody(ICelestialBody body) {
        var id = Objects.requireNonNull(body.getId());
        if (bodies.containsKey(id)) throw new IllegalArgumentException("Duplicate celestial body " + id);
        if (body instanceof Planet planet) {
            planet.bindSatelliteManager(this);
            bind(planet);
        }
        bodies.put(id, body);
    }

    public void registerStar(StellarBody star) { registerBody(star); }
    public void registerPlanet(Planet planet) { registerBody(planet); }

    /** 在注册回调中声明维度。服务器运行时只更新绑定，实际世界由数据包加载。 */
    public void register(PlanetDimension binding) {
        var key = binding.levelKey();
        var planet = binding.planet();
        var id = planet.getId();
        if (dimensions.containsKey(key) || stations.isSpaceDimension(key))
            throw new IllegalArgumentException("Duplicate level " + key.location());
        if (byPlanet.containsKey(id) || (bodies.containsKey(id) && bodies.get(id) != planet))
            throw new IllegalArgumentException("Duplicate planet " + id);
        if (!bodies.containsKey(id)) registerPlanet(planet);
        dimensions.put(key, binding);
        byPlanet.put(id, binding);
    }

    public List<PlanetDimension> getDimensions() { return List.copyOf(dimensions.values()); }

    public Optional<PlanetDimension> getDimension(ResourceKey<Level> level) {
        return Optional.ofNullable(dimensions.get(level));
    }

    public Optional<PlanetDimension> getDimension(ResourceLocation planetId) {
        return Optional.ofNullable(byPlanet.get(planetId));
    }

    public Optional<PlanetDimension> getDimension(Planet planet) {
        return getDimension(planet.getId()).filter(binding -> binding.planet() == planet);
    }

    public boolean canTravelTo(ResourceLocation planetId) {
        return !pending(planetId) && getPlanet(planetId).map(Planet::canLand).orElse(false);
    }

    public boolean canTravelTo(ResourceKey<Level> dimension) {
        return getPlanet(dimension).filter(p -> !pending(p.getId())).map(Planet::canLand).orElse(false);
    }

    /** 恒星的不同直属行星各自构成独立系统。天然卫星沿母星链归到同一根行星。 */
    public Optional<Planet> getRootPlanet(ResourceLocation id) {
        return getPlanet(id).map(planet -> {
            while (planet.getParentProperties() != null) planet = planet.getParentProperties();
            return planet;
        });
    }

    public boolean arePlanetsInSamePlanetMoonSystem(ResourceLocation from, ResourceLocation to) {
        var root = getRootPlanet(from);
        return root.isPresent() && root.equals(getRootPlanet(to));
    }

    public boolean areDimensionsInSamePlanetMoonSystem(ResourceKey<Level> from, ResourceKey<Level> to) {
        var origin = getPlanet(from);
        var destination = getPlanet(to);
        return origin.isPresent() && destination.isPresent()
                && arePlanetsInSamePlanetMoonSystem(origin.get().getId(), destination.get().getId());
    }

    public Optional<ICelestialBody> getBody(ResourceLocation id) { return Optional.ofNullable(bodies.get(id)); }
    public <T extends ICelestialBody> Optional<T> getBody(ResourceLocation id, Class<T> type) {
        return getBody(id).filter(type::isInstance).map(type::cast);
    }
    public List<ICelestialBody> getBodies() { return List.copyOf(bodies.values()); }
    private <T extends ICelestialBody> List<T> bodiesOfType(Class<T> type) {
        return bodies.values().stream().filter(type::isInstance).map(type::cast).toList();
    }
    public Optional<IOrbitable> getOrbitable(ResourceLocation id) { return getBody(id, IOrbitable.class); }
    public Optional<StellarBody> getStar(ResourceLocation id) { return getBody(id, StellarBody.class); }
    public List<StellarBody> getStars() { return bodiesOfType(StellarBody.class); }
    public Optional<Planet> getPlanet(ResourceLocation id) { return getBody(id, Planet.class); }
    public List<Planet> getPlanets() { return bodiesOfType(Planet.class); }

    public Optional<Planet> getPlanet(ResourceKey<Level> dimension) {
        return getDimension(dimension).map(PlanetDimension::planet);
    }

    public static Optional<Planet> getPlanet(ServerLevel level) {
        return get(level.getServer()).getPlanet(level.dimension());
    }
}
