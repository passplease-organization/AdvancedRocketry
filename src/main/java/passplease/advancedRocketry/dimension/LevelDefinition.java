package passplease.advancedRocketry.dimension;

import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;

/** 可复用的生成规则。T 是本次生成所需的行星或太空维度，定义本身不缓存实例。 */
public abstract class LevelDefinition<T> {
    protected abstract DimensionType createType(BootstrapContext<DimensionType> context, T owner);
    protected abstract ChunkGenerator createGenerator(BootstrapContext<LevelStem> context, T owner);

    final void registerType(BootstrapContext<DimensionType> context, ResourceKey<Level> level, T owner) {
        context.register(ResourceKey.create(Registries.DIMENSION_TYPE, level.location()), createType(context, owner));
    }

    final void registerStem(BootstrapContext<LevelStem> context, ResourceKey<Level> level, T owner) {
        var typeKey = ResourceKey.create(Registries.DIMENSION_TYPE, level.location());
        var type = context.lookup(Registries.DIMENSION_TYPE).getOrThrow(typeKey);
        var stem = ResourceKey.create(Registries.LEVEL_STEM, level.location());
        context.register(stem, new LevelStem(type, createGenerator(context, owner)));
    }
}
