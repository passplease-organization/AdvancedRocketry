package passplease.advancedRocketry.item;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.stations.SpaceStation;

public final class ItemStationChip extends Item {
    public ItemStationChip(Properties properties) { super(properties.stacksTo(1)); }

    public static Optional<FlightPlan> address(ItemStack stack) {
        return FlightPlan.read(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getCompound(FlightPlan.KEY)).filter(plan -> plan.station() > 0);
    }

    public static boolean bind(ItemStack stack, SpaceStation station, Player player) {
        if (player.level().isClientSide || !station.canBindChip(player.getUUID())
                || !stack.is(ItemRegister.STATION_CHIP.get())
                || stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().contains(FlightPlan.KEY))
            return false;
        var plan = new FlightPlan(station.getLevelKey().location(), station.getId(), 0, 0);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(FlightPlan.KEY, plan.save()));
        return true;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            var station = SpaceStation.at(level, player.blockPosition()).orElse(null);
            if (player.isShiftKeyDown()) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(FlightPlan.KEY));
                player.displayClientMessage(Component.translatable("facility.ar.cleared"), true);
            } else if (station != null && station.isCreated()) {
                if (!station.canBindChip(player.getUUID()))
                    player.displayClientMessage(Component.translatable("facility.ar.owner_only"), true);
                else if (!bind(stack, station, player))
                    player.displayClientMessage(Component.translatable("facility.ar.need_blank"), true);
                else player.displayClientMessage(Component.translatable("facility.ar.station", station.getId()), true);
            } else player.displayClientMessage(Component.translatable("facility.ar.no_station"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(address(stack).map(p -> Component.translatable("facility.ar.station", p.station()))
                .orElseGet(() -> Component.translatable("facility.ar.blank")));
    }
}
