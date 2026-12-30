package passplease.advancedRocketry.dimension;

import java.io.IOException;
import java.nio.file.*;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.Mixin.RespawnAccess;

/** 正常退出前确定目的地。关闭世界后只复核文件，绝不再访问区块。 */
final class PlayerRelocation {
    private record Home(ServerLevel level, Vec3 pos) {}

    private static Home home(MinecraftServer server, CompoundTag tag, Set<String> removed) throws IOException {
        String spawn = tag.contains("SpawnDimension") ? tag.getString("SpawnDimension") : "minecraft:overworld";
        var id = ResourceLocation.tryParse(spawn);
        if (id != null && !removed.contains(spawn) && tag.contains("SpawnX", Tag.TAG_INT)) {
            var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            var pos = new BlockPos(tag.getInt("SpawnX"), tag.getInt("SpawnY"), tag.getInt("SpawnZ"));
            if (level != null && level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)) {
                var result = RespawnAccess.advancedrocketry$respawn(level, pos, tag.getFloat("SpawnAngle"),
                        tag.getBoolean("SpawnForced"), true);
                if (result.isPresent()) return new Home(level, result.get().position());
            }
        }
        var world = server.overworld();
        var origin = world.getSharedSpawnPos();
        for (var p : BlockPos.spiralAround(origin, 16, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH)) {
            if (!world.getWorldBorder().isWithinBounds(p)) continue;
            var pos = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            var v = Vec3.atBottomCenterOf(pos);
            if (world.isInWorldBounds(pos.above()) && world.getBlockState(pos.below()).isFaceSturdy(world,
                    pos.below(), net.minecraft.core.Direction.UP) && world.getFluidState(pos).isEmpty()
                    && world.noCollision(EntityType.PLAYER.getDimensions().makeBoundingBox(v))) return new Home(world, v);
        }
        throw new IOException("No safe overworld spawn");
    }

    static void online(ServerPlayer player, Set<String> removed) throws IOException {
        if (removed.contains(player.getRespawnDimension().location().toString()))
            player.setRespawnPosition(Level.OVERWORLD, null, 0, false, false);
        if (!removed.contains(player.level().dimension().location().toString())) return;
        var target = home(player.getServer(), player.saveWithoutId(new CompoundTag()), removed);
        player.stopRiding();
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0;
        var v = target.pos();
        if (!player.teleportTo(target.level(), v.x, v.y, v.z, Set.of(), player.getYRot(), player.getXRot())
                || player.level() != target.level()) throw new IOException("Player relocation failed " + player.getUUID());
    }

    private static ListTag vector(Vec3 pos) {
        var list = new ListTag();
        for (double v : new double[]{pos.x, pos.y, pos.z}) list.add(DoubleTag.valueOf(v));
        return list;
    }

    static boolean patch(MinecraftServer server, CompoundTag tag, Set<String> removed) throws IOException {
        boolean move = removed.contains(tag.getString("Dimension"));
        boolean reset = removed.contains(tag.getString("SpawnDimension"));
        if (!move && !reset) return false;
        if (server == null) throw new IOException("Player data still references a retiring dimension");
        if (move) {
            var target = home(server, tag, removed);
            tag.putString("Dimension", target.level().dimension().location().toString());
            tag.put("Pos", vector(target.pos()));
            tag.put("Motion", vector(Vec3.ZERO));
            tag.putFloat("FallDistance", 0);
            tag.remove("RootVehicle");
            tag.remove("PortalCooldown");
        }
        if (reset) for (String key : new String[]{"SpawnDimension","SpawnX","SpawnY","SpawnZ","SpawnForced","SpawnAngle"})
            tag.remove(key);
        return true;
    }

    static void scan(MinecraftServer server, ManagedBodies files, Set<String> removed) throws IOException {
        if (removed.isEmpty()) return;
        var dir = files.safe("playerdata");
        if (Files.exists(dir)) try (var stream = Files.newDirectoryStream(dir, "*.dat")) {
            for (var path : stream) {
                if (Files.isSymbolicLink(path)) throw new IOException("Linked player file");
                var tag = ManagedBodies.read(path);
                if (server != null && server.getPlayerList().getPlayers().stream()
                        .anyMatch(p -> path.getFileName().toString().equals(p.getStringUUID() + ".dat"))) continue;
                if (patch(server, tag, removed)) {
                    Files.copy(path, path.resolveSibling(path.getFileName() + ".ar-" + java.util.UUID.randomUUID() + ".bak"));
                    ManagedBodies.write(path, tag);
                }
            }
        }
        if (server != null) {
            var owner = server.getPlayerList().getSingleplayerData();
            if (owner != null) patch(server, owner, removed);
            var loaded = server.getWorldData().getLoadedPlayerTag();
            if (loaded != null) patch(server, loaded, removed);
        } else {
            var data = ManagedBodies.read(files.safe("level.dat")).getCompound("Data");
            if (data.contains("Player")) patch(null, data.getCompound("Player"), removed);
        }
    }
}
