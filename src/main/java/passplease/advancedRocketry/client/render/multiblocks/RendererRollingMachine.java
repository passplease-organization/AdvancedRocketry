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
import passplease.advancedRocketry.tile.multiblock.machine.TileRollingMachine;

public final class RendererRollingMachine implements BlockEntityRenderer<TileRollingMachine> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/rollingmachine.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/rollingmachine.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull", "roller_1", "roller_2", "roller_3");

    public RendererRollingMachine(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileRollingMachine tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - facing.toYRot()));
        poses.translate(-0.5, 0, -1.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        float angle = tile.getRenderProgress(partialTick) * 720;
        roller("roller_1", 1.375, 0.6875, -angle, poses, mesh, light, overlay);
        roller("roller_2", 1.9375, 0.6875, -angle, poses, mesh, light, overlay);
        roller("roller_3", 1.65625, 1.125, angle, poses, mesh, light, overlay);
        poses.popPose();
    }

    private void roller(String name, double x, double y, float angle, PoseStack poses, VertexConsumer mesh,
                        int light, int overlay) {
        poses.pushPose();
        poses.translate(x, y, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(angle));
        model.draw(name, poses, mesh, light, overlay);
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TileRollingMachine tile) {
        Direction front = tile.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        var pos = tile.getBlockPos();
        return new AABB(pos.relative(front.getClockWise())).minmax(
                new AABB(pos.relative(front.getCounterClockWise(), 3).relative(front.getOpposite(), 2).above()));
    }
}
