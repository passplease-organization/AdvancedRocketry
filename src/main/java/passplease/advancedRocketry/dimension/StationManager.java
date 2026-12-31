package passplease.advancedRocketry.dimension;

import passplease.advancedRocketry.advancements.ARAdvancements;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.network.StationRemovePayload;
import passplease.advancedRocketry.network.StationUpdatePayload;
import passplease.advancedRocketry.network.SyncState;
import passplease.advancedRocketry.stations.SpaceLayout;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.stations.StationModule;

/** 每个星系实例独立管理太空维度及其对象。站点编号只在所属维度内查找。 */
public final class StationManager {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final ResourceLocation STATION = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "station");
    private StationSavedData savedData;
    private SpaceStation deploying;
    private StationCleanup cleanup;
    private final Set<Address> reserved = new HashSet<>();
    private HolderLookup.Provider registries;

    private static final class Space {
        final SpaceObjectDimension dimension;
        int nextCandidate = 1;
        boolean layoutConflict;
        SpaceRegionCleaner cleaner = SpaceRegionCleaner.DEFAULT;
        final Map<Integer, ISpaceObject> objects = new LinkedHashMap<>();

        Space(SpaceObjectDimension dimension) {
            this.dimension = dimension;
        }
    }

    @FunctionalInterface
    public interface Factory {
        ISpaceObject create(int id, ResourceKey<Level> level, IOrbitable orbitingBody, BlockPos spawn);
    }

    /** 仅在恢复内置站点和接收站点同步时允许缺失轨道，不加入天体注册表。 */
    private record MissingOrbit(ResourceLocation id) implements IOrbitable {
        public ResourceLocation getId() { return id; }
        public String getName() { return id.toString(); }
        public passplease.advancedRocketry.dimension.body.StellarBody getSystemStar() { return null; }
        public int getSolarOrbitalDistance() { return 0; }
        public double getSolarTheta() { return 0; }
        public double getOrbitalInsolation(float distance) { return 0; }
    }

    private IOrbitable restoredOrbit(ResourceLocation kind, ResourceLocation id) {
        return owner.getOrbitable(id).orElseGet(() -> {
            if (!STATION.equals(kind)) throw new IllegalArgumentException("Unknown orbit target " + id);
            return new MissingOrbit(id);
        });
    }

    /** 站点持有绑定，只有所属管理器可以变更环绕天体与区内出生点。 */
    public static final class StationBinding {
        private IOrbitable orbitingBody;
        private BlockPos spawn;
        private StationManager manager;

        public StationBinding(IOrbitable orbitingBody, BlockPos spawn) {
            this.orbitingBody = Objects.requireNonNull(orbitingBody);
            this.spawn = Objects.requireNonNull(spawn).immutable();
        }

        public ResourceLocation orbitId() { return orbitingBody.getId(); }
        public IOrbitable orbitingBody() {
            if (manager == null) return orbitingBody;
            var current = resolve(orbitId());
            if (current.isPresent()) orbitingBody = current.get();
            else if (!(orbitingBody instanceof MissingOrbit)) orbitingBody = new MissingOrbit(orbitId());
            return orbitingBody;
        }
        public boolean pending(ResourceLocation id) { return manager != null && manager.owner.pending(id); }
        public boolean orphaned() { return orbitingBody() instanceof MissingOrbit; }
        public BlockPos spawn() { return spawn; }

        public Optional<IOrbitable> resolve(ResourceLocation id) {
            return manager == null ? Optional.empty() : manager.owner.getOrbitable(id);
        }

        public boolean isServer() {
            return manager != null && manager.owner.isActiveServer();
        }

        public void warpStarted(SpaceStation station) {
            var server = manager.owner.missionServer();
            if (server == null) return;
            var level = server.getLevel(station.getLevelKey());
            if (level != null) ARAdvancements.warp(level, station);
        }

        public long gameTime() { return manager.owner.getGameTime(); }

        public boolean changeOrbit(SpaceStation station, IOrbitable target) {
            return manager.changeOrbit(station, target);
        }

        public boolean canEditFacility(SpaceStation station, BlockPos pos) {
            return manager != null && manager.owner.isActiveServer()
                    && manager.getSpaceObject(station.getLevelKey(), pos).orElse(null) == station;
        }

        public void update(SpaceStation station) {
            if (manager != null && manager.owner.isActiveServer()) manager.markDirty(station);
        }
    }

    void tickWarps() {
        for (var space : spaces.values())
            for (var object : space.objects.values())
                if (object instanceof SpaceStation station && station.isWarping()) station.tickWarp();
    }

    private void checkStation(SpaceStation station) {
        if (!owner.isActiveServer() || getSpaceObject(station.getLevelKey(), station.getId()).orElse(null) != station)
            throw new IllegalStateException("Expected a registered server station");
    }

    /** 可环绕无地表维度的天体。换轨不改变空间站所在维度、编号或区域。 */
    public boolean changeOrbit(SpaceStation station, IOrbitable orbitingBody) {
        checkStation(station);
        if (owner.getOrbitable(orbitingBody.getId()).orElse(null) != orbitingBody)
            throw new IllegalArgumentException("Unregistered orbit target " + orbitingBody.getId());
        if (!station.canChangeOrbit() || station.getOrbitingBody() == orbitingBody) return false;
        station.binding().orbitingBody = orbitingBody;
        markDirty(station);
        return true;
    }

    public boolean setSpawnLocation(SpaceStation station, BlockPos spawn) {
        checkStation(station);
        if (spaces.get(station.getLevelKey()).dimension.layout().idAt(spawn) != station.getId())
            throw new IllegalArgumentException("Spawn outside station region");
        if (station.getSpawnLocation().equals(spawn)) return false;
        station.binding().spawn = spawn.immutable();
        markDirty(station);
        return true;
    }

    private record Address(ResourceKey<Level> level, int id) {}
    private final SyncState<ServerGamePacketListenerImpl, Address> sync = new SyncState<>();
    private final Map<ResourceLocation, Factory> factories = new LinkedHashMap<>();
    private final Map<Class<?>, ResourceLocation> kinds = new LinkedHashMap<>();
    private final DimensionManager owner;
    private final Map<ResourceKey<Level>, Space> spaces = new LinkedHashMap<>();

    StationManager(DimensionManager owner) {
        this.owner = owner;
        registerType(STATION, SpaceStation.class, SpaceStation::new);
        register(new SpaceObjectDimension(DimensionManager.SPACE_STATION, LevelDefinitions.SPACE_STATION,
                new SpaceLayout(1024)));
    }

    public static StationManager get() { return DimensionManager.get().getStationManager(); }

    public static StationManager get(Level level) { return DimensionManager.get(level).getStationManager(); }

    public static StationManager get(Entity entity) { return DimensionManager.get(entity).getStationManager(); }

    public static StationManager get(MinecraftServer server) {
        return DimensionManager.get(server).getStationManager();
    }

    public static StationManager client() {
        return DimensionManager.client().getStationManager();
    }

    void registerToData(RegistrySetBuilder builder) {
        builder.add(Registries.DIMENSION_TYPE, context ->
                spaces.values().forEach(space -> space.dimension.registerType(context)));
        builder.add(Registries.LEVEL_STEM, context ->
                spaces.values().forEach(space -> space.dimension.registerStem(context)));
    }

    public void register(SpaceObjectDimension dimension) {
        var key = dimension.levelKey();
        if (owner.getDimension(key).isPresent() || spaces.containsKey(key))
            throw new IllegalArgumentException("Duplicate level " + key.location());
        spaces.put(key, new Space(dimension));
    }

    /** 附属在维度注册回调中提供完整的清理实现。自定义实现必须支持重复执行。 */
    public void setRegionCleaner(ResourceKey<Level> level, SpaceRegionCleaner cleaner) {
        if (cleanup != null) throw new IllegalStateException("Register cleaners before server startup");
        Objects.requireNonNull(spaces.get(level), "Unknown space dimension").cleaner = Objects.requireNonNull(cleaner);
    }

    public boolean isPendingCleanup(ResourceKey<Level> level, int id) {
        return reserved.contains(new Address(level, id));
    }

    /** 此时已持有世界锁，原版还未打开维度文件。日志损坏时禁止继续分配编号。 */
    void prepareStorage(Path world) {
        try {
            Path root = world.toRealPath();
            cleanup = new StationCleanup(root);
            spaces.get(DimensionManager.SPACE_STATION).dimension.useLayout(
                    cleanup.initializeLayout(root, ARConfiguration.getCurrentConfig().stationSize));
            var pending = cleanup.pending();
            for (var task : pending) {
                if (!reserved.add(new Address(task.level(), task.id())))
                    throw new IOException("Duplicate cleanup address " + task);
                var space = spaces.get(task.level());
                if (space == null) continue;
                removeObject(space, task.id());
                try {
                    if (!task.equals(SpaceRegionCleaner.Task.of(task.level(), task.id(), space.dimension.layout())))
                        space.layoutConflict = true;
                } catch (IllegalStateException | ArithmeticException invalidLayout) {
                    space.layoutConflict = true;
                }
                if (space.layoutConflict)
                    LOGGER.error("Station cleanup and new registrations suspended for changed layout {}", task.level());
            }
            for (var task : pending) {
                var space = spaces.get(task.level());
                if (space == null) {
                    LOGGER.warn("Missing dimension for pending station cleanup {}", task);
                    continue;
                }
                if (space.layoutConflict) continue;
                try {
                    Path folder = DimensionType.getStorageFolder(task.level(), root);
                    if (!folder.startsWith(root.resolve("dimensions")) || !folder.normalize().equals(folder))
                        throw new IOException("Unsafe space dimension path " + folder);
                    for (Path dir = folder; !dir.equals(root); dir = dir.getParent())
                        if (Files.isSymbolicLink(dir)) throw new IOException("Linked space directory " + dir);
                    space.cleaner.clean(folder, task);
                    cleanup.complete(task);
                    reserved.remove(new Address(task.level(), task.id()));
                } catch (IOException | RuntimeException error) {
                    LOGGER.error("Station cleanup deferred until next startup: {}", task, error);
                }
            }
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot initialize station layout or cleanup journal", error);
        }
    }

    /** 只查询，不预占。主世界存档就绪后才能确定未恢复对象占用的编号。 */
    public int nextAvailableId(ResourceKey<Level> level) {
        if (savedData == null) throw new IllegalStateException("Station storage is not attached");
        var space = spaces.get(level);
        if (space == null) throw new IllegalArgumentException("Unknown space level " + level);
        if (space.layoutConflict) throw new IllegalStateException("Pending cleanup layout mismatch " + level);
        while (space.objects.containsKey(space.nextCandidate) || savedData.contains(level, space.nextCandidate)
                || isPendingCleanup(level, space.nextCandidate)) {
            if (space.nextCandidate == Integer.MAX_VALUE)
                throw new IllegalStateException("No free space object ID in " + level);
            space.nextCandidate++;
        }
        return space.nextCandidate;
    }

    /** 在服务端主线程分配编号并登记普通站点。实际结构由部署逻辑生成。 */
    public SpaceStation createStation(ResourceKey<Level> level, IOrbitable orbitingBody, int y) {
        return (SpaceStation) create(STATION, level, orbitingBody, y);
    }

    public ISpaceObject create(ResourceLocation kind, ResourceKey<Level> level, IOrbitable orbitingBody, int y) {
        var factory = factories.get(kind);
        if (factory == null) throw new IllegalArgumentException("Unknown type " + kind);
        int id = nextAvailableId(level);
        var spawn = spaces.get(level).dimension.layout().center(id, y);
        var object = factory.create(id, level, orbitingBody, spawn);
        validateIdentity(object, kind, level, id, orbitingBody, spawn);
        register(object);
        return object;
    }

    /** 火箭在服务端交付模块。成功后调用方才消耗物品并使用返回的站点编号。 */
    public Optional<SpaceStation> create(ServerLevel level, IOrbitable orbitingBody, ItemStack module) {
        return create(level, orbitingBody, level.getMinBuildHeight() + level.getHeight() / 2, module);
    }

    private static Optional<SpaceStation> deploymentRejected(ResourceKey<Level> key, String reason) {
        LOGGER.warn("Station deployment rejected in {}: {}", key.location(), reason);
        return Optional.empty();
    }

    /** 新站以指定高度为中心。扩建从模块读取地址，保持已有站点的轨道和出生点。 */
    public Optional<SpaceStation> create(ServerLevel level, IOrbitable orbitingBody, int y, ItemStack module) {
        var key = level.dimension();
        if (!level.getServer().isSameThread())
            return deploymentRejected(key, "called outside the server thread");
        if (DimensionManager.activeStations(level.getServer()).orElse(null) != this)
            return deploymentRejected(key, "inactive station manager");
        if (savedData == null) return deploymentRejected(key, "station storage not attached");
        if (deploying != null) return deploymentRejected(key, "already deploying station " + deploying.getId());
        var space = spaces.get(key);
        if (space == null) return deploymentRejected(key, "unregistered space dimension");
        if (space.layoutConflict) return deploymentRejected(key, "station layout conflict");
        if (owner.getOrbitable(orbitingBody.getId()).orElse(null) != orbitingBody)
            return deploymentRejected(key, "unregistered or stale orbiting body " + orbitingBody.getId());
        var contents = StationModule.read(module, key).orElse(null);
        if (contents == null) return deploymentRejected(key, "invalid station module data");
        boolean extension = contents.stationId() != 0;
        var layout = space.dimension.layout();
        SpaceStation station;
        if (extension) {
            var object = space.objects.get(contents.stationId());
            if (!(object instanceof SpaceStation existing) || existing.getOrbitingBody() != orbitingBody
                    || !existing.isCreated() || existing.isWarping())
                return deploymentRejected(key, "invalid extension target " + contents.stationId());
            station = existing;
        } else {
            int id = nextAvailableId(key);
            var spawn = layout.center(id, y);
            if (!level.isInWorldBounds(spawn) || !level.getWorldBorder().isWithinBounds(spawn))
                return deploymentRejected(key, "spawn outside world bounds " + spawn);
            station = new SpaceStation(id, key, orbitingBody, spawn, contents.owner());
        }

        var deployment = new StationDeployment(level, layout, station);
        try {
            if (!deployment.prepare(contents.structure(), extension))
                return deploymentRejected(key, "module preparation failed for station " + station.getId());
        } catch (RuntimeException error) {
            LOGGER.warn("Cannot prepare station module {}/{}", key.location(), station.getId(), error);
            return Optional.empty();
        }
        var previous = extension ? station.serializeNBT(registries) : null;
        boolean committed = false;
        deploying = station;
        try {
            // 放置期间方块实体可以查询本站，所有设施变化在成功后一次保存和同步。
            if (!extension) insert(station);
            if (!deployment.place())
                return deploymentRejected(key, "structure placement failed for station " + station.getId());
            station.setCreated(true);
            savedData.update(station, kinds.get(station.getClass()), registries);
            committed = true;
        } catch (RuntimeException error) {
            LOGGER.warn("Failed to deploy station module {}/{}", key.location(), station.getId(), error);
            return Optional.empty();
        } finally {
            try {
                if (!committed) {
                    try {
                        deployment.rollback();
                    } finally {
                        if (extension) station.deserializeNBT(registries, previous);
                        else if (space.objects.get(station.getId()) == station) removeObject(space, station.getId());
                    }
                }
            } finally {
                deploying = null;
            }
        }
        broadcast(station);
        return Optional.of(station);
    }

    /** 显式编号允许在启动时登记。加载存档时同号记录优先，包括暂时无法恢复的记录。 */
    public void register(ISpaceObject object) {
        var space = spaces.get(object.getLevelKey());
        if (space != null && space.layoutConflict)
            throw new IllegalStateException("Pending cleanup layout mismatch " + object.getLevelKey());
        var kind = kinds.get(object.getClass());
        if (kind == null) throw new IllegalArgumentException("Unregistered space object type " + object.getClass());
        if (isPendingCleanup(object.getLevelKey(), object.getId())
                || savedData != null && savedData.contains(object.getLevelKey(), object.getId()))
            throw new IllegalArgumentException("Reserved space object " + object.getLevelKey() + "/" + object.getId());
        insert(object);
        if (savedData == null) return;
        try {
            savedData.update(object, kind, registries);
        } catch (RuntimeException error) {
            removeObject(spaces.get(object.getLevelKey()), object.getId());
            throw error;
        }
        broadcast(object);
    }

    /** 注销立即移除运行时对象，编号保留至下次启动清理成功。 */
    public boolean unregister(ISpaceObject object) {
        var level = object.getLevelKey();
        int id = object.getId();
        if (getSpaceObject(level, id).orElse(null) != object) return false;
        return unregister(level, id);
    }

    public boolean unregister(ResourceKey<Level> level, int id) {
        if (savedData == null) throw new IllegalStateException("Station storage is not attached");
        var space = spaces.get(level);
        if (space == null || !space.objects.containsKey(id)) return false;
        if (space.layoutConflict) throw new IllegalStateException("Pending cleanup layout mismatch " + level);
        if (cleanup == null) throw new IllegalStateException("Station cleanup journal is not attached");
        var task = SpaceRegionCleaner.Task.of(level, id, space.dimension.layout());
        try {
            cleanup.enqueue(task);
        } catch (IOException error) {
            if (!cleanup.pending().contains(task))
                throw new UncheckedIOException("Cannot record station removal " + task, error);
            // 原子替换已完成，目录刷盘失败也不能把可能已提交的站点重新开放。
            LOGGER.error("Station removal committed, directory sync failed for {}", task, error);
        }
        var address = new Address(level, id);
        reserved.add(address);
        removeObject(space, id);
        savedData.remove(level, id);
        sync.forget(address);
        var packet = new StationRemovePayload(level.location(), id);
        for (var player : owner.onlinePlayers()) PacketDistributor.sendToPlayer(player, packet);
        return true;
    }

    private static void removeObject(Space space, int id) {
        if (space.objects.remove(id) instanceof SpaceStation station) station.binding().manager = null;
    }

    public void receive(StationRemovePayload packet) {
        var level = ResourceKey.create(Registries.DIMENSION, packet.level());
        var space = spaces.get(level);
        if (space != null) removeObject(space, packet.id());
        sync.forget(new Address(level, packet.id()));
    }

    private void validateIdentity(ISpaceObject object, ResourceLocation kind, ResourceKey<Level> level,
                                  int id, IOrbitable orbitingBody, BlockPos spawn) {
        if (!kind.equals(kinds.get(object.getClass())) || object.getOrbitingBody() != orbitingBody
                || object.getId() != id || !level.equals(object.getLevelKey())
                || !spawn.equals(object.getSpawnLocation()))
            throw new IllegalStateException("Space object identity mismatch " + level + "/" + id);
    }

    private void insert(ISpaceObject object) {
        var key = object.getLevelKey();
        var space = spaces.get(key);
        if (space == null) throw new IllegalArgumentException("Unknown space level " + key);
        var orbitingBody = Objects.requireNonNull(object.getOrbitingBody());
        if (!(orbitingBody instanceof MissingOrbit && object instanceof SpaceStation)
                && owner.getOrbitable(orbitingBody.getId()).orElse(null) != orbitingBody)
            throw new IllegalArgumentException("Unregistered orbit target " + orbitingBody.getId());
        int id = object.getId();
        if (id <= 0 || space.dimension.layout().idAt(object.getSpawnLocation()) != id)
            throw new IllegalArgumentException("Invalid location for space object " + id);
        if (object instanceof SpaceStation station && station.binding().manager != null
                && station.binding().manager != this)
            throw new IllegalArgumentException("Station already bound to another manager");
        if (space.objects.putIfAbsent(id, object) != null)
            throw new IllegalArgumentException("Duplicate space object " + id + " in " + key.location());
        if (object instanceof SpaceStation station) station.binding().manager = this;
    }

    /** 天体全部恢复后调用。恢复路径不广播，也不把默认值写回原始记录。 */
    void attach(StationSavedData data, HolderLookup.Provider provider) {
        if (savedData != null) throw new IllegalStateException("Station storage already attached");
        savedData = data;
        registries = provider;
        var dimensions = data.snapshot();
        for (var space : spaces.values()) {
            space.nextCandidate = 1;
            for (var object : List.copyOf(space.objects.values()))
                if (data.contains(object.getLevelKey(), object.getId())
                        || isPendingCleanup(object.getLevelKey(), object.getId()))
                    removeObject(space, object.getId());
            for (var object : space.objects.values())
                data.update(object, kinds.get(object.getClass()), provider);
        }
        for (String name : dimensions.getAllKeys()) {
            var objects = dimensions.getCompound(name).getCompound("objects");
            for (String key : objects.getAllKeys()) {
                try {
                    var level = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(name));
                    if (!spaces.containsKey(level)) throw new IllegalArgumentException("Unknown space dimension");
                    int id = Integer.parseInt(key);
                    if (id <= 0 || !Integer.toString(id).equals(key)) throw new IllegalArgumentException("Invalid ID");
                    if (isPendingCleanup(level, id)) continue;
                    var entry = objects.getCompound(key);
                    if (!entry.contains("spawn", Tag.TAG_LONG) || !entry.contains("state", Tag.TAG_COMPOUND))
                        throw new IllegalArgumentException("Incomplete space object");
                    var kind = ResourceLocation.parse(entry.getString("kind"));
                    var factory = factories.get(kind);
                    if (factory == null) throw new IllegalArgumentException("Unknown type " + kind);
                    var bodyId = ResourceLocation.parse(entry.getString("orbitingBody"));
                    var orbitingBody = restoredOrbit(kind, bodyId);
                    var spawn = BlockPos.of(entry.getLong("spawn"));
                    var object = factory.create(id, level, orbitingBody, spawn);
                    object.deserializeNBT(provider, entry.getCompound("state"));
                    validateIdentity(object, kind, level, id, orbitingBody, spawn);
                    // 只在读档时直接抵达。客户端首包和增量仍保留飞行状态。
                    if (object instanceof SpaceStation station && station.isWarping()) {
                        var targetId = station.getDestinationId().orElseThrow();
                        var target = restoredOrbit(kind, targetId);
                        station.binding().orbitingBody = target;
                        station.completeRestoredWarp();
                        insert(station);
                        data.update(station, kind, provider);
                    } else {
                        insert(object);
                    }
                } catch (RuntimeException error) {
                    LOGGER.warn("Keeping unresolved space object {}/{}", name, key, error);
                }
            }
        }
    }

    void detach() {
        for (var space : spaces.values())
            for (var object : space.objects.values())
                if (object instanceof SpaceStation station) station.binding().manager = null;
        savedData = null;
        registries = null;
    }

    public boolean isTypeRegistered(Class<? extends ISpaceObject> type) {
        return kinds.containsKey(type);
    }

    /** 在双端注册回调中声明存档和同步类型。按实际类匹配，避免把附属对象还原为普通站点。 */
    public void registerType(ResourceLocation kind, Class<? extends ISpaceObject> type, Factory factory) {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(type);
        Objects.requireNonNull(factory);
        if (factories.containsKey(kind) || kinds.containsKey(type))
            throw new IllegalArgumentException("Duplicate space object type " + kind);
        factories.put(kind, factory);
        kinds.put(type, kind);
    }

    public void markDirty(ISpaceObject object) {
        if (!owner.isActiveServer() || getSpaceObject(object.getLevelKey(), object.getId()).orElse(null) != object)
            throw new IllegalStateException("Expected a registered server space object");
        if (!kinds.containsKey(object.getClass()))
            throw new IllegalStateException("Missing sync type for " + object.getClass());
        if (savedData == null || object == deploying) return;
        savedData.update(object, kinds.get(object.getClass()), registries);
        broadcast(object);
    }

    private void broadcast(ISpaceObject object) {
        var players = owner.onlinePlayers();
        if (!players.isEmpty()) send(object, players, players.getFirst().registryAccess(), false);
    }

    void syncTo(ServerPlayer player) {
        for (var space : spaces.values())
            for (var object : space.objects.values())
                send(object, List.of(player), player.registryAccess(), true);
    }

    private void send(ISpaceObject object, List<ServerPlayer> players, HolderLookup.Provider registries, boolean initial) {
        var key = new Address(object.getLevelKey(), object.getId());
        var state = new CompoundTag();
        state.putString("orbitingBody", object.getOrbitingBody().getId().toString());
        state.putLong("spawn", object.getSpawnLocation().asLong());
        state.put("state", object.writeSyncData(registries));
        for (var player : players) {
            sync.send(player.connection, key, state, initial, full -> {
                full.putString("kind", kinds.get(object.getClass()).toString());
                transmit(object, player, new StationUpdatePayload(key.level().location(), key.id(), false, full));
            }, delta -> transmit(object, player, new StationUpdatePayload(key.level().location(), key.id(), true, delta)));
        }
    }

    private void transmit(ISpaceObject object, ServerPlayer player, StationUpdatePayload packet) {
        if (object instanceof SpaceStation station) station.sendUpdate(player, packet);
        else PacketDistributor.sendToPlayer(player, packet);
    }

    public void receive(StationUpdatePayload packet, HolderLookup.Provider registries) {
        var level = ResourceKey.create(Registries.DIMENSION, packet.level());
        var key = new Address(level, packet.id());
        var object = getSpaceObject(level, packet.id()).orElse(null);
        if (packet.delta() && object == null) throw new IllegalStateException("Missing station " + key);
        var data = sync.receive(key, packet.state(), packet.delta());
        var kind = ResourceLocation.parse(data.getString("kind"));
        var orbitingBody = restoredOrbit(kind, ResourceLocation.parse(data.getString("orbitingBody")));
        var spawn = BlockPos.of(data.getLong("spawn"));
        boolean create = object == null;
        if (create) {
            var factory = factories.get(kind);
            if (factory == null) throw new IllegalArgumentException("Unknown space object type " + kind);
            object = factory.create(packet.id(), level, orbitingBody, spawn);
        } else if (object instanceof SpaceStation station) {
            if (!kind.equals(kinds.get(object.getClass())) || spaces.get(level).dimension.layout().idAt(spawn) != key.id())
                throw new IllegalStateException("Invalid station binding " + key);
            station.binding().orbitingBody = orbitingBody;
            station.binding().spawn = spawn;
        }
        validateIdentity(object, kind, level, packet.id(), orbitingBody, spawn);
        object.readSyncData(registries, data.getCompound("state"));
        if (create) register(object);
    }

    public boolean isSpaceDimension(ResourceKey<Level> level) { return spaces.containsKey(level); }

    public List<SpaceObjectDimension> getSpaceDimensions() {
        return spaces.values().stream().map(space -> space.dimension).toList();
    }

    public Optional<SpaceObjectDimension> getSpaceDimension(ResourceKey<Level> level) {
        var space = spaces.get(level);
        return space == null ? Optional.empty() : Optional.of(space.dimension);
    }

    public List<ISpaceObject> getSpaceObjects(ResourceKey<Level> level) {
        var space = spaces.get(level);
        return space == null ? List.of() : List.copyOf(space.objects.values());
    }

    public Optional<ISpaceObject> getSpaceObject(ResourceKey<Level> level, int id) {
        var space = spaces.get(level);
        return space == null ? Optional.empty() : Optional.ofNullable(space.objects.get(id));
    }

    public Optional<ISpaceObject> getSpaceObject(ResourceKey<Level> level, BlockPos pos) {
        var space = spaces.get(level);
        if (space == null) return Optional.empty();
        return Optional.ofNullable(space.objects.get(space.dimension.layout().idAt(pos)));
    }

    /** 大气查询也可能发生在服务器加载或卸载期间。 */
    public static Optional<ISpaceObject> getSpaceObject(ServerLevel level, BlockPos pos) {
        return DimensionManager.activeStations(level.getServer())
                .flatMap(stations -> stations.getSpaceObject(level.dimension(), pos));
    }

    public Optional<IOrbitable> getOrbitingBody(ResourceKey<Level> level, BlockPos pos) {
        return getSpaceObject(level, pos).map(ISpaceObject::getOrbitingBody);
    }

    public Optional<Planet> getOrbitingPlanet(ResourceKey<Level> level, BlockPos pos) {
        return getSpaceObject(level, pos).flatMap(ISpaceObject::getOrbitingPlanet);
    }

    public float getGravityMultiplier(Level level, BlockPos pos) {
        var space = spaces.get(level.dimension());
        return space == null ? 1f : space.dimension.getGravityMultiplier(level, pos);
    }

    public boolean canReceiveSunlight(ServerLevel level, BlockPos pos, Direction direction) {
        var object = getSpaceObject(level.dimension(), pos).orElse(null);
        return object != null && (!(object.getOrbitingBody() instanceof Planet planet)
                || owner.isDay(level.getServer(), planet))
                && object.canReceiveSunlight(level, pos, direction);
    }

    public double getInsolationMultiplier(ResourceKey<Level> level, BlockPos pos) {
        return getSpaceObject(level, pos).map(ISpaceObject::getInsolationMultiplier).orElse(0d);
    }
}
