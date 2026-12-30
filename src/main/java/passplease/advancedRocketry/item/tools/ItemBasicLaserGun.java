package passplease.advancedRocketry.item.tools;

import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class ItemBasicLaserGun extends Item {
    public static final int DURATION = 16;
    private static final int RANGE = 50;

    // 只在服务端维护本次使用的目标，换维度、方块状态变化或移开准星均中断。
    private record Target(ResourceKey<Level> dimension, BlockPos pos, BlockState state) {}
    private final WeakHashMap<ServerPlayer, Target> targets = new WeakHashMap<>();

    public ItemBasicLaserGun(Properties properties) {
        super(properties.stacksTo(1).component(DataComponents.TOOL,
                new Tool(Tiers.DIAMOND.createToolProperties(BlockTags.MINEABLE_WITH_PICKAXE).rules(), 0, 0)));
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) { return 0; }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) { return DURATION; }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    public static BlockHitResult trace(Player player, float partialTick) {
        var hit = player.pick(RANGE, partialTick, false);
        return hit.getType() == HitResult.Type.BLOCK ? (BlockHitResult) hit : null;
    }

    private static Target target(Player player) {
        var hit = trace(player, 1);
        if (hit == null) return null;
        Level level = player.level();
        BlockPos pos = hit.getBlockPos();
        if (!level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)) return null;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0) return null;
        return new Target(level.dimension(), pos.immutable(), state);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // ServerPlayerGameMode.destroyBlock 按主手检查工具和掉落。
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResultHolder.pass(stack);
        Target target = target(player);
        if (target == null) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        if (player.getUseItem() != stack) return InteractionResultHolder.fail(stack);
        if (player instanceof ServerPlayer server) targets.put(server, target);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (user instanceof ServerPlayer player) {
            Target locked = targets.get(player);
            if (locked == null || !locked.equals(target(player))) player.stopUsingItem();
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer player) {
            Target locked = targets.remove(player);
            if (locked != null && player.getMainHandItem() == stack && !player.isSpectator()
                    && locked.equals(target(player))) {
                player.gameMode.destroyBlock(locked.pos());
            }
        }
        return stack;
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity user, int remaining) {
        if (user instanceof ServerPlayer player) targets.remove(player);
    }
}
