package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.entity.EntityElevatorCapsule;

public final class RenderElevatorCapsule extends EntityRenderer<EntityElevatorCapsule> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("advancedrocketry:textures/models/spaceelevatorcapsule.png");
    private final MachineMesh model = new MachineMesh(RendererSpaceElevator.MODEL, "Capsule", "Door");

    public RenderElevatorCapsule(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(EntityElevatorCapsule car) { return TEXTURE; }
    @Override public void render(EntityElevatorCapsule car, float yaw, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.translate(0, 1, 0);
        poses.mulPose(Axis.YP.rotationDegrees(yaw));
        var solid = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        model.draw("Capsule", poses, solid, light, overlay);
        if (car.moving()) model.draw("Door", poses, solid, light, overlay);
        poses.popPose();
        super.render(car, yaw, partial, poses, buffers, light);
    }
}
