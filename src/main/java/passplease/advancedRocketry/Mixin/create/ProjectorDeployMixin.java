package passplease.advancedRocketry.Mixin.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.CreateClient;
import java.util.Map;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.compat.create.CreateProjection;
import passplease.advancedRocketry.compat.create.ProjectorRenderer;
import passplease.advancedRocketry.item.ItemProjector;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.client.tools.DeployTool", remap=false)
abstract class ProjectorDeployMixin {
    @Unique private CustomData ar$previewData;
    @Unique private Map<BlockPos, BlockState> ar$previewBlocks;

    // Before deployment Create draws only the outline. Its pose already includes cursor smoothing and rotation.
    @Inject(method="renderTool", at=@At(value="INVOKE",
            target="Lnet/createmod/catnip/outliner/AABBOutline;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/createmod/catnip/render/SuperRenderTypeBuffer;Lnet/minecraft/world/phys/Vec3;F)V"))
    private void ar$renderHeld(PoseStack poses, SuperRenderTypeBuffer buffers, Vec3 camera, CallbackInfo ci) {
        var handler = CreateClient.SCHEMATIC_HANDLER;
        var stack = handler.getActiveSchematicItem();
        if (handler.isDeployed() || stack == null || !ItemProjector.is(stack)) return;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return;
        if (data != ar$previewData) {
            ar$previewBlocks = CreateProjection.previewBlocks(Minecraft.getInstance().level, stack, Mirror.NONE);
            ar$previewData = data;
        }
        ProjectorRenderer.renderBlocks(poses, buffers, ar$previewBlocks);
    }
}
