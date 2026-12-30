package passplease.advancedRocketry.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.GUI.ChartScreen;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.network.ChartAction;
import passplease.advancedRocketry.tile.station.TileHolographicPlanetSelector;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class HologramRenderer implements BlockEntityRenderer<TileHolographicPlanetSelector> {
    public HologramRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(TileHolographicPlanetSelector tile) {
        return new AABB(tile.getBlockPos()).inflate(tile.radius() + 1, 2, tile.radius() + 1);
    }
    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int color) {
        out.addVertex(pose.pose(), x, y, 0).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }

    @Override public void render(TileHolographicPlanetSelector tile, float partial, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay) {
        var client = Minecraft.getInstance();
        var font = client.font;
        for (var node : tile.nodes()) {
            var at = tile.local(node);
            boolean selected = tile.selected(node.body());
            float r = (float)tile.iconRadius(node);
            poses.pushPose();
            poses.translate(at.x, at.y, at.z);
            poses.mulPose(client.gameRenderer.getMainCamera().rotation());
            var out = buffers.getBuffer(RenderType.entityTranslucent(ChartScreen.icon(node.body())));
            int color = selected ? 0xffffffff : 0xd090eaff;
            vertex(out, poses.last(), -r, r, 0, 0, color);
            vertex(out, poses.last(), -r, -r, 0, 1, color);
            vertex(out, poses.last(), r, -r, 1, 1, color);
            vertex(out, poses.last(), r, r, 1, 0, color);
            if (selected) {
                poses.translate(0, r + .15, 0);
                poses.scale(-.015f, -.015f, .015f);
                var name = node.body().getName();
                font.drawInBatch(name, -font.width(name)/2f, 0, 0xffa4faff, false, poses.last().pose(), buffers,
                        Font.DisplayMode.NORMAL, 0x80051428, LightTexture.FULL_BRIGHT);
            }
            poses.popPose();
        }
    }

    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || mc.level == null || mc.player == null
                || mc.player.isShiftKeyDown() || mc.player.isSpectator() || mc.screen != null) return;
        var pos = mc.player.chunkPosition();
        ChartAction action = null;
        double distance = Double.POSITIVE_INFINITY;
        for (int x = pos.x - 2; x <= pos.x + 2; x++) for (int z = pos.z - 2; z <= pos.z + 2; z++) {
            var chunk = mc.level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (var tile : chunk.getBlockEntities().values()) {
                if (!(tile instanceof TileHolographicPlanetSelector holo) || !mc.player.blockPosition().closerThan(tile.getBlockPos(), 19)) continue;
                var hit = holo.hit(mc.player);
                if (hit != null && hit.distance() < distance) {
                    distance = hit.distance();
                    action = new ChartAction(-1, holo.getBlockPos(), hit.id(), 0, 0);
                }
            }
        }
        if (action != null) {
            event.setCanceled(true);
            PacketDistributor.sendToServer(action);
        }
    }
}
