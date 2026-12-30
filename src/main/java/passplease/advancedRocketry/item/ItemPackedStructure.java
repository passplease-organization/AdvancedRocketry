package passplease.advancedRocketry.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.stations.StationModule;

public final class ItemPackedStructure extends Item {
    public ItemPackedStructure(Properties properties) { super(properties.stacksTo(1)); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        StationModule.read(stack, DimensionManager.SPACE_STATION).ifPresent(module ->
                lines.add(module.stationId() == 0 ? Component.translatable("facility.ar.new_station")
                        : Component.translatable("facility.ar.station", module.stationId())));
    }
}
