package passplease.advancedRocketry.rocket;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.stations.SpaceStation;

/** Shared chart coordinates. A null focus denotes the stellar overview. */
public final class StarChart {
    private StarChart() {}
    public record Node(IOrbitable body, double x, double z) {}

    public static boolean visible(Level level, BlockPos pos, IOrbitable body) {
        if (!(body instanceof Planet planet)) return true;
        if (!ARConfiguration.getCurrentConfig().planetsMustBeDiscovered || planet.isKnown()) return true;
        if (DimensionManager.get(level).getEffectiveBody(level.dimension(), pos).orElse(null) == planet) return true;
        return SpaceStation.at(level, pos).map(s -> s.isPlanetKnown(planet)).orElse(false);
    }

    public static IOrbitable parent(IOrbitable body) {
        if (body instanceof Planet p) return p.isMoon() ? p.getParentProperties() : p.getStar();
        if (body instanceof StellarBody star) return star.getParentStar();
        return null;
    }

    public static IOrbitable visibleParent(Level level, BlockPos pos, IOrbitable body) {
        var ancestor = parent(body);
        while (ancestor != null && !visible(level, pos, ancestor)) ancestor = parent(ancestor);
        return ancestor;
    }

    public static List<Node> nodes(Level level, BlockPos pos, ResourceLocation focus) {
        var manager = DimensionManager.get(level);
        var center = focus == null ? null : manager.getOrbitable(focus).orElse(null);
        if (center != null && !visible(level, pos, center)) center = null;
        var nodes = new ArrayList<Node>();
        if (center == null) {
            var stars = manager.getStars().stream().filter(star -> star.getParentStar() == null).toList();
            double span = stars.stream().mapToDouble(star -> Math.hypot(star.getPosX(), star.getPosZ())).max().orElse(1);
            for (var star : stars) nodes.add(new Node(star, star.getPosX() / Math.max(1, span), star.getPosZ() / Math.max(1, span)));
            return nodes;
        }
        nodes.add(new Node(center, 0, 0));
        var children = new ArrayList<IOrbitable>();
        for (var p : manager.getPlanets()) if (visible(level, pos, p) && visibleParent(level, pos, p) == center) children.add(p);
        if (center instanceof StellarBody star) children.addAll(star.getSubStars());
        children.sort(Comparator.comparingDouble(b -> b instanceof Planet p ? p.getOrbitalDist() : 0));
        for (int i = 0; i < children.size(); i++) {
            var body = children.get(i);
            double theta = body instanceof Planet p ? p.orbitalAngleAt(level.getGameTime()) : i * 2.4;
            double r = .17 + .83 * (i + 1) / children.size();
            nodes.add(new Node(body, r * Math.cos(theta), r * Math.sin(theta)));
        }
        return nodes;
    }

    public static void write(ItemStack chip, Planet planet, int x, int z) {
        if (!chip.is(ItemRegister.PLANET_CHIP.get())) throw new IllegalArgumentException("Expected planet chip");
        var plan = new FlightPlan(planet.getId(), 0, x, z);
        CustomData.update(DataComponents.CUSTOM_DATA, chip, tag -> tag.put(FlightPlan.KEY, plan.save()));
    }
}
