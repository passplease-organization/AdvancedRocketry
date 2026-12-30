package passplease.advancedRocketry.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.GUI.ChartMenu;
import passplease.advancedRocketry.tile.station.TileHolographicPlanetSelector;

public record ChartAction(int menu, BlockPos pos, ResourceLocation body, int x, int z) implements CustomPacketPayload {
    public static final Type<ChartAction> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:chart_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChartAction> CODEC = StreamCodec.ofMember(ChartAction::write,
            b -> new ChartAction(b.readVarInt(), b.readBlockPos(), b.readResourceLocation(), b.readInt(), b.readInt()));
    private void write(RegistryFriendlyByteBuf b) {
        b.writeVarInt(menu);
        b.writeBlockPos(pos);
        b.writeResourceLocation(body);
        b.writeInt(x).writeInt(z);
    }
    @Override public Type<ChartAction> type() { return TYPE; }
    public static void handle(ChartAction data, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || player.isSpectator()) return;
        if (data.menu == -1) {
            var world = player.serverLevel();
            if (player.mayBuild() && player.blockPosition().closerThan(data.pos, 19) && world.hasChunkAt(data.pos)
                    && world.mayInteract(player, data.pos) && world.getBlockEntity(data.pos) instanceof TileHolographicPlanetSelector holo)
                holo.interact(player, data.body);
        } else if (player.containerMenu instanceof ChartMenu menu && menu.containerId == data.menu)
            menu.choose(player, data.body, data.x, data.z);
    }
}
