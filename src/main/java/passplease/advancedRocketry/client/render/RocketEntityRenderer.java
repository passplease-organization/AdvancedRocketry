package passplease.advancedRocketry.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.model.data.ModelData;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.entity.RocketEntity.Part;

/** The renderer is rebuilt on resource reload. Cache only immutable geometry, never cargo or a fake level. */
public final class RocketEntityRenderer extends EntityRenderer<RocketEntity> {
    private record Batch(BlockPos pos, RenderType layer, List<BakedQuad> quads, int tint) {}
    private record Mesh(List<Batch> batches, List<Part> animated) {}
    private final Map<RocketEntity, Mesh> meshes = new WeakHashMap<>();
    private final BlockRenderDispatcher blocks;

    public RocketEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
    }

    private Mesh bake(RocketEntity rocket) {
        var opaque = new HashSet<BlockPos>();
        for (var part : rocket.parts())
            if (part.state().isSolidRender(EmptyBlockGetter.INSTANCE, part.pos())) opaque.add(part.pos());
        var batches = new ArrayList<Batch>();
        var animated = new ArrayList<Part>();
        var random = RandomSource.create(42);
        for (var part : rocket.parts()) {
            var state = part.state();
            if (rocket.collectorDirection() != null && state.getBlock() instanceof passplease.advancedRocketry.api.IRocketEngine) {
                animated.add(part);
                continue;
            }
            if (state.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED) animated.add(part);
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            var model = blocks.getBlockModel(state);
            int color = Minecraft.getInstance().getBlockColors().getColor(state, null, null, 0);
            for (var layer : model.getRenderTypes(state, random, ModelData.EMPTY)) {
                var quads = new ArrayList<BakedQuad>();
                for (var face : Direction.values()) {
                    if (opaque.contains(part.pos().relative(face))) continue;
                    random.setSeed(42);
                    quads.addAll(model.getQuads(state, face, random, ModelData.EMPTY, layer));
                }
                random.setSeed(42);
                quads.addAll(model.getQuads(state, null, random, ModelData.EMPTY, layer));
                if (!quads.isEmpty()) batches.add(new Batch(part.pos(), RenderTypeHelper.getEntityRenderType(layer, false), quads, color));
            }
        }
        return new Mesh(batches, animated);
    }

    @Override public void render(RocketEntity rocket, float yaw, float partialTick, PoseStack poses,
                                 MultiBufferSource buffers, int light) {
        if (rocket.parts().isEmpty()) return;
        var mesh = meshes.computeIfAbsent(rocket, this::bake);
        poses.pushPose();
        poses.translate(-rocket.size().getX() * 0.5, 0, -rocket.size().getZ() * 0.5);
        for (var batch : mesh.batches()) {
            poses.pushPose();
            poses.translate(batch.pos().getX(), batch.pos().getY(), batch.pos().getZ());
            var buffer = buffers.getBuffer(batch.layer());
            for (var quad : batch.quads()) {
                int tint = quad.isTinted() ? batch.tint() : 0xffffff;
                buffer.putBulkData(poses.last(), quad, (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f,
                        (tint & 255) / 255f, 1f, light, OverlayTexture.NO_OVERLAY);
            }
            poses.popPose();
        }
        for (var part : mesh.animated()) {
            poses.pushPose();
            poses.translate(part.pos().getX(), part.pos().getY(), part.pos().getZ());
            if (rocket.collectorDirection() != null && part.state().getBlock() instanceof passplease.advancedRocketry.api.IRocketEngine engine)
                engine.renderEngine(part.state(), rocket.collectorDirection(), net.minecraft.world.level.block.Mirror.NONE,
                        poses, buffers, light, OverlayTexture.NO_OVERLAY);
            else blocks.renderSingleBlock(part.state(), poses, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            poses.popPose();
        }
        poses.popPose();
        super.render(rocket, yaw, partialTick, poses, buffers, light);
    }

    @Override public ResourceLocation getTextureLocation(RocketEntity rocket) { return TextureAtlas.LOCATION_BLOCKS; }
}
