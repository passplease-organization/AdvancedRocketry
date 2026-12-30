package passplease.advancedRocketry.dimension;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.stations.SpaceLayout;

/** 一个维度只注册一次。维度内各对象按整数编号分区，环绕天体由各对象分别提供。 */
public class SpaceObjectDimension {
    private final ResourceKey<Level> level;
    private final Optional<LevelDefinition<SpaceObjectDimension>> definition;
    private SpaceLayout layout;
    final void useLayout(SpaceLayout layout) { this.layout = layout; }

    public SpaceObjectDimension(ResourceKey<Level> level, LevelDefinition<SpaceObjectDimension> definition, SpaceLayout layout) {
        this(level, Optional.of(definition), layout);
    }

    public static SpaceObjectDimension existing(ResourceKey<Level> level, SpaceLayout layout) {
        return new SpaceObjectDimension(level, Optional.empty(), layout);
    }

    private SpaceObjectDimension(ResourceKey<Level> level, Optional<LevelDefinition<SpaceObjectDimension>> definition,
                                 SpaceLayout layout) {
        this.level = Objects.requireNonNull(level);
        this.definition = definition;
        this.layout = Objects.requireNonNull(layout);
    }

    public final ResourceKey<Level> levelKey() { return level; }
    public final SpaceLayout layout() { return layout; }
    public final Optional<LevelDefinition<SpaceObjectDimension>> definition() { return definition; }
    public final Optional<ServerLevel> getLevel(MinecraftServer server) { return Optional.ofNullable(server.getLevel(level)); }

    public float getGravityMultiplier(Level world, BlockPos pos) {
        if (!level.equals(world.dimension())) throw new IllegalArgumentException("Mismatched level " + world.dimension());
        return StationManager.get(world).getSpaceObject(level, pos).map(ISpaceObject::getGravitationalMultiplier).orElse(.1f);
    }

    final void registerType(BootstrapContext<DimensionType> context) {
        definition.ifPresent(rules -> rules.registerType(context, level, this));
    }

    final void registerStem(BootstrapContext<LevelStem> context) {
        definition.ifPresent(rules -> rules.registerStem(context, level, this));
    }
}
