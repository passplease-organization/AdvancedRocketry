package passplease.advancedRocketry.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import passplease.advancedRocketry.entity.EntityRegister;

public final class ItemHovercraft extends Item {
    public ItemHovercraft(Properties properties) { super(properties.stacksTo(1)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var eye = player.getEyePosition();
        var ray = player.getLookAngle().scale(5);
        var hit = level.clip(new ClipContext(eye, eye.add(ray), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        for (var entity : level.getEntities(player, player.getBoundingBox().expandTowards(ray).inflate(1), Entity::isPickable))
            if (entity.getBoundingBox().inflate(entity.getPickRadius()).contains(eye)) return InteractionResultHolder.pass(stack);
        if (!level.mayInteract(player, hit.getBlockPos())) return InteractionResultHolder.fail(stack);
        var craft = EntityRegister.HOVERCRAFT.get().create(level);
        if (craft == null) return InteractionResultHolder.fail(stack);
        var pos = hit.getLocation();
        var state = level.getBlockState(hit.getBlockPos());
        boolean water = state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(level, hit.getBlockPos()).isEmpty();
        craft.moveTo(pos.x, pos.y - (water ? .12 : 0), pos.z, player.getYRot(), 0);
        if (!level.noCollision(craft, craft.getBoundingBox().deflate(.1))) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide) {
            if (!level.addFreshEntity(craft)) return InteractionResultHolder.fail(stack);
            stack.consume(1, player);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.advancedrocketry.hovercraft.tooltip"));
    }
}
