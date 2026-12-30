package passplease.advancedRocketry.client.render.planet;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.dimension.stations.ISpaceObject;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.api.dimension.IOrbitable;

@OnlyIn(Dist.CLIENT)
final class PlanetSkyEffects {
    private PlanetSkyEffects() {}

    static DimensionSpecialEffects space() { return new Render(); }
    static void orbitalMap(Matrix4f view, ResourceLocation terrain, ResourceLocation outer, float size,
                           float opacity, float brightness, Vec3 sky, int glow) {
        Render.draw(view, () -> {}, pose -> {
            Vec3 tint = new Vec3(brightness, brightness, brightness);
            Render.quad(pose, outer, size * 400, -15.1f, tint, opacity, false, 0, 1, 0, 1);
            Render.quad(pose, terrain, size, -15, tint, opacity, false, 0, 1, 0, 1);
            if (glow > 0) Render.quad(pose, Render.Planetary.ATMOSPHERE_LEO, size * 10, -14, sky,
                    1 - (float)Math.pow(.95, glow), false, 0, 1, 0, 1);
        });
    }

    static DimensionSpecialEffects surface() { return new Surface(); }

    private static final class Surface extends DimensionSpecialEffects.OverworldEffects {
        private final Render.Planetary renderer = new Render.Planetary();

        @Override
        public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f view,
                Camera camera, Matrix4f projection, boolean isFoggy, Runnable setupFog) {
            if (!ARConfiguration.getCurrentConfig().planetSkyOverride) return false;
            var manager = DimensionManager.client();
            Planet planet = manager.getPlanet(level.dimension()).orElse(null);
            if (planet == null || planet.skyRenderOverride || isFoggy) return false;
            var scene = Render.collectScene(level, camera, partialTick, manager, planet, null);
            return Render.draw(view, setupFog, pose -> renderer.render(pose, scene, partialTick));
        }
    }

    static final class Render extends DimensionSpecialEffects {
        private final Station station = new Station();

        private Render() {
            super(Float.NaN, false, SkyType.NONE, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
            // 太空 Biome 已定义黑雾；星球距离/跃迁造成的动态亮度另见 collectScene。
            return fogColor;
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false; // 旧 SpaceStationWorld.getAtmosphereDensity() == 0。
        }

        @Override
        public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack pose,
                double camX, double camY, double camZ, Matrix4f view, Matrix4f projection) {
            return true; // 接管且不绘制云，避免原版云层进入太空。
        }

        @Override
        public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f view,
                Camera camera, Matrix4f projection, boolean isFoggy, Runnable setupFog) {
            if (!useCustomSky()) return false;
            if (isFoggy) return true;
            return draw(view, setupFog, pose -> {
                var manager = DimensionManager.client();
                var object = manager.getStationManager().getSpaceObject(level.dimension(), camera.getBlockPosition());
                if (object.isEmpty() || object.get() instanceof SpaceStation s && s.isOrphaned()) {
                    station.renderStars(pose, 1.0F, 0.0F, false, Direction.NORTH);
                } else {
                    var scene = collectScene(level, camera, partialTick, manager, object.get().getOrbitingBody(), object.get());
                    station.render(pose, scene, partialTick);
                }
            });
        }

        private static boolean draw(Matrix4f view, Runnable setupFog, java.util.function.Consumer<PoseStack> render) {
            setupFog.run();
            PoseStack pose = new PoseStack();
            pose.mulPose(view);
            ShaderInstance previousShader = RenderSystem.getShader();
            int previousTexture = RenderSystem.getShaderTexture(0);
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            try {
                render.accept(pose);
            } finally {
                RenderSystem.setShaderColor(1, 1, 1, 1);
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableBlend();
                RenderSystem.enableCull();
                RenderSystem.depthMask(true);
                RenderSystem.setShaderTexture(0, previousTexture);
                if (previousShader != null) RenderSystem.setShader(() -> previousShader);
            }
            return true;
        }

        private static boolean useCustomSky() {
            return ARConfiguration.getCurrentConfig().stationSkyOverride;
        }

        private static Vec3 color(float[] rgb) {
            return new Vec3(rgb[0], rgb[1], rgb[2]);
        }

        private static Star star(StellarBody sun) {
            if (sun == null) return null;
            return new Star(new Vec3(sun.getPosX(), 0, sun.getPosZ()), sun.getSize(), sun.getDisplayRadius(),
                    sun.getStarSeparation(), sun.getTemperature(), color(sun.getColor()), sun.isBlackHole(),
                    sun.getSubStars().stream().map(Render::star).toList());
        }

        static Body body(Planet planet, Star primary, long gameTime) {
            var textures = PlanetRenderer.textures(planet);
            double previous = planet.prevOrbitalTheta;
            double theta = planet.getOrbitTheta();
            if (primary != null || planet.isMoon()) {
                double period = planet.getOrbitalPeriod() * 24000d;
                if (Double.isFinite(period) && period > 0) {
                    double step = 2 * Math.PI / period;
                    theta = (gameTime % period * step + planet.baseOrbitTheta) * (planet.isRetrograde ? -1 : 1);
                    previous = theta + (planet.isRetrograde ? step : -step);
                }
            }
            double distance = planet.getOrbitalDist();
            Vec3 position = new Vec3(distance * Math.cos(theta), distance * Math.sin(planet.orbitalPhi),
                    distance * Math.sin(theta));
            return new Body(planet.getName(), position, textures.icon(), textures.leo(), planet.getOrbitalDist(),
                    planet.getSolarOrbitalDistance(), planet.rotationalPeriod, planet.getGravitationalMultiplier(),
                    theta, previous, planet.orbitalPhi, planet.rotationalPhi, planet.baseOrbitTheta,
                    planet.isMoon(), false, planet.hasAtmosphere(), planet.isGasGiant(), planet.hasRings(),
                    planet.hasDecorators(), color(planet.getSkyColor()), color(planet.getRingColor()),
                    planet.getRenderSizePlanetView(), planet.getRenderSizeSolarView(), primary, List.of());
        }

        private static StationScene collectScene(ClientLevel level, Camera camera, float partialTick,
                DimensionManager manager, IOrbitable target, ISpaceObject orbital) {
            long time = level.getGameTime();
            Planet planet = target instanceof Planet p ? p : null;
            Star primary = star(target instanceof StellarBody sun ? sun : planet != null ? planet.getStar() : target.getSystemStar());
            Body world = planet != null ? body(planet, primary, time)
                    : new Body(target.getName(), Vec3.ZERO, Planetary.SUN, Planetary.SUN,
                            0, 0, 24000, 1, 0, 0, 0, 0, 0, false, true,
                            false, false, false, false, Vec3.ZERO, Vec3.ZERO, 1, 1, primary, List.of());
            double y = camera.getPosition().y;
            float angle = level.getTimeOfDay(partialTick);
            if (orbital != null) {
                SpaceStation station = orbital instanceof SpaceStation s ? s : null;
                return new StationScene(world, null, primary, List.of(), 0, 0, Vec3.ZERO, angle,
                        1, 0, false, station != null && station.isWarping(),
                        station == null ? Direction.NORTH : station.getForwardDirection(),
                        station == null ? 0 : station.getRotation(Direction.Axis.Y, time, partialTick),
                        station == null ? 0 : station.getRotation(Direction.Axis.X, time, partialTick),
                        station == null ? 0 : station.getRotation(Direction.Axis.Z, time, partialTick),
                        station == null ? 4 : station.getOrbitalDistance(), y, 0, null);
            }
            var parent = planet.getParentProperties();
            var children = planet.getChildPlanets().stream().map(manager::getPlanet)
                    .flatMap(java.util.Optional::stream).map(child -> body(child, primary, time)).toList();
            var sky = level.getSkyColor(camera.getPosition(), partialTick).multiply(world.skyColor)
                    .scale(passplease.advancedRocketry.client.PlanetVisuals.light(level, partialTick));
            float atmosphere = planet.getAtmosphereDensityAtHeight(y);
            return new StationScene(world, parent == null ? null : body(parent, primary, time), primary, children,
                    atmosphere, planet.getAtmosphereDensity(), sky, angle, level.getStarBrightness(partialTick),
                    level.getRainLevel(partialTick), level.isRainingAt(camera.getBlockPosition().above()),
                    false, Direction.NORTH, 0, 0, 0, 0, y, level.getLevelData().getHorizonHeight(level),
                    level.effects().getSunriseColor(angle, partialTick));
        }

        // 只携带旧算法原本读取的参数，防止新绘制器加载尚未迁移的 API/世界提供器。
        // 数据桥负责从真实业务对象生成快照；使用同一份客户端天体注册数据。
        protected record Star(Vec3 position, float size, float displayRadius, float separation,
                int temperature, Vec3 color, boolean blackHole, List<Star> subStars) {}
        protected record Body(String name, Vec3 position, ResourceLocation icon, ResourceLocation leoIcon,
                int orbitalDistance, int solarDistance, int rotationalPeriod, float gravity,
                double theta, double previousTheta, double phi, double rotationalPhi, double baseTheta,
                boolean moon, boolean starBody, boolean atmosphere, boolean gasGiant, boolean rings,
                boolean decorators, Vec3 skyColor, Vec3 ringColor, float planetViewSize, float solarViewSize,
                Star star, List<Body> children) {}
        protected record StationScene(Body world, Body parent, Star primary, List<Body> children,
                float atmosphere, int atmospherePercent, Vec3 skyColor, float celestialAngle,
                float starBrightness, float rainStrength, boolean rainingAbove,
                boolean warping, Direction forward, double yawTurns, double pitchTurns, double rollTurns,
                float stationDistance, double eyeY, double horizon, float[] sunriseColors) {}
        /** RenderPlanetarySky 的公共绘制层；旧 GL 显示列表改为 CPU 缓存顶点。 */
        protected static class Planetary {
            private static final List<double[]> STARS = Calculations.starVertices();
            protected static final ResourceLocation SUN = texture("env/sun.png");
            protected static final ResourceLocation BLACK_HOLE = texture("env/blackhole.png");
            protected static final ResourceLocation DISK = texture("env/accretiondisk.png");
            protected static final ResourceLocation RINGS = texture("planets/rings.png");
            protected static final ResourceLocation RING_SHADOW = texture("planets/ringshadow.png");
            protected static final ResourceLocation ATM_GLOW = texture("planets/atmglow.png");
            protected static final ResourceLocation ATMOSPHERE = texture("planets/atmosphere2.png");
            protected static final ResourceLocation ATMOSPHERE_LEO = texture("planets/atmosphereleo.png");
            protected static final ResourceLocation SHADOW = texture("planets/shadow.png");
            protected static final ResourceLocation RETICLE = texture("gui/recticle.png");

            protected void render(PoseStack pose, StationScene scene, float partialTick) {
                Vec3 sky = Calculations.atmosphericSkyColor(scene.skyColor, scene.atmospherePercent, scene.atmosphere);
                float rainAlpha = scene.atmosphere > 0 ? 1 - scene.rainStrength * (scene.atmosphere / 100F) : 1F;
                float starAlpha = Calculations.starBrightness(scene.starBrightness, rainAlpha, scene.atmosphere,
                        sky.x, sky.y, sky.z, scene.rainingAbove, scene.rainStrength);
                renderSkyPlane(pose, sky, 16);
                renderSunrise(pose, scene);
                pose.pushPose();
                try {
                    rotate(pose, -90, 0, 1, 0);
                    rotate(pose, scene.world.rotationalPhi, 0, 1, 0);
                    if (!scene.warping && scene.world.rings) renderLocalRings(pose, scene);
                    if (!scene.warping) rotateAroundAxis(pose, scene);
                    renderStars(pose, starAlpha, scene.atmosphere, scene.warping, scene.forward);
                    if (!scene.warping && !scene.world.starBody) drawStarAndSubStars(pose, scene.primary, scene.world.solarDistance,
                            Calculations.sunMultiplier(scene.atmosphere, scene.rainingAbove, scene.rainStrength));
                    if (!scene.warping) renderOrbitalBodies(pose, scene, partialTick);
                } finally { pose.popPose(); }
                renderHorizon(pose, scene);
            }

            protected void renderStars(PoseStack pose, float brightness, float atmosphere, boolean warp, Direction forward) {
                if (brightness <= 0) return;
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                if (warp) {
                    for (int i = -3; i < 5; i++) {
                        pose.pushPose();
                        double magnitude = Calculations.warpMagnitude(i, System.currentTimeMillis());
                        pose.translate(-forward.getStepZ() * magnitude, forward.getStepY() * magnitude,
                                forward.getStepX() * magnitude);
                        drawStarVertices(pose, brightness, brightness);
                        pose.popPose();
                    }
                } else {
                    drawStarVertices(pose, brightness, brightness);
                    if (atmosphere < 0.5F) {
                        pose.pushPose(); rotate(pose, -90, 0, 1, 0);
                        drawStarVertices(pose, brightness, brightness / 2F); pose.popPose();
                    }
                    if (atmosphere < 0.25F) {
                        pose.pushPose(); rotate(pose, 90, 0, 1, 0);
                        for (int i = 0; i < extraQuarterStarPasses(); i++) drawStarVertices(pose, brightness, brightness / 4F); pose.popPose();
                    }
                }
            }

            protected int extraQuarterStarPasses() { return 2; } // 原 PlanetarySky 的 +90 度分支绘制两次。

            private static void drawStarVertices(PoseStack pose, float brightness, float alpha) {
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                for (double[] vertex : STARS) buffer.addVertex(pose.last().pose(), (float)vertex[0], (float)vertex[1], (float)vertex[2])
                        .setColor(channel(brightness), channel(brightness), channel(brightness), channel(alpha));
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            }

            protected ResourceLocation getTextureForPlanet(Body body) { return body.icon; }
            protected ResourceLocation getTextureForPlanetLEO(Body body) { return body.leoIcon; }
            protected Direction getRotationAxis(Direction stationForward) { return Direction.EAST; }
            protected float getSkyRotationAmount(StationScene scene) { return scene.celestialAngle; }
            protected Vec3 getRotateAxis(StationScene scene) { return Vec3.atLowerCornerOf(getRotationAxis(scene.forward).getNormal()); }
            protected void rotateAroundAxis(PoseStack pose, StationScene scene) {
                Vec3 axis = getRotateAxis(scene); rotate(pose, getSkyRotationAmount(scene) * 360F, axis.x, axis.y, axis.z);
            }
            protected void rotateAroundAntiAxis(PoseStack pose, StationScene scene) {
                Vec3 axis = getRotateAxis(scene); rotate(pose, -getSkyRotationAmount(scene) * 360F, axis.x, axis.y, axis.z);
            }

            protected void renderPlanet(PoseStack pose, Body body, float distance, float alpha, double shadow,
                    float[] shadowColor, float shadowAlpha) {
                float size = 20F * Calculations.bodySizeMultiplier(distance) * (float)Math.pow(body.gravity, 0.4);
                renderPlanet2(pose, body, size, alpha, shadow, shadowColor, shadowAlpha);
            }
            protected void renderPlanet2(PoseStack pose, Body body, float size, float alpha, double shadow,
                    float[] shadowColor, float shadowAlpha) {
                renderPlanetPubHelper(pose, body, getTextureForPlanet(body), size * 0.2F, alpha, shadow, shadowColor, shadowAlpha);
            }

            protected static void renderPlanetPubHelper(PoseStack pose, Body body, ResourceLocation icon,
                    float size, float alpha, double shadow, float[] shadowColor, float shadowAlpha) {
                pose.pushPose();
                try {
                    pose.translate(0, -20, 0);
                    if (body.decorators) {
                        pose.pushPose(); rotate(pose, 90 - shadow * 180 / Math.PI, 0, 1, 0);
                        if (body.rings) {
                            // 原二维 helper 的 ringColor 取自 properties.skyColor，此处保留原行为。
                            quad(pose, RINGS, size * 1.4F, -20.01F, body.skyColor, alpha * 0.2F, false, 0, 1, 0, 1);
                            quad(pose, RING_SHADOW, size * 1.4F, -20.01F, Vec3.ZERO, alpha, false, 0, 1, 0, 1);
                        }
                        quad(pose, ATM_GLOW, size, -19.99F, WHITE, alpha, true, 0, 1, 0, 1);
                        pose.popPose();
                    }
                    quad(pose, icon, size, -20, WHITE, alpha, false, 0, 1, 0, 1);
                    if (body.decorators) {
                        if (body.atmosphere) quad(pose, ATMOSPHERE, size, -20, body.skyColor, alpha, true, 0, 1, 0, 1);
                        rotate(pose, 90 - shadow * 180 / Math.PI, 0, 1, 0);
                        quad(pose, SHADOW, size * 1.05F, -20.01F,
                                new Vec3(shadowColor[0], shadowColor[1], shadowColor[2]), shadowAlpha, false, 0, 1, 0, 1);
                    }
                } finally { pose.popPose(); }
            }

            protected void drawStarAndSubStars(PoseStack pose, Star star, int distance, float multiplier) {
                if (star == null) return;
                drawStar(pose, star, distance, multiplier);
                if (star.subStars == null || star.subStars.isEmpty()) return;
                pose.pushPose();
                try {
                    float phase = 360F / star.subStars.size();
                    for (Star child : star.subStars) {
                        rotate(pose, phase, 0, 1, 0); pose.pushPose();
                        rotate(pose, child.separation * Calculations.bodySizeMultiplier(distance), 1, 0, 0);
                        drawStar(pose, child, distance, multiplier); pose.popPose();
                    }
                } finally { pose.popPose(); }
            }

            protected void drawStar(PoseStack pose, Star star, int distance, float multiplier) {
                if (star == null) return;
                if (star.blackHole) drawBlackHole(pose, star.size, distance, false);
                else quad(pose, SUN, star.size * 15F * Calculations.bodySizeMultiplier(distance), 100,
                        star.color, Math.min(multiplier * 2F, 1F), true, 0, 1, 0, 1);
            }

            protected void drawBlackHole(PoseStack pose, float size, float distance, boolean stationView) {
                long now = System.currentTimeMillis();
                pose.pushPose();
                try {
                    if (stationView) rotate(pose, 180, 0, 0, 1);
                    pose.pushPose(); pose.translate(0, 100, 0);
                    rotate(pose, Calculations.blackHolePhase(now), 0, 1, 0);
                    float scale = Calculations.blackHoleScale(now); pose.scale(scale, scale, scale);
                    quad(pose, BLACK_HOLE, size * (stationView ? 2F : 2.5F) * Calculations.bodySizeMultiplier(distance),
                            0, ORANGE, 1, true, 0, 1, 0, 1); pose.popPose();
                    for (int i = 0; i < 3; i++) {
                        float speed = i * 1.01F + 1;
                        for (int layer = 0; layer < 3; layer++) {
                            pose.pushPose();
                            pose.translate(0, stationView ? 100 - layer * 0.1F + i * 50 : 100 - layer * 0.01F, 0);
                            rotate(pose, stationView ? 60 : 80, stationView ? 1 : -1, stationView ? 0 : 1, 0);
                            rotate(pose, Calculations.accretionRotation(now, speed, stationView, layer), 0, 1, 0);
                            float radius = size * (stationView ? new float[]{40, 30, 15}[layer] : new float[]{20, 15, 7.5F}[layer])
                                    * Calculations.bodySizeMultiplier(distance);
                            quad(pose, DISK, radius, 0, DISK_COLORS[layer], 1, true, 0, 1, 0, 1); pose.popPose();
                        }
                    }
                } finally { pose.popPose(); }
                // 不照搬旧 glClear(GL_DEPTH_BUFFER_BIT)：共享世界深度不能在此清除。
            }

            protected void renderOrbitalBodies(PoseStack pose, StationScene scene, float partialTick) {
                // 原枚举使用 value > threshold；恰好 800 仍不是 SUPERHIGHPRESSURE。
                if ((int)(100 * scene.atmosphere) > 800) return;
                float multiplier = Calculations.sunMultiplier(scene.atmosphere, scene.rainingAbove, scene.rainStrength);
                Vec3 sky = Calculations.atmosphericSkyColor(scene.skyColor, scene.atmospherePercent, scene.atmosphere);
                float[] shadowColor = {(float)sky.x, (float)sky.y, (float)sky.z};
                if (scene.world.moon && scene.parent != null) {
                    Body world = scene.world;
                    float theta = Calculations.parentPlanetTheta(world.rotationalPeriod, world.orbitalDistance,
                            scene.parent.gravity, world.theta, world.baseTheta);
                    pose.pushPose();
                    try {
                        rotate(pose, world.phi, 0, 0, 1); rotate(pose, theta, 1, 0, 0); rotateAroundAntiAxis(pose, scene);
                        if (scene.parent.rings) renderParentRings(pose, scene.parent, theta, world.theta, multiplier);
                        shadowColor = Calculations.shadowColor(scene.sunriseColors, shadowColor, sky,
                                scene.celestialAngle * 360, theta, multiplier);
                        renderPlanet(pose, scene.parent, world.orbitalDistance, multiplier,
                                Calculations.shadowRotation(world.phi, world.theta, false), shadowColor, scene.atmosphere >= 2 ? 0 : 1);
                    } finally { pose.popPose(); }
                }
                shadowColor[0] = 1.000001F * shadowColor[0]; // 保留旧初始化修正，未擅自删除。
                for (Body child : scene.children) {
                    float theta = Calculations.interpolatedTheta(child.theta, child.previousTheta, partialTick);
                    pose.pushPose();
                    try {
                        rotate(pose, child.phi, 0, 0, 1); rotate(pose, theta, 1, 0, 0);
                        shadowColor = Calculations.shadowColor(scene.sunriseColors, shadowColor, sky,
                                scene.celestialAngle * 360, theta, multiplier);
                        renderPlanet(pose, child, child.orbitalDistance, multiplier,
                                Calculations.shadowRotation(child.phi, child.theta, true), shadowColor, scene.atmosphere >= 2 ? 0 : 1);
                    } finally { pose.popPose(); }
                }
            }

            protected void renderSunrise(PoseStack pose, StationScene scene) {
                float[] colors = scene.sunriseColors;
                if (colors == null) return;
                pose.pushPose();
                try {
                    rotate(pose, 90, 1, 0, 0);
                    rotate(pose, Mth.sin(scene.celestialAngle * (float)Math.PI * 2) < 0 ? 180 : 0, 0, 0, 1);
                    rotate(pose, 90 - scene.world.rotationalPhi, 0, 0, 1);
                    RenderSystem.defaultBlendFunc(); RenderSystem.setShader(GameRenderer::getPositionColorShader);
                    BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
                    buffer.addVertex(pose.last().pose(),0,100,0).setColor(colors[0],colors[1],colors[2],colors[3]*scene.atmosphere);
                    for (int i=0;i<=16;i++) {
                        float angle=i*(float)Math.PI*2F/16;
                        buffer.addVertex(pose.last().pose(),Mth.sin(angle)*120F,Mth.cos(angle)*120F,-Mth.cos(angle)*40F*colors[3])
                                .setColor(colors[0],colors[1],colors[2],0F);
                    }
                    BufferUploader.drawWithShader(buffer.buildOrThrow());
                } finally { pose.popPose(); }
            }

            protected void renderSkyPlane(PoseStack pose, Vec3 color, float y) {
                RenderSystem.defaultBlendFunc(); RenderSystem.setShader(GameRenderer::getPositionColorShader);
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                Matrix4f matrix = pose.last().pose();
                float r = (float) color.x, g = (float) color.y, b = (float) color.z;
                for (int x = -384; x <= 384; x += 64) for (int z = -384; z <= 384; z += 64) {
                    buffer.addVertex(matrix, x, y, z).setColor(r, g, b, 1);
                    buffer.addVertex(matrix, x + 64, y, z).setColor(r, g, b, 1);
                    buffer.addVertex(matrix, x + 64, y, z + 64).setColor(r, g, b, 1);
                    buffer.addVertex(matrix, x, y, z + 64).setColor(r, g, b, 1);
                }
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            }

            protected void renderHorizon(PoseStack pose, StationScene scene) {
                double height=scene.eyeY-scene.horizon;
                if (height>=0) return;
                pose.pushPose(); pose.translate(0,12,0); renderSkyPlane(pose,Vec3.ZERO,-16); pose.popPose();
                float bottom=-(float)(height+65D);
                float[][] points={{-1,bottom,1},{1,bottom,1},{1,-1,1},{-1,-1,1},
                        {-1,-1,-1},{1,-1,-1},{1,bottom,-1},{-1,bottom,-1},
                        {1,-1,-1},{1,-1,1},{1,bottom,1},{1,bottom,-1},
                        {-1,bottom,-1},{-1,bottom,1},{-1,-1,1},{-1,-1,-1},
                        {-1,-1,-1},{-1,-1,1},{1,-1,1},{1,-1,-1}};
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                BufferBuilder buffer=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
                for(float[] p:points) buffer.addVertex(pose.last().pose(),p[0],p[1],p[2]).setColor(0F,0F,0F,1F);
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            }

            protected void renderLocalRings(PoseStack pose, StationScene scene) {
                float multiplier=Calculations.sunMultiplier(scene.atmosphere,scene.rainingAbove,scene.rainStrength);
                pose.pushPose();
                try {
                    rotate(pose,90,0,1,0); rotate(pose,70,1,0,0); pose.translate(0,-10,0);
                    quad(pose,RINGS,100,0,scene.world.ringColor,multiplier,true,0,1,0,1);
                } finally { pose.popPose(); }
                pose.pushPose();
                try {
                    rotate(pose,90,0,1,0); rotate(pose,70,1,0,0);
                    rotate(pose,scene.warping?0:scene.celestialAngle*360F,0,1,0); pose.translate(0,-10,0);
                    quad(pose,RING_SHADOW,100,0,Vec3.ZERO,multiplier,false,0,1,0,1);
                } finally { pose.popPose(); }
            }

            private void renderParentRings(PoseStack pose,Body parent,float theta,double orbitalTheta,float multiplier) {
                for(int layer=0;layer<2;layer++) {
                    pose.pushPose();
                    try {
                        rotate(pose,-theta+((float)(orbitalTheta*180F/Math.PI)%360F),1,0,0);
                        rotate(pose,90,0,1,0); rotate(pose,70,1,0,0); pose.translate(0,-10,50);
                        quad(pose,layer==0?RINGS:RING_SHADOW,100,0,layer==0?parent.ringColor:Vec3.ZERO,
                                layer==0?multiplier:1,layer==0,0,1,0,1);
                    } finally { pose.popPose(); }
                }
            }

        }

        /** RenderSpaceSky：轨道视角专用覆盖，和通用平面天体绘制分开。 */
        protected static final class Station extends Planetary {
            private float stationDistance;
            @Override protected void render(PoseStack pose, StationScene scene, float partialTick) {
                stationDistance = scene.stationDistance;
                super.render(pose, scene, partialTick);
            }

            @Override protected void renderOrbitalBodies(PoseStack pose, StationScene scene, float partialTick) {
                // 显示空间站直接环绕的天体，包括恒星和黑洞。
                renderPlanet(pose, scene.world, stationDistance, 1, 0, new float[]{1, 1, 1}, 1);
            }
            @Override protected ResourceLocation getTextureForPlanet(Body body) { return getTextureForPlanetLEO(body); }
            @Override protected Direction getRotationAxis(Direction stationForward) {
                return stationForward == null || stationForward.getAxis().isVertical() ? Direction.EAST : stationForward.getClockWise();
            }
            @Override protected void rotateAroundAxis(PoseStack pose, StationScene scene) {
                rotate(pose, scene.yawTurns * 360, 0, 1, 0);
                rotate(pose, scene.pitchTurns * 360, 1, 0, 0);
                rotate(pose, scene.rollTurns * 360, 0, 0, 1);
            }
            @Override protected void renderPlanet2(PoseStack pose, Body body, float ignoredSize, float alpha,
                    double shadow, float[] shadowColor, float shadowAlpha) {
                if (body.starBody) {
                    if (body.star != null && body.star.blackHole) drawBlackHole(pose, 10, stationDistance, true);
                    else if (body.star != null) quad(pose, SUN, body.star.size * 15F * Calculations.bodySizeMultiplier(stationDistance),
                            100, body.star.color, 1, true, 0, 1, 0, 1);
                    return;
                }
                float size = 100F * Calculations.bodySizeMultiplier(stationDistance);
                float offset = (float)(System.currentTimeMillis() / 1000000D % 1);
                var icon = getTextureForPlanet(body);
                var texture = Minecraft.getInstance().getTextureManager().getTexture(icon);
                texture.setBlurMipmap(true, false);
                try {
                    quad(pose, icon, size, -10, WHITE, alpha, false, offset, 1 + offset, offset, 1 + offset, true);
                } finally {
                    texture.restoreLastBlurMipmap();
                }
                if (!body.decorators) return;
                if (body.gasGiant || body.atmosphere) renderAtmosphere(pose, body, size);
            }
            private void renderAtmosphere(PoseStack pose, Body body, float size) {
                long time = System.currentTimeMillis();
                float u0 = (float)(time / 100000D % 1), u1 = u0 + 1, v0 = u0, v1 = u1;
                if (body.gasGiant) {
                    float longitude = (float)(net.minecraft.Util.getMillis() / 100000D % 1);
                    for (int i = 0; i < 6; i++) {
                        float x = longitude * (i - 6 / 4F), y = -longitude * i;
                        u0 = 0 + x; u1 = i + x; v0 = 0 + y; v1 = i + y;
                        atmospherePatches(pose, ATMOSPHERE_LEO, size, (float)(-10D + i * Calculations.atmosphereLayerScale(stationDistance)),
                                body.skyColor, 0.5F, true, u0, u1, v0, v1);
                    }
                } else atmospherePatches(pose, ATMOSPHERE_LEO, size, -10, WHITE, 0.5F, true, u0, u1, v0, v1);
                for (int i = 0; i < 5; i++) {
                    float height = (float)(Calculations.atmosphereLayerDistance(stationDistance)
                            + i * Calculations.atmosphereLayerScale(stationDistance));
                    coloredQuad(pose, size, height, body.skyColor, 0.08F);
                }
            }

        }

        private static final Vec3 WHITE = new Vec3(1, 1, 1);
        private static final Vec3 ORANGE = new Vec3(1, 0.5, 0.4);
        private static final Vec3[] DISK_COLORS = {ORANGE, new Vec3(0.8, 0.7, 0.4), new Vec3(0.2, 0.4, 1)};
        // 旧 glColor 会限制到 [0,1]；新版顶点颜色写入 byte 前须显式限制，避免大于1时溢出。
        private static float channel(double value) { return (float)Math.max(0,Math.min(value,1)); }
        private static ResourceLocation texture(String path) { return ResourceLocation.fromNamespaceAndPath(Constants.MODID, "textures/" + path); }
        private static void rotate(PoseStack pose, double degrees, double x, double y, double z) {
            pose.mulPose(new Quaternionf().rotationAxis((float)(degrees * Math.PI / 180), new org.joml.Vector3f((float)x, (float)y, (float)z).normalize()));
        }
        private static void useTexturedSkyShader(ResourceLocation texture) {
            if ((Planetary.BLACK_HOLE.equals(texture) || Planetary.DISK.equals(texture))
                    && PlanetRenderer.blackHoleShader != null)
                RenderSystem.setShader(() -> PlanetRenderer.blackHoleShader);
            else RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        }
        private static void quad(PoseStack pose, ResourceLocation texture, float size, float y, Vec3 color,
                float alpha, boolean additive, float u0, float u1, float v0, float v1) {
            quad(pose, texture, size, y, color, alpha, additive, u0, u1, v0, v1, false);
        }
        private static void quad(PoseStack pose, ResourceLocation texture, float size, float y, Vec3 color,
                float alpha, boolean additive, float u0, float u1, float v0, float v1, boolean opaque) {
            if (texture == null) return; // 数据桥未提供纹理时不伪造。
            useTexturedSkyShader(texture);
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.blendFunc(opaque ? GlStateManager.SourceFactor.ONE : GlStateManager.SourceFactor.SRC_ALPHA,
                    opaque ? GlStateManager.DestFactor.ZERO : additive ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            Matrix4f matrix = pose.last().pose();
            buffer.addVertex(matrix, -size, y, size).setUv(u0, v1).setColor(channel(color.x), channel(color.y), channel(color.z), channel(alpha));
            buffer.addVertex(matrix, size, y, size).setUv(u1, v1).setColor(channel(color.x), channel(color.y), channel(color.z), channel(alpha));
            buffer.addVertex(matrix, size, y, -size).setUv(u1, v0).setColor(channel(color.x), channel(color.y), channel(color.z), channel(alpha));
            buffer.addVertex(matrix, -size, y, -size).setUv(u0, v0).setColor(channel(color.x), channel(color.y), channel(color.z), channel(alpha));
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        }
        private static void atmospherePatches(PoseStack pose,ResourceLocation texture,float size,float y,Vec3 color,
                float alpha,boolean additive,float u0,float u1,float v0,float v1) {
            for(float[] r:new float[][]{{-size,-size,0,0},{0,0,size,size},{-size,0,0,size},{0,-size,size,0}}) {
                useTexturedSkyShader(texture); RenderSystem.setShaderTexture(0,texture);
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                        additive?GlStateManager.DestFactor.ONE:GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                BufferBuilder buffer=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
                Matrix4f m=pose.last().pose();
                buffer.addVertex(m,r[0],y,r[3]).setUv(u0,v1).setColor(channel(color.x),channel(color.y),channel(color.z),channel(alpha));
                buffer.addVertex(m,r[2],y,r[3]).setUv(u1,v1).setColor(channel(color.x),channel(color.y),channel(color.z),channel(alpha));
                buffer.addVertex(m,r[2],y,r[1]).setUv(u1,v0).setColor(channel(color.x),channel(color.y),channel(color.z),channel(alpha));
                buffer.addVertex(m,r[0],y,r[1]).setUv(u0,v0).setColor(channel(color.x),channel(color.y),channel(color.z),channel(alpha));
                BufferUploader.drawWithShader(buffer.buildOrThrow());
            }
        }
        private static void coloredQuad(PoseStack pose, float size, float y, Vec3 color, float alpha) {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Matrix4f m = pose.last().pose();
            for (float[] p : new float[][]{{-size,y,size},{size,y,size},{size,y,-size},{-size,y,-size}})
                buffer.addVertex(m,p[0],p[1],p[2]).setColor(channel(color.x),channel(color.y),channel(color.z),channel(alpha));
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        }

        /** 原公式的纯计算部分；不调用旧 GL、不加载旧 Provider/LibVulpes。 */
        protected static final class Calculations {
            private Calculations() {}
            static List<double[]> starVertices() {
                java.util.ArrayList<double[]> vertices = new java.util.ArrayList<>();
                java.util.Random random = new java.util.Random(10842L);
                for (int i = 0; i < 2000; ++i) {
                    double d0=random.nextFloat()*2F-1F, d1=random.nextFloat()*2F-1F, d2=random.nextFloat()*2F-1F;
                    double d3=0.15F+random.nextFloat()*0.1F, d4=d0*d0+d1*d1+d2*d2;
                    if (d4 < 1D && d4 > 0.01D) {
                        d4=1D/Math.sqrt(d4); d0*=d4; d1*=d4; d2*=d4;
                        double d5=d0*100D,d6=d1*100D,d7=d2*100D,d8=Math.atan2(d0,d2),d9=Math.sin(d8),d10=Math.cos(d8);
                        double d11=Math.atan2(Math.sqrt(d0*d0+d2*d2),d1),d12=Math.sin(d11),d13=Math.cos(d11);
                        double d14=random.nextDouble()*Math.PI*2D,d15=Math.sin(d14),d16=Math.cos(d14);
                        for (int j=0;j<4;++j) {
                            double d17=0D,d18=((j&2)-1)*d3,d19=((j+1&2)-1)*d3;
                            double d20=d18*d16-d19*d15,d21=d19*d16+d18*d15,d22=d20*d12+d17*d13;
                            double d23=d17*d12-d20*d13,d24=d23*d9-d21*d10,d25=d21*d9+d23*d10;
                            vertices.add(new double[]{d5+d24,d6+d22,d7+d25});
                        }
                    }
                }
                return List.copyOf(vertices);
            }
            static float bodySizeMultiplier(float distance) { return 100F / distance; }
            static double distance(double ax,double ay,double az,double bx,double by,double bz) {
                double x=ax-bx,y=ay-by,z=az-bz; return Math.sqrt(x*x+y*y+z*z);
            }
            static float interpolatedTheta(double theta,double previous,float partial) {
                return (float)((partial*theta+(1-partial)*previous)*180F/Math.PI);
            }
            static double moonOrbitalPeriod(float distance,float mass) { return 8D*Math.pow(Math.pow(distance/100D,3)/mass,0.5D); }
            static float parentPlanetTheta(int rotationPeriod,int distance,float mass,double theta,double baseTheta) {
                float degrees=(float)(theta*180/Math.PI);
                float position=(((float)(moonOrbitalPeriod(distance,mass)*24000)/rotationPeriod)-1)*degrees;
                return (position+(float)(baseTheta*180/Math.PI))%360;
            }
            static double shadowRotation(double phi,double theta,boolean child) {
                float angle=(float)(phi*Math.PI/180F);
                double x=(child?-1:1)*Mth.sin(angle)*Mth.cos((float)theta), y=(child?1:-1)*Mth.sin((float)theta);
                return -Math.PI/2F+Math.atan2(x,y)-(theta-Math.PI)*Mth.sin(angle)+(child?Math.PI:0);
            }
            static float sunMultiplier(float atmosphere,boolean raining,float rain) {
                return (2-atmosphere)/2F*(raining?1-rain:1);
            }
            static float starBrightness(float worldStars,float rainAlpha,float atmosphere,double r,double g,double b,boolean raining,float rain) {
                float value=worldStars*rainAlpha+((atmosphere==0||(r<0.09&&g<0.09&&b<0.09))?1:0)-(atmosphere>1?atmosphere-1:0);
                return raining?value*(1-rain):value;
            }
            static Vec3 atmosphericSkyColor(Vec3 sky,int pressure,float atmosphere) {
                if (pressure<1) return Vec3.ZERO;
                double power=Math.sqrt(Math.max(atmosphere,0.81));
                return new Vec3((float)Math.pow((float)sky.x,power),(float)Math.pow((float)sky.y,power),(float)Math.pow((float)sky.z,power));
            }
            static double warpMagnitude(int layer,long now) { return layer*-100+((now+50)%2000)/20F; }
            static float blackHolePhase(long now) { return -(now%3600)/3600F*360F; }
            static float blackHoleScale(long now) { return 1+(float)Math.sin(-(now%3600)/3600F*3.14)*0.1F; }
            static double atmosphereLayerDistance(float distance) { return -5D-4*distance/200D; }
            static double atmosphereLayerScale(float distance) { return 1D-0.9*distance/200D; }
            static double stellarBrightness(float size,int temperature,int distance,boolean onlyBlackHoles) {
                float temp=temperature/100F,radius=distance/100F;
                return (onlyBlackHoles?0.25F:1F)*((Math.pow(size,2)*Math.pow(temp,4))/Math.pow(radius,2));
            }
            static float accretionRotation(long now,float speed,boolean station,int layer) {
                if(station) {
                    if(layer==0)return (now%(int)(360*360*speed))/(360F*speed);
                    if(layer==1)return (now%(int)(360*200*speed))/(200F*speed);
                    return (now%(int)(36000*speed))/(100F*speed);
                }
                if(layer==0)return (now%(int)(speed*36000))/(100F*speed);
                if(layer==1)return (now%(int)(speed*360*50))/(50F*speed);
                return (now%(int)(speed*360*25))/(25F*speed);
            }
            static float[] shadowColor(float[] sunrise,float[] previous,Vec3 sky,float celestial,float theta,float multiplier) {
                if(sunrise!=null&&((180<celestial&&celestial<360-theta)||(180>celestial&&celestial<360-theta)))
                    return new float[]{(float)sky.x,(float)sky.y,(float)sky.z};
                if(sunrise!=null&&(theta<105||theta>255))return new float[]{
                        sunrise[0]*(1-multiplier)+(float)sky.x*multiplier,
                        sunrise[1]*(1-multiplier)+(float)sky.y*multiplier,
                        sunrise[2]*(1-multiplier)+(float)sky.z*multiplier};
                return previous;
            }
            // 旧 anaglyph 选项在新版已移除；只保留原颜色公式，不擅自增加新的客户端设置。
            static float[] anaglyph(float r,float g,float b) {
                return new float[]{(r*30F+g*59F+b*11F)/100F,(r*30F+g*70F)/100F,(r*30F+b*70F)/100F};
            }
            static double perceivedBrightness(double brightness) { return Math.pow(1.5,Math.log10(brightness)/Math.log10(2)); }
            static double[][] crossHairVertices(double x,double y,double z,float size,float rx,float rz,float ryz,float rxy,float rxz) {
                // 对应旧 rotationX, rotationXZ, rotationZ, rotationYZ, rotationXY，顺序保持原样。
                double px=(float)x,py=(float)y,pz=(float)z;
                return new double[][]{{px+(-rx*size-rxy*size),py+(-rz*size),pz+(-ryz*size-rxz*size)},
                        {px+(-rx*size+rxy*size),py+(rz*size),pz+(-ryz*size+rxz*size)},
                        {px+(rx*size+rxy*size),py+(rz*size),pz+(ryz*size+rxz*size)},
                        {px+(rx*size-rxy*size),py+(-rz*size),pz+(ryz*size-rxz*size)}};
            }
        }
    }
}
