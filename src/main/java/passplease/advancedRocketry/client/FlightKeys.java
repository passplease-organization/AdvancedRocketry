package passplease.advancedRocketry.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import passplease.advancedRocketry.api.Constants;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class FlightKeys {
    // Preserve the existing key ID so rebinding applies to both actions.
    static final KeyMapping DESCEND_OR_TOGGLE = new KeyMapping("key.toggleJetpack", InputConstants.KEY_X,
            "key.controls.advancedrocketry");

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) { event.register(DESCEND_OR_TOGGLE); }
}
