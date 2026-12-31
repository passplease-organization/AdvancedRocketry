package passplease.advancedRocketry.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.entity.RocketEntity;

/** localPos 相对火箭包围盒最小角，hitLocation 是世界坐标。 */
public record RocketPartHitResult(BlockPos localPos, BlockState state, Vec3 hitLocation, Direction face) {
    public RocketPartHitResult {
        localPos = localPos.immutable();
    }

    /** 从本侧玩家视线重新计算，忽略包围盒内的空气，取世界遮挡前最近的部件轮廓。 */
    public static Optional<RocketPartHitResult> trace(RocketEntity rocket, Player player) {
        if (player.level() != rocket.level() || rocket.isRemoved() || !player.canInteractWithEntity(rocket, 1))
            return Optional.empty();
        var eye = player.getEyePosition();
        var end = eye.add(player.getLookAngle().scale(player.entityInteractionRange()));
        var obstacle = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        var box = rocket.getBoundingBox();
        var origin = new Vec3(box.minX, box.minY, box.minZ);
        var start = eye.subtract(origin);
        var limit = obstacle.getLocation().subtract(origin);
        RocketPartHitResult nearest = null;
        double distance = start.distanceToSqr(limit);
        for (var part : rocket.parts()) {
            var pos = part.pos();
            var shape = part.state().getShape(EmptyBlockGetter.INSTANCE, pos);
            var hit = shape.clip(start, limit, pos);
            if (hit == null) continue;
            double d = start.distanceToSqr(hit.getLocation());
            if (d >= distance) continue;
            distance = d;
            nearest = new RocketPartHitResult(pos, part.state(), hit.getLocation().add(origin), hit.getDirection());
        }
        return Optional.ofNullable(nearest);
    }
}
