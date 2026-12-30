package passplease.advancedRocketry.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.DimensionManager;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class ClientConfigurationEvents {
    private ClientConfigurationEvents() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(DimensionManager::bindClientThread);
    }
}
