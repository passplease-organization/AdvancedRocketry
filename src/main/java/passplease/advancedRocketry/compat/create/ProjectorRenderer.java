package passplease.advancedRocketry.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.schematics.client.SchematicRenderer;
import java.util.Map;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import passplease.advancedRocketry.client.ProjectorPreview;

/** Projector stacks carry a palette, not a schematic file. Render their local models in Create's pose. */
public final class ProjectorRenderer extends SchematicRenderer {
    public ProjectorRenderer(Level level, ItemStack stack, Mirror mirror) {
        super(new SchematicLevel(level));
        schematic.getBlockMap().putAll(CreateProjection.previewBlocks(level, stack, mirror));
    }

    @Override public void render(PoseStack poses, SuperRenderTypeBuffer buffers) {
        renderBlocks(poses, buffers, schematic.getBlockMap());
    }

    public static void renderBlocks(PoseStack poses, SuperRenderTypeBuffer buffers, Map<BlockPos, BlockState> blocks) {
        var dispatcher = Minecraft.getInstance().getBlockRenderer();
        var ghost = ProjectorPreview.ghostBuffer(buffers);
        blocks.forEach((pos, state) -> {
            poses.pushPose();
            try {
                poses.translate(pos.getX(), pos.getY(), pos.getZ());
                dispatcher.renderSingleBlock(state, poses, ghost, LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            } finally {
                poses.popPose();
            }
        });
    }
}
