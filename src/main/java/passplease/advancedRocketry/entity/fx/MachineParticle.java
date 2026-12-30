package passplease.advancedRocketry.entity.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

public final class MachineParticle extends TextureSheetParticle {
    public enum Effect { GRAVITY, EXHAUST, INTAKE }
    private final Effect effect;

    public MachineParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                           SpriteSet sprites, Effect effect) {
        super(level, x, y, z);
        this.effect = effect;
        hasPhysics = false;
        pickSprite(sprites);
        setParticleSpeed(dx, dy, dz);
        if (effect == Effect.GRAVITY) {
            lifetime = 5;
            setColor(.1f, 1, 1);
            alpha = .2f;
            quadSize = .25f;
        } else {
            boolean intake = effect == Effect.INTAKE;
            float shade = (intake ? .8f : .4f) + random.nextFloat() * .2f;
            setColor(shade, shade, shade);
            lifetime = intake ? 100 : 1000;
            quadSize = .25f * (6f + random.nextFloat() * .6f);
            if (intake) {
                alpha = 0;
                quadSize += .25f * (float)Math.pow(1.04, lifetime);
                setPos(x + dx * lifetime, y + dy * lifetime, z + dz * lifetime);
                xo = this.x;
                yo = this.y;
                zo = this.z;
                setParticleSpeed(-dx, -dy, -dz);
            }
        }
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    @Override public void tick() {
        if (age++ >= lifetime) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        switch (effect) {
            case GRAVITY -> { alpha /= 1.1f; quadSize *= 1.2f; }
            case EXHAUST -> { alpha = 1 - (float)age / lifetime; quadSize *= 1.002f; }
            case INTAKE -> { alpha = .25f * age / lifetime; quadSize /= 1.02f; }
        }
        setPos(x + xd, y + yd, z + zd);
    }
}
