package passplease.advancedRocketry.client;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Updated on the client thread, read by chunk mesh workers. */
public final class MachineVisibility {
    private static final ConcurrentHashMap<BlockPos, BlockEntity> OWNERS = new ConcurrentHashMap<>();

    private MachineVisibility() {}

    public static boolean hidden(BlockPos pos) {
        if (OWNERS.isEmpty()) return false;
        var tile = OWNERS.get(pos);
        return tile != null && tile.getLevel() == Minecraft.getInstance().level;
    }

    public static void update(BlockEntity owner, long[] previous, long[] current) {
        for (long encoded : previous) {
            BlockPos pos = BlockPos.of(encoded);
            if (OWNERS.remove(pos, owner)) rebuild(pos);
        }
        for (long encoded : current) {
            BlockPos pos = BlockPos.of(encoded);
            if (OWNERS.put(pos, owner) != owner) rebuild(pos);
        }
    }

    private static void rebuild(BlockPos pos) {
        var section = SectionPos.of(pos);
        Minecraft.getInstance().levelRenderer.setSectionDirtyWithNeighbors(section.x(), section.y(), section.z());
    }
}
