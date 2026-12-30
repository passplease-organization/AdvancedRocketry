package passplease.advancedRocketry.item.components;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public class ItemJetpack extends Item {
    public ItemJetpack(Properties properties) {
        super(properties.stacksTo(1));
    }

    public boolean isEnabled(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean("enabled");
    }

    public void setEnabledState(ItemStack stack, boolean enabled) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean("enabled", enabled);
            tag.remove("height");
        });
    }

    public boolean isHovering(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("mode") == 1;
    }

    public void setHovering(ItemStack stack, boolean hover) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt("mode", hover ? 1 : 0);
            tag.remove("height");
        });
    }

    public double getHeight(ItemStack stack, double fallback) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains("height") ? tag.getDouble("height") : fallback;
    }

    public void setHeight(ItemStack stack, double height) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putDouble("height", height));
    }
}
