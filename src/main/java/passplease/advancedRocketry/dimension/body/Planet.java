package passplease.advancedRocketry.dimension.body;

import passplease.advancedRocketry.api.dimension.IOrbitable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import passplease.advancedRocketry.network.PlanetUpdatePayload;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.dimension.DimensionDefaults;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.api.satellite.ISatellite;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.EntityGravity;
import passplease.advancedRocketry.dimension.PlanetGeneration;
import passplease.advancedRocketry.world.biome.BiomeRegister;
import passplease.advancedRocketry.world.biome.EnvironmentChange;
import passplease.advancedRocketry.world.biome.EnvironmentQueue;

/** 行星和天然卫星。对象只维护直接关系，无需已加载的世界或全局管理器。 */
public class Planet implements ISmallCelestialBody, IOrbitable {
    public enum Temps {
        TOOHOT(450),
        HOT(325),
        NORMAL(275),
        COLD(250),
        FRIGID(175),
        SNOWBALL(0);

        private final int temp;
        Temps(int i) {
            temp = i;
        }

        @Deprecated
        public int getTemp() {
            return temp;
        }

        public boolean hotterThan(Temps type)
        {
            return this.compareTo(type) < 0;
        }

        public boolean colderThan(Temps type)
        {
            return this.compareTo(type) > 0;
        }

        /**
         * @param lowerBound lower Bound (inclusive)
         * @param upperBound upper Bound (inclusive)
         * @return true if this resides between the to bounds
         */
        public boolean isInRange(Temps lowerBound, Temps upperBound) {
            return this.compareTo(lowerBound) <= 0 && this.compareTo(upperBound) >= 0;
        }

        /**
         * @return a temperature that refers to the supplied value
         */

        public static Temps getTempFromValue(int value) {
            for(Temps type : Temps.values()) {
                if(value > type.temp)
                    return type;
            }
            return SNOWBALL;
        }
    }

    /**
     * Contains standardized pressure ranges for planets
     * where 100 is earthlike, largers values are higher pressure
     */
    public enum AtmosphereTypes {
        SUPERHIGHPRESSURE(800),
        HIGHPRESSURE(200),
        NORMAL(75),
        LOW(25),
        NONE(0);

        private final int value;

        AtmosphereTypes(int value) {
            this.value = value;
        }

        public int getAtmosphereValue() {
            return value;
        }

        public boolean denserThan(AtmosphereTypes type) {
            return this.compareTo(type) < 0;
        }

        public boolean lessDenseThan(AtmosphereTypes type) {
            return this.compareTo(type) > 0;
        }

        public static AtmosphereTypes getAtmosphereTypeFromValue(int value) {
            for(AtmosphereTypes type : AtmosphereTypes.values()) {
                if(value > type.value)
                    return type;
            }
            return NONE;
        }
    }

    public static final int MAX_ATM_PRESSURE = 1600;
    public static final int MIN_ATM_PRESSURE = 0;

    public static final int MAX_DISTANCE = Integer.MAX_VALUE;
    public static final int MIN_DISTANCE = 1;

    public static final int MAX_GRAVITY = 400;
    public static final int MIN_GRAVITY = 0;

    public boolean skyRenderOverride;
    //Gas giants DO NOT need a dimension registered to them
    public float[] skyColor;
    public float[] fogColor;
    public float[] ringColor;
    public float gravitationalMultiplier;
    private float initialGravity = 1;
    public int orbitalDist;
    public boolean hasOxygen;
    public boolean colorOverride;
    private int originalAtmosphereDensity;
    //Used in solar panels
    public double peakInsolationMultiplier;
    public double peakInsolationMultiplierWithoutAtmosphere;
    private int atmosphereDensity;
    //Stored in Kelvin
    public int averageTemperature;
    public int rotationalPeriod;
    //Stored in radians
    public double orbitTheta;
    public double baseOrbitTheta;
    public double prevOrbitalTheta;
    public double orbitalPhi;
    public double rotationalPhi;
    public boolean isRetrograde;
    public String customIcon = "";
    public float[] sunriseSunsetColors;
    private String name;
    private boolean isTerraformed = false;
    private Runnable updateListener;
    public boolean hasRings;
    public List<ItemStack> requiredArtifacts;
    private boolean isGasGiant;
    private boolean canDecorate; //Should the button draw shadows, etc.  Clientside
    private boolean overrideDecoration;
    private List<Fluid> harvestableAtmosphere;
    // 维度定义选择生成器，行星生成器在绑定时根据类型 2 启用小行星带。
    private int generatorType;

    private final ResourceLocation id;
    private StellarBody star;
    private Planet parent;
    private final Map<ResourceLocation, Planet> children = new LinkedHashMap<>();

    private final Set<BlockPos> beacons = new LinkedHashSet<>();
    private boolean initiallyKnown;

    /** 注册定义控制初始可见性，运行时信标不改变该定义。 */
    public void setInitiallyKnown(boolean known) {
        if (ownerManager != null) throw new IllegalStateException("Already registered: " + id);
        initiallyKnown = known;
    }

    public boolean isKnown() { return initiallyKnown || !beacons.isEmpty(); }

    public Set<BlockPos> getBeacons() { return Collections.unmodifiableSet(beacons); }

    public boolean addBeaconLocation(BlockPos pos) {
        if (!beacons.add(pos.immutable())) return false;
        update();
        return true;
    }

    public boolean removeBeaconLocation(BlockPos pos) {
        if (!beacons.remove(pos)) return false;
        update();
        return true;
    }

    private void writeBeacons(CompoundTag tag) {
        if (!beacons.isEmpty()) tag.putLongArray("beacons", beacons.stream().mapToLong(BlockPos::asLong).toArray());
    }

    private void readBeacons(CompoundTag tag) {
        beacons.clear();
        for (long packed : tag.getLongArray("beacons")) beacons.add(BlockPos.of(packed));
        if (!tag.contains("beacons")) {
            for (var entry : tag.getList("beaconLocations", Tag.TAG_INT_ARRAY)) {
                int[] xyz = ((net.minecraft.nbt.IntArrayTag) entry).getAsIntArray();
                if (xyz.length == 3) beacons.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
            }
        }
    }

    public Planet(ResourceLocation id) { this(id, "Temp"); }

    public Planet(ResourceLocation id, String name) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
        skyColor = new float[]{1, 1, 1};
        fogColor = new float[]{1, 1, 1};
        ringColor = new float[]{.4f, .4f, .7f};
        sunriseSunsetColors = new float[]{.7f, .2f, .2f, 1};
        gravitationalMultiplier = 1;
        orbitalDist = averageTemperature = 100;
        rotationalPeriod = 24000;
        originalAtmosphereDensity = atmosphereDensity = 100;
        hasOxygen = canDecorate = true;
        peakInsolationMultiplier = peakInsolationMultiplierWithoutAtmosphere = -1;
        requiredArtifacts = new ArrayList<>();
        harvestableAtmosphere = new ArrayList<>();
    }

    @Override
    public ResourceLocation getId() { return id; }

    @Override
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }

    @Override public StellarBody getSystemStar() {
        var sun = getStar();
        return sun == null ? null : sun.getSystemStar();
    }

    @Override public double getOrbitalInsolation(float distance) {
        return getPeakInsolationMultiplierWithoutAtmosphere();
    }

    @Override public StellarBody getStar() { return parent == null ? star : parent.getStar(); }

    @Override
    public ResourceLocation getStarId() { return getStar() == null ? null : getStar().getId(); }

    @Nonnull
    public float[] getSunColor() { return requireStar().getColor(); }

    @Nonnull
    private StellarBody requireStar() {
        return Objects.requireNonNull(getStar(), () -> "No star bound to " + id);
    }

    public void setStar(StellarBody next) {
        if (parent != null) {
            if (next != parent.getStar()) throw new IllegalStateException("Moon inherits its parent's star");
            return;
        }
        if (next == star) return;
        if (next != null) next.attach(this);
        if (star != null) star.detach(this);
        star = next;
    }

    @Override
    public ResourceLocation getParentPlanet() { return parent == null ? null : parent.id; }

    @Override
    public Planet getParentProperties() { return parent; }

    @Override
    public boolean isMoon() { return parent != null; }

    @Override
    public boolean hasChildren() { return !children.isEmpty(); }

    @Override
    public Set<ResourceLocation> getChildPlanets() { return Collections.unmodifiableSet(children.keySet()); }

    @Override
    public int getPathLengthToStar() { return parent == null ? 1 : 1 + parent.getPathLengthToStar(); }

    public void setParentPlanet(Planet next) {
        if (parent == next) return;
        for (Planet p = next; p != null; p = p.parent)
            if (id.equals(p.id)) throw new IllegalArgumentException("Planet cycle: " + id);
        StellarBody previousStar = getStar();
        if (next != null) {
            if (next.children.putIfAbsent(id, this) != null)
                throw new IllegalArgumentException("Duplicate moon: " + id);
        } else if (previousStar != null) {
            previousStar.attach(this);
        }
        if (parent != null) parent.children.remove(id);
        else if (star != null) star.detach(this);
        parent = next;
        star = next == null ? previousStar : null;
    }

    public boolean addChildPlanet(Planet child) {
        if (child == this || children.containsKey(child.id)) return false;
        child.setParentPlanet(this);
        return true;
    }

    public void removeChild(ResourceLocation id) {
        Planet child = children.get(id);
        if (child != null) child.setParentPlanet(null);
    }

    public boolean hasSurface() { return !isGasGiant; }

    /** 登陆资格只取决于本实例的维度绑定，不加载世界，也不依赖地表生成方式。 */
    public boolean canLand() {
        return ownerManager != null && ownerManager.getDimension(this).isPresent();
    }

    @Override
    public boolean isGasGiant() { return isGasGiant; }
    public boolean isAsteroid() { return generatorType == 2; }

    @Override
    public int getSolarOrbitalDistance() { return parent == null ? orbitalDist : parent.getSolarOrbitalDistance(); }
    @Override public double getSolarTheta() { return parent == null ? orbitTheta : parent.getSolarTheta(); }

    /** 绕恒星运行时必须已经绑定恒星，天然卫星使用母星的重力。 */
    @Nonnull
    public double getOrbitalPeriod() {
        if (parent != null)
            return 8d * Math.sqrt(Math.pow(orbitalDist / 100d, 3) / parent.getGravitationalMultiplier());
        return 48d * Math.sqrt(Math.pow(orbitalDist / (100d * requireStar().getSize()), 3));
    }

    /** 卫星由 DimensionManager 单独调度，轨道计算只由世界时间驱动。 */
    public void updateOrbit(long gameTime) {
        prevOrbitalTheta = orbitTheta;
        orbitTheta = orbitalAngleAt(gameTime);
    }

    public double orbitalAngleAt(long gameTime) {
        if (parent == null && getStar() == null) return orbitTheta;
        double ticks = 24000d * getOrbitalPeriod();
        if (!(ticks > 0) || !Double.isFinite(ticks)) return orbitTheta;
        return (gameTime % ticks / ticks * 2 * Math.PI + baseOrbitTheta) * (isRetrograde ? -1 : 1);
    }

    @Override
    public int getAverageTemp() {
        StellarBody sun = getStar();
        if (sun == null) return averageTemperature;
        float radius = sun.getSize() / 215f;
        float distance = getSolarOrbitalDistance() / 100f;
        double base = 58 * sun.getTemperature() * Math.sqrt(radius / (2 * distance)) * Math.pow(.7f, .25);
        averageTemperature = (int) (base * Math.max(1, 1.125 * Math.pow(atmosphereDensity / 100d, .25)));
        return averageTemperature;
    }

    /** 自定义周期或无已加载世界时使用，周期起点为日出。 */
    public boolean isDay(long dayTime) {
        return rotationalPeriod > 0 && Math.floorMod(dayTime, rotationalPeriod) * 2L < rotationalPeriod;
    }

    @Override
    public double getPeakInsolationMultiplierWithoutAtmosphere() {
        if (getStar() == null) return 0;
        peakInsolationMultiplierWithoutAtmosphere = getStar().getStellarBrightness(getSolarOrbitalDistance()) * 1.308;
        return peakInsolationMultiplierWithoutAtmosphere;
    }

    @Override
    public double getPeakInsolationMultiplier() {
        peakInsolationMultiplier = getPeakInsolationMultiplierWithoutAtmosphere() * Math.exp(-.0026899 * atmosphereDensity);
        return peakInsolationMultiplier;
    }

    public int getOriginalAtmosphereDensity() { return originalAtmosphereDensity; }
    /** 设置注册时的初始气压。游戏期间修改气压请用 setAtmosphereDensity。 */
    public void setAtmosphereDensityDirect(int density) {
        originalAtmosphereDensity = atmosphereDensity = density;
        isTerraformed = false;
        refreshBiomes();
    }

    @Override
    public void setAtmosphereDensity(int density) {
        if (density == atmosphereDensity) return;
        var server = ownerManager == null ? null : ownerManager.missionServer();
        var level = server == null ? null : ownerManager.getDimension(this)
                .flatMap(binding -> binding.getLevel(server)).orElse(null);
        if (level == null) applyDensity(density);
        else AtmosphereHandler.changePlanetDensity(level, () -> applyDensity(density));
    }

    private void applyDensity(int density) {
        if (AtmosphereTypes.getAtmosphereTypeFromValue(atmosphereDensity) != AtmosphereTypes.getAtmosphereTypeFromValue(density))
            isTerraformed = true;
        atmosphereDensity = density;
        refreshBiomes();
        update();
    }

    /** 由所属服务器的管理器绑定，停服时解除。 */
    public final void setUpdateListener(Runnable listener) {
        if (listener != null && updateListener != null)
            throw new IllegalStateException("Planet already has an update listener: " + id);
        updateListener = listener;
    }

    private DimensionManager ownerManager;
    private final Map<Long, ISatellite> satellites = new LinkedHashMap<>();
    private final Map<Long, CompoundTag> missingSatellites = new LinkedHashMap<>();
    private boolean tickingSatellites;

    /** 由所属管理器在注册时绑定，客户端与不同存档的工厂互相隔离。 */
    public final void bindSatelliteManager(DimensionManager manager) {
        if (ownerManager != null && ownerManager != manager)
            throw new IllegalStateException("Planet belongs to another manager: " + id);
        if (ownerManager == null) initialGravity = gravitationalMultiplier;
        ownerManager = Objects.requireNonNull(manager);
    }

    public final boolean hasSatelliteId(long id) {
        return satellites.containsKey(id) || missingSatellites.containsKey(id);
    }

    @Override
    public void addSatellite(ISatellite satellite) {
        if (ownerManager == null) throw new IllegalStateException("Unregistered planet " + id);
        ownerManager.validateSatellite(satellite);
        satellites.put(satellite.getId(), satellite);
        update();
    }

    @Override
    @Nullable
    public ISatellite getSatellite(long id) { return satellites.get(id); }

    @Override
    public List<ISatellite> getAllSatellites() { return List.copyOf(satellites.values()); }

    @Override
    @Nullable
    public ISatellite removeSatellite(long id) {
        var satellite = satellites.remove(id);
        if (satellite != null) update();
        return satellite;
    }

    @Override
    public void tickSatellites() {
        if (satellites.isEmpty() || tickingSatellites) return;
        tickingSatellites = true;
        try {
            // 允许回调移除其他卫星。新加入的卫星从下一次遍历开始运行。
            for (var satellite : getAllSatellites()) {
                long key = satellite.getId();
                if (satellites.get(key) != satellite) continue;
                if (!satellite.isRemoved()) satellite.tick(this);
                if (satellite.isRemoved() && satellites.get(key) == satellite) removeSatellite(key);
            }
        } finally {
            tickingSatellites = false;
        }
    }

    private void writeSatellites(HolderLookup.Provider registries, CompoundTag tag, boolean sync) {
        if (satellites.isEmpty() && missingSatellites.isEmpty()) return;
        ListTag entries = new ListTag();
        for (var satellite : satellites.values()) {
            var entry = new CompoundTag();
            entry.putString("type", satellite.getType().toString());
            entry.putLong("id", satellite.getId());
            if (sync && satellite instanceof passplease.advancedRocketry.mission.MissionResourceCollection mission)
                entry.put("data", mission.summary());
            else entry.put("data", satellite.serializeNBT(registries));
            entries.add(entry);
        }
        missingSatellites.values().forEach(entry -> entries.add(entry.copy()));
        tag.put("satellites", entries);
    }

    private void readSatellites(HolderLookup.Provider registries, CompoundTag tag) {
        satellites.clear();
        missingSatellites.clear();
        var entries = tag.getList("satellites", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            long key = entry.getLong("id");
            var type = ResourceLocation.tryParse(entry.getString("type"));
            var satellite = ownerManager == null || type == null ? null
                    : ownerManager.restoreSatellite(type, key).orElse(null);
            if (satellite == null) {
                missingSatellites.put(key, entry.copy());
                continue;
            }
            satellite.deserializeNBT(registries, entry.getCompound("data").copy());
            satellites.put(key, satellite);
        }
    }

    @Override
    public void update() {
        if (updateListener != null) updateListener.run();
    }

    /** 存档只记录相对注册定义的变化，恢复默认状态时返回空标签。 */
    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (gravitationalMultiplier != initialGravity) tag.putFloat("gravity", gravitationalMultiplier);
        if (atmosphereDensity != originalAtmosphereDensity) tag.putInt("density", atmosphereDensity);
        if (isTerraformed) tag.putBoolean("terraformed", true);
        writeBeacons(tag);
        writeSatellites(registries, tag, false);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
        readBeacons(tag);
        readSatellites(registries, tag);
        gravitationalMultiplier = tag.contains("gravity", Tag.TAG_FLOAT) ? tag.getFloat("gravity") : initialGravity;
        applyAtmosphereState(tag.contains("density", Tag.TAG_INT) ? tag.getInt("density") : originalAtmosphereDensity,
                tag.getBoolean("terraformed"));
    }

    @Override
    public CompoundTag writeSyncData(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("gravity", gravitationalMultiplier);
        tag.putInt("density", atmosphereDensity);
        tag.putBoolean("terraformed", isTerraformed);
        writeBeacons(tag);
        writeSatellites(registries, tag, true);
        return tag;
    }

    @Override
    public void readSyncData(HolderLookup.Provider registries, CompoundTag tag) {
        readBeacons(tag);
        readSatellites(registries, tag);
        if (tag.contains("gravity", Tag.TAG_FLOAT)) gravitationalMultiplier = tag.getFloat("gravity");
        applyAtmosphereState(tag.getInt("density"), tag.getBoolean("terraformed"));
    }

    private void applyAtmosphereState(int density, boolean terraformed) {
        atmosphereDensity = density;
        isTerraformed = terraformed;
        refreshBiomes();
    }

    @Override
    public boolean hasAtmosphere() { return AtmosphereTypes.getAtmosphereTypeFromValue(atmosphereDensity) != AtmosphereTypes.NONE; }

    @Override
    public AtmosphereType.Holder getAtmosphere() {
        if (!hasAtmosphere()) return AtmosphereType.VACUUM;
        int temperature = getAverageTemp();
        if (temperature >= 900) return hasOxygen ? AtmosphereType.SUPERHEATED : AtmosphereType.SUPERHEATEDNOO2;
        if (Temps.getTempFromValue(temperature) == Temps.TOOHOT)
            return hasOxygen ? AtmosphereType.VERYHOT : AtmosphereType.VERYHOTNOO2;
        return switch (AtmosphereTypes.getAtmosphereTypeFromValue(atmosphereDensity)) {
            case SUPERHIGHPRESSURE -> hasOxygen ? AtmosphereType.SUPERHIGHPRESSURE : AtmosphereType.SUPERHIGHPRESSURENOO2;
            case HIGHPRESSURE -> hasOxygen ? AtmosphereType.HIGHPRESSURE : AtmosphereType.HIGHPRESSURENOO2;
            case LOW -> hasOxygen ? AtmosphereType.LOWOXYGEN : AtmosphereType.NOO2;
            case NORMAL -> hasOxygen ? AtmosphereType.AIR : AtmosphereType.NOO2;
            case NONE -> AtmosphereType.VACUUM;
        };
    }

    /** 保留 getAtmosphere 的预设身份，实际采样时再附加高度对应的密度。 */
    public AtmosphereType.Holder getAtmosphereAtHeight(double y) {
        int density = Math.clamp(Math.round(100f * getAtmosphereDensityAtHeight(y)), 0, MAX_ATM_PRESSURE);
        return getAtmosphere().withDensity(density);
    }

    public record FogParameters(float start, float end) {}

    public static FogParameters fog(int density, float distance, boolean antiFog) {
        float d = Math.clamp(density, 0, antiFog ? 100 : 200) / 100f;
        return d > 1 ? new FogParameters(.75f * distance * (2 - d*d), distance)
                : new FogParameters(.75f * distance * (2 - d), distance * (2.002f - d));
    }

    public static float stellarLight(StellarBody star, int distance) {
        if (star == null) return 1;
        double flux = star.getStellarBrightness(Math.max(1, distance));
        return flux > 0 && Double.isFinite(flux) ? (float)Math.pow(flux, Math.log(1.5) / Math.log(2)) : 0;
    }

    /** 原版已计算昼夜与天气，只附加大气散射带来的晨昏差值。 */
    public float lightMultiplier(long time, float partial, float dayAngle, double y, boolean earthBright) {
        float light = earthBright ? 1 : stellarLight(getStar(), getSolarOrbitalDistance());
        float sun = (float)Math.cos(dayAngle * 2 * Math.PI) * 2 + .2f;
        light *= 1 + Math.clamp(sun + getAtmosphereDensityAtHeight(y) / 4, 0f, 1f) - Math.clamp(sun, 0f, 1f);
        if (parent != null) return light * eclipse(time, partial);
        for (Planet moon : children.values()) light *= moon.eclipse(time, partial);
        return light;
    }

    private float eclipse(long time, float partial) {
        double width = 200 - orbitalDist;
        if (width <= 0) return 1;
        double start = orbitalAngleAt(time);
        double theta = start + Math.IEEEremainder(orbitalAngleAt(time + 1) - start, 2 * Math.PI) * partial;
        double offset = Math.abs(Math.IEEEremainder(Math.toDegrees(theta) - 180, 360));
        if (offset >= width / 2) return 1;
        double alignment = Math.clamp((Math.abs(Math.cos(Math.toRadians(orbitalPhi))) - .95) * 20, 0, 1);
        double transmission = Math.clamp(getSolarOrbitalDistance() / width * (.05 + offset / 10), 0, 1);
        return (float)(1 - alignment * (1 - transmission));
    }

    public List<Fluid> getHarvestableGasses() {
        return harvestableAtmosphere;
    }

    public List<ItemStack> getRequiredArtifacts() {
        return requiredArtifacts;
    }

    @Override
    public float getGravitationalMultiplier() {
        return gravitationalMultiplier;
    }

    @Override
    public float getGravitationalMultiplier(Level level, BlockPos pos) {
        return getGravitationalMultiplier();
    }

    /** 保留原版无重力、飞行和滑翔行为。实体属性和状态效果已计入 original。 */
    public double gravityFor(Entity entity, double original) {
        return gravityFor(this, entity, original);
    }

    public static double gravityFor(@Nullable Planet planet, Entity entity, double original) {
        if (original == 0 || entity.isNoGravity()) return 0;
        if (entity instanceof FlyingMob
                || entity instanceof Player player && player.getAbilities().flying
                || entity instanceof LivingEntity living && living.isFallFlying()) return original;
        float override = EntityGravity.multiplier(entity);
        if (override > 0) return original * override;
        return planet == null ? original : planet.gravityAt(entity.level(), entity.blockPosition(), original);
    }

    public double gravityAt(Level level, BlockPos pos, double original) {
        return original * getGravitationalMultiplier(level, pos);
    }

    @Override
    public void setGravitationalMultiplier(float mult) {
        if (!Float.isFinite(mult) || mult < 0) throw new IllegalArgumentException("Invalid gravity " + mult);
        if (gravitationalMultiplier == mult) return;
        gravitationalMultiplier = mult;
        refreshBiomes();
        update();
    }

    private PlanetGeneration generation;

    /** 气态巨行星及沿用外部世界生成器的行星没有本模组的地表配置。 */
    public final Optional<PlanetGeneration> getGeneration() {
        return Optional.ofNullable(generation);
    }

    /** 恢复初始气压时使用原始数据包或存档配置，包括显式指定的群系。 */
    public final PlanetGeneration currentGeneration() {
        var initial = getGeneration().orElseThrow();
        return atmosphereDensity == originalAtmosphereDensity ? initial : initial.withEnvironment(this);
    }

    public final void bindGeneration(PlanetGeneration settings) {
        if (!hasSurface()) throw new IllegalStateException("No surface on " + id);
        if (generation != null && !generation.equals(settings))
            throw new IllegalStateException("Conflicting generation settings for " + id);
        generation = Objects.requireNonNull(settings);
    }

    public void setGasGiant(boolean gas) {
        if (gas && generation != null) throw new IllegalStateException("Surface already bound for " + id);
        this.isGasGiant = gas;
    }

    @Override
    public boolean hasRings() {
        return this.hasRings;
    }

    public void setHasRings(boolean value) {
        this.hasRings = value;
    }

    @Override
    public int getParentOrbitalDistance() {
        return orbitalDist;
    }

    @Override
    public boolean isTerraformed() {
        return isTerraformed;
    }

    @Override
    public int getAtmosphereDensity() {
        return atmosphereDensity;
    }

    public boolean hasDecorators() {
        return !isAsteroid() || (canDecorate && overrideDecoration);
    }

    public void setDecoratoration(boolean value)
    {
        canDecorate = value;
        overrideDecoration = true;
    }

    public boolean isDecorationOverridden()
    {
        return overrideDecoration;
    }

    public void unsetDecoratoration()
    {
        overrideDecoration = false;
    }

    @Override
    public float getAtmosphereDensityAtHeight(double y) {
        int top = DimensionDefaults.OVERWORLD_MIN_Y + DimensionDefaults.OVERWORLD_LEVEL_HEIGHT;
        return atmosphereDensity * Math.clamp((float) (1 + (top - y) / 200d), 0f, 1f) / 100f;
    }

    /**
     * Gets the fog color at a given altitude, used to assist the illusion of thinning atmosphere
     * @param y y-height
     * @param fogColor current fog color at this location
     */
    public float[] getFogColorAtHeight(double y, Vec3 fogColor) {
        float atmDensity = getAtmosphereDensityAtHeight(y);
        return new float[] { (float) (atmDensity * fogColor.x), (float) (atmDensity * fogColor.y), (float) (atmDensity * fogColor.z) };
    }

    public boolean isHabitable() {
        return this.getAtmosphere().isBreathable()
                && Temps.getTempFromValue(this.averageTemperature).isInRange(Temps.COLD, Temps.HOT);
    }

    @Override
    public void setParentOrbitalDistance(int distance) {
        this.orbitalDist = distance;

    }

    public double[] getPlanetPosition()
    {
        double orbitalDistance = this.orbitalDist;
        double theta = this.orbitTheta;
        double phi = this.orbitalPhi;

        return new double[] {orbitalDistance*Math.cos(theta), orbitalDistance*Math.sin(phi), orbitalDistance*Math.sin(theta)};
    }

    @Override
    public double getOrbitTheta() {
        return orbitTheta;
    }

    @Override
    public int getOrbitalDist() {
        return orbitalDist;
    }

    public void setGenType(int genType)
    {
        this.generatorType = genType;
    }

    public int getGenType() {
        return generatorType;
    }

    @Override
    public float getRenderSizePlanetView()
    {
        return (isMoon() ? 8f : 10f)*Math.max(this.getGravitationalMultiplier()*this.getGravitationalMultiplier(), .5f)*100;
    }

    @Override
    public float getRenderSizeSolarView()
    {
        return (isMoon() ? 0.2f : 1f)*Math.max(this.getGravitationalMultiplier()*this.getGravitationalMultiplier(), .5f)*100;
    }

    public float[] getRingColor() {
        return ringColor;
    }

    public float[] getSkyColor() {
        return skyColor;
    }

    private Set<ResourceKey<Biome>> biomeWhitelist = Set.of();
    private Set<ResourceKey<Biome>> biomeBlacklist = Set.of(BiomeRegister.SPACE);

    // 公开字段、母星及恒星都可能在行星 setter 之外变化，读取时核对筛选条件。
    private record BiomeInputs(long revision, int temperature, int density, float gravity, boolean oxygen,
                               int distance, int solarDistance, ResourceLocation parentId, StellarBody star) {}

    private BiomeInputs biomeInputs;
    private Map<ResourceKey<Biome>, Integer> biomeCache;

    public final Set<ResourceKey<Biome>> getBiomeWhitelist() { return biomeWhitelist; }
    public final Set<ResourceKey<Biome>> getBiomeBlacklist() { return biomeBlacklist; }

    public final void setBiomeLists(Set<ResourceKey<Biome>> whitelist, Set<ResourceKey<Biome>> blacklist) {
        var allowed = Set.copyOf(whitelist);
        var denied = Set.copyOf(blacklist);
        biomeWhitelist = allowed;
        biomeBlacklist = denied;
        refreshBiomes();
    }

    /** 自定义筛选条件变化时主动调用。只清除缓存，下次查询时重新筛选。 */
    public final synchronized void refreshBiomes() {
        biomeCache = null;
        biomeInputs = null;
        onBiomeCacheInvalidated();
    }

    /** 子类可在此清理自己的派生数据，无需调用 super。不要在此再次调用 refreshBiomes。 */
    protected void onBiomeCacheInvalidated() {}

    private final EnvironmentQueue environment = new EnvironmentQueue();

    public final EnvironmentQueue environment() { return environment; }

    public final void registerEnvironmentChange(ResourceKey<Biome> target, EnvironmentChange change) {
        environment.register(target, change);
    }

    /** 只读取本行星已加载的列。高度指非树叶、阻挡运动或含流体的最上层方块。 */
    public final OptionalInt surfaceY(ServerLevel level, int x, int z) {
        if (DimensionManager.surfacePlanet(level) != this) return OptionalInt.empty();
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return OptionalInt.empty();
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
        return level.isOutsideBuildHeight(y) ? OptionalInt.empty() : OptionalInt.of(y);
    }

    public final boolean allowsBiome(PlanetBiome biome) {
        ResourceKey<Biome> key = biome.getBiome();
        return !BiomeRegister.isExcluded(key) && !biomeBlacklist.contains(key)
                && (biomeWhitelist.isEmpty() || biomeWhitelist.contains(key))
                && biome.allowsPlanet(this) && biome.isSuitable(this);
    }

    /** 当前环境下的只读生成权重。地球化进度和区块实际群系均不参与缓存。 */
    public final synchronized Map<ResourceKey<Biome>, Integer> getBiomes() {
        var inputs = new BiomeInputs(BiomeRegister.revision(), getAverageTemp(), getAtmosphereDensity(),
                getGravitationalMultiplier(), hasOxygen, getOrbitalDist(), getSolarOrbitalDistance(),
                getParentPlanet(), getStar());
        if (biomeCache != null && !inputs.equals(biomeInputs)) refreshBiomes();
        if (biomeCache == null) {
            biomeCache = selectBiomes();
            biomeInputs = inputs;
        }
        return biomeCache;
    }

    private Map<ResourceKey<Biome>, Integer> selectBiomes() {
        var normal = new ArrayList<PlanetBiome>();
        var single = new ArrayList<PlanetBiome>();
        var high = new ArrayList<PlanetBiome>();
        Map<ResourceKey<Biome>, Integer> weights = new LinkedHashMap<>();
        for (var key : BiomeRegister.getAllBiomes()) {
            PlanetBiome entry = BiomeRegister.getDetails(key);
            if (entry == null || !allowsBiome(entry)) continue;
            int weight = entry.getWeight(this);
            if (weight <= 0) continue;
            weights.put(key, weight);
            if (entry.canBeSingleBiome(this)) single.add(entry);
            (entry.isHighPressure() ? high : normal).add(entry);
        }
        // 固定同一颗行星的抽样顺序，避免反复查询导致群系漂移。
        Random random = new Random(id.toString().hashCode());
        if (!single.isEmpty() && random.nextInt(3) == 0) {
            var key = single.get(random.nextInt(single.size())).getBiome();
            return Map.of(key, weights.get(key));
        }
        int limit = BiomeRegister.maximum();
        if (limit >= 0 && normal.size() > limit) {
            Collections.shuffle(normal, random);
            normal.subList(limit, normal.size()).clear();
        }
        normal.addAll(high);
        if (normal.isEmpty()) return Map.of(Biomes.THE_VOID, 1);
        Map<ResourceKey<Biome>, Integer> result = new LinkedHashMap<>();
        for (var entry : normal) result.put(entry.getBiome(), weights.get(entry.getBiome()));
        return Collections.unmodifiableMap(result);
    }
    /** Manager 决定发送时机与接收者，子类可定制传输。登录包包含星系定义。 */
    public void sendUpdate(ServerPlayer player, PlanetUpdatePayload packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }

}
