package passplease.advancedRocketry.Mixin.block;

import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereDetector;
import passplease.advancedRocketry.atmosphere.AtmospherePosition;
import passplease.advancedRocketry.atmosphere.Combustion;

@Mixin({TorchBlock.class, LanternBlock.class, AbstractCandleBlock.class, CampfireBlock.class, FireBlock.class})
public abstract class AtmosphereLightsMixin implements IAtmosphereDetector {
    // 外部模组继承原版照明类时仍能通过名单选择脱落。显式覆写接口的子类自行决定。
    @Override public boolean shouldDestroyInAtmosphere(AtmospherePosition position, BlockState state,
                                                       IAtmosphere.IAtmosphereHolder atmosphere) {
        var namespace = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
        return !namespace.equals("minecraft") && !namespace.equals(passplease.advancedRocketry.api.Constants.MODID)
                && passplease.advancedRocketry.atmosphere.TorchRules.listed(position.level(), state)
                && atmosphere instanceof passplease.advancedRocketry.atmosphere.AtmosphereType.Holder holder
                && !holder.allowsCombustion();
    }

    @Override public void onAtmosphereReview(AtmospherePosition position, BlockState state, IAtmosphere.IAtmosphereHolder atmosphere) {
        Combustion.review(position, state, atmosphere);
    }
}
