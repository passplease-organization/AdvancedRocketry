package passplease.advancedRocketry.Mixin.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.SchematicannonInventory;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import passplease.advancedRocketry.compat.create.CreateProjection;
import passplease.advancedRocketry.item.ItemProjector;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity", remap=false)
abstract class ProjectorCannonMixin {
    @Shadow protected abstract boolean grabItemsFromAttachedInventories(ItemRequirement.StackRequirement item, boolean simulate);
    @Unique private BlockState ar$replacement;

    @WrapOperation(method="tickPrinter", at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/SchematicPrinter;getCurrentRequirement()Lcom/simibubi/create/content/schematics/requirement/ItemRequirement;"))
    private ItemRequirement ar$select(SchematicPrinter printer, Operation<ItemRequirement> call) {
        ar$replacement = null;
        var original = call.call(printer);
        var part = CreateProjection.current(printer);
        if (part == null || part.choices().size() < 2) return original;
        // Probe every tier before committing. Create performs the actual extraction once.
        for (var alternative : part.printable()) {
            boolean primary = part.state().is(alternative);
            var state = alternative.withPropertiesOf(part.state());
            var requirement = primary ? original : CreateProjection.requirement(state);
            if (requirement.isInvalid() || requirement.isEmpty() || !ar$available(requirement)) continue;
            if (!primary) ar$replacement = state;
            return requirement;
        }
        return original;
    }

    @Unique private boolean ar$available(ItemRequirement requirement) {
        for (var stack : requirement.getRequiredItems())
            if (!grabItemsFromAttachedInventories(stack,true)) return false;
        return true;
    }

    @WrapOperation(method="tickPrinter", at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/SchematicPrinter;handleCurrentTarget(Lcom/simibubi/create/content/schematics/SchematicPrinter$BlockTargetHandler;Lcom/simibubi/create/content/schematics/SchematicPrinter$EntityTargetHandler;)V"))
    private void ar$launch(SchematicPrinter printer, SchematicPrinter.BlockTargetHandler blocks,
                           SchematicPrinter.EntityTargetHandler entities, Operation<Void> call) {
        var selected = ar$replacement;
        ar$replacement = null;
        call.call(printer,selected == null ? blocks : CreateProjection.substitute(blocks,selected),entities);
    }

    @Shadow public SchematicannonInventory inventory;
    @Shadow private boolean blockSkipped;
    @Shadow public SchematicPrinter printer;

    // Create stacks blank schematics in slot 1. A reusable projector needs the entire slot.
    @Inject(method={"tickPrinter", "tickPaperPrinter", "finishedPrinting"}, at=@At("HEAD"), cancellable=true)
    private void ar$waitForOutput(CallbackInfo ci) {
        var input = inventory.getStackInSlot(0);
        var output = inventory.getStackInSlot(1);
        if (!input.isEmpty() && !output.isEmpty() && (ItemProjector.is(input) || ItemProjector.is(output))) {
            blockSkipped = false; // End Create's fast-forward loop for this tick.
            ci.cancel();
        }
    }

    // Keep the consumed stack local to this invocation, including Create's failed-load paths.
    // Never turn a previously returned projector into a stack of blank schematics on a second finish.
    @WrapOperation(method={"initializePrinter","finishedPrinting"}, at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/cannon/SchematicannonInventory;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"))
    private void ar$retain(SchematicannonInventory inventory, int slot, ItemStack stack, Operation<Void> call,
                           @Share("projector") LocalRef<ItemStack> consumed) {
        if (slot == 0) {
            var input = inventory.getStackInSlot(0);
            if (ItemProjector.is(input)) consumed.set(input);
        } else if (slot == 1) {
            if (ItemProjector.is(inventory.getStackInSlot(1))) return;
            if (consumed.get() != null) {
                stack = consumed.get();
            } else if (CreateProjection.plan(printer) != null) {
                // The projector was removed while the printer still had its plan.
                return;
            }
        }
        call.call(inventory, slot, stack);
    }
}
