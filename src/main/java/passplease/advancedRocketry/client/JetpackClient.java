package passplease.advancedRocketry.client;

import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import passplease.advancedRocketry.network.JetpackToggle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.network.JetpackInput;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class JetpackClient {
    static final ResourceLocation HUD = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "textures/gui/rockethud.png");
    private static boolean jumping;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        while (FlightKeys.DESCEND_OR_TOGGLE.consumeClick()) {
            if (mc.player != null && mc.screen == null && !mc.player.isSpectator()
                    && mc.player.getItemBySlot(EquipmentSlot.CHEST).is(ItemRegister.SPACE_CHESTPLATE.get()))
                PacketDistributor.sendToServer(new JetpackToggle(mc.player.isShiftKeyDown()));
        }
    }

    public static boolean isJumping() { return jumping; }

    @SubscribeEvent
    public static void input(MovementInputUpdateEvent event) {
        var player = event.getEntity();
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        var armor = ItemRegister.SPACE_CHESTPLATE.get();
        var pack = ItemRegister.JETPACK.get();
        boolean pressed = event.getInput().jumping && chest.is(armor)
                && armor.getComponents(chest).stream().anyMatch(s -> s.is(pack) && pack.isEnabled(s));
        if (pressed != jumping || pressed && player.tickCount % 5 == 0) {
            PacketDistributor.sendToServer(new JetpackInput(pressed));
        }
        jumping = pressed;
    }

    @SubscribeEvent
    public static void drawFuel(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        var chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
        var armor = ItemRegister.SPACE_CHESTPLATE.get();
        if (!chest.is(armor)) return;
        var components = armor.getComponents(chest);
        if (components.stream().noneMatch(s -> s.is(ItemRegister.JETPACK.get()))) return;
        long amount = 0, capacity = 0;
        for (var item : components) {
            var tank = item.getCapability(Capabilities.FluidHandler.ITEM);
            if (tank == null || !tank.getFluidInTank(0).is(FluidsRegister.fluidHydrogen)) continue;
            amount += tank.getFluidInTank(0).getAmount();
            capacity += tank.getTankCapacity(0);
        }
        if (capacity <= 0) return;
        var config = ARConfiguration.getCurrentConfig();
        var gui = event.getGuiGraphics();
        int x = position(gui.guiWidth(), config.hydrogenBarModeX, config.hydrogenBarX);
        int y = position(gui.guiHeight(), config.hydrogenBarModeY, config.hydrogenBarY);
        gui.blit(HUD, x, y, 23, 34, 83, 17);
        gui.blit(HUD, x, y, 23, 51, (int) Math.min(83, 83 * amount / capacity), 17);
    }

    static int position(int size, int mode, int offset) {
        return mode == 1 ? size - offset : mode == 0 ? size / 2 - offset : offset;
    }
}
