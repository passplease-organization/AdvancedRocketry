package passplease.advancedRocketry.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.entity.EntityHoverCraft;
import passplease.advancedRocketry.network.HovercraftInput;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class HovercraftClient {
    private static int lastVehicle = -1, lastKeys;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void input(MovementInputUpdateEvent event) {
        var player = event.getEntity();
        if (!(player.getVehicle() instanceof EntityHoverCraft craft)) {
            lastVehicle = -1;
            return;
        }
        var input = event.getInput();
        int keys = 0;
        if (Minecraft.getInstance().screen == null) {
            if (input.up) keys |= EntityHoverCraft.FORWARD;
            if (input.down) keys |= EntityHoverCraft.BACK;
            if (input.left) keys |= EntityHoverCraft.LEFT;
            if (input.right) keys |= EntityHoverCraft.RIGHT;
            if (input.jumping) keys |= EntityHoverCraft.UP;
            if (FlightKeys.DESCEND_OR_TOGGLE.isDown()) keys |= EntityHoverCraft.DOWN;
        }
        input.jumping = false;
        if (keys != lastKeys || lastVehicle != craft.getId() || keys != 0 && player.tickCount % 5 == 0)
            PacketDistributor.sendToServer(new HovercraftInput(craft.getId(), keys));
        lastKeys = keys;
        lastVehicle = craft.getId();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void consumeClicks(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() instanceof EntityHoverCraft)
            while (FlightKeys.DESCEND_OR_TOGGLE.consumeClick()) { /* Held state drives descent. */ }
    }
}
