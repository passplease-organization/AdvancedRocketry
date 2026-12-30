package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.tile.multiblock.TileSpaceElevator;

public final class RendererSpaceElevator implements BlockEntityRenderer<TileSpaceElevator> {
    static final ResourceLocation MODEL = ResourceLocation.parse("advancedrocketry:models/spaceelevator.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("advancedrocketry:textures/models/spaceelevator.png");
    private final MachineMesh mesh = new MachineMesh(MODEL, "Anchor", "Tether");

    public RendererSpaceElevator(BlockEntityRendererProvider.Context context) {}

    @Override public void render(TileSpaceElevator tile, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (!tile.hasModel()) return;
        poses.pushPose();
        poses.translate(.5, 0, .5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - tile.structureFacing().toYRot()));
        if (tile.orbital()) {
            poses.translate(0, 1, 0);
            poses.mulPose(Axis.XP.rotationDegrees(180));
        }
        poses.translate(4.5, 0, .5);
        var solid = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        mesh.draw("Anchor", poses, solid, light, overlay);
        if (tile.connected()) mesh.draw("Tether", poses, solid, light, overlay);
        poses.popPose();
        if (!tile.connected() || tile.orbital() || tile.getLevel() == null) return;
        var axis = tile.getBlockPos().relative(tile.structureFacing(), -5).subtract(tile.getBlockPos());
        poses.pushPose();
        poses.translate(axis.getX(), 0, axis.getZ());
        long time = tile.getLevel().getGameTime();
        net.minecraft.client.renderer.blockentity.BeaconRenderer.renderBeaconBeam(poses, buffers,
                ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png"),
                partial, 1, time, 4, 800, 0x1cffff00, .04f, .24f);
        poses.translate(.5, 8, .5);
        var glow = buffers.getBuffer(RenderType.debugFilledBox());
        double phase = (time % 320 + partial) / 4;
        for (int i = 0; i < 10; ++i) {
            for (double radius = .25; radius <= 1; radius += .25) {
                for (int direction = -1; direction <= 1; direction += 2) {
                    double y = i * 80 + (direction > 0 ? phase : 80 - phase);
                    net.minecraft.client.renderer.LevelRenderer.addChainedFilledBoxVertices(poses, glow,
                            -radius, y - radius, -radius, radius, y + radius, radius, 1, 1, 1, .11f);
                }
            }
        }
        poses.popPose();
    }

    @Override public AABB getRenderBoundingBox(TileSpaceElevator tile) {
        return new AABB(tile.getBlockPos()).inflate(10, 2, 10).expandTowards(0, tile.orbital() ? -508 : 810, 0);
    }
}
