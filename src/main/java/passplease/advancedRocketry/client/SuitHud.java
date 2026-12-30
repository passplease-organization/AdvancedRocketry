package passplease.advancedRocketry.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.armor.ItemSpaceArmor;
import passplease.advancedRocketry.entity.RocketEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.atmosphere.AtmosphereExposure;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemAtmosphereAnalyzer;
import passplease.advancedRocketry.item.ItemBeaconFinder;
import passplease.advancedRocketry.item.ItemRegister;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class SuitHud {
    private SuitHud() {}
    private static final ResourceLocation FRAME = texture("framebg");
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ResourceLocation[] ICONS = {texture("space_helmet"), texture("space_chestplate"),
            texture("space_leggings"), texture("space_boots")};

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MODID, "textures/gui/" + name + ".png");
    }

    private static void panel(net.minecraft.client.gui.GuiGraphics gui, net.minecraft.world.entity.player.Player player,
                              ARConfiguration config) {
        int x = JetpackClient.position(gui.guiWidth(), config.suitPanelModeX, config.suitPanelX);
        int y = JetpackClient.position(gui.guiHeight(), config.suitPanelModeY, config.suitPanelY);
        if (player.getVehicle() instanceof RocketEntity && x < 21) x = 21;
        for (int i = 0; i < SLOTS.length; i++) {
            var stack = player.getItemBySlot(SLOTS[i]);
            if (!(stack.getItem() instanceof ItemSpaceArmor) && !AirtightSeal.sealed(stack)) continue;
            int row = y + i * 32;
            var modules = stack.getItem() instanceof ItemSpaceArmor armor ? armor.getComponents(stack)
                    : java.util.List.<net.minecraft.world.item.ItemStack>of();
            int width = 30 + modules.size() * 26;
            gui.blit(FRAME, x - 4, row - 4, width, 32, 0, 0, 32, 20, 32, 20);
            gui.blit(ICONS[i], x, row, 24, 24, 0, 0, 16, 16, 16, 16);
            for (int slot = 0; slot < modules.size(); slot++) {
                gui.pose().pushPose();
                gui.pose().translate(x + 26 + slot * 26, row, 0);
                gui.pose().scale(1.5f, 1.5f, 1);
                gui.renderItem(modules.get(slot), 0, 0);
                gui.pose().popPose();
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.options.hideGui || player.isCreative() || player.isSpectator()) return;
        var gui = event.getGuiGraphics();
        var config = ARConfiguration.getCurrentConfig();
        if (config.enableOxygen) panel(gui, player, config);
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        var armor = ItemRegister.SPACE_CHESTPLATE.get();
        if (config.enableOxygen && (chest.is(armor) || AirtightSeal.sealed(chest))) {
            int x = JetpackClient.position(gui.guiWidth(), config.oxygenBarModeX, config.oxygenBarX);
            int y = JetpackClient.position(gui.guiHeight(), config.oxygenBarModeY, config.oxygenBarY);
            int capacity = chest.is(armor) ? armor.getMaxAir(chest) : AirtightSeal.capacity();
            int air = chest.is(armor) ? armor.getAirRemaining(chest) : AirtightSeal.oxygen(chest);
            int fill = capacity == 0 ? 0 : (int)Math.min(83, 83L * air / capacity);
            gui.blit(JetpackClient.HUD, x, y, 23, 0, 83, 17);
            if (fill > 0) gui.blit(JetpackClient.HUD, x, y, 23, 17, fill, 17);
        }

        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        var head = ItemRegister.SPACE_HELMET.get();
        if (!helmet.is(head)) return;
        var modules = head.getComponents(helmet);
        if (config.enableOxygen && modules.stream().anyMatch(s -> s.is(ItemRegister.ATMOSPHERE_ANALYZER.get()))) {
            AtmosphereExposure.clientState().environment().ifPresent(environment -> {
                int x = JetpackClient.position(gui.guiWidth(), config.atmBarModeX, config.atmBarX);
                int y = JetpackClient.position(gui.guiHeight(), config.atmBarModeY, config.atmBarY);
                for (var line : ItemAtmosphereAnalyzer.readout(environment)) {
                    gui.drawString(mc.font, line, x, y, 0xffffffff);
                    y += mc.font.lineHeight + 1;
                }
            });
        }
        if (modules.stream().noneMatch(s -> s.is(ItemRegister.BEACON_FINDER.get()))) return;
        var level = player.level();
        DimensionManager.get(level).getPlanet(level.dimension()).ifPresent(planet -> {
            for (var pos : planet.getBeacons()) {
                double angle = ItemBeaconFinder.bearing(player.position(), player.getYHeadRot(), pos);
                if (Math.abs(angle) > 90) continue;
                int x = (int)Math.round(gui.guiWidth() * (.5 + angle / 180));
                for (int i = 0; i < 7; i++) gui.fill(x - 6 + i, i, x + 7 - i, i + 1, 0xff9090ff);
            }
        });
    }
}
