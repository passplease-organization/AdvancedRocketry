package passplease.advancedRocketry.client.render.planet;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.client.PlanetVisuals;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.entity.EntityElevatorCapsule;
import passplease.advancedRocketry.entity.RocketEntity;

/** 乘员俯视图。只在客户端主线程分批采样已收到的区块，先画飞行器正下方。 */
@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class OrbitalMap {
    private static final int SIZE = 512, GRID = SIZE / 16, OUTER = 64;
    private static final List<Integer> ORDER = IntStream.range(0, GRID * GRID).boxed()
            .sorted(Comparator.comparingInt(i -> {
                int x = i % GRID - GRID / 2, z = i / GRID - GRID / 2;
                return x*x + z*z;
            })).toList();
    private static OrbitalMap current;
    private final Entity vehicle;
    private final int minX, minZ;
    private final DynamicTexture terrain = new DynamicTexture(SIZE, SIZE, true);
    private final DynamicTexture outer = new DynamicTexture(OUTER, OUTER, true);
    private final ResourceLocation terrainId, outerId;
    private int cursor, samples, red, green, blue;
    private int uploaded, attempts;

    private OrbitalMap(Entity vehicle) {
        this.vehicle = vehicle;
        minX = vehicle.chunkPosition().x - GRID / 2;
        minZ = vehicle.chunkPosition().z - GRID / 2;
        var textures = Minecraft.getInstance().getTextureManager();
        terrainId = textures.register("advancedrocketry_terrain", terrain);
        outerId = textures.register("advancedrocketry_horizon", outer);
    }

    private static void clear() {
        if (current == null) return;
        var textures = Minecraft.getInstance().getTextureManager();
        textures.release(current.terrainId);
        textures.release(current.outerId);
        current = null;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var ride = mc.player == null ? null : mc.player.getVehicle();
        var planet = DimensionManager.surfacePlanet(mc.level);
        if (planet == null || planet.skyRenderOverride || !ARConfiguration.getCurrentConfig().planetSkyOverride
                || !(ride instanceof RocketEntity r && r.airborne() || ride instanceof EntityElevatorCapsule c && c.moving())) {
            clear();
            return;
        }
        if (mc.isPaused()) return;
        if (current == null || current.vehicle != ride) {
            clear();
            current = new OrbitalMap(ride);
        }
        current.sample(mc.level);
    }

    private void sample(ClientLevel level) {
        if (cursor == ORDER.size()) return;
        var pos = new BlockPos.MutableBlockPos();
        for (int n = 0; n < 16 && cursor < ORDER.size(); n++) {
            int index = ORDER.get(cursor++);
            int cx = minX + index % GRID, cz = minZ + index / GRID;
            var chunk = level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
            if (chunk == null) continue;
            for (int x = cx * 16; x < cx * 16 + 16; x++) for (int z = cz * 16; z < cz * 16 + 16; z++) {
                int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (y < level.getMinBuildHeight()) continue;
                pos.set(x, y, z);
                var state = chunk.getBlockState(pos);
                var color = state.getMapColor(level, pos);
                if (color == MapColor.NONE) continue;
                int rgb = color.col;
                if (color == MapColor.GRASS) rgb = level.getBiome(pos).value().getGrassColor(x, z);
                else if (state.is(BlockTags.LEAVES)) rgb = level.getBiome(pos).value().getFoliageColor();
                else if (color == MapColor.WATER) rgb = level.getBiome(pos).value().getWaterColor();
                int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                terrain.getPixels().setPixelRGBA(x - minX * 16, z - minZ * 16, FastColor.ABGR32.color(255, b, g, r));
                red += r; green += g; blue += b; samples++;
            }
        }
        if (cursor == ORDER.size() && samples == 0 && ++attempts < 3) cursor = 0;
        if (samples == uploaded || uploaded != 0 && cursor % 128 != 0 && cursor < ORDER.size()) return;
        var noise = new java.util.Random(vehicle.getUUID().getLeastSignificantBits());
        for (int z = 0; z < OUTER; z++) for (int x = 0; x < OUTER; x++) {
            int tint = 22 + noise.nextInt(21);
            outer.getPixels().setPixelRGBA(x, z, FastColor.ABGR32.color(255, Math.min(255, blue / samples + tint),
                    Math.min(255, green / samples + tint), Math.min(255, red / samples + tint)));
        }
        terrain.upload();
        outer.upload();
        uploaded = samples;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY || current == null || current.uploaded == 0) return;
        var mc = Minecraft.getInstance();
        var camera = event.getCamera();
        if (mc.player == null || mc.player.getVehicle() != current.vehicle || camera.getEntity() != mc.player
                || camera.getFluidInCamera() != FogType.NONE || current.vehicle.level() != mc.level) return;
        double y = camera.getPosition().y;
        if (y <= 200) return;
        var planet = DimensionManager.surfacePlanet(mc.level);
        if (planet == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float size = (float)((double)SIZE * ARConfiguration.getCurrentConfig().orbit / (5000d * y));
        float brightness = .43f * mc.level.getSkyDarken(partial) * PlanetVisuals.light(mc.level, partial);
        int glow = (int)Math.ceil(Math.clamp((planet.getAtmosphereDensity() * .01 * y - 280) / 30, 0, 10));
        PlanetSkyEffects.orbitalMap(event.getModelViewMatrix(), current.terrainId, current.outerId, size,
                (float)Math.min(1, (y - 200) / 50), brightness, mc.level.getSkyColor(camera.getPosition(), partial), glow);
    }
}
