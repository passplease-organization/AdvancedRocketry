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
import passplease.advancedRocketry.tile.multiblock.machine.TileCrystallizer;

public final class RendererCrystallizer implements BlockEntityRenderer<TileCrystallizer> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/crystalliser.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/crystalliser.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull", "Liquid");

    public RendererCrystallizer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileCrystallizer tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(90 - facing.toYRot()));
        poses.translate(-0.5, 0, -1.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        if (tile.hasVisibleWork() && !tile.displayStack().isEmpty()) {
            float progress = tile.getRenderProgress(partialTick);
            var client = Minecraft.getInstance();
            int tint = client.getItemColors().getColor(tile.displayStack(), 0);
            poses.pushPose();
            poses.translate(0, 1.1, 0);
            poses.scale(1, progress < 0.05f ? 20 * progress : Math.max(0.001f, 1.1f - 1.111f * progress), 1);
            poses.translate(0, -1.1, 0);
            model.draw("Liquid", poses, buffers.getBuffer(RenderType.entityTranslucent(
                    ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png"))),
                    light, overlay, 0xe4000000 | (tint >> 1 & 0x7f7f7f));
            poses.popPose();
            if (progress > 0 && tile.getLevel() != null) {
                float angle = tile.getLevel().getGameTime() % 360 + partialTick;
                for (int i = 0; i < 3; i++) {
                    poses.pushPose();
                    poses.translate(1, 1.2, 0.7 + 0.8 * i);
                    poses.mulPose(Axis.YP.rotationDegrees(angle));
                    poses.scale(progress, progress, progress);
                    client.getItemRenderer().renderStatic(tile.displayStack(),
                            net.minecraft.world.item.ItemDisplayContext.FIXED, light, overlay, poses, buffers, tile.getLevel(), 0);
                    poses.popPose();
                }
            }
        }
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TileCrystallizer tile) {
        return new AABB(tile.getBlockPos()).inflate(1);
    }
}
