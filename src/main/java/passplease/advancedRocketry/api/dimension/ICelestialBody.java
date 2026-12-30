package passplease.advancedRocketry.api.dimension;

import net.minecraft.resources.ResourceLocation;

/** 所有天体共用同一个标识空间，标识与世界维度无关。 */
public interface ICelestialBody {
    ResourceLocation getId();
    String getName();
}
