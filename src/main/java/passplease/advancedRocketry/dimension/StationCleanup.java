package passplease.advancedRocketry.dimension;

import java.io.IOException;
import passplease.advancedRocketry.stations.SpaceLayout;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.SpaceRegionCleaner.Task;

/** 注销日志独立于 SavedData 自动保存。只在持有世界锁的服务端访问。 */
final class StationCleanup {
    private final Path journal;
    private final Path stations;
    private final Set<Task> tasks = new LinkedHashSet<>();

    StationCleanup(Path root) throws IOException {
        Path data = root.resolve("data");
        journal = data.resolve(Constants.MODID + "_station_cleanup.dat");
        stations = data.resolve(Constants.MODID + "_stations.dat");
        if (Files.isSymbolicLink(data) || Files.isSymbolicLink(journal) || Files.isSymbolicLink(stations))
            throw new IOException("Linked station data path " + data);
        if (Files.notExists(journal)) return;
        var tag = NbtIo.readCompressed(journal, NbtAccounter.unlimitedHeap());
        if (tag.getInt("version") != 1 || !(tag.get("tasks") instanceof ListTag list)
                || (!list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND))
            throw new IOException("Invalid station cleanup journal " + journal);
        for (int i = 0; i < list.size(); i++) {
            var entry = list.getCompound(i);
            var level = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(entry.getString("level")));
            int[] bounds = entry.getIntArray("bounds");
            int id = entry.getInt("id");
            if (id <= 0 || bounds.length != 4) throw new IOException("Invalid station cleanup entry");
            if (!tasks.add(new Task(level, id, bounds[0], bounds[1], bounds[2], bounds[3])))
                throw new IOException("Duplicate station cleanup entry");
        }
    }

    // 在任何 Level 打开前执行。双份标记防止丢失单个文件后把新布局误判成旧存档。
    SpaceLayout initializeLayout(Path root, int requested) throws IOException {
        var key = DimensionManager.SPACE_STATION;
        Path folder = root.resolve("dimensions").resolve(Constants.MODID).resolve("station_space");
        Path marker = stations.resolveSibling(Constants.MODID + "_station_layout.dat");
        Path copy = folder.resolve("station_layout.dat");
        for (Path path = copy; !path.equals(root); path = path.getParent())
            if (Files.isSymbolicLink(path)) throw new IOException("Linked station path " + path);
        if (Files.isSymbolicLink(marker)) throw new IOException("Linked station layout");
        if (!Files.notExists(marker) || !Files.notExists(copy)) {
            var saved = NbtIo.readCompressed(Files.notExists(marker) ? copy : marker, NbtAccounter.unlimitedHeap());
            var layout = new SpaceLayout(saved.getInt("size"));
            if (saved.getInt("version") != 1 || saved.getInt("stride") != layout.stride()
                    || (!Files.notExists(copy) && !saved.equals(NbtIo.readCompressed(copy, NbtAccounter.unlimitedHeap()))))
                throw new IOException("Invalid or inconsistent station layout");
            if (Files.notExists(marker)) write(marker, saved);
            if (Files.notExists(copy)) write(copy, saved);
            return layout;
        }

        var layout = new SpaceLayout(requested);
        if (!Files.notExists(stations)) {
            var saved = NbtIo.readCompressed(stations, NbtAccounter.unlimitedHeap());
            var dimensions = saved.getCompound("data").getCompound("dimensions");
            if (dimensions.contains(key.location().toString())) {
                dimensions.remove(key.location().toString());
                write(stations, saved);
                syncDirectory(stations.getParent());
            }
        }
        var keep = new LinkedHashSet<>(tasks);
        if (keep.removeIf(task -> task.level().equals(key))) commit(keep);
        if (!Files.notExists(folder)) {
            com.mojang.logging.LogUtils.getLogger().warn("清空旧版空间站维度及站点数据 {}", folder);
            Files.walkFileTree(folder, new java.nio.file.SimpleFileVisitor<Path>() {
                @Override public java.nio.file.FileVisitResult visitFile(Path file,
                        java.nio.file.attribute.BasicFileAttributes attrs) throws IOException {
                    Files.delete(file);
                    return java.nio.file.FileVisitResult.CONTINUE;
                }
                @Override public java.nio.file.FileVisitResult postVisitDirectory(Path dir, IOException failure)
                        throws IOException {
                    if (failure != null) throw failure;
                    Files.delete(dir);
                    return java.nio.file.FileVisitResult.CONTINUE;
                }
            });
        }
        var saved = new CompoundTag();
        saved.putInt("version", 1);
        saved.putInt("size", layout.size());
        saved.putInt("stride", layout.stride());
        write(copy, saved);
        syncDirectory(folder);
        write(marker, saved);
        syncDirectory(marker.getParent());
        return layout;
    }

    List<Task> pending() { return List.copyOf(tasks); }

    void enqueue(Task task) throws IOException {
        var next = new LinkedHashSet<>(tasks);
        if (!next.add(task)) throw new IOException("Already queued " + task);
        commit(next);
    }

    /** 断电时站点自动存档可能仍包含旧记录。先持久化删除，再允许释放编号。 */
    void complete(Task task) throws IOException {
        if (!Files.notExists(stations)) {
            var root = NbtIo.readCompressed(stations, NbtAccounter.unlimitedHeap());
            if (!root.contains("data", Tag.TAG_COMPOUND))
                throw new IOException("Invalid station data " + stations);
            var objects = root.getCompound("data").getCompound("dimensions")
                    .getCompound(task.level().location().toString()).getCompound("objects");
            if (objects.contains(Integer.toString(task.id()))) {
                objects.remove(Integer.toString(task.id()));
                write(stations, root);
                syncDirectory(stations.getParent());
            }
        }
        var next = new LinkedHashSet<>(tasks);
        next.remove(task);
        commit(next);
    }

    private void commit(Set<Task> next) throws IOException {
        var tag = new CompoundTag();
        tag.putInt("version", 1);
        var entries = new ListTag();
        for (var task : next) {
            var entry = new CompoundTag();
            entry.putString("level", task.level().location().toString());
            entry.putInt("id", task.id());
            entry.putIntArray("bounds", new int[]{task.minX(), task.minZ(), task.maxX(), task.maxZ()});
            entries.add(entry);
        }
        tag.put("tasks", entries);
        write(journal, tag);
        tasks.clear();
        tasks.addAll(next);
        syncDirectory(journal.getParent());
    }

    private static void write(Path file, CompoundTag data) throws IOException {
        Files.createDirectories(file.getParent());
        syncDirectory(file.getParent());
        var temp = Files.createTempFile(file.getParent(), file.getFileName().toString(), ".pending");
        try {
            NbtIo.writeCompressed(data, temp);
            replace(temp, file);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void replace(Path temp, Path file) throws IOException {
        try (var channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void syncDirectory(Path dir) throws IOException {
        // Windows 的默认文件系统提供者不支持打开目录通道。
        if (dir.getFileSystem().getSeparator().equals("\\")) return;
        try (var channel = FileChannel.open(dir, StandardOpenOption.READ)) {
            channel.force(true);
        }
    }

    static void cleanRegionFiles(Path dimension, Task task) throws IOException {
        for (String type : List.of("region", "entities", "poi")) {
            var dir = dimension.resolve(type);
            if (Files.notExists(dir, LinkOption.NOFOLLOW_LINKS)) continue;
            if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Unsafe region directory " + dir);
            var info = new RegionStorageInfo(Constants.MODID, task.level(), type);
            for (int rx = task.minX() >> 5; rx <= task.maxX() >> 5; rx++) {
                for (int rz = task.minZ() >> 5; rz <= task.maxZ() >> 5; rz++) {
                    var file = dir.resolve("r." + rx + "." + rz + ".mca");
                    if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) continue;
                    if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                        throw new IOException("Unsafe region file " + file);
                    int x = rx << 5, z = rz << 5;
                    if (task.minX() <= x && task.maxX() >= x + 31 && task.minZ() <= z && task.maxZ() >= z + 31)
                        Files.delete(file);
                    else clearPartial(file, info, task, x, z);
                }
            }
            // 即使上次在删除 mca 后断电，也要重试外置区块文件。
            try (var files = Files.newDirectoryStream(dir, "c.*.*.mcc")) {
                for (var file : files) {
                    var parts = file.getFileName().toString().split("\\.");
                    if (parts.length != 4) continue;
                    try {
                        int x = Integer.parseInt(parts[1]), z = Integer.parseInt(parts[2]);
                        if (x >= task.minX() && x <= task.maxX() && z >= task.minZ() && z <= task.maxZ())
                            Files.deleteIfExists(file);
                    } catch (NumberFormatException ignored) {
                        // 非原版命名的文件交由附属处理。
                    }
                }
            }
            syncDirectory(dir);
        }
    }

    /** 共享区域只在副本上修改索引，避免中途掉电破坏相邻区块。 */
    private static void clearPartial(Path file, RegionStorageInfo info, Task task, int x, int z) throws IOException {
        var temp = Files.createTempFile(file.getParent(), file.getFileName().toString(), ".pending");
        try {
            Files.copy(file, temp, StandardCopyOption.REPLACE_EXISTING);
            try (var region = new RegionFile(info, temp, file.getParent(), false)) {
                for (int cx = Math.max(x, task.minX()); cx <= Math.min(x + 31, task.maxX()); cx++)
                    for (int cz = Math.max(z, task.minZ()); cz <= Math.min(z + 31, task.maxZ()); cz++)
                        region.clear(new ChunkPos(cx, cz));
            }
            replace(temp, file);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
