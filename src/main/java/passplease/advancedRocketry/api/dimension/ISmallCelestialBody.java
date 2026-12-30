package passplease.advancedRocketry.api.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.INBTSerializable;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.satellite.ISatellite;
import passplease.advancedRocketry.dimension.body.StellarBody;

import java.util.Collection;
import java.util.Set;
import javax.annotation.Nullable;

/** 行星和天然卫星的公共属性。天体标识独立于可选的世界维度。 */
public interface ISmallCelestialBody extends ICelestialBody, INBTSerializable<CompoundTag> {
    /** 通知管理器保存动态状态并安排同步。加载和接收数据时不可回调。 */
    default void update() {}

    default CompoundTag writeSyncData(HolderLookup.Provider registries) {
        throw new UnsupportedOperationException("Planet sync writer is not implemented");
    }

    default void readSyncData(HolderLookup.Provider registries, CompoundTag data) {
        throw new UnsupportedOperationException("Planet sync reader is not implemented");
    }

    /** 尚未关联恒星时返回 null。 */
    StellarBody getStar();

    /** 尚未关联恒星时返回 null。 */
    ResourceLocation getStarId();

    /** 无父行星时返回 null。 */
    ISmallCelestialBody getParentProperties();

    /** 无父行星时返回 null。 */
    ResourceLocation getParentPlanet();

    boolean isMoon();
    boolean hasChildren();

    /** 仅含直接环绕的天然卫星。 */
    Set<ResourceLocation> getChildPlanets();

    /** 在轨人造卫星，实例 ID 在同一存档中唯一。 */
    void addSatellite(ISatellite satellite);
    @Nullable ISatellite getSatellite(long id);
    Collection<ISatellite> getAllSatellites();
    @Nullable ISatellite removeSatellite(long id);
    void tickSatellites();

    /** 直接绕恒星运行为 1，每多一级天然卫星加 1。 */
    int getPathLengthToStar();

    /** 相对直接母天体的距离，地球绕日和月球绕地各以 100 为基准。 */
    int getParentOrbitalDistance();
    void setParentOrbitalDistance(int distance);
    int getOrbitalDist();

    /** 天然卫星沿用母行星到恒星的距离。 */
    int getSolarOrbitalDistance();

    /** 当前轨道角度，单位为弧度。 */
    double getOrbitTheta();

    boolean isGasGiant();
    /** 天体固有的重力倍率，供轨道和显示计算使用。 */
    float getGravitationalMultiplier();

    /** 供绑定的维度查询指定位置的重力，附属可以按高度或区域重写。 */
    default float getGravitationalMultiplier(Level level, BlockPos pos) {
        return getGravitationalMultiplier();
    }

    void setGravitationalMultiplier(float mult);

    /** 平均温度，单位为开尔文。 */
    int getAverageTemp();

    /** 行星默认环境，不包含局部供氧。 */
    IAtmosphere.IAtmosphereHolder getAtmosphere();
    boolean hasAtmosphere();

    /** 地球标准大气密度为 100。 */
    int getAtmosphereDensity();

    /** 默认需要正常或更稠密的大气，与是否含氧无关。 */
    default boolean allowsLightning() {
        return getAtmosphereDensity() > passplease.advancedRocketry.dimension.body.Planet.AtmosphereTypes.NORMAL.getAtmosphereValue();
    }
    void setAtmosphereDensity(int density);

    /** 高度衰减后的相对密度，地球地表为 1。 */
    float getAtmosphereDensityAtHeight(double posY);
    boolean isTerraformed();

    /** 相对地球地表的峰值日照倍率。 */
    double getPeakInsolationMultiplier();
    double getPeakInsolationMultiplierWithoutAtmosphere();

    boolean hasRings();
    float[] getRingColor();
    float[] getSkyColor();
    float[] getSunColor();

    float getRenderSizePlanetView();
    float getRenderSizeSolarView();
}
