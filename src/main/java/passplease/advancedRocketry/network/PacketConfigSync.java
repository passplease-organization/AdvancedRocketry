package passplease.advancedRocketry.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;

import java.util.Objects;

/** 服务端下发的配置快照；同步 needsSync 字段及大气总开关，不写入客户端配置文件。 */
public final class PacketConfigSync implements CustomPacketPayload {
    public static final Type<PacketConfigSync> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "config_sync"));

    // 小行星配置含 ItemStack，需要带注册表上下文的缓冲区。
    public static final StreamCodec<RegistryFriendlyByteBuf, PacketConfigSync> STREAM_CODEC =
            StreamCodec.ofMember(PacketConfigSync::write, PacketConfigSync::decode);

    private final ARConfiguration config;

    public PacketConfigSync(ARConfiguration config) {
        this.config = new ARConfiguration(Objects.requireNonNull(config));
    }

    public PacketConfigSync() {
        this(ARConfiguration.getCurrentConfig());
    }

    private void write(RegistryFriendlyByteBuf out) {
        config.writeConfigToNetwork(out);
        out.writeBoolean(config.enableOxygen);
    }

    private static PacketConfigSync decode(RegistryFriendlyByteBuf in) {
        // 保留客户端不参与同步的设置；解码只修改副本，应用配置由 handler 完成。
        ARConfiguration config = new ARConfiguration(ARConfiguration.getCurrentConfig());
        config.readConfigFromNetwork(in);
        config.enableOxygen = in.readBoolean();
        return new PacketConfigSync(config);
    }

    @Override
    public Type<PacketConfigSync> type() {
        return TYPE;
    }

    /** NetworkRegister 使用 playToClient 注册，默认在客户端主线程执行。 */
    public static void handle(PacketConfigSync payload, IPayloadContext context) {
        try {
            ARConfiguration.loadConfigFromServer(payload.config);
        } catch (RuntimeException exception) {
            ARConfiguration.logger.error("Failed to apply server configuration", exception);
            context.disconnect(Component.literal("Failed to apply Advanced Rocketry server configuration"));
        }
    }
}
