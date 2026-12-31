package passplease.advancedRocketry.api;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import passplease.advancedRocketry.entity.RocketEntity;

/**
 * 在 NeoForge.EVENT_BUS 上按逻辑侧独立发布。订阅 Client 做显示，订阅 Server 处理操作。
 * 两侧命中可能不同。客户端事件不携带可写实体、库存或返回结果，也不会被传回服务端。
 */
public abstract class RocketPartInteractEvent extends Event {
    private final int entityId;
    private final UUID rocketId;
    private final UUID playerId;
    private final InteractionHand hand;
    private final RocketPartHitResult hit;

    private RocketPartInteractEvent(RocketEntity rocket, Player player, InteractionHand hand, RocketPartHitResult hit) {
        this.entityId = rocket.getId();
        this.rocketId = rocket.getUUID();
        this.playerId = player.getUUID();
        this.hand = hand;
        this.hit = hit;
    }

    public final int getEntityId() { return entityId; }
    public final UUID getRocketId() { return rocketId; }
    public final UUID getPlayerId() { return playerId; }
    public final InteractionHand getHand() { return hand; }
    public final RocketPartHitResult getHit() { return hit; }
    public final BlockPos getLocalPos() { return hit.localPos(); }
    public final BlockState getState() { return hit.state(); }
    public final Vec3 getHitLocation() { return hit.hitLocation(); }
    public final Direction getFace() { return hit.face(); }

    public static final class Client extends RocketPartInteractEvent {
        public Client(RocketEntity rocket, Player player, InteractionHand hand, RocketPartHitResult hit) {
            super(rocket, player, hand, hit);
            if (!rocket.level().isClientSide) throw new IllegalArgumentException("Client event on server");
        }
    }

    /** 取消后跳过火箭默认交互。仅取消时返回 FAIL，处理成功可指定 SUCCESS 或 CONSUME。 */
    public static final class Server extends RocketPartInteractEvent implements ICancellableEvent {
        private final RocketEntity rocket;
        private final ServerPlayer player;
        private InteractionResult result = InteractionResult.FAIL;

        public Server(RocketEntity rocket, ServerPlayer player, InteractionHand hand, RocketPartHitResult hit) {
            super(rocket, player, hand, hit);
            this.rocket = rocket;
            this.player = player;
        }

        public RocketEntity getRocket() { return rocket; }
        public ServerPlayer getPlayer() { return player; }
        public InteractionResult getCancellationResult() { return result; }
        public void setCancellationResult(InteractionResult result) { this.result = Objects.requireNonNull(result); }
    }
}
