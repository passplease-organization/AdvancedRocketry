package passplease.advancedRocketry.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.DimensionManager;

/** 服务端下发单个行星的动态状态，登录首包还包含数据包天体和随机生成结果。 */
public record PlanetUpdatePayload(ResourceLocation id, boolean delta, CompoundTag state) implements CustomPacketPayload {
    public static final Type<PlanetUpdatePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "planet_update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlanetUpdatePayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, PlanetUpdatePayload::id,
            ByteBufCodecs.BOOL, PlanetUpdatePayload::delta,
            ByteBufCodecs.COMPOUND_TAG, PlanetUpdatePayload::state, PlanetUpdatePayload::new);

    @Override public Type<PlanetUpdatePayload> type() { return TYPE; }

    public static void handle(PlanetUpdatePayload payload, IPayloadContext context) {
        DimensionManager.receive(payload, context.player().registryAccess());
    }
}
