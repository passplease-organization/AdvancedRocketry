package passplease.advancedRocketry.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import passplease.advancedRocketry.GUI.ProjectorMenu;
import passplease.advancedRocketry.multiblock.Projection;
import passplease.advancedRocketry.compat.create.CreateProjection;

public final class ItemProjector extends Item {
    public ItemProjector(Properties properties) { super(properties.stacksTo(1)); }

    public static boolean create() { return ModList.get().isLoaded("create"); }
    public static boolean is(ItemStack stack) { return stack.is(ItemRegister.PROJECTOR.get()); }
    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("ar_projector");
    }
    // Component codecs can compact integer lists into int arrays. Vanilla templates expect lists.
    public static CompoundTag previewData(ItemStack stack) {
        var tag = data(stack);
        normalizeVector(tag, "size");
        var blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) normalizeVector(blocks.getCompound(i), "pos");
        return tag;
    }

    private static void normalizeVector(CompoundTag tag, String key) {
        if (tag.get(key) instanceof IntArrayTag array && array.size() == 3) {
            var list = new ListTag();
            for (int value : array.getAsIntArray()) list.add(IntTag.valueOf(value));
            tag.put(key, list);
        }
    }

    public static ResourceLocation machine(ItemStack stack) {
        String id = data(stack).getString("machine");
        return id.isEmpty() ? null : ResourceLocation.tryParse(id);
    }

    public static void select(ServerPlayer player, ItemStack stack, Projection plan) {
        CompoundTag tag = plan.preview();
        tag.putString("machine", plan.id().toString());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, nbt -> nbt.put("ar_projector", tag));
        if (create()) CreateProjection.configure(stack, player, plan);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() && machine(stack) != null)
            return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) {
            var ids = Projection.machines();
            server.openMenu(new SimpleMenuProvider((id, inv, user) -> new ProjectorMenu(id, inv, ids),
                    stack.getHoverName()), buf -> buf.writeCollection(ids, (b, key) -> b.writeResourceLocation(key)));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND || machine(stack) == null)
            return InteractionResult.PASS;
        if (create()) return CreateProjection.useOn(context);
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        var anchor = context.getClickedPos().relative(context.getClickedFace());
        if (!context.getLevel().isClientSide) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, nbt -> {
                var tag = nbt.getCompound("ar_projector");
                var dimension = context.getLevel().dimension().location().toString();
                if (tag.contains("anchor") && tag.getLong("anchor") == anchor.asLong()
                        && dimension.equals(tag.getString("level"))) tag.remove("anchor");
                else {
                    tag.putLong("anchor", anchor.asLong());
                    tag.putString("level", dimension);
                    tag.putInt("turn", player.getDirection().getOpposite().get2DDataValue());
                }
            });
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var id = machine(stack);
        if (id != null) lines.add(Component.translatable(id.toLanguageKey("block")));
        lines.add(Component.translatable("gui.advancedrocketry.projector.hint"));
    }
}
