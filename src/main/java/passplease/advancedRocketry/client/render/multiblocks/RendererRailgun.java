package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.tile.multiblock.TileRailgun;

public final class RendererRailgun implements BlockEntityRenderer<TileRailgun> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("advancedrocketry:textures/models/railgun.png");
    private final MachineMesh mesh = new MachineMesh(ResourceLocation.parse("advancedrocketry:models/railgun.obj"), "Base", "Barrel");

    public RendererRailgun(BlockEntityRendererProvider.Context context) {}

    @Override public void render(TileRailgun tile, float partial, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        if (!tile.hasModel() || tile.getLevel() == null) return;
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - tile.structureFacing().toYRot()));
        poses.translate(3, 0, 0);
        var solid = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        mesh.draw("Base", poses, solid, light, overlay);
        float elapsed = tile.getLevel().getGameTime() - tile.lastShot() + partial;
        if (elapsed >= 0 && elapsed < 200 && !tile.displayShot().isEmpty()) {
            poses.pushPose();
            poses.translate(0, 11 + elapsed * 2, 0);
            poses.mulPose(Axis.YP.rotationDegrees(elapsed * 10));
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(tile.displayShot(),
                    net.minecraft.world.item.ItemDisplayContext.GROUND, light, overlay, poses, buffers, tile.getLevel(), 0);
            poses.popPose();
        }
        poses.translate(0, (Math.clamp(elapsed, 0, 20) - 20) / 50f, 0);
        mesh.draw("Barrel", poses, solid, light, overlay);
        poses.popPose();
    }

    @Override public AABB getRenderBoundingBox(TileRailgun tile) {
        return new AABB(tile.getBlockPos()).inflate(7, 0, 7).expandTowards(0, tile.getLevel() != null && tile.getLevel().getGameTime() - tile.lastShot() < 200 ? 411 : 11, 0);
    }
}
