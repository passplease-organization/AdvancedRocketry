package passplease.advancedRocketry.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

/** One persistent ticking ticket per assembled controller, owned by its position in its level. */
public final class MultiblockChunkLoader {
    private MultiblockChunkLoader() {}

    public interface Owner {
        boolean needsChunkTicket();
    }

    private static final TicketController TICKETS = new TicketController(
            ResourceLocation.parse("advancedrocketry:multiblock"), MultiblockChunkLoader::validate);

    static void register(RegisterTicketControllersEvent event) { event.register(TICKETS); }

    public static void setForced(ServerLevel level, BlockPos controller, boolean forced) {
        ChunkPos chunk = new ChunkPos(controller);
        TICKETS.forceChunk(level, controller, chunk.x, chunk.z, forced, true);
    }

    private static void validate(ServerLevel level, TicketHelper helper) {
        helper.getBlockTickets().forEach((pos, tickets) -> {
            // Restoration precedes runtime layout binding. Check saved intent, not constructed().
            if (!(level.getBlockEntity(pos) instanceof Owner owner) || !owner.needsChunkTicket()) {
                helper.removeAllTickets(pos);
                return;
            }
            long expected = new ChunkPos(pos).toLong();
            for (long chunk : tickets.nonTicking().toLongArray()) helper.removeTicket(pos, chunk, false);
            for (long chunk : tickets.ticking().toLongArray())
                if (chunk != expected) helper.removeTicket(pos, chunk, true);
        });
    }
}
