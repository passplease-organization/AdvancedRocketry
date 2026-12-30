package passplease.advancedRocketry.Mixin.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import passplease.advancedRocketry.block.AtmospherePumpkin;

@Mixin(Blocks.class)
public abstract class JackOLanternMixin {
    @Redirect(method = "<clinit>", at = @At(value = "NEW", target = "net/minecraft/world/level/block/CarvedPumpkinBlock"), require = 1)
    private static CarvedPumpkinBlock advancedRocketry$lamp(BlockBehaviour.Properties properties) {
        return new AtmospherePumpkin(properties);
    }
}
