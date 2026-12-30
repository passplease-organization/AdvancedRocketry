package passplease.advancedRocketry.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import javax.annotation.Nullable;
import java.util.List;

public class ItemAsteroidChip extends ItemMultiData {
    // 旧版 UUID 字段实际存放生成矿物使用的 long 种子，0 也是有效种子。
    private static final String SEED = "UUID";
    private static final String TYPE = "astype";

    public ItemAsteroidChip(Properties properties) {
        super(properties);
    }

    public void erase(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove(SEED);
            tag.remove(TYPE);
            clearResearch(tag);
        });
    }

    @Nullable
    public Long getUUID(ItemStack stack) {
        CompoundTag tag = readTag(stack);
        return tag.contains(SEED, Tag.TAG_LONG) ? tag.getLong(SEED) : null;
    }

    public void setUUID(ItemStack stack, long seed) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(SEED, seed));
    }

    @Nullable
    public String getType(ItemStack stack) {
        CompoundTag tag = readTag(stack);
        return tag.contains(TYPE, Tag.TAG_STRING) ? tag.getString(TYPE) : null;
    }

    public void setType(ItemStack stack, String type) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(TYPE, type));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Long seed = getUUID(stack);
        if (seed == null) {
            tooltip.add(Component.translatable("msg.unprogrammed"));
            return;
        }
        tooltip.add(Component.translatable("msg.asteroidChip.asteroid").append("-")
                .append(Component.literal(seed.toString()).withStyle(ChatFormatting.DARK_GREEN)));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
