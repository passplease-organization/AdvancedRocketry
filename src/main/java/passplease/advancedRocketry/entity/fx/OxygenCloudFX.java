package passplease.advancedRocketry.entity.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;

/** 同位置的柔和云雾，沿用旧大小与透明度比例。 */
public class OxygenCloudFX extends OxygenTraceFX {
    public OxygenCloudFX(ClientLevel level, double x, double y, double z,
                         double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz, sprites);
    }
    @Override protected float maximumAlpha() { return 0.2F; }
    @Override protected float maximumSize() { return 2.5F; }
}
