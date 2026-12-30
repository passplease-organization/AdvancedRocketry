package passplease.advancedRocketry.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import passplease.advancedRocketry.tile.TileFluidTank;

/** 使用流体自身的静止贴图和染色渲染本格液面；不再操作全局 GL 状态。 */
public class RenderTank implements BlockEntityRenderer<TileFluidTank> {
    public RenderTank(BlockEntityRendererProvider.Context context) { }
    @Override public void render(TileFluidTank tile, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light, int overlay) {
        var tank = tile.getLocalTank();
        var fluid = tank.getFluid();
        if (fluid.isEmpty() || tank.getCapacity() <= 0) return;
        var extension = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(extension.getStillTexture(fluid));
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        float min = 1f / 16 + .01f, max = 15f / 16 - .01f;
        float top = .01f + .98f * Math.clamp(fluid.getAmount() / (float) tank.getCapacity(), 0f, 1f);
        int tint = extension.getTintColor(fluid);
        var pose = poses.last();
        quad(vertices, pose, sprite, light, tint, 0,1,0, new float[][]{{min,top,min},{min,top,max},{max,top,max},{max,top,min}});
        quad(vertices, pose, sprite, light, tint, 0,-1,0, new float[][]{{min,.01f,max},{min,.01f,min},{max,.01f,min},{max,.01f,max}});
        quad(vertices, pose, sprite, light, tint, 0,0,-1, new float[][]{{max,.01f,min},{min,.01f,min},{min,top,min},{max,top,min}});
        quad(vertices, pose, sprite, light, tint, 0,0,1, new float[][]{{min,.01f,max},{max,.01f,max},{max,top,max},{min,top,max}});
        quad(vertices, pose, sprite, light, tint, -1,0,0, new float[][]{{min,.01f,min},{min,.01f,max},{min,top,max},{min,top,min}});
        quad(vertices, pose, sprite, light, tint, 1,0,0, new float[][]{{max,.01f,max},{max,.01f,min},{max,top,min},{max,top,max}});
    }
    private static void quad(VertexConsumer vertices, PoseStack.Pose pose, TextureAtlasSprite sprite, int light,
                             int tint, float nx, float ny, float nz, float[][] points) {
        float[] us = {sprite.getU0(),sprite.getU1(),sprite.getU1(),sprite.getU0()};
        float[] vs = {sprite.getV1(),sprite.getV1(),sprite.getV0(),sprite.getV0()};
        for (int i = 0; i < 4; i++) vertices.addVertex(pose.pose(), points[i][0], points[i][1], points[i][2])
                .setColor(tint).setUv(us[i],vs[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,nx,ny,nz);
    }
}
