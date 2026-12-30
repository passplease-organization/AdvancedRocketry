package passplease.advancedRocketry.client.render.multiblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import passplease.advancedRocketry.block.BlockLathePart;
import passplease.advancedRocketry.tile.multiblock.machine.TileCuttingMachine;

public final class RendererCuttingMachine implements BlockEntityRenderer<TileCuttingMachine> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/cuttingmachine.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/cuttingmachine.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull", "Saw");

    public RendererCuttingMachine(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileCuttingMachine tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - facing.toYRot()));
        poses.translate(-0.5, 0, -1.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        float progress = tile.getRenderProgress(partialTick);
        poses.pushPose();
        poses.translate(1, 1, 1.5);
        poses.mulPose(Axis.XP.rotationDegrees(-6 * progress * tile.renderDuration()));
        poses.translate(-1, -1, -1.5);
        model.draw("Saw", poses, mesh, light, overlay);
        poses.popPose();
        if (tile.hasVisibleWork()) {
            poses.translate(1, 1.05, 2.55 - 2.2 * progress);
            poses.mulPose(Axis.XP.rotationDegrees(90));
            Minecraft.getInstance().getItemRenderer().renderStatic(tile.displayStack(progress),
                    net.minecraft.world.item.ItemDisplayContext.FIXED, light, overlay, poses, buffers, tile.getLevel(), 0);
        }
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TileCuttingMachine tile) {
        return new AABB(tile.getBlockPos()).inflate(1);
    }
}
