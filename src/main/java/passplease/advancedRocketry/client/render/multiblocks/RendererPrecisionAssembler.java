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
import passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler;

public final class RendererPrecisionAssembler implements BlockEntityRenderer<TilePrecisionAssembler> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/precisionassembler.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/precisionassembler.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull", "Tray", "ProcessA", "ProcessB", "ProcessC");

    public RendererPrecisionAssembler(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TilePrecisionAssembler tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - facing.toYRot()));
        poses.translate(-0.5, 0, -0.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        float progress = tile.getRenderProgress(partialTick);
        float tray = progress * 3;
        poses.pushPose();
        poses.translate(0, 0, tray);
        model.draw("Tray", poses, mesh, light, overlay);
        poses.popPose();

        float phase = tray * 6;
        poses.pushPose();
        poses.translate(0, -0.25f * pulse(phase, 3), 0);
        model.draw("ProcessA", poses, mesh, light, overlay);
        poses.popPose();
        poses.pushPose();
        poses.translate(0, -0.25f * pulse(phase, 9), 0);
        model.draw("ProcessB", poses, mesh, light, overlay);
        poses.popPose();
        poses.pushPose();
        poses.translate(1.55, 1.47, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(90 * pulse(phase, 14)));
        poses.translate(-1.55, -1.47, 0);
        model.draw("ProcessC", poses, mesh, light, overlay);
        poses.popPose();
        if (!tile.displayStack().isEmpty()) {
            poses.translate(1, 1.2, tray + 0.75);
            poses.mulPose(Axis.XP.rotationDegrees(90));
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(tile.displayStack(),
                    net.minecraft.world.item.ItemDisplayContext.FIXED, light, overlay, poses, buffers, tile.getLevel(), 0);
        }
        poses.popPose();
    }

    private static float pulse(float phase, float peak) {
        return Math.max(0, 1 - Math.abs(phase - peak));
    }

    @Override
    public AABB getRenderBoundingBox(TilePrecisionAssembler tile) {
        return new AABB(tile.getBlockPos()).inflate(4);
    }
}
