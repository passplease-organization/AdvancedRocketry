package passplease.advancedRocketry.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

public class ItemMultiData extends BaseDataItem {
    private static final String MAX_DATA = "maxData";

    public ItemMultiData(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean accepts(CompoundTag data, String key) {
        return true;
    }

    @Override
    public int getMaxData(ItemStack stack) {
        return Math.max(0, readTag(stack).getInt(MAX_DATA));
    }

    public void setMaxData(ItemStack stack, int amount) {
        int limit = Math.max(0, amount);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(MAX_DATA, limit);
            CompoundTag data = tag.getCompound(DATA);
            for (Research type : Research.values()) {
                String key = type.getId().toString();
                if (data.contains(key, Tag.TAG_INT) && data.getInt(key) > limit) data.putInt(key, limit);
            }
        });
    }

    protected static void clearResearch(CompoundTag tag) {
        tag.remove(MAX_DATA);
        if (!tag.contains(DATA, Tag.TAG_COMPOUND)) return;
        CompoundTag data = tag.getCompound(DATA);
        for (Research type : Research.values()) data.remove(type.getId().toString());
        if (data.isEmpty()) tag.remove(DATA);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = readTag(stack);
        CompoundTag data = tag.getCompound(DATA);
        int limit = tag.getInt(MAX_DATA);
        for (Research type : Research.values()) {
            tooltip.add(type.format(data.getInt(type.getId().toString()), limit));
        }
    }
}
