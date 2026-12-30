package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.tile.multiblock.energy.TileMicrowaveReciever;

public final class RendererMicrowaveReciever implements BlockEntityRenderer<TileMicrowaveReciever> {
    private static final ResourceLocation TOP = ResourceLocation.parse("advancedrocketry:textures/blocks/solar.png");
    private static final ResourceLocation SIDE = ResourceLocation.parse("advancedrocketry:textures/blocks/panelside.png");

    public RendererMicrowaveReciever(BlockEntityRendererProvider.Context context) {}

    @Override public void render(TileMicrowaveReciever tile, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay) {
        if (!tile.hasModel() || tile.getLevel() == null) return;
        var pose = poses.last();
        var top = buffers.getBuffer(RenderType.entitySolid(TOP));
        float time = (tile.getLevel().getGameTime() % 4096 + partialTick) * 0.5f;
        boolean heat = tile.isProducingPower() && ARConfiguration.getCurrentConfig().advancedVFX
                && net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera()
                .getPosition().distanceToSqr(tile.getBlockPos().getCenter()) < 256;
        int segments = heat ? 40 : 5;
        for (int x = 0; x < segments; x++) {
            for (int z = 0; z < segments; z++) {
                surface(top, pose, x, z, segments, time, light, overlay);
                surface(top, pose, x, z + 1, segments, time, light, overlay);
                surface(top, pose, x + 1, z + 1, segments, time, light, overlay);
                surface(top, pose, x + 1, z, segments, time, light, overlay);
            }
        }
        var side = buffers.getBuffer(RenderType.entitySolid(SIDE));
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                float x = j == 0 || j == 3 ? -2.5f : 2.5f;
                float y = j < 2 ? 0 : 1.01f;
                side.addVertex(poses.last().pose(), x, y, 2.5f).setColor(-1).setUv(x + 2.5f, 1 - y)
                        .setOverlay(overlay).setLight(light).setNormal(poses.last(), 0, 0, 1);
            }
            poses.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
        }
        poses.popPose();
        if (tile.isProducingPower()) {
            var beam = buffers.getBuffer(RenderType.lightning());
            for (float radius = 0.25f; radius < 2; radius += 0.25f) {
                for (int i = 0; i < 4; i++) {
                    beam.addVertex(pose.pose(), 0.5f, 200, 0.5f).setColor(0x50333333);
                    beam.addVertex(pose.pose(), 0.5f, 200, 0.5f).setColor(0x50333333);
                    for (int j = i; j <= i + 1; j++) {
                        double angle = j * Math.PI / 2;
                        beam.addVertex(pose.pose(), 0.5f + radius * (float) Math.cos(angle), 1.01f,
                                0.5f + radius * (float) Math.sin(angle)).setColor(0x50333333);
                    }
                }
            }
        }
    }

    private static void surface(VertexConsumer buffer, PoseStack.Pose pose, int x, int z, int n,
                                float time, int light, int overlay) {
        float u = 5f * x / n, v = 5f * z / n;
        float wave = n == 5 ? 0 : 0.002f / n * Math.min(x, n - x) * Math.min(z, n - z)
                * (float) Math.sin(8 * x + z * 0.5f + time);
        buffer.addVertex(pose.pose(), u - 2, 1.01f + wave, v - 2).setColor(-1).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
    }

    @Override public AABB getRenderBoundingBox(TileMicrowaveReciever tile) {
        return new AABB(tile.getBlockPos()).inflate(2).expandTowards(0, 200, 0);
    }
}
