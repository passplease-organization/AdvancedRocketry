package passplease.advancedRocketry.satellite.orbit;

import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;

public class MicrowaveSatellite extends PoweredSatellite {
    public MicrowaveSatellite(long id) {
        super(BuiltinSatellites.SOLAR_ENERGY, id);
    }

    /** 实际发送时取出全部储能，接收端另行计算当地日照。 */
    public int transmitEnergy(ISmallCelestialBody planet, boolean simulate) {
        requireOwner(planet);
        int stored = getEnergyStored();
        int output = (int) (ARConfiguration.getCurrentConfig().microwaveRecieverMulitplier * stored);
        if (!simulate && stored > 0) {
            consume(stored);
            planet.update();
        }
        return output;
    }
}
