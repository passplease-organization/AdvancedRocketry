package passplease.advancedRocketry.mission;

import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.util.AsteroidDefinition;

public final class MissionOreMining extends MissionResourceCollection {
    public static final ResourceLocation TYPE = ResourceLocation.parse("advancedrocketry:asteroidminer");
    MissionOreMining(DimensionManager manager, long id) { super(manager, id); }
    @Override public ResourceLocation getType() { return TYPE; }

    public static ResourceLocation target(ItemStack stack) {
        var chip = ItemRegister.ASTEROID_CHIP.get();
        if (!stack.is(chip) || chip.getUUID(stack) == null || chip.getType(stack) == null) return null;
        return ResourceLocation.tryParse(chip.getType(stack));
    }

    public static AsteroidDefinition definition(ServerLevel world, ItemStack stack) {
        var id = target(stack);
        return id == null ? null : world.registryAccess().registryOrThrow(AsteroidDefinition.KEY).get(id);
    }

    public static double ticks(AsteroidDefinition type, float power) {
        return type.timeMultiplier() * ARConfiguration.getCurrentConfig().asteroidMiningTimeMult
                * (power == 0 ? 36000 : 360 / power);
    }

    static void load(Iterable<IItemHandler> holds, ItemStack stack) {
        for (var hold : holds) {
            stack = ItemHandlerHelper.insertItemStacked(hold, stack, false);
            if (stack.isEmpty()) break;
        }
    }

    @Override protected void collect(ServerLevel world, RocketEntity rocket) {
        var stack = rocket.missionChip();
        var item = ItemRegister.ASTEROID_CHIP.get();
        var type = definition(world, stack);
        if (type == null) return;
        long seed = item.getUUID(stack);
        var random = new Random(seed ^ getId());
        int max = item.getMaxData(stack);
        if (rocket.stats().drillingPower() > 0 && max > 0 && item.getAmount(stack, Research.DISTANCE) > random.nextDouble() * max) {
            var holds = rocket.inventories().values();
            for (var entry : type.resolve(target(stack)).getHarvest(seed)) {
                var ore = entry.stack;
                if (item.getAmount(stack, Research.COMPOSITION) >= random.nextDouble() * max)
                    ore.setCount((int)(ore.getCount() * 1.25f));
                if (item.getAmount(stack, Research.MASS) >= random.nextDouble() * max)
                    ore.setCount((int)(ore.getCount() * 1.25f));
                if (!ore.isEmpty()) load(holds, ore);
            }
        }
        rocket.clearAsteroidChip();
    }
}
