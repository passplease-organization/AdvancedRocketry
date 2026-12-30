package passplease.advancedRocketry.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.GUI.OreMapMenu;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.satellite.orbit.OreMappingSatellite;
import passplease.advancedRocketry.tile.Facility;

public final class ItemOreScanner extends Item {
    public ItemOreScanner(Properties properties) { super(properties.stacksTo(1)); }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            var id = stack.get(ItemRegister.SATELLITE_ID.get());
            if (id == null || !(DimensionManager.get(level).getSatellite(id).orElse(null) instanceof OreMappingSatellite mapper)
                    || !OreMapMenu.open(server, mapper, null, hand))
                player.displayClientMessage(Facility.text("scanner_link"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var id = stack.get(ItemRegister.SATELLITE_ID.get());
        lines.add(id == null ? Facility.text("bind_scanner") : Component.literal("#" + id));
    }
}
