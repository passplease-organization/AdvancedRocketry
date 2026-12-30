package passplease.advancedRocketry.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Optional;

public class ItemData extends BaseDataItem {
    public static final int CAPACITY = 1000;

    public ItemData(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    protected boolean accepts(CompoundTag data, String key) {
        return data.isEmpty() || (data.size() == 1 && data.contains(key));
    }

    @Override
    protected void writePoints(CompoundTag data, String key, int points) {
        // 单元耗尽后释放类型，附属数据由提供方显式移除。
        if (points == 0) data.remove(key);
        else super.writePoints(data, key, points);
    }

    @Override
    public int getMaxData(ItemStack stack) {
        return CAPACITY;
    }

    public Optional<ResourceLocation> getDataType(ItemStack stack) {
        CompoundTag data = readTag(stack).getCompound(DATA);
        if (data.size() != 1) return Optional.empty();
        return Optional.ofNullable(ResourceLocation.tryParse(data.getAllKeys().iterator().next()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var id = getDataType(stack);
        if (id.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.advancedrocketry.dataunit.empty", CAPACITY));
            return;
        }
        for (Research type : Research.values()) {
            if (type.getId().equals(id.get())) {
                tooltip.add(type.format(getAmount(stack, type), CAPACITY));
                return;
            }
        }
        tooltip.add(Component.literal(id.get().toString()));
    }
}
