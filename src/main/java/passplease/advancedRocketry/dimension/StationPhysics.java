package passplease.advancedRocketry.dimension;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** 四个无限质量平面。每个子步独立处理各刚体，连接约束仍由 Sable 求解。 */
final class StationPhysics {
    private final WeakHashMap<ServerSubLevel, Integer> regions = new WeakHashMap<>();

    static void register() {
        NeoForge.EVENT_BUS.addListener(new StationPhysics()::afterStep);
    }

    static BlockPos worldPosition(Level level, BlockPos pos) {
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return pos;
        var plot = container.getPlot(pos.getX() >> 4, pos.getZ() >> 4);
        return plot == null ? pos : BlockPos.containing(plot.getSubLevel().logicalPose().transformPosition(Vec3.atCenterOf(pos)));
    }

    private void afterStep(ForgeSablePostPhysicsTickEvent event) {
        var level = event.getPhysicsSystem().getLevel();
        var layout = StationBoundary.layout(level);
        if (layout == null || event.getTimeStep() <= 0) return;
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        for (var body : container.getAllSubLevels()) {
            if (body.isRemoved() || body.getMassTracker().isInvalid()) continue;
            var pos = body.logicalPose().position();
            int id = layout.idAt(BlockPos.containing(pos.x(), pos.y(), pos.z()));
            if (id != 0) regions.put(body, id);
            else id = regions.getOrDefault(body, 0);
            if (id == 0) continue;
            var c = layout.center(id, 0);
            int half = layout.size() / 2;
            var box = body.boundingBox();
            double dt = event.getTimeStep();
            if (box.minX() < c.getX() - half) contact(body, 1, 0, c.getX() - half, dt);
            if (box.maxX() > c.getX() + half) contact(body, -1, 0, -c.getX() - half, dt);
            if (box.minZ() < c.getZ() - half) contact(body, 0, 1, c.getZ() - half, dt);
            if (box.maxZ() > c.getZ() + half) contact(body, 0, -1, -c.getZ() - half, dt);
        }
    }

    // 旋转包围盒沿平面法线的最深接触点。平行面取质心投影，避免正撞时产生虚假扭矩。
    static double support(double normal, double min, double max, double center) {
        return Math.abs(normal) < 1e-8 ? Math.clamp(center, min, max) : normal > 0 ? min : max;
    }

    static double normalImpulse(double speed, double depth, double dt, double inverseMass) {
        if (!(inverseMass > 0) || depth <= 0 || dt <= 0) return 0;
        double impulse = (Math.max(-speed, Math.min(4, .2 * depth / dt)) - speed) / inverseMass;
        return Double.isFinite(impulse) ? Math.max(0, impulse) : 0;
    }

    private static void contact(ServerSubLevel body, int x, int z, int plane, double dt) {
        var handle = RigidBodyHandle.of(body);
        if (!handle.isValid()) return;
        var pose = body.logicalPose();
        var rotation = new Quaterniond(pose.orientation());
        var normal = new Vector3d(x, 0, z);
        var local = rotation.transformInverse(new Vector3d(normal));
        var mass = body.getMassTracker();
        var center = mass.getCenterOfMass();
        var b = body.getPlot().getBoundingBox();
        var point = new Vector3d(support(local.x, b.minX(), b.maxX()+1, center.x()),
                support(local.y, b.minY(), b.maxY()+1, center.y()),
                support(local.z, b.minZ(), b.maxZ()+1, center.z()));
        var world = pose.transformPosition(new Vec3(point.x, point.y, point.z));
        double depth = plane - x * world.x - z * world.z;
        if (depth <= 0) return;
        var torque = new Vector3d(point).sub(center).cross(local);
        double speed = normal.dot(handle.getLinearVelocity())
                + rotation.transform(new Vector3d(torque)).dot(handle.getAngularVelocity());
        double impulse = normalImpulse(speed, depth, dt, mass.getInverseNormalMass(point, local));
        if (impulse == 0) return;
        handle.addLinearAndAngularVelocity(normal.mul(impulse * mass.getInverseMass()),
                rotation.transform(torque.mul(mass.getInverseInertiaTensor()).mul(impulse)));
    }
}
