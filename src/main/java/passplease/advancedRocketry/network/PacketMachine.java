package passplease.advancedRocketry.network;

import io.netty.buffer.Unpooled;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.INetworkMachine;

/** 旧 LibVulpes PacketMachine 的现代替代：定位机器、传输操作数据、调用接口。 */
public final class PacketMachine implements CustomPacketPayload {
    // 留出维度、坐标等头部空间，低于服务端接收 payload 的 32 KiB 上限。
    private static final int MAX_DATA_LENGTH = 30 * 1024;
    public static final Type<PacketMachine> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "machine"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PacketMachine> STREAM_CODEC =
            StreamCodec.ofMember(PacketMachine::write, PacketMachine::decode);

    private final ResourceKey<Level> dimension;
    private final BlockPos pos;
    private final byte packetId;
    private final byte[] data;

    /** 用接口编码机器当前状态，创建时取快照，不在网络编码线程访问世界。 */
    public PacketMachine(BlockEntity machine, byte packetId) {
        this(Objects.requireNonNull(machine.getLevel()).dimension(), machine.getBlockPos(), packetId,
                encode(buffer -> {
                    if (!(machine instanceof INetworkMachine networkMachine)) {
                        throw new IllegalArgumentException("Block entity must implement INetworkMachine");
                    }
                    networkMachine.writeDataToNetwork(buffer, packetId);
                }));
    }

    private PacketMachine(ResourceKey<Level> dimension, BlockPos pos, byte packetId, byte[] data) {
        if (data.length > MAX_DATA_LENGTH) throw new IllegalArgumentException("Machine data too large");
        this.dimension = Objects.requireNonNull(dimension);
        this.pos = Objects.requireNonNull(pos).immutable();
        this.packetId = packetId;
        this.data = data.clone();
    }

    /** Screen 可编码操作输入，无需持有或修改客户端方块实体。 */
    public static PacketMachine create(ResourceKey<Level> dimension, BlockPos pos, byte packetId,
                                       Consumer<FriendlyByteBuf> writer) {
        return new PacketMachine(dimension, pos, packetId, encode(writer));
    }

    private static byte[] encode(Consumer<FriendlyByteBuf> writer) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            writer.accept(buffer);
            if (buffer.readableBytes() > MAX_DATA_LENGTH) {
                throw new IllegalArgumentException("Machine data too large");
            }
            byte[] data = new byte[buffer.readableBytes()];
            buffer.readBytes(data);
            return data;
        } finally {
            buffer.release();
        }
    }

    private void write(RegistryFriendlyByteBuf out) {
        out.writeResourceLocation(dimension.location());
        out.writeBlockPos(pos);
        out.writeByte(packetId);
        out.writeByteArray(data);
    }

    private static PacketMachine decode(RegistryFriendlyByteBuf in) {
        return new PacketMachine(ResourceKey.create(Registries.DIMENSION, in.readResourceLocation()),
                in.readBlockPos(), in.readByte(), in.readByteArray(MAX_DATA_LENGTH));
    }

    @Override
    public Type<PacketMachine> type() {
        return TYPE;
    }

    /** NetworkRegister 默认在游戏主线程调用；不接受跨维度或远程任意机器操作。 */
    public static void handleServer(PacketMachine payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        Level level = player.level();
        if (!level.dimension().equals(payload.dimension) || !level.hasChunkAt(payload.pos)
                || player.distanceToSqr(payload.pos.getX() + 0.5, payload.pos.getY() + 0.5,
                        payload.pos.getZ() + 0.5) > 64.0 || !player.mayInteract(level, payload.pos)) return;
        payload.apply(player, LogicalSide.SERVER);
    }

    /** 使用 context 中的玩家，公共网络类无需加载 Minecraft 客户端专属类。 */
    public static void handleClient(PacketMachine payload, IPayloadContext context) {
        payload.apply(context.player(), LogicalSide.CLIENT);
    }

    private void apply(Player player, LogicalSide side) {
        Level level = player.level();
        if (!level.dimension().equals(dimension) || !level.hasChunkAt(pos)) return;
        BlockEntity tile = level.getBlockEntity(pos);
        if (tile == null || tile.isRemoved() || !(tile instanceof INetworkMachine machine)) return;
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        try {
            CompoundTag tag = new CompoundTag();
            machine.readDataFromNetwork(buffer, packetId, tag);
            if (buffer.isReadable()) return; // 未知编号或编码不匹配，不应用部分数据。
            // 具体机器仍需校验菜单归属、权限、操作编号与字段，不由通用包猜测业务。
            machine.useNetworkData(player, side, packetId, tag);
        } finally {
            buffer.release();
        }
    }
}
