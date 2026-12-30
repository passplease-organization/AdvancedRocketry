package passplease.advancedRocketry.client.render.planet;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.Planet.Temps;

/** 行星纹理和天空的客户端入口。资源包可分别覆盖远景与近地轨道贴图。 */
@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class PlanetRenderer {
    private PlanetRenderer() {}

    static ShaderInstance blackHoleShader;

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "black_hole");
        event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION_TEX_COLOR),
                shader -> blackHoleShader = shader);
    }

    @SubscribeEvent
    public static void registerEffects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(DimensionManager.PLANET_EFFECTS, PlanetSkyEffects.surface());
        event.register(DimensionManager.SPACE_STATION.location(), PlanetSkyEffects.space());
    }

    public record Textures(ResourceLocation icon, ResourceLocation leo) {
        private static Textures of(String namespace, String name) {
            String base = "textures/planets/" + name;
            return new Textures(ResourceLocation.fromNamespaceAndPath(namespace, base + ".png"),
                    ResourceLocation.fromNamespaceAndPath(namespace, base + "leo.png"));
        }
    }

    private static final Textures EARTH = Textures.of(Constants.MODID, "earthlike");
    private static final Textures MOON = Textures.of(Constants.MODID, "moon");
    private static final Textures MARS = Textures.of(Constants.MODID, "marslike");
    private static final Textures ICE = Textures.of(Constants.MODID, "iceworld");
    private static final Textures GAS = Textures.of(Constants.MODID, "gasgiantblue");
    private static final Textures ASTEROID = Textures.of(Constants.MODID, "asteroid");

    static Textures defaults(Planet planet) {
        if (planet.isGasGiant()) return GAS;
        if (planet.isAsteroid()) return ASTEROID;
        Temps temperature = Temps.getTempFromValue(planet.getAverageTemp());
        if (temperature == Temps.TOOHOT) return MARS;
        if (planet.hasAtmosphere()) return temperature.colderThan(Temps.COLD) ? ICE : EARTH;
        return temperature.hotterThan(Temps.COLD) ? MARS : MOON;
    }

    /** customIcon 兼容旧的文件基名，也支持 namespace:name。无效或缺失的资源逐张回退。 */
    public static Textures textures(Planet planet) {
        Textures fallback = defaults(planet);
        if (planet.customIcon == null || planet.customIcon.isBlank()) return fallback;
        return resolve(planet.customIcon, fallback, Minecraft.getInstance().getResourceManager());
    }

    static Textures resolve(String name, Textures fallback, ResourceManager resources) {
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        var id = ResourceLocation.tryParse(normalized.contains(":") ? normalized : Constants.MODID + ":" + normalized);
        if (id == null || id.getPath().isEmpty() || id.getPath().contains("..")) return fallback;
        var custom = Textures.of(id.getNamespace(), id.getPath());
        return new Textures(resources.getResource(custom.icon()).isPresent() ? custom.icon() : fallback.icon(),
                resources.getResource(custom.leo()).isPresent() ? custom.leo() : fallback.leo());
    }

    public static ResourceLocation getPlanetIcon(Planet planet) { return textures(planet).icon(); }
    public static ResourceLocation getPlanetIconLEO(Planet planet) { return textures(planet).leo(); }
}
