package passplease.advancedRocketry.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import passplease.advancedRocketry.stations.SpaceLayout;

/** 区段切换回调先于碰撞箱更新，延后到本次移动结束处理。 */
final class StationPlayerMovement {
    private StationPlayerMovement() {}

    static void onSection(EntityEvent.EnteringSection event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || entity.isPassenger() || !entity.isAlive()) return;
        boolean below = entity instanceof ServerPlayer && entity.getY() < level.getMinBuildHeight();
        if (!below && !event.didChunkChange()) return;
        var layout = StationBoundary.layout(level);
        if (layout == null) return;
        int current = layout.idAt(entity.blockPosition());
        int id = current != 0 ? current : layout.idAt(event.getOldPos().center());
        if (id == 0) return;
        if (!below && current != 0) {
            var center = layout.center(id, 0);
            var box = entity.getBoundingBox();
            double half = layout.size() / 2.0;
            if (Math.abs(entity.getX() - center.getX()) + box.getXsize() < half
                    && Math.abs(entity.getZ() - center.getZ()) + box.getZsize() < half) return;
        }
        var server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (entity.level() != level || entity.isPassenger() || !entity.isAlive()) return;
            int now = layout.idAt(entity.blockPosition());
            if (now != 0 && now != id) return;
            if (entity instanceof ServerPlayer player && player.getY() < level.getMinBuildHeight()) {
                DimensionManager.activeStations(server).flatMap(m -> m.getSpaceObject(level.dimension(), id))
                        .ifPresent(station -> rescue(player, station.getSpawnLocation()));
                return;
            }
            bounce(entity, layout, id);
        }));
    }

    static void bounce(Entity entity, SpaceLayout layout, int id) {
        Vec3 push = correction(layout, id, entity.getBoundingBox());
        if (push.equals(Vec3.ZERO)) return;
        var velocity = entity.getDeltaMovement();
        // 正常碰撞移动，保留切向速度，不传送实体或乘客。
        entity.move(MoverType.SELF, push);
        entity.setDeltaMovement(rebound(push.x, velocity.x), velocity.y, rebound(push.z, velocity.z));
        entity.hasImpulse = true;
        entity.hurtMarked = true;
        if (entity instanceof ServerPlayer player)
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    static Vec3 correction(SpaceLayout layout, int id, AABB box) {
        var center = layout.center(id, 0);
        double half = layout.size() / 2.0;
        return new Vec3(offset(box.minX, box.maxX, center.getX(), half), 0,
                offset(box.minZ, box.maxZ, center.getZ(), half));
    }

    private static double offset(double min, double max, int center, double half) {
        if (max - min >= half * 2) return center - (max + min) / 2;
        if (min < center - half) return center - half - min + .001;
        if (max > center + half) return center + half - max - .001;
        return 0;
    }

    static double rebound(double push, double speed) {
        return push == 0 ? speed : Math.copySign(Math.max(.25, Math.abs(speed)), push);
    }

    /** 登录时已经位于底界以下的玩家可能没有跨区段事件。 */
    static void onDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)
                || player.isPassenger() || player.getY() >= player.serverLevel().getMinBuildHeight()) return;
        StationManager.getSpaceObject(player.serverLevel(), player.blockPosition()).ifPresent(station -> {
            if (rescue(player, station.getSpawnLocation())) event.setCanceled(true);
        });
    }

    private static boolean rescue(ServerPlayer player, BlockPos spawn) {
        var level = player.serverLevel();
        var target = Vec3.atBottomCenterOf(spawn.above(2));
        var box = player.getBoundingBox().move(target.subtract(player.position()));
        for (int dy = 0; box.maxY + dy <= level.getMaxBuildHeight(); dy++) {
            if (box.minY + dy < level.getMinBuildHeight() || !level.noCollision(player, box.move(0, dy, 0))) continue;
            var velocity = player.getDeltaMovement();
            player.fallDistance = 0;
            move(player, target.add(0, dy, 0), new Vec3(velocity.x, 0, velocity.z));
            player.sendSystemMessage(Component.translatable("message.advancedrocketry.station_return"));
            return true;
        }
        return false;
    }

    private static void move(ServerPlayer player, Vec3 position, Vec3 velocity) {
        player.teleportTo(position.x, position.y, position.z);
        player.setDeltaMovement(velocity);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }
}
