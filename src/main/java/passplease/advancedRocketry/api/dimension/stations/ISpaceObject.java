package passplease.advancedRocketry.api.dimension.stations;

import java.util.Optional;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.INBTSerializable;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.dimension.body.Planet;

/** 每个对象独立提供所在维度和环绕天体。注册期间 ID 和维度键保持不变。 */
public interface ISpaceObject extends INBTSerializable<CompoundTag> {
    int getId();
    ResourceKey<Level> getLevelKey();
    IOrbitable getOrbitingBody();

    default Optional<Planet> getOrbitingPlanet() {
        return getOrbitingBody() instanceof Planet planet ? Optional.of(planet) : Optional.empty();
    }

    BlockPos getSpawnLocation();
    IAtmosphere.IAtmosphereHolder getAtmosphere();
    float getGravitationalMultiplier();
    double getInsolationMultiplier();

    /** 管理器已检查环绕天体的昼夜。由对象决定从设备位置向指定方向能否接收到日光。 */
    boolean canReceiveSunlight(ServerLevel level, BlockPos pos, Direction direction);

    /** 只查询已加载的世界，不持有世界实例。 */
    default Optional<ServerLevel> getLevel(MinecraftServer server) {
        return Optional.ofNullable(server.getLevel(getLevelKey()));
    }

    default void update() {}

    default CompoundTag writeSyncData(HolderLookup.Provider registries) {
        throw new UnsupportedOperationException("Space object sync writer is not implemented");
    }

    default void readSyncData(HolderLookup.Provider registries, CompoundTag data) {
        throw new UnsupportedOperationException("Space object sync reader is not implemented");
    }
}
