package passplease.advancedRocketry.mission;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.IIntake;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.entity.RocketEntity;

public final class MissionGasCollection extends MissionResourceCollection {
    public static final ResourceLocation TYPE = ResourceLocation.parse("advancedrocketry:gasmining");
    MissionGasCollection(DimensionManager manager, long id) { super(manager, id); }
    @Override public ResourceLocation getType() { return TYPE; }

    private static int intake(RocketEntity rocket) {
        int power = 0;
        for (var part : rocket.parts())
            if (part.state().getBlock() instanceof IIntake inlet) power += inlet.getIntakeAmt(part.state());
        return power;
    }

    public static double ticks(RocketEntity rocket) {
        long capacity = 0;
        for (var tank : rocket.tanks().values()) capacity += tank.getTankCapacity(0);
        int power = intake(rocket);
        return (power <= 0 ? 360 : (long)(2 * (capacity / (float)power))) * ARConfiguration.getCurrentConfig().gasCollectionMult;
    }

    @Override protected void collect(ServerLevel level, RocketEntity rocket) {
        rocket.propulsion().empty();
        if (intake(rocket) <= 0 || rocket.missionGas() == null) return;
        BuiltInRegistries.FLUID.getOptional(rocket.missionGas()).ifPresent(gas -> {
            for (var tank : rocket.tanks().values())
                tank.fill(new FluidStack(gas, 64000), IFluidHandler.FluidAction.EXECUTE);
        });
    }
}
