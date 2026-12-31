package passplease.advancedRocketry.compat.create;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import passplease.advancedRocketry.item.ItemProjector;
import passplease.advancedRocketry.multiblock.Projection;

/** Only loaded alongside Create. No schematic files or client-supplied block data on the server. */
public final class CreateProjection {
    private static final Map<SchematicPrinter,Map<BlockPos,Projection.Part>> PLANS =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static void configure(ItemStack stack, ServerPlayer player, Projection plan) {
        stack.set(AllDataComponents.SCHEMATIC_OWNER, player.getGameProfile().getName());
        stack.set(AllDataComponents.SCHEMATIC_FILE, "ar_" + plan.id().getPath().replace('/', '_') + "_" + UUID.randomUUID() + ".nbt");
        stack.set(AllDataComponents.SCHEMATIC_DEPLOYED, false);
        stack.set(AllDataComponents.SCHEMATIC_ANCHOR, BlockPos.ZERO);
        stack.set(AllDataComponents.SCHEMATIC_ROTATION, Rotation.NONE);
        stack.set(AllDataComponents.SCHEMATIC_MIRROR, Mirror.NONE);
        stack.set(AllDataComponents.SCHEMATIC_BOUNDS, plan.size());
        stack.remove(AllDataComponents.SCHEMATIC_HASH);
    }

    public static boolean ready(ItemStack stack) {
        return ItemProjector.is(stack) && stack.has(AllDataComponents.SCHEMATIC_FILE)
                && stack.has(AllDataComponents.SCHEMATIC_BOUNDS) && ItemProjector.machine(stack) != null;
    }

    public static InteractionResult useOn(UseOnContext context) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:schematic")).useOn(context);
    }

    /** Read only the selected projection, without placing it or constructing live machine entities. */
    public static Map<BlockPos, BlockState> previewBlocks(Level level, ItemStack stack, Mirror mirror) {
        var tag = ItemProjector.previewData(stack);
        var registry = level.registryAccess().lookupOrThrow(Registries.BLOCK);
        var palette = tag.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND);
        var states = new ArrayList<BlockState>();
        for (int i = 0; i < palette.size(); i++)
            states.add(net.minecraft.nbt.NbtUtils.readBlockState(registry, palette.getCompound(i)).mirror(mirror));
        var size = tag.getList("size", net.minecraft.nbt.Tag.TAG_INT);
        var blocks = tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        var result = new LinkedHashMap<BlockPos, BlockState>();
        for (int i = 0; i < blocks.size(); i++) {
            var entry = blocks.getCompound(i);
            int index = entry.getInt("state");
            if (index < 0 || index >= states.size() || states.get(index).isAir()) continue;
            var pos = entry.getList("pos", net.minecraft.nbt.Tag.TAG_INT);
            int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2);
            if (mirror == Mirror.FRONT_BACK) x = size.getInt(0) - 1 - x;
            if (mirror == Mirror.LEFT_RIGHT) z = size.getInt(2) - 1 - z;
            result.put(new BlockPos(x, y, z), states.get(index));
        }
        return result;
    }

    public static StructureTemplate template(Level level, ItemStack stack, SchematicPrinter printer, boolean process) {
        var template = new StructureTemplate();
        var registry = level.registryAccess().lookupOrThrow(Registries.BLOCK);
        if (level.isClientSide) {
            template.load(registry, ItemProjector.previewData(stack));
            return template;
        }
        var settings = SchematicItem.getSettings(stack, process);
        var anchor = stack.getOrDefault(AllDataComponents.SCHEMATIC_ANCHOR, BlockPos.ZERO);
        java.util.function.UnaryOperator<BlockPos> toWorld = pos ->
                anchor.offset(StructureTemplate.calculateRelativePosition(settings, pos));
        if (!(level instanceof ServerLevel server)) return template;
        var plan = Projection.build(ItemProjector.machine(stack), server, toWorld);
        if (plan == null) return template;
        template.load(registry, plan.preview());
        var positions = new HashMap<BlockPos,Projection.Part>();
        plan.parts().forEach((pos, part) -> positions.put(
                toWorld.apply(pos.subtract(plan.min())),part));
        PLANS.put(printer,positions);
        return template;
    }

    public static void clear(SchematicPrinter printer) { PLANS.remove(printer); }
    public static Map<BlockPos,Projection.Part> plan(SchematicPrinter printer) { return PLANS.get(printer); }

    public static Projection.Part current(SchematicPrinter printer) {
        var parts = plan(printer);
        return parts == null || printer.getPrintStage() == SchematicPrinter.PrintStage.ENTITIES
                ? null : parts.get(printer.getCurrentTarget());
    }

    public static ItemRequirement requirement(BlockState state) {
        return ItemRequirement.of(state, null);
    }

    public static SchematicPrinter.BlockTargetHandler substitute(SchematicPrinter.BlockTargetHandler handler, BlockState selected) {
        return (pos, original, entity) -> handler.handle(pos, selected.getBlock().withPropertiesOf(original), null);
    }
}
