package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.StationManager;

/** 注销只撤销站点登记，不触碰区域内的方块和实体。 */
public record StationRemovePayload(ResourceLocation level, int id) implements CustomPacketPayload {
    public static final Type<StationRemovePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "station_remove"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationRemovePayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, StationRemovePayload::level,
            ByteBufCodecs.VAR_INT, StationRemovePayload::id, StationRemovePayload::new);

    @Override public Type<StationRemovePayload> type() { return TYPE; }

    public static void handle(StationRemovePayload packet, IPayloadContext context) {
        StationManager.client().receive(packet);
    }
}
