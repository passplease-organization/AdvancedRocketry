package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.entity.RocketEntity;

public record RocketIgnition(int entity) implements CustomPacketPayload {
    public static final Type<RocketIgnition> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:rocket_ignition"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RocketIgnition> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, RocketIgnition::entity, RocketIgnition::new);
    @Override public Type<RocketIgnition> type() { return TYPE; }
    public static void handle(RocketIgnition packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.getVehicle() instanceof RocketEntity rocket
                && rocket.getId() == packet.entity()) rocket.command(player);
    }
}
