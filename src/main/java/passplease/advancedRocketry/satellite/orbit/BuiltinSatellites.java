package passplease.advancedRocketry.satellite.orbit;

import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.satellite.SatelliteBiomeChanger;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.BaseDataItem.Research;

public class BuiltinSatellites {
    public static final ResourceLocation OPTICAL = id("optical");
    public static final ResourceLocation DENSITY = id("density");
    public static final ResourceLocation COMPOSITION = id("composition");
    public static final ResourceLocation MASS = id("mass");
    public static final ResourceLocation SOLAR_ENERGY = id("solar_energy");
    public static final ResourceLocation ORE_SCANNER = id("ore_scanner");

    public static final ResourceLocation BIOME_CHANGER = id("biome_changer");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MODID, path);
    }

    public static void register(DimensionManager manager) {
        passplease.advancedRocketry.mission.MissionResourceCollection.register(manager);
        manager.registerSatellite(BIOME_CHANGER, SatelliteBiomeChanger::new);
        manager.registerSatellite(OPTICAL, id -> new ResearchSatellite(OPTICAL, id, Research.DISTANCE, manager::getGameTime));
        manager.registerSatellite(DENSITY, id -> new ResearchSatellite(DENSITY, id, Research.ATMOSPHEREDENSITY, manager::getGameTime));
        manager.registerSatellite(COMPOSITION, id -> new ResearchSatellite(COMPOSITION, id, Research.COMPOSITION, manager::getGameTime));
        manager.registerSatellite(MASS, id -> new ResearchSatellite(MASS, id, Research.MASS, manager::getGameTime));
        manager.registerSatellite(SOLAR_ENERGY, MicrowaveSatellite::new);
        manager.registerSatellite(ORE_SCANNER, OreMappingSatellite::new);
    }
}
