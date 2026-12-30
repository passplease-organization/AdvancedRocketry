package passplease.advancedRocketry.integration.viewer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.recipe.CuttingMachineRecipe;

/** The request contains no client-supplied inventory or slot indices. */
public record FillMachine(int window, ResourceLocation recipe, boolean chest, int batches) implements CustomPacketPayload {
    public static final Type<FillMachine> TYPE = new Type<>(ResourceLocation.parse("advancedrocketry:fill_machine"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FillMachine> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FillMachine::window, ResourceLocation.STREAM_CODEC, FillMachine::recipe,
            ByteBufCodecs.BOOL, FillMachine::chest, ByteBufCodecs.VAR_INT, FillMachine::batches, FillMachine::new);
    @Override public Type<FillMachine> type() { return TYPE; }

    public static void handle(FillMachine request, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()
                || !(player.containerMenu instanceof LatheMenu menu) || menu.containerId != request.window
                || !menu.stillValid(player) || request.batches < 1 || request.batches > 64) return;
        player.level().getRecipeManager().byKey(request.recipe).ifPresent(holder -> {
            if (holder.value() instanceof CuttingMachineRecipe r && r.vanillaWood()
                    && !ARConfiguration.getCurrentConfig().allowSawmillVanillaWood) return;
            var plan = plan(menu, holder, request.chest, player, request.batches);
            if (plan == null) return;
            for (int i = 0; i < plan.size(); i++) {
                if (i >= menu.inputSlots() && i < menu.machineSlots()) continue;
                var slot = menu.getSlot(i);
                if (!ItemStack.matches(slot.getItem(), plan.get(i))) slot.setByPlayer(plan.get(i));
            }
            menu.broadcastChanges();
        });
    }

    static List<ItemStack> plan(LatheMenu menu, RecipeHolder<?> recipe, boolean chest, Player player, int batches) {
        Process process = Process.of(recipe.value().getType());
        if (process == null || !process.accepts(menu) || !menu.getCarried().isEmpty()) return null;
        return plan(new Storage(menu.slots, menu.inputSlots(), menu.machineSlots()),
                Inputs.forRecipe(recipe.value(), chest), player, batches);
    }

    record Storage(List<Slot> slots, int inputSlots, int machineSlots) {
        Slot getSlot(int index) { return slots.get(index); }
    }

    static List<ItemStack> plan(Storage menu, List<Inputs> needs, Player player, int batches) {
        if (needs.isEmpty() || needs.size() > menu.inputSlots()) return null;
        var pool = new ArrayList<ItemStack>();
        for (int i = 0; i < menu.slots.size(); i++) {
            if (i >= menu.inputSlots() && i < menu.machineSlots()) continue;
            var slot = menu.getSlot(i);
            var stack = slot.getItem();
            if (stack.isEmpty()) continue;
            if (!slot.mayPickup(player)) return null;
            var group = pool.stream().filter(s -> ItemStack.isSameItemSameComponents(s, stack)).findFirst();
            if (group.isPresent()) group.get().grow(stack.getCount());
            else pool.add(stack.copy());
        }
        // Try one batch first. Shift-click searches for the largest feasible batch.
        int[] budget = {4096};
        var result = assign(menu, needs, pool, new ItemStack[menu.inputSlots()], 0, 1, budget);
        if (result == null || batches == 1) return result;
        int low = 2, high = Math.min(64, batches);
        while (low <= high && budget[0] > 0) {
            int mid = (low + high) / 2;
            var more = assign(menu, needs, pool, new ItemStack[menu.inputSlots()], 0, mid, budget);
            if (more == null) high = mid - 1;
            else { low = mid + 1; result = more; }
        }
        return result;
    }

    // Try alternatives for overlapping tags. Matching lens and already inserted stacks come first.
    private static List<ItemStack> assign(Storage menu, List<Inputs> needs, List<ItemStack> pool,
            ItemStack[] selected, int index, int batches, int[] budget) {
        if (--budget[0] < 0) return null;
        if (index == needs.size()) return pack(menu, selected);
        var need = needs.get(index);
        if (need.slot() >= selected.length) return null;
        var slot = menu.getSlot(need.slot());
        int count = need.count() * (need.catalyst() ? 1 : batches);
        for (int pass = 0; pass < 2; pass++) for (var stack : pool) {
            if (budget[0] <= 0) return null;
            if (stack.getCount() < count || ItemStack.isSameItemSameComponents(slot.getItem(), stack) != (pass == 0)) continue;
            var choice = stack.copyWithCount(count);
            if (!need.matches(choice) || !slot.mayPlace(choice) || slot.getMaxStackSize(choice) < count) continue;
            selected[need.slot()] = choice;
            int before = stack.getCount();
            stack.shrink(count);
            var plan = assign(menu, needs, pool, selected, index + 1, batches, budget);
            stack.setCount(before);
            if (plan != null) return plan;
        }
        return null;
    }

    private static List<ItemStack> pack(Storage menu, ItemStack[] selected) {
        var plan = new ArrayList<ItemStack>();
        for (var slot : menu.slots) plan.add(slot.getItem().copy());
        for (var choice : selected) {
            if (choice == null) continue;
            int left = choice.getCount();
            for (int i = 0; i < plan.size() && left > 0; i++) {
                if (i >= selected.length && i < menu.machineSlots()) continue;
                var stack = plan.get(i);
                if (!ItemStack.isSameItemSameComponents(stack, choice)) continue;
                int taken = Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
            if (left != 0) return null;
        }
        for (int i = 0; i < selected.length; i++) {
            var rest = plan.set(i, selected[i] == null ? ItemStack.EMPTY : selected[i].copy());
            var target = plan.get(i);
            if (ItemStack.isSameItemSameComponents(rest, target) && !target.isEmpty()) {
                int keep = Math.min(rest.getCount(), menu.getSlot(i).getMaxStackSize(target) - target.getCount());
                target.grow(keep);
                rest.shrink(keep);
            }
            for (int pass = 0; pass < 2 && !rest.isEmpty(); pass++)
                for (int j = menu.machineSlots(); j < plan.size() && !rest.isEmpty(); j++) {
                    var old = plan.get(j);
                    if (old.isEmpty() != (pass == 1) || !old.isEmpty() && !ItemStack.isSameItemSameComponents(old, rest)) continue;
                    var slot = menu.getSlot(j);
                    if (!slot.mayPlace(rest)) continue;
                    int moved = Math.min(rest.getCount(), slot.getMaxStackSize(rest) - old.getCount());
                    if (moved > 0) {
                        plan.set(j, rest.copyWithCount(old.getCount() + moved));
                        rest.shrink(moved);
                    }
                }
            if (!rest.isEmpty()) return null;
        }
        return plan;
    }
}
