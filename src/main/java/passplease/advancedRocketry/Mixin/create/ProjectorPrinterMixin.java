package passplease.advancedRocketry.Mixin.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.MaterialChecklist;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import passplease.advancedRocketry.compat.create.CreateProjection;
import passplease.advancedRocketry.item.ItemProjector;
import passplease.advancedRocketry.multiblock.PartMatcher;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.SchematicPrinter", remap=false)
abstract class ProjectorPrinterMixin {
    @Inject(method={"loadSchematic","resetSchematic"}, at=@At("HEAD"))
    private void ar$reset(CallbackInfo ci) {
        CreateProjection.clear((SchematicPrinter)(Object)this);
    }

    @WrapOperation(method="loadSchematic", at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/SchematicItem;loadSchematic(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;"))
    private StructureTemplate ar$load(Level level, ItemStack stack, Operation<StructureTemplate> original,
                                      @Local(argsOnly=true) boolean process) {
        return ItemProjector.is(stack) ? CreateProjection.template(level,stack,(SchematicPrinter)(Object)this,process)
                : original.call(level,stack);
    }

    @Inject(method="shouldPlaceBlock", at=@At("HEAD"), cancellable=true)
    private void ar$skip(Level level, SchematicPrinter.PlacementPredicate predicate, BlockPos pos,
                         CallbackInfoReturnable<Boolean> result) {
        var plan = CreateProjection.plan((SchematicPrinter)(Object)this);
        if (plan == null) return;
        var part = plan.get(pos);
        if (part == null || level instanceof ServerLevel server && server.hasChunkAt(pos)
                && PartMatcher.placed(server,pos,part)) result.setReturnValue(false);
    }

    // The checklist is informational. Count every alternative, without changing the printer's block count.
    @WrapOperation(method="markAllBlockRequirements", at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/cannon/MaterialChecklist;require(Lcom/simibubi/create/content/schematics/requirement/ItemRequirement;)V"))
    private void ar$list(MaterialChecklist list, ItemRequirement original, Operation<Void> call,
                         @Local(ordinal=1) BlockPos worldPos) {
        call.call(list,original);
        var plan = CreateProjection.plan((SchematicPrinter)(Object)this);
        var part = plan == null ? null : plan.get(worldPos);
        if (part == null) return;
        for (var block : part.choices()) {
            if (part.state().is(block)) continue;
            var extra = CreateProjection.requirement(block.withPropertiesOf(part.state()));
            if (!extra.isInvalid() && !extra.isEmpty()) call.call(list,extra);
        }
    }
}
