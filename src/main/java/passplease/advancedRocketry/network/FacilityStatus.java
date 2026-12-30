package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.GUI.FacilityMenu;

public record FacilityStatus(int menu, Component status) implements CustomPacketPayload {
    public static final Type<FacilityStatus> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:facility_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FacilityStatus> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FacilityStatus::menu, ComponentSerialization.TRUSTED_STREAM_CODEC,
            FacilityStatus::status, FacilityStatus::new);
    @Override public Type<FacilityStatus> type() { return TYPE; }
    public static void handle(FacilityStatus packet, IPayloadContext context) {
        if (context.player().containerMenu instanceof FacilityMenu menu && menu.containerId == packet.menu)
            menu.status = packet.status;
    }
}
