package passplease.advancedRocketry.dimension;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;

/** The isolated atmosphere fixtures have no station registry or running server. */
public final class StationManager {
    public static Optional<ISpaceObject> getSpaceObject(ServerLevel level, BlockPos pos) {
        return Optional.empty();
    }
}
