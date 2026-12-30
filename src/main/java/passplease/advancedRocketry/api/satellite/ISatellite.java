package passplease.advancedRocketry.api.satellite;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.INBTSerializable;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;

/**
 * 在轨人造卫星。类型和实例 ID 在构造时确定，生命周期内不变。
 * NBT 只存自身状态，也用于客户端同步。状态改变后调用所属行星的 update()，
 * 反序列化时不要通知行星。
 */
public interface ISatellite extends INBTSerializable<CompoundTag> {
    ResourceLocation getType();
    long getId();

    /** 仅在服务端运行，不要求所属行星有已加载的维度。 */
    default void tick(ISmallCelestialBody planet) {}

    default boolean isRemoved() { return false; }
}
