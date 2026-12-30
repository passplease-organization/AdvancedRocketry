package passplease.advancedRocketry.entity.fx;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.client.VentEffects;

/** 本地生成旧版电弧。每段有两条对称支路，各自有一半概率继续分叉。 */
public final class FxSystemElectricArc {
    private FxSystemElectricArc() {}

    public static void spawnArc(Level level, Vec3 origin, double scale, int depth) {
        if (!level.isClientSide || depth <= 0 || scale <= 0) return;
        double angle = level.random.nextDouble() * Math.PI * 2;
        double dx = 2 * scale * Math.cos(angle);
        double dz = 2 * scale * Math.sin(angle);
        double dy = 4 * scale;
        int count = (int)(scale * 1000 / depth);
        for (int i = 0; i < count; i++) {
            double t = (double)i / count;
            double phase = depth * .5 * i / (Math.PI * 8);
            double offset = .1 * scale * (Math.sin(3 * phase) + Math.sin(phase));
            // 静止粒子以第一个速度参数传递尺寸。
            level.addParticle(VentEffects.ARC.get(), origin.x + t * (-dx + offset),
                    origin.y + t * (dy + offset), origin.z + t * dz, scale / 4, 0, 0);
            level.addParticle(VentEffects.ARC.get(), origin.x + t * (dx + offset),
                    origin.y + t * (dy - offset), origin.z - t * dz, scale / 4, 0, 0);
        }
        if (depth == 1) return;
        if (level.random.nextBoolean()) spawnArc(level, origin.add(-dx, dy, dz), scale / 2, depth - 1);
        if (level.random.nextBoolean()) spawnArc(level, origin.add(dx, dy, -dz), scale / 2, depth - 1);
    }
}
