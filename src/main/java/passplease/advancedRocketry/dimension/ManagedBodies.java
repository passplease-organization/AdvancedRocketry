package passplease.advancedRocketry.dimension;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import passplease.advancedRocketry.dimension.body.Planet;

/** 每颗天体一个独立包，目录名由 ID 确定。只有本存档签发的包能被归档。 */
final class ManagedBodies {
    final Path root;
    final Path file;
    private CompoundTag state;
    private final String owner;

    ManagedBodies(MinecraftServer server) throws IOException {
        this(server.getWorldPath(LevelResource.ROOT));
    }

    ManagedBodies(Path world) throws IOException {
        root = world.toRealPath();
        file = safe("data/advancedrocketry_deletions.dat");
        state = Files.exists(file) ? read(file) : new CompoundTag();
        owner = state.contains("owner") ? state.getString("owner") : UUID.randomUUID().toString();
    }

    static CompoundTag read(Path file) throws IOException {
        return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
    }

    static void write(Path file, CompoundTag data) throws IOException {
        Files.createDirectories(file.getParent());
        var temp = Files.createTempFile(file.getParent(), ".ar-", ".tmp");
        try {
            NbtIo.writeCompressed(data, temp);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    Path safe(String path) throws IOException {
        Path result = root;
        for (Path part : Path.of(path)) {
            if (part.toString().equals(".") || part.toString().equals("..")) throw new IOException("Invalid path");
            result = result.resolve(part);
            if (!result.startsWith(root) || Files.isSymbolicLink(result)) throw new IOException("Unsafe path " + result);
        }
        return result;
    }

    static void validate(ResourceLocation id) {
        if (id.getNamespace().equals("minecraft") || !id.getNamespace().matches("[a-z0-9_][a-z0-9_.-]*")
                || !id.getPath().matches("[a-z0-9_][a-z0-9_.-]*") || id.getPath().endsWith(".")
                || id.getNamespace().endsWith(".")) throw new IllegalArgumentException("Invalid managed ID: " + id);
    }

    static String key(ResourceLocation id) {
        return "ar_" + UUID.nameUUIDFromBytes(id.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    Path pack(ResourceLocation id, boolean archived) throws IOException {
        return safe((archived ? "advancedrocketry/archive/" : "datapacks/") + key(id));
    }

    Path terrain(ResourceLocation id) throws IOException {
        if (id.getNamespace().equals("minecraft") || id.getPath().contains("/") || id.getPath().isBlank())
            throw new IOException("Unsafe dimension " + id);
        return safe("dimensions/" + id.getNamespace() + "/" + id.getPath());
    }

    boolean owns(ResourceLocation id, boolean archived) throws IOException {
        var marker = safe(root.relativize(pack(id, archived)) + "/.ar-owner");
        return Files.isRegularFile(marker) && Files.readString(marker).equals(owner + "\n" + id);
    }

    CompoundTag entries(String key) { return state.getCompound(key).copy(); }

    void store(CompoundTag plans, CompoundTag archives) throws IOException {
        var next = new CompoundTag();
        next.putString("owner", owner);
        next.put("plans", plans);
        next.put("archives", archives);
        write(file, next);
        state = next;
    }

    void generate(ResourceLocation id, boolean star, JsonObject definition, JsonObject dimension) throws IOException {
        validate(id);
        var target = pack(id, false);
        if (Files.exists(target) || Files.exists(pack(id, true)) || dimension != null && Files.exists(terrain(id)))
            throw new IllegalArgumentException("ID already has files: " + id);
        store(entries("plans"), entries("archives"));
        var temp = Files.createTempDirectory(root, ".ar-pack-");
        try {
            Files.writeString(temp.resolve("pack.mcmeta"),
                    "{\"pack\":{\"pack_format\":48,\"description\":\"Advanced Rocketry managed body\"}}");
            Files.writeString(temp.resolve(".ar-owner"), owner + "\n" + id);
            var data = temp.resolve("data").resolve(id.getNamespace());
            writeJson(data, star ? "stars" : "planets", id, definition);
            if (dimension != null) writeJson(data, "dimension", id, dimension);
            Files.createDirectories(target.getParent());
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            if (Files.exists(temp)) erase(temp);
        }
    }

    private static void writeJson(Path data, String folder, ResourceLocation id, JsonObject json) throws IOException {
        var path = data.resolve(folder).resolve(id.getPath() + ".json");
        Files.createDirectories(path.getParent());
        Files.writeString(path, json.toString());
    }

    void checkPackContents(ResourceLocation id, boolean star, boolean dimension) throws IOException {
        var dir = pack(id, false);
        var data = dir.resolve("data").resolve(id.getNamespace());
        var allowed = new HashSet<>(List.of(dir.resolve("pack.mcmeta"), dir.resolve(".ar-owner"),
                data.resolve(star ? "stars" : "planets").resolve(id.getPath() + ".json")));
        if (dimension) allowed.add(data.resolve("dimension").resolve(id.getPath() + ".json"));
        try (var paths = Files.walk(dir)) {
            for (var path : (Iterable<Path>) paths::iterator) {
                if (Files.isSymbolicLink(path) || !Files.isDirectory(path) && !allowed.remove(path))
                    throw new IOException("Unexpected managed pack file " + path);
            }
        }
        if (!allowed.isEmpty()) throw new IOException("Incomplete managed pack " + id);
    }

    static void erase(Path dir) throws IOException {
        // 不跟随符号链接；仅用于本次创建的临时目录和已隔离的自有文件。
        try (var paths = Files.walk(dir)) {
            for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    static JsonObject surface(Planet planet) {
        var stem = new JsonObject();
        stem.addProperty("type", "advancedrocketry:planet");
        var generator = new JsonObject();
        generator.addProperty("type", "advancedrocketry:planet");
        generator.add("generation", PlanetGeneration.CODEC.encodeStart(JsonOps.INSTANCE,
                PlanetGeneration.initial(planet, new Random())).getOrThrow());
        stem.add("generator", generator);
        return stem;
    }
}
