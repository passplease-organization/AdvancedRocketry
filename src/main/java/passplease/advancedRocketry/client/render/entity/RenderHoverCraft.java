package passplease.advancedRocketry.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.client.render.multiblocks.MachineMesh;
import passplease.advancedRocketry.entity.EntityHoverCraft;

public final class RenderHoverCraft extends EntityRenderer<EntityHoverCraft> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("advancedrocketry:textures/models/hovercraft.png");
    private final MachineMesh model = new MachineMesh(ResourceLocation.parse("advancedrocketry:models/hovercraft.obj"));

    public RenderHoverCraft(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(EntityHoverCraft craft) { return TEXTURE; }

    @Override public void render(EntityHoverCraft craft, float yaw, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.translate(0, 1, 0);
        poses.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        model.drawAll(poses, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        var glow = buffers.getBuffer(RenderType.lightning());
        float phase = (craft.level().getGameTime() % 10 + partial) * .01F;
        for (int i = 0; i < 5; i++) {
            float y = -.85F - phase - i * .1F;
            float radius = (.1F * (5 - i) - phase) * .5F;
            jet(poses, glow, 0, y, 0, radius);
            jet(poses, glow, .5F, y, 1.9F, radius);
            jet(poses, glow, -.5F, y, 1.9F, radius);
        }
        poses.popPose();
        super.render(craft, yaw, partial, poses, buffers, light);
    }

    private static void jet(PoseStack poses, VertexConsumer glow, float x, float y, float z, float r) {
        var matrix = poses.last().pose();
        glow.addVertex(matrix, x - r, y, z - r).setColor(26, 26, 255, 204);
        glow.addVertex(matrix, x - r, y, z + r).setColor(26, 26, 255, 204);
        glow.addVertex(matrix, x + r, y, z + r).setColor(26, 26, 255, 204);
        glow.addVertex(matrix, x + r, y, z - r).setColor(26, 26, 255, 204);
    }
}
