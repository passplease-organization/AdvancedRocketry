package passplease.advancedRocketry.entity.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Quaternionf;

public final class LaserImpactFx extends TextureSheetParticle {
    private final boolean heat;

    public LaserImpactFx(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
                         SpriteSet sprites, boolean heat) {
        super(level, x, y, z);
        this.heat = heat;
        pickSprite(sprites);
        setColor(.8f, .2f, .2f);
        lifetime = heat ? 20 : 10;
        quadSize = heat ? .02f : .012f;
        hasPhysics = false;
        friction = 1;
        setParticleSpeed(dx, dy, dz);
    }

    @Override protected int getLightColor(float partial) { return LightTexture.FULL_BRIGHT; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public float getQuadSize(float partial) { return heat ? quadSize * alpha : quadSize; }

    @Override public void tick() {
        super.tick();
        alpha = Math.max(0, 1 - (float)age / lifetime);
    }

    @Override protected void renderRotatedQuad(VertexConsumer buffer, Quaternionf rotation,
                                                float x, float y, float z, float partial) {
        super.renderRotatedQuad(buffer, rotation, x, y, z, partial);
        if (!heat) {
            for (int i = 1; i <= 4; i++) {
                float t = i * .125f;
                super.renderRotatedQuad(buffer, rotation, x + (float)xd * t, y + (float)yd * t, z + (float)zd * t, partial);
            }
        }
    }
}
