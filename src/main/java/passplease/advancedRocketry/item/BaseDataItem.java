package passplease.advancedRocketry.item;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import passplease.advancedRocketry.api.Constants;

import java.util.Locale;
import java.util.Optional;

public abstract class BaseDataItem extends Item {
    protected static final String DATA = "data";

    protected BaseDataItem(Properties properties) {
        super(properties);
    }

    protected static CompoundTag readTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public <T> Optional<T> getData(ItemStack stack, IDataType<T> type) {
        Tag value = readTag(stack).getCompound(DATA).get(type.getId().toString());
        if (value == null) return Optional.empty();
        return type.getCodec().parse(NbtOps.INSTANCE, value).result();
    }

    protected abstract boolean accepts(CompoundTag data, String key);

    protected void writePoints(CompoundTag data, String key, int points) {
        data.putInt(key, points);
    }

    /** 类型冲突时拒绝写入。编码失败时保留原数据并向调用方报告异常。 */
    public <T> boolean setData(ItemStack stack, IDataType<T> type, T value) {
        CompoundTag tag = readTag(stack);
        if (tag.contains(DATA) && !tag.contains(DATA, Tag.TAG_COMPOUND)) return false;
        CompoundTag data = tag.getCompound(DATA);
        String key = type.getId().toString();
        if (!accepts(data, key)) return false;

        if (type instanceof Research && value instanceof Integer amount) {
            int points = Math.clamp(amount, 0, getMaxData(stack));
            writePoints(data, key, points);
        } else {
            data.put(key, type.getCodec().encodeStart(NbtOps.INSTANCE, value).getOrThrow());
        }
        if (data.isEmpty()) tag.remove(DATA);
        else tag.put(DATA, data);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        return true;
    }

    public boolean hasData(ItemStack stack, IDataType<?> type) {
        return readTag(stack).getCompound(DATA).contains(type.getId().toString());
    }

    public void removeData(ItemStack stack, IDataType<?> type) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (!tag.contains(DATA, Tag.TAG_COMPOUND)) return;
            CompoundTag data = tag.getCompound(DATA);
            data.remove(type.getId().toString());
            if (data.isEmpty()) tag.remove(DATA);
        });
    }

    /** 只有内置科研点数共用容量和提示规则，其他数据仅由其提供方解释。 */
    public enum Research implements IDataType<Integer> {
        DISTANCE, HUMIDITY, TEMPERATURE, COMPOSITION, ATMOSPHEREDENSITY, MASS;

        private final ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                Constants.MODID, name().toLowerCase(Locale.ROOT));

        @Override
        public ResourceLocation getId() {
            return id;
        }

        @Override
        public Codec<Integer> getCodec() {
            return Codec.INT;
        }

        public Component format(int amount, int limit) {
            return Component.translatable("tooltip.advancedrocketry.research",
                    Component.translatable("data." + id.getPath() + ".name"), amount, limit);
        }
    }

    public abstract int getMaxData(ItemStack stack);

    public int getAmount(ItemStack stack, Research type) {
        return getData(stack, type).orElse(0);
    }

    public boolean isFull(ItemStack stack, Research type) {
        return getAmount(stack, type) >= getMaxData(stack);
    }

    public int addData(ItemStack stack, int amount, Research type) {
        int current = getAmount(stack, type);
        int added = Math.min(amount, getMaxData(stack) - current);
        if (added <= 0) return 0;
        return setData(stack, type, current + added) ? added : 0;
    }

    public int removeData(ItemStack stack, int amount, Research type) {
        int current = getAmount(stack, type);
        int removed = Math.min(amount, current);
        if (removed <= 0) return 0;
        return setData(stack, type, current - removed) ? removed : 0;
    }
}
