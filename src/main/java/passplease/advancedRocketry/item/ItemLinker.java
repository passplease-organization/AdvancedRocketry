package passplease.advancedRocketry.item;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.network.chat.Component;
import passplease.advancedRocketry.api.ILinkableTile;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.multiblock.RailgunLink;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.cables.TileWirelessTransciever;
import passplease.advancedRocketry.tile.infrastructure.RocketPort;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;

public final class ItemLinker extends Item {
    private static final String KEY = "advancedrocketry:link";
    public ItemLinker(Properties properties) { super(properties.stacksTo(1)); }

    public static Optional<GlobalPos> origin(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(KEY) ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(KEY)).result() : Optional.empty();
    }
    private static void clear(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
    }
    private static void finish(ItemStack stack, ServerPlayer player, boolean ok) {
        if (ok) clear(stack);
        player.displayClientMessage(Facility.text(ok ? "linked" : "failed"), true);
    }
    public static void connect(ItemStack stack, ServerPlayer player, RocketEntity rocket) {
        var world = player.serverLevel();
        boolean ok = origin(stack).filter(p -> p.dimension().equals(world.dimension()) && world.hasChunkAt(p.pos())
                && player.mayBuild() && world.mayInteract(player, p.pos()) && player.canInteractWithEntity(rocket, 1))
                .map(p -> world.getBlockEntity(p.pos()) instanceof RocketPort port && port.bind(rocket)).orElse(false);
        finish(stack, player, ok);
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var world = context.getLevel();
        var pos = context.getClickedPos();
        var target = world.getBlockEntity(pos);
        if (world.isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !player.mayBuild() || !world.mayInteract(player, pos))
            return InteractionResult.FAIL;
        var start = origin(stack).orElse(null);
        if (player.isShiftKeyDown()) {
            if (start == null && target instanceof TileWirelessTransciever radio) radio.unlink();
            if (start == null && target instanceof RocketPort port) port.unlink();
            if (start == null && target instanceof RailgunLink gun) gun.unbind();
            clear(stack);
            player.displayClientMessage(Facility.text("cleared"), true);
        } else if (start == null) {
            if (!(target instanceof TileWirelessTransciever || target instanceof RocketPort || target instanceof RailgunLink || target instanceof TileRocketBuilder
                    || target instanceof ILinkableTile tile && tile.onLinkStart(stack, target, player, world)))
                return InteractionResult.PASS;
            var address = GlobalPos.of(world.dimension(), pos);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY,
                    GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, address).getOrThrow()));
            player.displayClientMessage(Facility.text("origin", pos.toShortString()), true);
        } else {
            var source = start.dimension().equals(world.dimension()) && world.hasChunkAt(start.pos())
                    && world.mayInteract(player, start.pos()) ? world.getBlockEntity(start.pos()) : null;
            boolean ok;
            if (source instanceof TileWirelessTransciever radio)
                ok = target instanceof TileWirelessTransciever other && radio.link(other);
            else if (target instanceof RailgunLink gun) ok = gun.bind(start);
            else if (source instanceof RocketPort port) ok = target != null && port.bind(target);
            else if (target instanceof RocketPort port) ok = source != null && port.bind(source);
            else ok = target instanceof ILinkableTile tile && tile.onLinkComplete(stack, target, player, world);
            finish(stack, player, ok);
        }
        return InteractionResult.CONSUME;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        origin(stack).ifPresent(p -> lines.add(Facility.text("origin", p.dimension().location() + " " + p.pos().toShortString())));
    }
}
