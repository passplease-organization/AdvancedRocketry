package passplease.advancedRocketry.client;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.ParticleStatus;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.dimension.DimensionManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill;

/** 客户端按游戏刻发射粒子，音源跟随实体或发射口，不依赖渲染帧率。 */
@EventBusSubscriber(modid = Constants.MODID, value = Dist.CLIENT)
public final class EngineEffects {
    private EngineEffects() {}

    @SubscribeEvent
    public static void gauges(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof RocketEntity rocket)) return;
        var gui = event.getGuiGraphics();
        var config = ARConfiguration.getCurrentConfig();
        int orbit = DimensionManager.SPACE_STATION.equals(rocket.level().dimension())
                ? config.stationClearanceHeight : config.orbit;
        int ground = rocket.level().getSeaLevel();
        double altitude = Math.clamp((rocket.getY() - ground) / Math.max(1, orbit - ground), 0, 1);
        double speed = Math.clamp(rocket.getDeltaMovement().y, -1, 1);
        int fuel = 68 * rocket.fuelPercent() / 100;
        float scale = Math.min(1, (gui.guiHeight() - 2) / 252f);
        gui.pose().pushPose();
        gui.pose().scale(scale, scale, 1);
        gui.blit(JetpackClient.HUD, 0, 0, 0, 0, 17, 252);
        gui.blit(JetpackClient.HUD, 3, 8 + (int)(79 * (1 - altitude)), 17, 0, 6, 6);
        gui.blit(JetpackClient.HUD, 3, 94 + (int)(34.5 * (1 - speed)), 17, 0, 6, 6);
        if (fuel > 0) gui.blit(JetpackClient.HUD, 3, 242 - fuel, 17, 75 - fuel, 3, fuel);
        gui.pose().popPose();
        var message = rocket.countdownSeconds() > 0
                ? Component.translatable("message.advancedrocketry.flight.countdown", rocket.countdownSeconds())
                : rocket.phaseLabel();
        gui.drawCenteredString(mc.font, message, gui.guiWidth() / 2, gui.guiHeight() / 12, 0xffffff);
    }

    public static void rocket(RocketEntity rocket) {
        var mc = Minecraft.getInstance();
        var level = rocket.level();
        if (level != mc.level || rocket.nozzles().isEmpty()) return;
        Loop.ensure(rocket, VentEffects.ROCKET.get(), SoundSource.NEUTRAL);
        var setting = mc.options.particles().get();
        if (setting == ParticleStatus.MINIMAL) return;
        Direction nozzle = rocket.collectorDirection() == null ? Direction.DOWN : rocket.collectorDirection();
        double speed = nozzle == Direction.DOWN ? .75 : .15;
        boolean smoke = setting == ParticleStatus.ALL && rocket.emitsSmoke() && level.getGameTime() % 10 == 0;
        var random = level.random;
        var outlets = rocket.nozzles();
        // 大型火箭轮换采样，限制长寿命烟团和每刻的粒子数量。
        int groups = (outlets.size() + 7) / 8;
        int first = smoke ? (int)(level.getGameTime() / 10 % groups) * 8
                : (int)(level.getGameTime() * 32 % outlets.size());
        for (int j = 0; j < Math.min(32, outlets.size()); j++) {
            int i = (first + j) % outlets.size();
            var pos = outlets.get(i);
            double x = rocket.getX() + pos.getX() + .5 - rocket.size().getX() * .5 + nozzle.getStepX() * .5;
            double y = rocket.getY() + pos.getY() + .5 + nozzle.getStepY() * .5;
            double z = rocket.getZ() + pos.getZ() + .5 - rocket.size().getZ() * .5 + nozzle.getStepZ() * .5;
            if (smoke && i / 8 == level.getGameTime() / 10 % groups)
                level.addParticle(VentEffects.EXHAUST.get(), x, y, z, 0, 0, 0);
            for (int n = 0; n < (setting == ParticleStatus.ALL ? 4 : 1); n++) {
                double dx = nozzle.getStepX() == 0 ? (random.nextFloat() - .5) / 8 : speed * nozzle.getStepX();
                double dy = nozzle.getStepY() == 0 ? (random.nextFloat() - .5) / 8 : speed * nozzle.getStepY();
                double dz = nozzle.getStepZ() == 0 ? (random.nextFloat() - .5) / 8 : speed * nozzle.getStepZ();
                level.addParticle(VentEffects.FLAME.get(), x, y, z, dx, dy, dz);
            }
        }
    }

    public static void drill(TileOrbitalLaserDrill drill) {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || level != drill.getLevel() || !drill.hasModel()) return;
        Loop.ensure(drill, VentEffects.DRILL.get(), SoundSource.BLOCKS);
        var setting = mc.options.particles().get();
        if (setting == ParticleStatus.MINIMAL) return;
        var pos = drill.emitter();
        var random = level.random;
        for (int i = 0; i < (setting == ParticleStatus.ALL ? 5 : 1); i++) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + .5, pos.getY() - .1, pos.getZ() + .5,
                    (random.nextFloat() - .5) * .35, -random.nextFloat() * .5, (random.nextFloat() - .5) * .35);
        }
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private static final Map<Object, Loop> playing = new WeakHashMap<>();
        private final WeakReference<Object> owner;

        private Loop(Object source, SoundEvent sound, SoundSource category) {
            super(sound, category, RandomSource.create());
            owner = new WeakReference<>(source);
            looping = true;
            delay = 0;
            tick();
        }

        static void ensure(Object source, SoundEvent sound, SoundSource category) {
            var mc = Minecraft.getInstance();
            if (mc.options.getSoundSourceVolume(category) <= 0 || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0)
                return;
            var manager = mc.getSoundManager();
            var old = playing.get(source);
            if (old != null && !old.isStopped() && manager.isActive(old)) return;
            var loop = new Loop(source, sound, category);
            playing.put(source, loop);
            if (!loop.isStopped()) manager.play(loop);
        }

        @Override public void tick() {
            var level = Minecraft.getInstance().level;
            var source = owner.get();
            if (source instanceof RocketEntity rocket && !rocket.isRemoved() && rocket.level() == level
                    && rocket.engineVolume() > 0) {
                x = rocket.getX(); y = rocket.getY(); z = rocket.getZ();
                volume = rocket.engineVolume();
                double vertical = rocket.getDeltaMovement().y;
                pitch = (volume + 1) * .6f + .4f * (1 + (float)Math.abs(rocket.returning() ? vertical / 5 : 1 - vertical));
            } else if (source instanceof TileOrbitalLaserDrill drill && !drill.isRemoved() && drill.getLevel() == level
                    && drill.hasModel() && drill.isActive()) {
                var pos = drill.emitter();
                x = pos.getX() + .5; y = pos.getY() + .5; z = pos.getZ() + .5;
                volume = 1;
                pitch = .7f;
            } else stop();
        }
    }
}
