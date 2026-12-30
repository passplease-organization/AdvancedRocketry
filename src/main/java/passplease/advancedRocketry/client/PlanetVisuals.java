package passplease.advancedRocketry.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.atmosphere.AtmosphereExposure;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.stations.SpaceStation;

@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class PlanetVisuals {
    private PlanetVisuals() {}

    private static int stationId, flashTicks;
    private static boolean warping;

    @SubscribeEvent
    public static void warpTransition(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        if (mc.player == null || mc.level == null || !DimensionManager.SPACE_STATION.equals(mc.level.dimension())
                || !(DimensionManager.client().getSpaceObject(mc.level.dimension(), mc.player.blockPosition())
                .orElse(null) instanceof SpaceStation station)) {
            stationId = flashTicks = 0;
            return;
        }
        if (stationId != station.getId()) flashTicks = 0;
        else if (station.isWarping() != warping) flashTicks = 20;
        else if (flashTicks > 0) flashTicks--;
        stationId = station.getId();
        warping = station.isWarping();
    }

    private static boolean equipped(net.minecraft.world.item.Item visor) {
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        var stack = player.getItemBySlot(EquipmentSlot.HEAD);
        var helmet = ItemRegister.SPACE_HELMET.get();
        return stack.is(helmet) && helmet.getComponents(stack).stream().anyMatch(module -> module.is(visor));
    }

    public static float light(ClientLevel level, float partial) {
        var player = Minecraft.getInstance().player;
        if (level == null || player == null || !ARConfiguration.getCurrentConfig().enableOxygen) return 1;
        var surface = DimensionManager.surfacePlanet(level);
        if (surface != null)
            return surface.lightMultiplier(level.getGameTime(), partial, level.getTimeOfDay(partial),
                    player.getEyeY(), equipped(ItemRegister.EARTHBRIGHT_VISOR.get()));
        if (!DimensionManager.SPACE_STATION.equals(level.dimension()) || equipped(ItemRegister.EARTHBRIGHT_VISOR.get())) return 1;
        var object = DimensionManager.client().getSpaceObject(level.dimension(), player.blockPosition()).orElse(null);
        if (object instanceof SpaceStation station) {
            if (station.getOrbitingBody() instanceof Planet planet)
                return Planet.stellarLight(planet.getStar(), planet.getSolarOrbitalDistance());
            if (station.getOrbitingBody() instanceof StellarBody star)
                return Planet.stellarLight(star, Math.round(station.getOrbitalDistance()));
        }
        return 1;
    }

    private static boolean normalView(ViewportEvent event) {
        var player = Minecraft.getInstance().player;
        return ARConfiguration.getCurrentConfig().enableOxygen && player != null
                && event.getCamera().getEntity() == player && event.getCamera().getFluidInCamera() == FogType.NONE
                && !player.hasEffect(MobEffects.BLINDNESS) && !player.hasEffect(MobEffects.DARKNESS);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || !normalView(event)) return;
        var mc = Minecraft.getInstance();
        var planet = DimensionManager.surfacePlanet(mc.level);
        var environment = AtmosphereExposure.clientState().environment();
        if (planet == null && environment.isEmpty() && !DimensionManager.SPACE_STATION.equals(mc.level.dimension())) return;
        int density = environment.map(AtmosphereType.Holder::density)
                .orElseGet(() -> planet == null ? 0 : planet.getAtmosphereAtHeight(mc.player.getEyeY()).density());
        var fog = Planet.fog(density, event.getFarPlaneDistance(), equipped(ItemRegister.ANTI_FOG_VISOR.get()));
        event.setNearPlaneDistance(fog.start());
        event.setFarPlaneDistance(fog.end());
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!normalView(event)) return;
        if (flashTicks > 0 && ARConfiguration.getCurrentConfig().stationSkyOverride) {
            float white = Math.clamp((flashTicks - (float)event.getPartialTick()) / 20f, 0, 1);
            event.setRed(white);
            event.setGreen(white);
            event.setBlue(white);
            return;
        }
        float light = light(Minecraft.getInstance().level, (float)event.getPartialTick());
        event.setRed(event.getRed() * light);
        event.setGreen(event.getGreen() * light);
        event.setBlue(event.getBlue() * light);
    }
}
