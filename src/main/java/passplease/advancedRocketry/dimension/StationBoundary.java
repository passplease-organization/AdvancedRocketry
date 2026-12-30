package passplease.advancedRocketry.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.level.PistonEvent;
import passplease.advancedRocketry.stations.SpaceLayout;

public final class StationBoundary {
    static final boolean SABLE = ModList.get().isLoaded("sable");

    private StationBoundary() {}

    static SpaceLayout layout(Level level) {
        if (!(level instanceof ServerLevel server)) return null;
        return DimensionManager.activeStations(server.getServer())
                .flatMap(m -> m.getSpaceDimension(level.dimension())).map(SpaceObjectDimension::layout).orElse(null);
    }

    public static boolean blocked(Level level, BlockPos pos) {
        var layout = layout(level);
        if (layout == null) return false;
        if (SABLE) pos = StationPhysics.worldPosition(level, pos);
        return layout.idAt(pos) == 0;
    }

    static void onPiston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || layout(level) == null) return;
        if (event.getPistonMoveType().isExtend && blocked(level, event.getFaceOffsetPos())) {
            event.setCanceled(true);
            return;
        }
        var resolver = event.getStructureHelper();
        if (resolver != null && resolver.resolve())
            for (var pos : resolver.getToPush())
                if (blocked(level, pos.relative(resolver.getPushDirection()))) {
                    event.setCanceled(true);
                    return;
                }
    }
}
