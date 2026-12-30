package passplease.advancedRocketry.entity.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** 旧抽液轨迹的图集粒子实现，从液体位置收束到泵。 */
public class InverseTrailFluid extends TextureSheetParticle {
    private static SpriteSet registeredSprites;
    private final double fromX, fromY, fromZ, targetX, targetY, targetZ;
    public static void registerSprites(SpriteSet sprites) { registeredSprites = sprites; }
    public static InverseTrailFluid create(ClientLevel level, double x, double y, double z,
                                           double targetX, double targetY, double targetZ, int color) {
        return registeredSprites == null ? null : new InverseTrailFluid(level,x,y,z,targetX,targetY,targetZ,color,registeredSprites);
    }
    public InverseTrailFluid(ClientLevel level, double x, double y, double z,
                             double targetX, double targetY, double targetZ, int color, SpriteSet sprites) {
        super(level,x,y,z); fromX=x;fromY=y;fromZ=z;this.targetX=targetX;this.targetY=targetY;this.targetZ=targetZ;
        lifetime=200;hasPhysics=false;alpha=0;quadSize=.19f+random.nextFloat()*.06f;
        float intensity=.7f+random.nextFloat()*.3f;
        setColor(((color>>16)&255)/255f*intensity,((color>>8)&255)/255f*intensity,(color&255)/255f*intensity);
        pickSprite(sprites);
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    @Override public void tick() {
        xo=x;yo=y;zo=z;
        if (age++ >= lifetime) { remove(); return; }
        double phase=age/(double)lifetime, remaining=Math.pow(1-phase,4);
        alpha=.25f*(float)phase;
        setPos(targetX+(fromX-targetX)*remaining,fromY+(targetY-fromY)*phase,targetZ+(fromZ-targetZ)*remaining);
    }
}
