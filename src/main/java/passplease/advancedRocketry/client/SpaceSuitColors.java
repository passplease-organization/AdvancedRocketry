package passplease.advancedRocketry.client;

import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.item.ItemRegister;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class SpaceSuitColors {
    private SpaceSuitColors() {}

    private static int color(ItemStack stack) {
        return FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(stack, 0xFFFFFF));
    }

    @SubscribeEvent
    public static void inventory(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0 ? color(stack) : -1, ItemRegister.SPACE_HELMET.get(),
                ItemRegister.SPACE_CHESTPLATE.get(), ItemRegister.SPACE_LEGGINGS.get(), ItemRegister.SPACE_BOOTS.get());
    }

    @SubscribeEvent
    public static void equipped(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public int getDefaultDyeColor(ItemStack stack) {
                return color(stack);
            }
        }, ItemRegister.SPACE_HELMET.get(), ItemRegister.SPACE_CHESTPLATE.get(),
                ItemRegister.SPACE_LEGGINGS.get(), ItemRegister.SPACE_BOOTS.get());
    }
}
