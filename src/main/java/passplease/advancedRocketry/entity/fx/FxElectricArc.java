package passplease.advancedRocketry.entity.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Quaternionf;

public final class FxElectricArc extends TextureSheetParticle {
    public FxElectricArc(ClientLevel level, double x, double y, double z, double size, SpriteSet sprites) {
        super(level, x, y, z);
        setSize(.12f, .12f);
        quadSize *= (float)size;
        lifetime = 5;
        pickSprite(sprites);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override protected int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }

    @Override
    protected void renderRotatedQuad(VertexConsumer buffer, Quaternionf rotation, float x, float y, float z, float partialTick) {
        super.renderRotatedQuad(buffer, rotation, x, y + 2 * quadSize, z, partialTick);
        super.renderRotatedQuad(buffer, rotation, x, y, z, partialTick);
    }

    @Override
    public void tick() {
        alpha = 1 - (float)age / lifetime;
        if (age++ >= lifetime) remove();
    }
}
