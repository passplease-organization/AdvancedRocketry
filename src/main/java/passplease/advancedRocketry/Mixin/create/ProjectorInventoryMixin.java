package passplease.advancedRocketry.Mixin.create;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import passplease.advancedRocketry.compat.create.CreateProjection;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.cannon.SchematicannonInventory", remap=false)
abstract class ProjectorInventoryMixin {
    @Inject(method="isItemValid", at=@At("HEAD"), cancellable=true)
    private void ar$accept(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (slot == 0 && CreateProjection.ready(stack)) result.setReturnValue(true);
    }
}
