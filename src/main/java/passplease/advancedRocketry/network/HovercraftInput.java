package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.entity.EntityHoverCraft;

public record HovercraftInput(int entityId, int buttons) implements CustomPacketPayload {
    public static final Type<HovercraftInput> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "hovercraft_input"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HovercraftInput> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HovercraftInput::entityId, ByteBufCodecs.VAR_INT, HovercraftInput::buttons,
            HovercraftInput::new);

    @Override public Type<HovercraftInput> type() { return TYPE; }

    public static void handle(HovercraftInput input, IPayloadContext context) {
        var player = context.player();
        if (player.getVehicle() instanceof EntityHoverCraft craft && craft.getId() == input.entityId)
            craft.control(player, input.buttons);
    }
}
