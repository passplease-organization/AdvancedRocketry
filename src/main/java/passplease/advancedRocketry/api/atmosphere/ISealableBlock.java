package passplease.advancedRocketry.api.atmosphere;

import passplease.advancedRocketry.atmosphere.AtmospherePosition;

public interface ISealableBlock {
    boolean isBlockSealed(AtmospherePosition position);
}
