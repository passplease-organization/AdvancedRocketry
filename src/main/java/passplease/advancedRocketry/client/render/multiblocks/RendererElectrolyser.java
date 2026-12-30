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
import passplease.advancedRocketry.tile.multiblock.machine.TileElectrolyser;

public final class RendererElectrolyser implements BlockEntityRenderer<TileElectrolyser> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/electrolyser.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/electrolyser.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull");

    public RendererElectrolyser(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileElectrolyser tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        poses.translate(1.5, 0, -0.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        if (tile.isRenderingRunning() && tile.getLevel() != null) {
            float time = (tile.getLevel().getGameTime() & 65535) + partialTick;
            var arc = buffers.getBuffer(RenderType.lightning());
            float y = 1.4f, z = 1;
            for (int i = 0; i < 4; i++) {
                float x = -1.8f + i * 0.15f;
                float nextY = i == 3 ? 1.4f : 1.4f + 0.1f * (float) Math.sin(time * 2 + i * Math.PI);
                float nextZ = i == 3 ? 1 : 1 + 0.1f * (float) Math.sin(time * 3 + i * Math.PI);
                ribbon(poses, arc, x, y, z, nextY, nextZ, 0.01f, 0);
                ribbon(poses, arc, x, y, z, nextY, nextZ, 0, 0.01f);
                y = nextY;
                z = nextZ;
            }
        }
        poses.popPose();
    }

    private static void ribbon(PoseStack poses, VertexConsumer arc, float x, float y, float z,
                               float nextY, float nextZ, float dy, float dz) {
        var pose = poses.last().pose();
        arc.addVertex(pose, x, y - dy, z - dz).setColor(164, 164, 255, 155);
        arc.addVertex(pose, x, y + dy, z + dz).setColor(164, 164, 255, 155);
        arc.addVertex(pose, x + 0.15f, nextY + dy, nextZ + dz).setColor(164, 164, 255, 155);
        arc.addVertex(pose, x + 0.15f, nextY - dy, nextZ - dz).setColor(164, 164, 255, 155);
    }

    @Override
    public AABB getRenderBoundingBox(TileElectrolyser tile) {
        return new AABB(tile.getBlockPos()).inflate(1);
    }
}
