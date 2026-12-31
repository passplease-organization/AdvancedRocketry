package passplease.advancedRocketry.ponder;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

public final class PonderBootstrap {
    private PonderBootstrap() {}

    public static void register(IEventBus modBus) {
        if (FMLEnvironment.dist == Dist.CLIENT && ModList.get().isLoaded("ponder")) AdvancedRocketryPonderPlugin.register(modBus);
    }
}
