package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.atmosphere.AtmosphereExposure;

/** 完整 Holder 参数（含压力等级）及暴露警告，无服务端接收入口。 */
public record AtmosphereExposurePayload(long atmosphere, boolean warning) implements CustomPacketPayload {
    public static final Type<AtmosphereExposurePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "atmosphere_exposure"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AtmosphereExposurePayload> STREAM_CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeLong(value.atmosphere);
                buffer.writeBoolean(value.warning);
            }, buffer -> new AtmosphereExposurePayload(buffer.readLong(), buffer.readBoolean()));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(AtmosphereExposurePayload payload, IPayloadContext context) {
        AtmosphereExposure.receive(payload.atmosphere, payload.warning,
                context.player().level().getGameTime());
    }
}
