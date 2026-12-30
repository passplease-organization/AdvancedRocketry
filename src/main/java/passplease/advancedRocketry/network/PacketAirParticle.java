package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;

/** 只下发实际世界坐标；没有服务端接收入口。 */
public record PacketAirParticle(Vec3 position) implements CustomPacketPayload {
    public static final Type<PacketAirParticle> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "air_particle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PacketAirParticle> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> {
                buffer.writeDouble(packet.position.x);
                buffer.writeDouble(packet.position.y);
                buffer.writeDouble(packet.position.z);
            }, buffer -> new PacketAirParticle(new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble())));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(PacketAirParticle packet, IPayloadContext context) {
        if (!Double.isFinite(packet.position.x) || !Double.isFinite(packet.position.y) || !Double.isFinite(packet.position.z)) return;
        Client.handle(packet.position);
    }
    private static final class Client {
        private static void handle(Vec3 position) {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            if (minecraft.level == null) return;
            var setting = minecraft.options.particles().get();
            if (setting == net.minecraft.client.ParticleStatus.ALL)
                minecraft.level.addParticle(passplease.advancedRocketry.client.VentEffects.CLOUD.get(),
                        position.x, position.y, position.z, 0, 0, 0);
            int count = switch (setting) { case ALL -> 5; case DECREASED -> 3; case MINIMAL -> 1; };
            for (int i = 0; i < count; i++)
                minecraft.level.addParticle(passplease.advancedRocketry.client.VentEffects.TRACE.get(),
                        position.x, position.y, position.z,
                        0.01 * (0.5 - Math.random()), 0.01 * (0.5 - Math.random()), 0.01 * (0.5 - Math.random()));
        }
    }
}
