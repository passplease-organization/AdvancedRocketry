package passplease.advancedRocketry.world.ore;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import passplease.advancedRocketry.dimension.OreSources;
import passplease.advancedRocketry.dimension.PlanetChunkGenerator;

public final class OreGenerator extends Feature<NoneFeatureConfiguration> {
    public OreGenerator() { super(NoneFeatureConfiguration.CODEC); }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level().getLevel();
        if (!level.dimension().equals(Level.OVERWORLD) || context.chunkGenerator() instanceof PlanetChunkGenerator) return false;
        return OreSources.placeOverworld(context.level(), context.chunkGenerator(), new ChunkPos(context.origin()), context.random());
    }
}
