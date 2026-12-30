package passplease.advancedRocketry.item.components;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidHandlerItemStack;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.item.ItemRegister;

public class ItemPressureTank extends Item {
    private final int multiplier;

    public ItemPressureTank(Properties properties, int multiplier) {
        super(properties.stacksTo(1));
        this.multiplier = multiplier;
    }

    public int getCapacity() {
        int base = (int) (1000 * ARConfiguration.getCurrentConfig().suitTankCapacity);
        return Math.clamp((long) base * multiplier, 0, Integer.MAX_VALUE);
    }

    public FluidHandlerItemStack createHandler(ItemStack stack) {
        return new FluidHandlerItemStack(ItemRegister.FLUID_CONTENT, stack, getCapacity()) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                // 配置下调后，超容量的存量只能抽出，不能产生负充入量。
                if (container.getOrDefault(componentType, SimpleFluidContent.EMPTY).getAmount() >= capacity) return 0;
                return super.fill(resource, action);
            }
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        var content = stack.getOrDefault(ItemRegister.FLUID_CONTENT, SimpleFluidContent.EMPTY);
        if (content.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.advancedrocketry.pressure_tank.empty", getCapacity()));
        } else {
            tooltip.add(Component.translatable("tooltip.advancedrocketry.pressure_tank.contents",
                    content.copy().getHoverName(), content.getAmount(), getCapacity()));
        }
    }
}
