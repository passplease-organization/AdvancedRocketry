package passplease.advancedRocketry.event;

import net.minecraft.world.InteractionResult;
import passplease.advancedRocketry.GUI.GuidanceComputerMenu;
import passplease.advancedRocketry.api.RocketPartInteractEvent;
import passplease.advancedRocketry.block.BlockRegister;

final class RocketNavigation {
    private RocketNavigation() {}

    static void interact(RocketPartInteractEvent.Server event) {
        var player = event.getPlayer();
        if (!event.getState().is(BlockRegister.GUIDANCE_COMPUTER.get()) || player.isShiftKeyDown()
                || !player.getItemInHand(event.getHand()).isEmpty()) return;
        if (GuidanceComputerMenu.openOnboard(player, event.getRocket(), event.getLocalPos())) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }
}
