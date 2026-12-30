package passplease.advancedRocketry.dimension;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import passplease.advancedRocketry.world.biome.BiomeRegister;

/** 所有空间站共用的空白维度。 */
public class SpaceStationLevel extends LevelDefinition<SpaceObjectDimension> {
    @Override
    protected DimensionType createType(BootstrapContext<DimensionType> context, SpaceObjectDimension space) {
        return new DimensionType(OptionalLong.empty(), false, false, false, true, 1,
                true, true, 0, 320, 320, BlockTags.INFINIBURN_OVERWORLD, DimensionManager.SPACE_STATION.location(), 0,
                new DimensionType.MonsterSettings(false, false, UniformInt.of(0, 7), 0));
    }

    @Override
    protected FlatLevelSource createGenerator(BootstrapContext<LevelStem> context, SpaceObjectDimension space) {
        var biome = context.lookup(Registries.BIOME).getOrThrow(BiomeRegister.SPACE);
        var settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct(List.of())), biome, List.of());
        settings.updateLayers();
        return new FlatLevelSource(settings);
    }
}
