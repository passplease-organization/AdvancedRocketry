package passplease.advancedRocketry.event;

import net.neoforged.bus.api.IEventBus;

public final class EventRegister {
    public static void register(IEventBus modBus) {
        passplease.advancedRocketry.material.MaterialDrops.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                net.neoforged.bus.api.EventPriority.LOW, RocketNavigation::interact);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SuitMovement::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(passplease.advancedRocketry.tile.cables.ResearchNetworks::tick);
    }
}
