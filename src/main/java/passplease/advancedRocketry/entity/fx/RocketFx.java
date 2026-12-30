package passplease.advancedRocketry.entity.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** 同一喷焰供发动机和四分之一尺寸的背包喷口使用。 */
public final class RocketFx extends TextureSheetParticle {
    public RocketFx(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                    SpriteSet sprites, float scale) {
        super(level, x, y, z);
        pickSprite(sprites);
        setColor(.9f + random.nextFloat() / 10, .6f + random.nextFloat() / 5, 0);
        quadSize *= (6 + random.nextFloat() * .6f) * scale;
        lifetime = (int)(8 / (random.nextDouble() * .8 + .6));
        setParticleSpeed(dx, dy, dz);
        friction = 1;
        hasPhysics = false;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }

    @Override public void tick() {
        alpha = 1 - (float)age / lifetime;
        gCol *= 1 - (float)age / (2 * lifetime);
        super.tick();
    }
}
