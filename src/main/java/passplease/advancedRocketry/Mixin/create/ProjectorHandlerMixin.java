package passplease.advancedRocketry.Mixin.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.schematics.client.SchematicRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.compat.create.CreateProjection;
import passplease.advancedRocketry.compat.create.ProjectorRenderer;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.client.SchematicHandler", remap=false)
abstract class ProjectorHandlerMixin {
    @ModifyExpressionValue(method="findBlueprintInHand", at=@At(value="INVOKE",
            target="Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean ar$held(boolean schematic, @Local ItemStack stack) {
        return schematic || CreateProjection.ready(stack);
    }

    @Shadow private ItemStack activeSchematicItem;
    @Shadow @Final private SchematicRenderer[] renderers;

    // Create applies the live translation/rotation itself and chooses one of three mirrored previews.
    @Inject(method="setupRenderer", at=@At("HEAD"), cancellable=true)
    private void ar$preview(CallbackInfo ci) {
        if (!CreateProjection.ready(activeSchematicItem)) return;
        var level = Minecraft.getInstance().level;
        renderers[0] = new ProjectorRenderer(level, activeSchematicItem, Mirror.NONE);
        renderers[1] = new ProjectorRenderer(level, activeSchematicItem, Mirror.FRONT_BACK);
        renderers[2] = new ProjectorRenderer(level, activeSchematicItem, Mirror.LEFT_RIGHT);
        ci.cancel();
    }
}
