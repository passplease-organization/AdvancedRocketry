package passplease.advancedRocketry.atmosphere;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.network.AtmosphereExposurePayload;

/** 客户端同步完整 long 参数，而不是只同步 Type 或预设名称。 */
public final class AtmosphereExposure {
    private AtmosphereExposure() {}
    public record State(Optional<AtmosphereType.Holder> environment, long warningTime) {}
    private static final State EMPTY = new State(Optional.empty(), Long.MIN_VALUE);
    private static State clientState = EMPTY;
    public static State clientState() { return clientState; }
    public static void resetClient() { clientState = EMPTY; }

    public static void receive(long atmosphere, boolean warning, long gameTime) {
        if (atmosphere == AtmosphereHandler.EMPTY_ATMOSPHERE_DATA) {
            resetClient();
            return;
        }
        try {
            var decoded = AtmosphereHandler.getAtmosphereHolder(atmosphere);
            clientState = decoded instanceof AtmosphereType.Holder holder
                    ? new State(Optional.of(holder), warning ? gameTime : Long.MIN_VALUE)
                    : EMPTY;
        } catch (IllegalArgumentException invalid) {
            resetClient();
        }
    }

    public static void notifyPlayer(LivingEntity entity, AtmosphereType.Holder holder) {
        if (!(entity instanceof ServerPlayer player)) return;
        // 沿用旧版会发送暴露警告的组合；普通高压和有氧高温只同步状态。
        if (holder.oxygen() != AtmosphereType.Oxygen.NORMAL
                || holder.pressure() == AtmosphereType.Pressure.SUPER_HIGH) {
            PacketDistributor.sendToPlayer(player,
                    new AtmosphereExposurePayload(holder.toLong(), true));
        }
    }
}
