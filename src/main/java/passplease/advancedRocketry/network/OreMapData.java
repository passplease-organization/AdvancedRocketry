package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.GUI.OreMapMenu;

public record OreMapData(int menu, int x, int z, int radius, int filter, int state, byte[] pixels) implements CustomPacketPayload {
    public static final Type<OreMapData> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:ore_map"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OreMapData> CODEC = StreamCodec.ofMember(OreMapData::write,
            b -> new OreMapData(b.readVarInt(), b.readInt(), b.readInt(), b.readUnsignedByte(), b.readByte(),
                    b.readByte(), b.readByteArray(128 * 128)));
    private void write(RegistryFriendlyByteBuf b) {
        b.writeVarInt(menu);
        b.writeInt(x).writeInt(z).writeByte(radius).writeByte(filter).writeByte(state);
        b.writeByteArray(pixels);
    }
    @Override public Type<OreMapData> type() { return TYPE; }
    public static void handle(OreMapData data, IPayloadContext ctx) {
        if (ctx.player().containerMenu instanceof OreMapMenu menu && menu.containerId == data.menu
                && data.radius > 0 && data.radius <= 64 && (data.state != 2 || data.pixels.length == 4 * data.radius * data.radius))
            menu.receive(data);
    }
}
