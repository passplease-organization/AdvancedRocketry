package passplease.advancedRocketry.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.RetryOptions;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.energy.IEnergyStorage;
import passplease.advancedRocketry.api.Constants;

/**
 * Shared constants and helpers for the NeoForge GameTest suite.
 *
 * <p>The mod id follows {@link Constants#MODID} ({@code advancedrocketry}); tests are
 * registered under that namespace and use templates from
 * {@code data/advancedrocketry/structure/}.
 */
public final class GameTestSupport {
    public static final String TEST_NAMESPACE = Constants.MODID;

    private GameTestSupport() {}

    /** Inventory and game-mode operations that require ServerPlayer, without login or world ticks. */
    static ServerPlayer localPlayer(ServerLevel level, BlockPos pos) {
        ServerPlayer player = localPlayer(level);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return player;
    }

    static ServerPlayer localPlayer(ServerLevel level) {
        var id = UUID.randomUUID();
        return new FakePlayer(level, new GameProfile(id, "test-" + id.toString().substring(0, 8)));
    }

    /** CraftingMenu casts the inventory owner to ServerPlayer when it recalculates the output. */
    static CraftingMenu craftingMenu(GameTestHelper helper, BlockPos table, ServerPlayer player) {
        var pos = helper.absolutePos(table);
        player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
        var menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = menu;
        return menu;
    }

    static ServerPlayer serverPlayer(GameTestHelper helper) {
        return serverPlayer(helper, GameType.CREATIVE);
    }

    static ServerPlayer serverPlayer(GameTestHelper helper, GameType mode) {
        return serverPlayer(helper, "test-" + UUID.randomUUID().toString().substring(0, 8), mode);
    }

    static ServerPlayer serverPlayer(GameTestHelper helper, String name, GameType mode) {
        var level = helper.getLevel();
        var server = level.getServer();
        var profile = new GameProfile(UUID.randomUUID(), name);
        var cookie = new CommonListenerCookie(profile, 0, ClientInformation.createDefault(), false, ConnectionType.NEOFORGE);
        var player = new ServerPlayer(server, level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var channel = new EmbeddedChannel(connection);
        cleanupPlayer(helper, player, channel);
        // EmbeddedChannel skips configuration. Login already sends mod payloads in OnDatapackSyncEvent.
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(mode);
        return player;
    }

    private static void cleanupPlayer(GameTestHelper helper, ServerPlayer player, EmbeddedChannel channel) {
        onFinish(helper, () -> removePlayer(player, channel));
    }

    private static void removePlayer(ServerPlayer player, EmbeddedChannel channel) {
        var players = player.serverLevel().getServer().getPlayerList();
        try {
            if (players.getPlayer(player.getUUID()) == player) {
                if (player.isPassenger()) player.stopRiding();
                if (player.containerMenu != player.inventoryMenu) player.closeContainer();
                players.remove(player);
            }
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    /**
     * 1.21.1 的无头服务器只跟踪最初注册的 GameTestInfo。让外层等待最终结果，
     * 每轮单独创建测试结构、计时器和清理监听器，避免上一轮延迟回调进入下一轮。
     */
    static void retry(GameTestHelper outer, int attempts, int ticks, Consumer<GameTestHelper> body) {
        var parent = outer.testInfo;
        var original = parent.getTestFunction();
        var bounds = parent.getStructureBounds();
        var corner = BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ);
        var test = new TestFunction(original.batchName(), original.testName(), original.structureName(),
                Rotation.NONE, ticks, 0, true, false, 1, 1, original.skyAccess(), body);
        outer.onEachTick(new Runnable() {
            private int number;
            private GameTestInfo current;

            @Override public void run() {
                if (current != null) {
                    if (!current.isDone()) return;
                    if (current.hasSucceeded()) {
                        if (number > 1) com.mojang.logging.LogUtils.getLogger().info(
                                "{} passed on attempt {}/{}", original.testName(), number, attempts);
                        outer.succeed();
                        return;
                    }
                    com.mojang.logging.LogUtils.getLogger().warn("{} failed on attempt {}/{}",
                            original.testName(), number, attempts, current.getError());
                    if (number == attempts) {
                        parent.fail(current.getError());
                        return;
                    }
                }
                number++;
                current = new GameTestInfo(test, parent.getRotation(), outer.getLevel(), RetryOptions.noRetries());
                current.setNorthWestCorner(corner);
                current.prepareTestStructure().placeStructure().startExecution(1);
                GameTestTicker.SINGLETON.add(current);
            }
        });
    }

    static void keepChunkTicking(GameTestHelper helper, ServerLevel level, int x, int z) {
        if (level.setChunkForced(x, z, true))
            onFinish(helper, () -> level.setChunkForced(x, z, false));
    }

    /** Covers delayed assertions and timeouts, which escape the setup method's try/finally. */
    static void onFinish(GameTestHelper helper, Runnable cleanup) {
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { cleanup.run(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { cleanup.run(); }
        });
    }

    /** Converts a data-pack layout offset (right, up, forward) into a template-relative position. */
    public static BlockPos local(BlockPos controller, Direction facing, int right, int up, int forward) {
        return controller.relative(facing.getClockWise(), right).above(up).relative(facing, forward);
    }

    public static void fill(GameTestHelper helper, int minX, int minY, int minZ,
                            int maxX, int maxY, int maxZ, Block block) {
        for (int x = minX; x <= maxX; x++)
            for (int y = minY; y <= maxY; y++)
                for (int z = minZ; z <= maxZ; z++)
                    helper.setBlock(x, y, z, block);
    }

    /** Reset persisted fields before loading, keeping live multiblock bindings intact. */
    static void reloadSame(GameTestHelper helper, BlockEntity entity) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = entity.saveWithFullMetadata(registries);
        BlockEntity fresh = entity.getType().create(entity.getBlockPos(), entity.getBlockState());
        helper.assertTrue(fresh != null, "could not create a clean block entity");
        entity.loadWithComponents(fresh.saveWithFullMetadata(registries), registries);
        entity.loadWithComponents(saved, registries);
    }

    public static int charge(IEnergyStorage storage, int amount) {
        int received = storage.receiveEnergy(amount, false);
        if (received != amount) {
            throw new IllegalStateException("expected to receive " + amount + " FE, got " + received);
        }
        return received;
    }
}
