package passplease.advancedRocketry.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.network.RocketIgnition;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class RocketInput {
    private static boolean held;

    @SubscribeEvent public static void input(MovementInputUpdateEvent event) {
        boolean jump = event.getInput().jumping;
        if (event.getEntity().getVehicle() instanceof RocketEntity riding && riding.airborne()) event.getInput().shiftKeyDown = false;
        if (jump && !held && event.getEntity().getVehicle() instanceof RocketEntity rocket)
            PacketDistributor.sendToServer(new RocketIgnition(rocket.getId()));
        held = jump;
    }
}
