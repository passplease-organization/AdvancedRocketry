package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.tile.multiblock.TileAreaGravityController;

public final class RenderAreaGravityController implements BlockEntityRenderer<TileAreaGravityController> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("advancedrocketry:textures/models/areagravitycontroller.png");
    private final MachineMesh mesh = new MachineMesh(ResourceLocation.parse("advancedrocketry:models/areagravitycontroller.obj"),
            "Hull", "Arm", "Blur");

    public RenderAreaGravityController(BlockEntityRendererProvider.Context context) {}

    @Override public void render(TileAreaGravityController tile, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (!tile.hasModel()) return;
        poses.pushPose();
        poses.translate(0.5, -0.5, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - tile.structureFacing().toYRot()));
        var solid = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        mesh.draw("Hull", poses, solid, light, overlay);
        poses.mulPose(Axis.YP.rotationDegrees(tile.armAngle(partial)));
        for (int i = 0; i < 5; i++) {
            poses.mulPose(Axis.YP.rotationDegrees(72));
            mesh.draw("Arm", poses, solid, light, overlay);
        }
        int alpha = Math.max(0, (tile.strength() - 200) * 255 / 10000);
        if (alpha > 0) {
            var glow = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
            poses.scale(1.1f, 1, 1.1f);
            for (int i = 0; i < 4; i++) {
                poses.scale(0.93f, 1, 0.93f);
                mesh.draw("Blur", poses, glow, 0xf000f0, overlay, (alpha << 24) | 0x00ffff);
            }
        }
        poses.popPose();
    }

    @Override public AABB getRenderBoundingBox(TileAreaGravityController tile) {
        return new AABB(tile.getBlockPos()).inflate(2);
    }
}
