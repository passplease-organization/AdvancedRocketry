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
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionLaserEtcher;

public final class RendererPrecisionLaserEtcher implements BlockEntityRenderer<TilePrecisionLaserEtcher> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/precisionlaseretcher.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/precisionlaseretcher.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull", "Mount", "Laser");

    public RendererPrecisionLaserEtcher(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TilePrecisionLaserEtcher tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(270 - facing.toYRot()));
        poses.translate(0.5, 0, 1.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        float progress = tile.getRenderProgress(partialTick);
        float phase = (progress * 16) % 1;
        // Fourteen scan passes followed by the carriage return.
        float z = progress < 0.875f ? progress - phase / 16 + Math.max(0, phase - 0.875f) / 2
                : (1 - progress) / 0.15f;
        poses.translate(0, 0, z);
        model.draw("Mount", poses, mesh, light, overlay);
        if (progress < 0.875f) poses.translate(phase < 0.875f ? -phase : -(1 - phase) / 0.15f, 0, 0);
        model.draw("Laser", poses, mesh, light, overlay);
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TilePrecisionLaserEtcher tile) {
        return new AABB(tile.getBlockPos()).inflate(2);
    }
}
