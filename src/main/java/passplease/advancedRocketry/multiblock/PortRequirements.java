package passplease.advancedRocketry.multiblock;

import java.util.Collections;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;

/** Each entry needs a distinct member. Repeated roles require multiple sockets. */
public interface PortRequirements {
    List<ResourceLocation> requiredPorts();

    default boolean hasRequiredPorts(Layout layout) {
        var ports = requiredPorts();
        return ports.stream().distinct().allMatch(role -> layout.countRole(role) >= Collections.frequency(ports, role));
    }
}
