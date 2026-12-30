package passplease.advancedRocketry.entity.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;

/** 旧追踪粒子：100 tick，逐渐显现再淡出，缓慢加速。 */
public class OxygenTraceFX extends TextureSheetParticle {
    public OxygenTraceFX(ClientLevel level, double x, double y, double z,
                         double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        setParticleSpeed(dx, dy, dz);
        float chroma = random.nextFloat() * 0.2F;
        setColor(0.7F + chroma, 0.7F + chroma, 0.9F);
        setSize(0.001F, 0.001F);
        lifetime = 100;
        alpha = 0;
        quadSize = 0.01F;
        hasPhysics = false;
        pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return 15728640; }
    protected float maximumAlpha() { return 1F; }
    protected float maximumSize() { return 0.125F; }

    @Override
    public void tick() {
        xo = x; yo = y; zo = z;
        float fade = Mth.sin(Mth.PI * age / lifetime);
        alpha = maximumAlpha() * fade;
        quadSize = maximumSize() * fade;
        xd *= 1.01; yd *= 1.01; zd *= 1.01;
        if (age++ >= lifetime) remove();
        else setPos(x + xd, y + yd, z + zd);
    }
}
