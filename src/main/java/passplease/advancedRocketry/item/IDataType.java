package passplease.advancedRocketry.item;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

/** 调用方提供稳定的命名空间 ID 和可用于 NbtOps 的编解码器，无需注册。 */
public interface IDataType<T> {
    ResourceLocation getId();

    Codec<T> getCodec();
}
