package passplease.advancedRocketry.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmosphereType;

public class ItemAtmosphereAnalyzer extends Item {
    private static final String PREFIX = "tooltip.advancedrocketry.atmanalyser.";

    public ItemAtmosphereAnalyzer(Properties properties) {
        super(properties);
    }

    public static List<Component> readout(AtmosphereType.Holder environment) {
        return List.of(
                Component.translatable(PREFIX + "environment", environment.displayName(), environment.pressureText(), environment.density()),
                Component.translatable(PREFIX + "breathable",
                        Component.translatable(PREFIX + (environment.isBreathable() ? "yes" : "no"))));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!passplease.advancedRocketry.api.ARConfiguration.getCurrentConfig().enableOxygen)
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        if (!level.isClientSide) {
            var environment = AtmosphereHandler.getAtmosphere(player).orElse(AtmosphereType.AIR);
            if (environment instanceof AtmosphereType.Holder holder) {
                readout(holder).forEach(player::sendSystemMessage);
            } else {
                player.sendSystemMessage(Component.translatable(PREFIX + "unknown"));
            }
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
