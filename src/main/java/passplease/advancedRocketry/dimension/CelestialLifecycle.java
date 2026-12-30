package passplease.advancedRocketry.dimension;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;

/** 每个服务器独立持有。加载只读计划，只有正常停止并复核玩家数据后才能提交。 */
public final class CelestialLifecycle {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private final MinecraftServer server;
    private final ManagedBodies files;
    private final Set<String> retiring = new HashSet<>(), retiringLevels = new HashSet<>();
    private final Map<ResourceLocation,ResourceLocation> stagedParents = new HashMap<>();
    private boolean prepared;
    private boolean failed;

    CelestialLifecycle(MinecraftServer server) throws IOException {
        this.server = server;
        files = new ManagedBodies(server);
        refresh();
        if (Files.exists(files.safe("advancedrocketry/transaction.dat")))
            LOG.error("Interrupted celestial file operation. Inspect advancedrocketry/transaction.dat before editing.");
        if (!retiring.isEmpty()) LOG.warn("Pending celestial deletion on normal shutdown (undo available): {}", retiring);
    }

    private void refresh() {
        retiring.clear();
        retiringLevels.clear();
        var plans = files.entries("plans");
        for (String root : plans.getAllKeys()) {
            var plan = plans.getCompound(root);
            retiring.addAll(plan.getCompound("bodies").getAllKeys());
            retiringLevels.addAll(plan.getCompound("dimensions").getAllKeys());
        }
    }

    boolean pending(ResourceLocation id) { return retiring.contains(id.toString()); }
    public boolean pendingLevel(ResourceLocation id) { return retiringLevels.contains(id.toString()); }

    CelestialDefinitions filter(CelestialDefinitions defs) {
        var stars = new TreeMap<>(defs.stars());
        var planets = new TreeMap<>(defs.planets());
        var archives = files.entries("archives");
        for (String root : archives.getAllKeys()) {
            var plan = archives.getCompound(root);
            for (String key : plan.getCompound("bodies").getAllKeys()) {
                var id = ResourceLocation.parse(key);
                stars.remove(id);
                planets.remove(id);
            }
        }
        return new CelestialDefinitions(stars, planets);
    }

    private DimensionManager manager() { return DimensionManager.get(server); }

    private void writable() throws IOException {
        if (prepared || Files.exists(files.safe("advancedrocketry/transaction.dat")))
            throw new IOException("Shutdown or unfinished transaction");
    }

    private void checkNew(ResourceLocation id, String name) throws IOException {
        writable();
        ManagedBodies.validate(id);
        if (id.equals(DimensionManager.EARTH) || id.equals(DimensionManager.LUNA) || id.equals(DimensionManager.SOL)
                || id.equals(DimensionManager.SPACE_STATION.location())) throw new IllegalArgumentException("Protected ID");
        if (name.isBlank() || name.length() > 128 || manager().getBody(id).isPresent()
                || server.levelKeys().stream().anyMatch(k -> k.location().equals(id)))
            throw new IllegalArgumentException("Invalid name or occupied ID: " + id);
        var archives = files.entries("archives");
        for (String key : archives.getAllKeys())
            if (archives.getCompound(key).getCompound("bodies").contains(id.toString()))
                throw new IllegalArgumentException("Archived ID: " + id);
    }

    public void star(ResourceLocation id, String name, int temp, int x, int z) throws IOException {
        checkNew(id, name);
        var def = new CelestialDefinitions.Star(name, temp, 1, List.of(x,z), false, Optional.empty(), 5, 0, 0, 0);
        files.generate(id, true, CelestialDefinitions.Star.CODEC.encodeStart(JsonOps.INSTANCE, def)
                .getOrThrow().getAsJsonObject(), null);
    }

    public void planet(ResourceLocation id, String name, String type, ResourceLocation parent) throws IOException {
        checkNew(id, name);
        boolean moon = type.equals("moon"), gas = type.equals("gas");
        var defs = manager().definitions();
        if (pending(parent) || !(moon ? defs.planets().containsKey(parent) : defs.stars().containsKey(parent))
                && !manager().codeBody(parent)) throw new IllegalArgumentException("Unavailable parent: " + parent);
        var body = manager().getOrbitable(parent).orElseThrow();
        if (moon ? !(body instanceof Planet) : !(body instanceof StellarBody))
            throw new IllegalArgumentException("Wrong parent type");
        var random = new Random();
        int pressure = gas ? 180 : moon ? 0 : random.nextInt(151);
        int distance = 50 + random.nextInt(151);
        var def = new CelestialDefinitions.World(new CelestialDefinitions.Identity(name, false),
                moon ? Optional.empty() : Optional.of(parent), moon ? Optional.of(parent) : Optional.empty(),
                gas ? 1.3f : moon ? .2f : .5f + random.nextFloat(), pressure, !gas && pressure >= 75,
                distance, 24000, List.of(1f,1f,1f), gas, gas, gas ? Optional.empty() : Optional.of(id),
                random.nextDouble() * Math.PI * 2, 0, false, CelestialDefinitions.Options.DEFAULT);
        var planet = def.create(id);
        JsonObject dimension = null;
        try {
            if (moon) planet.setParentPlanet((Planet) body);
            else planet.setStar((StellarBody) body);
            if (!gas) dimension = ManagedBodies.surface(planet);
        } finally {
            if (moon) planet.setParentPlanet(null);
            planet.setStar(null);
        }
        files.generate(id, false, CelestialDefinitions.World.CODEC.encodeStart(JsonOps.INSTANCE, def)
                .getOrThrow().getAsJsonObject(), dimension);
        stagedParents.put(id, parent);
    }

    private CompoundTag plan(ResourceLocation root, boolean star, int force, boolean purge) throws IOException {
        var defs = manager().definitions();
        if (!(star ? defs.stars().containsKey(root) : defs.planets().containsKey(root)) || !files.owns(root,false))
            throw new IllegalArgumentException("Not a managed body: " + root);
        var bodies = new CompoundTag();
        var dimensions = new CompoundTag();
        var todo = new ArrayDeque<ResourceLocation>();
        todo.add(root);
        while (!todo.isEmpty()) {
            var id = todo.remove();
            if (bodies.contains(id.toString())) continue;
            if (!id.equals(root) && force == 0) throw new IllegalArgumentException("Dependent body: " + id + " (force)");
            boolean own = files.owns(id, false);
            if (!own && force < 2) throw new IllegalArgumentException("External dependency: " + id + " (force force)");
            if (manager().codeBody(id) || id.getNamespace().equals("minecraft")
                    || id.equals(DimensionManager.SOL) || id.equals(DimensionManager.EARTH) || id.equals(DimensionManager.LUNA))
                throw new IllegalArgumentException("Protected body: " + id);
            var body = manager().getBody(id).orElseThrow();
            if (own) verifySource(id, body instanceof StellarBody ? "stars" : "planets");
            bodies.putBoolean(id.toString(), own);
            if (body instanceof Planet p) {
                todo.addAll(p.getChildPlanets());
                var binding = manager().getDimension(p).orElse(null);
                if (binding != null) {
                    var key = binding.levelKey().location();
                    if (key.getNamespace().equals("minecraft") || key.equals(DimensionManager.SPACE_STATION.location()))
                        throw new IllegalArgumentException("Protected world: " + key);
                    if (own) {
                        if (!id.equals(key)) throw new IllegalArgumentException("External dimension: " + key);
                        verifySource(id, "dimension");
                        if (purge && server.levelKeys().stream().map(k -> k.location()).anyMatch(k ->
                                k.getNamespace().equals(id.getNamespace()) && k.getPath().startsWith(id.getPath() + "/")))
                            throw new IOException("Nested dimension under " + id);
                    }
                    dimensions.putBoolean(key.toString(), own);
                }
            } else if (body instanceof StellarBody sun) {
                sun.getSubStars().forEach(s -> todo.add(s.getId()));
                sun.getPlanets().forEach(p -> todo.add(p.getId()));
            }
        }
        for (var staged : stagedParents.entrySet())
            if (bodies.contains(staged.getValue().toString()))
                throw new IllegalArgumentException("Restart to load new dependent body " + staged.getKey());
        var plan = new CompoundTag();
        plan.putBoolean("star", star);
        plan.putInt("force", force);
        plan.putBoolean("purge", purge);
        plan.put("bodies", bodies);
        plan.put("dimensions", dimensions);
        return plan;
    }

    private void verifySource(ResourceLocation id, String folder) {
        var path = id.withPath(folder + "/" + id.getPath() + ".json");
        var stack = server.getResourceManager().getResourceStack(path);
        if (stack.size() != 1 || !stack.getFirst().sourcePackId().equals("file/" + ManagedBodies.key(id)))
            throw new IllegalArgumentException("Conflicting resource: " + path);
    }

    public String schedule(ResourceLocation id, boolean star, int force, boolean purge) throws IOException {
        writable();
        var next = plan(id, star, force, purge);
        if (!Collections.disjoint(retiring, next.getCompound("bodies").getAllKeys()))
            throw new IllegalArgumentException("Overlapping plan. Undo the original first.");
        var plans = files.entries("plans");
        plans.put(id.toString(), next);
        files.store(plans, files.entries("archives"));
        refresh();
        server.getPlayerList().getPlayers().forEach(this::warn);
        return next.getCompound("bodies").getAllKeys().toString();
    }

    public void undo(ResourceLocation id, boolean star) throws IOException {
        writable();
        var plans = files.entries("plans");
        if (!plans.contains(id.toString()) || plans.getCompound(id.toString()).getBoolean("star") != star)
            throw new IllegalArgumentException("No matching plan: " + id);
        plans.remove(id.toString());
        files.store(plans, files.entries("archives"));
        refresh();
    }

    private void warn(ServerPlayer player) {
        String level = player.level().dimension().location().toString();
        var plans = files.entries("plans");
        for (String key : plans.getAllKeys()) {
            var p = plans.getCompound(key);
            if (p.getCompound("dimensions").contains(level))
                player.sendSystemMessage(Component.translatable("commands.advancedrocketry.delete." +
                        (p.getBoolean("purge") && p.getCompound("dimensions").getBoolean(level) ? "purge" : "warn"), key));
        }
    }

    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { notifyPlayer(event); }
    static void onTravel(PlayerEvent.PlayerChangedDimensionEvent event) { notifyPlayer(event); }
    private static void notifyPlayer(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var lifecycle = DimensionManager.lifecycle(player.getServer());
            if (lifecycle != null && !lifecycle.retiring.isEmpty()) lifecycle.warn(player);
        }
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var lifecycle = DimensionManager.lifecycle(player.getServer());
        if (lifecycle == null || lifecycle.retiringLevels.isEmpty()) return;
        try {
            PlayerRelocation.online(player, lifecycle.retiringLevels);
        } catch (Exception e) {
            lifecycle.failed = true;
            LOG.error("Player relocation failed. Deletion suspended", e);
        }
    }

    static void stopping(ServerStoppingEvent event) {
        var lifecycle = DimensionManager.lifecycle(event.getServer());
        if (lifecycle == null || lifecycle.failed || lifecycle.retiring.isEmpty()) return;
        try {
            lifecycle.prepare();
        } catch (Exception e) {
            LOG.error("Keeping pending celestial plans after failed shutdown checks", e);
        }
    }

    private void prepare() throws IOException {
        writable();
        var plans = files.entries("plans");
        for (String key : plans.getAllKeys()) {
            var p = plans.getCompound(key);
            var current = plan(ResourceLocation.parse(key), p.getBoolean("star"), p.getInt("force"), p.getBoolean("purge"));
            if (!current.equals(p)) throw new IOException("Dependencies changed: " + key);
        }
        for (var player : List.copyOf(server.getPlayerList().getPlayers())) PlayerRelocation.online(player, retiringLevels);
        PlayerRelocation.scan(server, files, retiringLevels);
        prepared = true;
    }

    public static void closed(MinecraftServer server) {
        var lifecycle = DimensionManager.lifecycle(server);
        if (lifecycle == null || !lifecycle.prepared || lifecycle.failed) return;
        lifecycle.prepared = false;
        try {
            PlayerRelocation.scan(null, lifecycle.files, lifecycle.retiringLevels);
            lifecycle.commit(null);
        } catch (Exception e) {
            LOG.error("Celestial deletion not completed. Inspect the world before retrying", e);
        }
    }

    public void restore(ResourceLocation id, boolean star) throws IOException {
        writable();
        var archives = files.entries("archives");
        var record = archives.getCompound(id.toString());
        if (!retiring.isEmpty()) throw new IllegalArgumentException("Undo pending deletions first");
        if (record.isEmpty() || record.getBoolean("star") != star || record.getBoolean("purge"))
            throw new IllegalArgumentException("No recoverable archive: " + id);
        var bodies = record.getCompound("bodies");
        var parents = new HashMap<ResourceLocation,ResourceLocation>();
        for (String key : bodies.getAllKeys()) {
            var body = ResourceLocation.parse(key);
            if (manager().getBody(body).isPresent()) throw new IllegalArgumentException("Occupied ID: " + key);
            if (!bodies.getBoolean(key)) {
                if (List.of("stars", "planets").stream().noneMatch(folder -> server.getResourceManager()
                        .getResource(body.withPath(folder + "/" + body.getPath() + ".json")).isPresent()))
                    throw new IOException("Missing external definition " + body);
                continue;
            }
            ManagedBodies.validate(body);
            var meta = files.safe("advancedrocketry/archive/" + ManagedBodies.key(body) + "/pack.mcmeta");
            if (!Files.isRegularFile(meta)) throw new IOException("Missing pack metadata " + body);
            boolean sun = star && body.equals(id);
            String folder = sun ? "stars" : "planets";
            for (String kind : List.of("stars", "planets", "dimension"))
                if (server.getResourceManager().getResource(body.withPath(kind + "/" + body.getPath() + ".json")).isPresent())
                    throw new IOException("Resource already present: " + body);
            var json = archivedJson(body, folder);
            if (sun) {
                CelestialDefinitions.Star.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            } else {
                var world = CelestialDefinitions.World.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                var parent = world.parent().or(world::star).orElseThrow();
                parents.put(body, parent);
                if (world.parent().isPresent() && (star && parent.equals(id) ||
                        !bodies.contains(parent.toString()) && manager().getPlanet(parent).isEmpty()))
                    throw new IOException("Missing parent planet " + parent);
                if (world.star().isPresent() && !(star && parent.equals(id)) && manager().getStar(parent).isEmpty())
                    throw new IOException("Missing star " + parent);
                if (record.getCompound("dimensions").getBoolean(key)) {
                    if (!world.dimension().equals(Optional.of(body))) throw new IOException("Changed dimension " + body);
                    var generator = archivedJson(body, "dimension").getAsJsonObject("generator");
                    PlanetGeneration.CODEC.parse(JsonOps.INSTANCE, generator.get("generation")).getOrThrow();
                }
            }
        }
        for (var child : parents.keySet()) {
            var seen = new HashSet<ResourceLocation>();
            for (var cursor = child; cursor != null; cursor = parents.get(cursor))
                if (!seen.add(cursor)) throw new IOException("Circular orbit " + cursor);
        }
        commit(id.toString());
        stagedParents.putAll(parents);
    }

    private JsonObject archivedJson(ResourceLocation id, String folder) throws IOException {
        var path = files.safe("advancedrocketry/archive/" + ManagedBodies.key(id) + "/data/"
                + id.getNamespace() + "/" + folder + "/" + id.getPath() + ".json");
        return com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    // 先隔离所有自有文件，提交世界记录后才清除 purge 隔离区。中断时不在下次启动自动执行。
    private void commit(String restore) throws IOException {
        applyFiles(files, restore);
        refresh();
    }

    static void applyFiles(ManagedBodies files, String restore) throws IOException {
        var plans = files.entries("plans");
        var archives = files.entries("archives");
        var purged = new HashSet<String>();
        var moves = new LinkedHashMap<Path,Path>();
        var trash = files.safe("advancedrocketry/trash/" + UUID.randomUUID());
        var keys = restore == null ? Set.copyOf(plans.getAllKeys()) : Set.of(restore);
        for (var key : keys) {
            var plan = (restore == null ? plans : archives).getCompound(key);
            var bodies = plan.getCompound("bodies");
            var dimensions = plan.getCompound("dimensions");
            boolean purge = plan.getBoolean("purge");
            for (String name : bodies.getAllKeys()) {
                if (!bodies.getBoolean(name)) continue;
                var id = ResourceLocation.parse(name);
                ManagedBodies.validate(id);
                if (!files.owns(id, restore != null)) throw new IOException("Missing managed pack " + id);
                var from = files.pack(id, restore != null);
                if (purge) files.checkPackContents(id, plan.getBoolean("star") && key.equals(name), dimensions.getBoolean(name));
                var to = purge ? trash.resolve(ManagedBodies.key(id)) : files.pack(id, restore == null);
                moves.put(from, to);
                if (purge) purged.add(name);
                if (purge && dimensions.getBoolean(name)) {
                    var terrain = files.terrain(id);
                    if (Files.exists(terrain)) {
                        try (var children = Files.list(terrain)) {
                            var allowed = Set.of("region", "entities", "poi", "data");
                            if (children.anyMatch(p -> Files.isSymbolicLink(p) ||
                                    Files.isDirectory(p) && !allowed.contains(p.getFileName().toString())))
                                throw new IOException("Unrecognized directory under " + terrain);
                        }
                        moves.put(terrain, trash.resolve(ManagedBodies.key(id) + "_world"));
                    }
                }
            }
            if (restore != null) archives.remove(key);
            else {
                plans.remove(key);
                if (!purge || bodies.getAllKeys().stream().anyMatch(k -> !bodies.getBoolean(k)))
                    archives.put(key, plan);
            }
        }
        var saved = files.safe("data/advancedrocketry_planets.dat");
        CompoundTag updated = null;
        if (!purged.isEmpty() && Files.exists(saved)) {
            updated = ManagedBodies.read(saved);
            var data = updated.getCompound("data");
            for (var name : purged) {
                data.getCompound("planets").remove(name);
                data.getCompound("environments").remove(name);
            }
            moves.put(saved, trash.resolve("planets.dat"));
        }
        var journal = files.safe("advancedrocketry/transaction.dat");
        var paths = new CompoundTag();
        for (var move : moves.entrySet()) {
            if (Files.exists(move.getValue())) throw new IOException("Occupied destination " + move.getValue());
            paths.putString(files.root.relativize(move.getKey()).toString(), files.root.relativize(move.getValue()).toString());
        }
        ManagedBodies.write(journal, paths);
        var done = new ArrayDeque<Map.Entry<Path,Path>>();
        try {
            for (var move : moves.entrySet()) {
                Files.createDirectories(move.getValue().getParent());
                Files.move(move.getKey(), move.getValue(), StandardCopyOption.ATOMIC_MOVE);
                done.push(move);
            }
            if (updated != null) ManagedBodies.write(saved, updated);
            files.store(plans, archives);
        } catch (IOException error) {
            for (var move : done) Files.move(move.getValue(), move.getKey(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            Files.delete(journal);
            throw error;
        }
        if (Files.exists(trash)) ManagedBodies.erase(trash);
        Files.delete(journal);
    }
}
