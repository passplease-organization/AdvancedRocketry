package passplease.advancedRocketry.dimension;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import passplease.advancedRocketry.api.Constants;

/** 临时实体覆盖随实体同步，不写入行星存档，也不修改原版重力属性。 */
public final class EntityGravity {
    private static final AttachmentType<Float> MULTIPLIER = AttachmentType.builder(() -> 0f)
            .sync(ByteBufCodecs.FLOAT).build();

    private EntityGravity() {}

    static void register(IEventBus bus) {
        var types = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Constants.MODID);
        types.register("gravity_multiplier", () -> MULTIPLIER);
        types.register(bus);
    }

    public static float multiplier(Entity entity) {
        Float value = entity.getExistingDataOrNull(MULTIPLIER);
        return value == null ? 0 : value;
    }

    public static void set(Entity entity, float value) {
        if (entity.level().isClientSide || !Float.isFinite(value) || value < 0)
            throw new IllegalArgumentException("Expected a finite nonnegative server gravity multiplier");
        if (value == 0) entity.removeData(MULTIPLIER);
        else entity.setData(MULTIPLIER, value);
    }
}
