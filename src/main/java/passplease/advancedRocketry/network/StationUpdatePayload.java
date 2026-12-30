package passplease.advancedRocketry.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.StationManager;

/** 维度和编号标识站点。类型随首包发送，环绕天体、出生点和站点状态参与增量同步。 */
public record StationUpdatePayload(ResourceLocation level, int id, boolean delta, CompoundTag state)
        implements CustomPacketPayload {
    public static final Type<StationUpdatePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "station_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationUpdatePayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, StationUpdatePayload::level,
            ByteBufCodecs.VAR_INT, StationUpdatePayload::id,
            ByteBufCodecs.BOOL, StationUpdatePayload::delta,
            ByteBufCodecs.COMPOUND_TAG, StationUpdatePayload::state, StationUpdatePayload::new);

    @Override public Type<StationUpdatePayload> type() { return TYPE; }

    public static void handle(StationUpdatePayload packet, IPayloadContext context) {
        StationManager.client().receive(packet, context.player().registryAccess());
    }
}
