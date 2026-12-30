package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.block.BlockLathePart;
import passplease.advancedRocketry.tile.multiblock.machine.TileLathe;

public final class RendererLathe implements BlockEntityRenderer<TileLathe> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/lathe.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/lathe.png");
    private static final ResourceLocation IRON = ResourceLocation.withDefaultNamespace("textures/block/iron_block.png");

    private final MachineMesh model = new MachineMesh(MODEL, "Hull", "Tool", "Shaft", "Rod");

    public RendererLathe(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileLathe tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;

        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(270 - facing.toYRot()));
        poses.translate(-0.5, -1, -2.5);

        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);

        float progress = tile.getRenderProgress(partialTick);
        float travel = tile.hasVisibleWork()
                ? progress < 0.95f ? progress / 0.85f : (1f - progress) / 0.05f
                : 0;
        poses.pushPose();
        poses.translate(0, 0, -travel);
        model.draw("Tool", poses, mesh, light, overlay);
        poses.popPose();

        poses.pushPose();
        poses.translate(0.375, 0.9375, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(progress * 1500));
        model.draw("Shaft", poses, mesh, light, overlay);
        poses.popPose();

        if (tile.hasVisibleWork()) {
            poses.pushPose();
            poses.translate(0.375, 1.1875, 0);
            poses.mulPose(Axis.ZP.rotationDegrees(progress * 1500));
            model.draw("Rod", poses, buffers.getBuffer(RenderType.entitySolid(IRON)), light, overlay);
            poses.popPose();
        }
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TileLathe tile) {
        var pos = tile.getBlockPos();
        var end = pos.relative(tile.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise(), 3);
        return new AABB(pos).minmax(new AABB(end.below()));
    }

}
