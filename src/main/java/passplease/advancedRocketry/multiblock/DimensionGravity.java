package passplease.advancedRocketry.multiblock;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.dimension.DimensionManager;

/** data/<dimension namespace>/advancedrocketry/gravity/<dimension path>.json */
public final class DimensionGravity extends SimpleJsonResourceReloadListener {
    private Map<ResourceLocation, Float> values = Map.of();

    public DimensionGravity() { super(new Gson(), "advancedrocketry/gravity"); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, Float> next = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                var value = json.getAsJsonObject().getAsJsonPrimitive("gravity");
                if (value != null && value.isNumber() && Float.isFinite(value.getAsFloat()) && value.getAsFloat() >= 0) {
                    next.put(id, value.getAsFloat());
                    return;
                }
            } catch (RuntimeException e) {
                LogUtils.getLogger().error("Cannot read gravity for {}", id, e);
                return;
            }
            LogUtils.getLogger().error("Invalid gravity for {}", id);
        });
        values = Map.copyOf(next);
    }

    /** 行星有位置相关的重力。未绑定的第三方维度沿用数据包配置。 */
    public int status(Level level, BlockPos pos, float maximum) {
        if (maximum == 0) return 0;
        var planet = DimensionManager.surfacePlanet(level);
        if (planet == null) return status(level.dimension().location(), maximum);
        return planet.getGravitationalMultiplier(level, pos) < maximum ? 0 : 1;
    }

    public int status(ResourceLocation dimension, float maximum) {
        if (maximum == 0) return 0;
        Float gravity = values.get(dimension);
        if (gravity == null) return 2;
        return gravity < maximum ? 0 : 1;
    }
}
