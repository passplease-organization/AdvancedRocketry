package passplease.advancedRocketry.dimension;

import java.util.List;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.dimension.body.StellarBody;

/** 每次建档使用一个随机源，只生成天体属性和轨道。 */
class PlanetGenerator {
    private final Random random;

    PlanetGenerator(Random random) {
        this.random = random;
    }

    static ResourceLocation planetId(ResourceLocation star, int index) {
        return star.withPrefix("generated/").withSuffix("/planet_" + index);
    }

    static ResourceLocation moonId(ResourceLocation star, int index) {
        return star.withPrefix("generated/").withSuffix("/moon_" + index);
    }

    static ResourceLocation id(StellarBody star, int index, boolean giant) {
        return giant ? star.getId().withPrefix("generated/").withSuffix("/gas_giant_" + index)
                : planetId(star.getId(), index);
    }

    Planet planet(StellarBody star, int index, boolean giant, boolean needsParent) {
        int pressure = index % 4 == 0 ? 0 : index != 6 && index % 4 == 2 ? 120 : 75;
        int distance = index % 3 == 0 ? 170 : index % 3 == 2 ? 30 : 100;
        var id = id(star, index, giant);
        var planet = new Planet(id, star.getName() + " " + (star.getNumPlanets() + 1));
        // 旧版批量调用把气压和距离传反了。气态巨行星的基础距离另加 50。
        environment(planet, giant ? 180 : pressure, giant ? 150 : distance, 125, 100, 75);
        // 在气体筛选、温度与地表快照计算之前保证新母星满足旧版重力门槛。
        if (needsParent && planet.gravitationalMultiplier < 1)
            planet.gravitationalMultiplier = 1f + random.nextInt(31) / 100f;
        var siblings = star.getPlanets();
        if (giant) {
            planet.orbitalDist = Math.min(800, planet.orbitalDist);
            planet.baseOrbitTheta = giantAngle(siblings);
            planet.setGasGiant(true);
            float gravity = planet.gravitationalMultiplier * 100;
            for (var gas : FluidsRegister.getGasGiantGasses()) {
                if (gravity >= gas.getMinGravity() && gravity <= gas.getMaxGravity()
                        && random.nextDouble() < gas.getChance())
                    planet.getHarvestableGasses().add(gas.getFluid());
            }
        } else {
            planet.orbitalDist = freeDistance(planet.orbitalDist, siblings);
        }
        planet.setStar(star);
        if (giant) planet.getAverageTemp();
        else finishSurface(planet);
        return planet;
    }

    static int capacity(Planet parent) {
        if (parent.gravitationalMultiplier < 1) return 0;
        return Math.max(0, (parent.isGasGiant() ? 7 : 3) - parent.getChildPlanets().size());
    }

    Planet moon(ResourceLocation id, List<Planet> parents, DimensionManager manager) {
        var available = parents.stream().filter(p -> capacity(p) > 0).toList();
        if (available.isEmpty()) return null;
        var parent = available.get(random.nextInt(available.size()));
        var siblings = parent.getChildPlanets().stream().map(key -> manager.getPlanet(key).orElseThrow()).toList();
        var moon = new Planet(id, parent.getName() + ": " + siblings.size());
        environment(moon, 25, 100, (int) (parent.gravitationalMultiplier / .02f), 25, 50);
        moon.orbitalDist = freeDistance(moon.orbitalDist, siblings);
        moon.setParentPlanet(parent);
        finishSurface(moon);
        return moon;
    }

    private void environment(Planet planet, int pressure, int distance, int gravity, int pressureRange, int gravityRange) {
        planet.setAtmosphereDensityDirect(Mth.clamp(pressure + random.nextInt(pressureRange) - pressureRange / 2,
                Planet.MIN_ATM_PRESSURE, Planet.MAX_ATM_PRESSURE));
        planet.orbitalDist = distance + random.nextInt(100);
        planet.gravitationalMultiplier = Mth.clamp((gravity + random.nextInt(gravityRange) - gravityRange / 2f) / 100f, .05f, 1.3f);
    }

    /** 每个已有轨道最多排除七个整数位置。只返回已检查的位置。 */
    static int freeDistance(int start, List<Planet> siblings) {
        for (int i = 0; i <= 14 * siblings.size(); i++) {
            long candidate = start + (i % 2 == 0 ? i / 2L : -(i + 1L) / 2);
            if (candidate < Planet.MIN_DISTANCE || candidate > Planet.MAX_DISTANCE) continue;
            if (siblings.stream().noneMatch(p -> Math.abs(p.orbitalDist - candidate) < 4))
                return (int) candidate;
        }
        throw new IllegalStateException("No available orbit near " + start);
    }

    private double giantAngle(List<Planet> siblings) {
        int start = random.nextInt(360);
        for (int i = 0; i < 360; i++) {
            double angle = Math.toRadians((start + i) % 360);
            if (siblings.stream().noneMatch(p ->
                    Math.abs(Math.IEEEremainder(angle - p.baseOrbitTheta, 2 * Math.PI)) < Math.PI / 40))
                return angle;
        }
        throw new IllegalStateException("No available gas giant orbit");
    }

    private void finishSurface(Planet planet) {
        planet.baseOrbitTheta = Math.toRadians(random.nextInt(360));
        planet.orbitalPhi = (random.nextGaussian() - .5) * 180;
        planet.rotationalPhi = (random.nextGaussian() - .5) * 180;
        float temperature = planet.getAverageTemp() / 3f;
        planet.skyColor[0] *= 1 - Mth.clamp(random.nextFloat() * .1f + (70 - temperature) / 100f, .2f, 1f);
        planet.skyColor[1] *= 1 - random.nextFloat() * .5f;
        planet.skyColor[2] *= 1 - Mth.clamp(random.nextFloat() * .1f + (temperature - 70) / 100f, 0f, 1f);
        if (random.nextInt(50) == 0) {
            planet.setHasRings(true);
            planet.ringColor = planet.skyColor.clone();
        }
        planet.rotationalPeriod = (int) (Math.pow(1 / planet.gravitationalMultiplier, 3) * 24000);
        planet.bindGeneration(PlanetGeneration.initial(planet, random));
    }
}
