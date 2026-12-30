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
import passplease.advancedRocketry.tile.multiblock.energy.TileBlackHoleGenerator;

public final class RenderBlackHoleGenerator implements BlockEntityRenderer<TileBlackHoleGenerator> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/blackholegenerator.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/blackholegenerator.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Cube_Cube.012");

    public RenderBlackHoleGenerator(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileBlackHoleGenerator tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!tile.hasModel()) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Cube_Cube.012", poses, mesh, light, overlay);
        if (tile.isProducingPower() && tile.getLevel() != null) {
            float dy = (float) Math.sin((tile.getLevel().getGameTime() + partialTick) / 2.56) * 0.3f;
            for (int sign : new int[]{-1, 1}) {
                float y = 1 + sign * dy;
                net.minecraft.client.renderer.LevelRenderer.addChainedFilledBoxVertices(poses,
                        buffers.getBuffer(RenderType.debugFilledBox()), -0.45, y - 0.05, 0.55,
                        0.45, y + 0.05, 1.45, 1, 1, 0.5f, 0.5f);
            }
        }
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TileBlackHoleGenerator tile) {
        return new AABB(tile.getBlockPos()).inflate(5);
    }
}
