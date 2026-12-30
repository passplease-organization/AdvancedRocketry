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
import passplease.advancedRocketry.tile.multiblock.machine.TileChemicalReactor;

public final class RendererChemicalReactor implements BlockEntityRenderer<TileChemicalReactor> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "models/chemicalreactor.obj");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("advancedrocketry", "textures/models/chemicalreactor.png");
    private final MachineMesh model = new MachineMesh(MODEL, "Hull");

    public RendererChemicalReactor(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TileChemicalReactor tile, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        var state = tile.getBlockState();
        if (!state.getValue(BlockLathePart.HIDDEN)) return;
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        poses.translate(1.5, -1, -0.5);
        VertexConsumer mesh = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        model.draw("Hull", poses, mesh, light, overlay);
        poses.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(TileChemicalReactor tile) {
        return new AABB(tile.getBlockPos()).inflate(1);
    }
}
