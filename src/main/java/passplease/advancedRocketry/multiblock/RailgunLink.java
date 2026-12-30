package passplease.advancedRocketry.multiblock;

import java.util.Optional;
import net.minecraft.core.GlobalPos;

/** Server-side contract for a future linker. Record the receiver's address, then bind the sender. */
public interface RailgunLink {
    GlobalPos address();
    Optional<GlobalPos> destination();
    boolean bind(GlobalPos receiver);
    void unbind();
}
