package passplease.advancedRocketry.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;

public final class EntityRegister {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Constants.MODID);

    public static final DeferredHolder<EntityType<?>,EntityType<EntityDummy>> DUMMY = ENTITIES.register("dummy",() ->
            EntityType.Builder.<EntityDummy>of(EntityDummy::new, MobCategory.MISC)
                    .sized(0.1F, 0.0F)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .noSave()
                    .fireImmune()
                    .build(Constants.MODID + ":dummy"));

    public static final DeferredHolder<EntityType<?>, EntityType<EntityHoverCraft>> HOVERCRAFT =
            ENTITIES.register("hovercraft", () -> EntityType.Builder.<EntityHoverCraft>of(EntityHoverCraft::new, MobCategory.MISC)
                    .sized(2.5F, 1F).clientTrackingRange(4).updateInterval(1)
                    .build(Constants.MODID + ":hovercraft"));

    public static final DeferredHolder<EntityType<?>, EntityType<RocketEntity>> ROCKET = ENTITIES.register("rocket", () ->
            EntityType.Builder.<RocketEntity>of(RocketEntity::new, MobCategory.MISC)
                    .sized(1, 1).clientTrackingRange(8).updateInterval(3).fireImmune().noSummon()
                    .build(Constants.MODID + ":rocket"));

    public static final DeferredHolder<EntityType<?>, EntityType<EntityElevatorCapsule>> ELEVATOR_CAPSULE =
            ENTITIES.register("elevator_capsule", () -> EntityType.Builder.<EntityElevatorCapsule>of(
                    EntityElevatorCapsule::new, MobCategory.MISC)
                    .sized(3, .2F).clientTrackingRange(8).updateInterval(1).fireImmune().noSummon()
                    .build(Constants.MODID + ":elevator_capsule"));

    private static void fuelCapability(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ENTITY, ROCKET.get(),
                (rocket, side) -> rocket.propulsion());
    }

    public static void register(IEventBus modBus){
        ENTITIES.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(passplease.advancedRocketry.rocket.RocketFuels::register);
        modBus.addListener(EntityRegister::fuelCapability);
    }
}
