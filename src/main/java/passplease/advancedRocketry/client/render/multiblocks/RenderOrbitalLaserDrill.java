package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill;

public final class RenderOrbitalLaserDrill implements BlockEntityRenderer<TileOrbitalLaserDrill> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("advancedrocketry:textures/models/orbitallaserdrill.png");
    private final MachineMesh mesh = new MachineMesh(ResourceLocation.parse("advancedrocketry:models/orbitallaserdrill.obj"), "Hull");

    public RenderOrbitalLaserDrill(BlockEntityRendererProvider.Context context) {}

    @Override public void render(TileOrbitalLaserDrill tile, float partial, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        if (!tile.hasModel() || tile.getLevel() == null) return;
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - tile.structureFacing().toYRot()));
        poses.translate(2.5, 0, 4.5);
        mesh.draw("Hull", poses, buffers.getBuffer(RenderType.entitySolid(TEXTURE)), light, overlay);
        poses.popPose();
        if (tile.isActive()) {
            var offset = tile.emitter().subtract(tile.getBlockPos());
            poses.pushPose();
            poses.translate(offset.getX(), 0, offset.getZ());
            net.minecraft.client.renderer.blockentity.BeaconRenderer.renderBeaconBeam(poses, buffers,
                    ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png"), partial, 1,
                    tile.getLevel().getGameTime(), 0, tile.getLevel().getMinBuildHeight() - tile.getBlockPos().getY(),
                    0xffff3344, .13f, .24f);
            poses.popPose();
        }
    }

    @Override public AABB getRenderBoundingBox(TileOrbitalLaserDrill tile) {
        var box = new AABB(tile.getBlockPos()).inflate(11, 4, 11);
        return tile.isActive() && tile.getLevel() != null ? box.setMinY(tile.getLevel().getMinBuildHeight()) : box;
    }
}
