package passplease.advancedRocketry.api.dimension.stations;

import passplease.advancedRocketry.api.atmosphere.IAtmosphere;

/** Test-only contract for the station-free world fixture. */
public interface ISpaceObject {
    IAtmosphere.IAtmosphereHolder getAtmosphere();
}
