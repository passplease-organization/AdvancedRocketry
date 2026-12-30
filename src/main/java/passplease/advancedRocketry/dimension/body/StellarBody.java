package passplease.advancedRocketry.dimension.body;

import passplease.advancedRocketry.api.dimension.IOrbitable;

import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 恒星和伴星。温度沿用旧版太阳为 100 的标度。 */
public class StellarBody implements IOrbitable {
    private final ResourceLocation id;
    private String name;
    private int temperature;
    private float size = 1f;
    private float separation = 5f;
    private boolean blackHole;
    private int posX, posZ;
    private StellarBody parentStar;
    private final Map<ResourceLocation, StellarBody> companions = new LinkedHashMap<>();
    private final Map<ResourceLocation, Planet> planets = new LinkedHashMap<>();

    public StellarBody(ResourceLocation id, String name) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
    }

    public ResourceLocation getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public int getTemperature() { return temperature; }
    public void setTemperature(int temperature) { this.temperature = temperature; }
    public float getSize() { return size; }
    public void setSize(float size) { this.size = size; }
    public int getDisplayRadius() { return (int) (100 * size); }
    public float getStarSeparation() { return separation; }
    public void setStarSeparation(float separation) { this.separation = separation; }
    public boolean isBlackHole() { return blackHole; }
    public void setBlackHole(boolean value) { blackHole = value; }
    public int getPosX() { return posX; }
    public int getPosZ() { return posZ; }
    public void setPosX(int x) { posX = x; }
    public void setPosZ(int z) { posZ = z; }
    @Override public StellarBody getSystemStar() {
        return parentStar == null ? this : parentStar.getSystemStar();
    }

    @Override public int getSolarOrbitalDistance() { return 0; }
    @Override public double getSolarTheta() { return 0; }
    @Override public double getOrbitalInsolation(float distance) {
        return getStellarBrightness(Math.max(1f, distance)) * 1.308;
    }

    public StellarBody getParentStar() { return parentStar; }
    public List<StellarBody> getSubStars() { return List.copyOf(companions.values()); }

    public void addSubStar(StellarBody star) {
        for (StellarBody ancestor = this; ancestor != null; ancestor = ancestor.parentStar)
            if (ancestor.id.equals(star.id)) throw new IllegalArgumentException("Star cycle: " + star.id);
        if (star.parentStar != null && star.parentStar != this)
            throw new IllegalArgumentException("Already orbiting another star: " + star.id);
        StellarBody existing = companions.putIfAbsent(star.id, star);
        if (existing != null && existing != star) throw new IllegalArgumentException("Duplicate star: " + star.id);
        star.parentStar = this;
    }

    public List<Planet> getPlanets() { return List.copyOf(planets.values()); }
    public int getNumPlanets() { return parentStar == null ? planets.size() : parentStar.getNumPlanets(); }
    public void addPlanet(Planet planet) { planet.setStar(this); }
    public void removePlanet(Planet planet) {
        if (planets.get(planet.getId()) == planet) planet.setStar(null);
    }

    void attach(Planet planet) {
        Planet old = planets.putIfAbsent(planet.getId(), planet);
        if (old != null && old != planet) throw new IllegalArgumentException("Duplicate planet: " + planet.getId());
    }

    void detach(Planet planet) { planets.remove(planet.getId(), planet); }

    public double getStellarBrightness(int distance) { return getStellarBrightness((double) distance); }

    private double getStellarBrightness(double distance) {
        boolean dim = blackHole && companions.values().stream().allMatch(StellarBody::isBlackHole);
        return (dim ? 0.25 : 1) * Math.pow(size, 2) * Math.pow(temperature / 100f, 4)
                / Math.pow(distance / 100f, 2);
    }

    // Tanner Helland 色温近似，三个分量均归一化至 0..1。
    public float[] getColor() {
        float t = temperature * .477f + 10f;
        double red = t < 66 ? 255 : 329.69 * Math.pow(t - 60, -.1332);
        double green = t < 66 ? 99.47 * Math.log(t) - 161.1 : 288 * Math.pow(t - 60, -.07551);
        double blue = t > 67 ? 255 : t <= 19 ? 0 : 138.51 * Math.log(t - 10) - 305.04;
        return new float[]{channel(red), channel(green), channel(blue)};
    }

    private static float channel(double value) { return (float) Math.clamp(value / 255, 0, 1); }

    public int getColorRGB8() {
        float[] rgb = getColor();
        return (int) (rgb[0] * 255) | ((int) (rgb[1] * 255) << 8) | ((int) (rgb[2] * 255) << 16);
    }
}
