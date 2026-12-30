package passplease.advancedRocketry.gametest;

import io.netty.buffer.Unpooled;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.extensions.ICommonPacketListener;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.network.ChartAction;
import passplease.advancedRocketry.network.JetpackInput;
import passplease.advancedRocketry.network.JetpackToggle;
import passplease.advancedRocketry.network.OreMapData;
import passplease.advancedRocketry.network.PacketMachine;
import net.minecraft.resources.ResourceLocation;

/** Encodes, decodes and dispatches PacketMachine on the server thread without a real connection. */
final class NetworkGameTestSupport {
    private NetworkGameTestSupport() {}

    static void sendMachinePacket(GameTestHelper helper, ServerPlayer player, BlockPos relativePos,
                                  byte packetId, Consumer<FriendlyByteBuf> writer) {
        ServerLevel level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(relativePos);
        PacketMachine payload = PacketMachine.create(level.dimension(), absolute, packetId, writer);
        io.netty.buffer.ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, level.registryAccess());
            PacketMachine.STREAM_CODEC.encode(buffer, payload);
            buffer.readerIndex(0);
            PacketMachine decoded = PacketMachine.STREAM_CODEC.decode(buffer);
            PacketMachine.handleServer(decoded, new ServerPayloadContext(player));
        } finally {
            raw.release();
        }
    }

    static void sendJetpackInput(ServerPlayer player, boolean jumping) {
        JetpackInput.handle(new JetpackInput(jumping), new ServerPayloadContext(player));
    }

    static void sendJetpackToggle(ServerPlayer player, boolean changeMode) {
        ServerLevel level = player.serverLevel();
        JetpackToggle payload = new JetpackToggle(changeMode);
        io.netty.buffer.ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, level.registryAccess());
            JetpackToggle.CODEC.encode(buffer, payload);
            buffer.readerIndex(0);
            JetpackToggle decoded = JetpackToggle.CODEC.decode(buffer);
            JetpackToggle.handle(decoded, new ServerPayloadContext(player));
        } finally {
            raw.release();
        }
    }

    static void sendChartAction(ServerLevel level, ServerPlayer player, int menu, BlockPos pos,
                                ResourceLocation body, int x, int z) {
        ChartAction payload = new ChartAction(menu, pos, body, x, z);
        io.netty.buffer.ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, level.registryAccess());
            ChartAction.CODEC.encode(buffer, payload);
            buffer.readerIndex(0);
            ChartAction decoded = ChartAction.CODEC.decode(buffer);
            ChartAction.handle(decoded, new ServerPayloadContext(player));
        } finally {
            raw.release();
        }
    }

    static void receiveOreMap(ServerLevel level, ServerPlayer player, OreMapData payload) {
        io.netty.buffer.ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, level.registryAccess());
            OreMapData.CODEC.encode(buffer, payload);
            buffer.readerIndex(0);
            OreMapData decoded = OreMapData.CODEC.decode(buffer);
            OreMapData.handle(decoded, new ServerPayloadContext(player));
        } finally {
            raw.release();
        }
    }

    private static final class ServerPayloadContext implements IPayloadContext {
        private final Player player;

        private ServerPayloadContext(Player player) {
            this.player = player;
        }

        @Override
        public ICommonPacketListener listener() {
            return null;
        }

        @Override
        public Player player() {
            return player;
        }

        @Override
        public CompletableFuture<Void> enqueueWork(Runnable task) {
            task.run();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public <T> CompletableFuture<T> enqueueWork(Supplier<T> task) {
            return CompletableFuture.completedFuture(task.get());
        }

        @Override
        public PacketFlow flow() {
            return PacketFlow.CLIENTBOUND;
        }

        @Override
        public void handle(CustomPacketPayload payload) {}

        @Override
        public void finishCurrentTask(ConfigurationTask.Type type) {}
    }
}
