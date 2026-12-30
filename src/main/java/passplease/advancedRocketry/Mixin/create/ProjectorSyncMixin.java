package passplease.advancedRocketry.Mixin.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import passplease.advancedRocketry.compat.create.CreateProjection;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.packet.SchematicSyncPacket", remap=false)
abstract class ProjectorSyncMixin {
    @ModifyExpressionValue(method="handle", at=@At(value="INVOKE",
            target="Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean ar$accept(boolean schematic, @Local ItemStack stack) {
        return schematic || CreateProjection.ready(stack);
    }
}
