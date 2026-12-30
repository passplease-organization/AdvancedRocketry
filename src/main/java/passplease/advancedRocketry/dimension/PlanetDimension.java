package passplease.advancedRocketry.dimension;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.dimension.body.Planet;

/** 一个行星与一个维度的绑定。仅保存维度键，世界由服务器从数据包加载。 */
public class PlanetDimension {
    private final ResourceKey<Level> level;
    private final Planet planet;

    public static PlanetDimension existing(ResourceKey<Level> level, Planet planet) {
        return new PlanetDimension(level, planet);
    }

    private PlanetDimension(ResourceKey<Level> level, Planet planet) {
        this.level = Objects.requireNonNull(level);
        this.planet = Objects.requireNonNull(planet);
    }

    public final ResourceKey<Level> levelKey() { return level; }
    public final Planet planet() { return planet; }

    /** 只解析服务器已有世界，不触发创建或区块加载。 */
    public final Optional<ServerLevel> getLevel(MinecraftServer server) {
        return Optional.ofNullable(server.getLevel(level));
    }

    public float getGravityMultiplier(Level world, BlockPos pos) {
        if (!level.equals(world.dimension())) throw new IllegalArgumentException("Mismatched level " + world.dimension());
        return planet.getGravitationalMultiplier(world, pos);
    }
}
