package passplease.advancedRocketry.Mixin;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerPlayer.class)
public interface RespawnAccess {
    @Invoker("findRespawnAndUseSpawnBlock")
    static Optional<ServerPlayer.RespawnPosAngle> advancedrocketry$respawn(
            ServerLevel level, BlockPos pos, float angle, boolean forced, boolean keepCharge) {
        throw new AssertionError();
    }
}
