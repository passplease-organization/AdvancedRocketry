package passplease.advancedRocketry.Mixin.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.SchematicannonInventory;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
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

    // A reusable projector stays in its input slot on success, failed load and empty template.
    @WrapOperation(method={"initializePrinter","finishedPrinting"}, at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/cannon/SchematicannonInventory;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"))
    private void ar$retain(SchematicannonInventory inventory, int slot, ItemStack stack, Operation<Void> call) {
        if (!ItemProjector.is(inventory.getStackInSlot(0))) call.call(inventory,slot,stack);
    }
}
