package passplease.advancedRocketry.stations;

import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/** 只读降落台快照。占用者包括已预订但尚未着陆的火箭。 */
public record LandingPad(BlockPos pos, String name, boolean allowAutoLand, @Nullable UUID occupant) {
    public LandingPad {
        pos = pos.immutable();
        Objects.requireNonNull(name);
    }

    public boolean occupied() { return occupant != null; }
}
