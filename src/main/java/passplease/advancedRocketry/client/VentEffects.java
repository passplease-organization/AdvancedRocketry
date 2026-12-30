package passplease.advancedRocketry.client;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.entity.fx.FxElectricArc;
import passplease.advancedRocketry.entity.fx.MachineParticle;
import passplease.advancedRocketry.entity.fx.RocketFx;
import passplease.advancedRocketry.entity.fx.LaserImpactFx;
import passplease.advancedRocketry.entity.fx.OxygenCloudFX;
import passplease.advancedRocketry.entity.fx.OxygenTraceFX;

/** 通风口效果的公共注册入口；客户端 provider 隔离加载。 */
public final class VentEffects {
    private VentEffects() {}
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Constants.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Constants.MODID);
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET = sound("combustionrocket");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRILL = sound("laserdrill");
    public static final DeferredHolder<SoundEvent, SoundEvent> CHART = sound("buttonblipa");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Constants.MODID, name)));
    }

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LASER_HEAT =
            PARTICLES.register("laser_heat", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LASER_SPARK =
            PARTICLES.register("laser_spark", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLAME =
            PARTICLES.register("rocket_flame", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SMALL_FLAME =
            PARTICLES.register("small_rocket_flame", () -> new SimpleParticleType(false));

    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRIC_SHOCK_SMALL = SOUNDS.register("electricshocksmall",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "electricshocksmall")));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ARC =
            PARTICLES.register("arc", () -> new SimpleParticleType(false));
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_HISS = SOUNDS.register("airhissloop",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "airhissloop")));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRACE =
            PARTICLES.register("oxygen_trace", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CLOUD =
            PARTICLES.register("oxygen_cloud", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PUMP_FLOW =
            PARTICLES.register("pump_flow", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GRAVITY =
            PARTICLES.register("gravity_ring", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> INTAKE =
            PARTICLES.register("rocket_smoke_inverse", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EXHAUST =
            PARTICLES.register("rocket_smoke", () -> new SimpleParticleType(false));

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        if (FMLEnvironment.dist == Dist.CLIENT) Client.register(bus);
    }

    private static final class Client {
        private static void register(IEventBus bus) { bus.addListener(Client::providers); }
        private static void providers(RegisterParticleProvidersEvent event) {
            event.registerSpriteSet(LASER_HEAT.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new LaserImpactFx(level, x, y, z, dx, dy, dz, sprites, true));
            event.registerSpriteSet(LASER_SPARK.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new LaserImpactFx(level, x, y, z, dx, dy, dz, sprites, false));
            event.registerSpriteSet(FLAME.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new RocketFx(level, x, y, z, dx, dy, dz, sprites, 1));
            event.registerSpriteSet(SMALL_FLAME.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new RocketFx(level, x, y, z, dx, dy, dz, sprites, .25f));
            event.registerSpriteSet(ARC.get(), sprites -> (type, level, x, y, z, size, dy, dz) ->
                    new FxElectricArc(level, x, y, z, size, sprites));
            event.registerSpriteSet(GRAVITY.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new MachineParticle(level, x, y, z, dx, dy, dz, sprites, MachineParticle.Effect.GRAVITY));
            event.registerSpriteSet(INTAKE.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new MachineParticle(level, x, y, z, dx, dy, dz, sprites, MachineParticle.Effect.INTAKE));
            event.registerSpriteSet(EXHAUST.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                    new MachineParticle(level, x, y, z, dx, dy, dz, sprites, MachineParticle.Effect.EXHAUST));
            event.registerSpriteSet(PUMP_FLOW.get(), sprites -> {
                passplease.advancedRocketry.entity.fx.InverseTrailFluid.registerSprites(sprites);
                return (type, level, x, y, z, dx, dy, dz) -> new passplease.advancedRocketry.entity.fx.InverseTrailFluid(
                        level,x,y,z,x+dx,y+dy,z+dz,0xffffff,sprites);
            });
            event.registerSpriteSet(TRACE.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new OxygenTraceFX(level, x, y, z, dx, dy, dz, sprites));
            event.registerSpriteSet(CLOUD.get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new OxygenCloudFX(level, x, y, z, dx, dy, dz, sprites));
        }
    }
}
