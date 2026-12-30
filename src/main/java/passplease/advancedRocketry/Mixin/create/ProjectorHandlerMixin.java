package passplease.advancedRocketry.Mixin.create;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import passplease.advancedRocketry.compat.create.CreateProjection;
import passplease.advancedRocketry.item.ItemProjector;

@Pseudo
@Mixin(targets="com.simibubi.create.content.schematics.client.SchematicHandler", remap=false)
abstract class ProjectorHandlerMixin {
    @ModifyExpressionValue(method="findBlueprintInHand", at=@At(value="INVOKE",
            target="Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean ar$held(boolean schematic, @Local ItemStack stack) {
        return schematic || CreateProjection.ready(stack);
    }

    @WrapOperation(method="setupRenderer", at=@At(value="INVOKE",
            target="Lcom/simibubi/create/content/schematics/SchematicItem;loadSchematic(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;"))
    private StructureTemplate ar$preview(Level level, ItemStack stack, Operation<StructureTemplate> original) {
        return ItemProjector.is(stack) ? CreateProjection.template(level,stack,null,true) : original.call(level,stack);
    }
}
