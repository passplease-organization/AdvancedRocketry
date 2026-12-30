package passplease.advancedRocketry.atmosphere;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import passplease.advancedRocketry.dimension.body.Planet;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;

/** 唯一的内置大气 Type；环境差异由不可变 Holder 参数表示，不占用额外 Type ID。 */
public final class AtmosphereType implements IAtmosphere {
    public enum Oxygen { NORMAL, LOW, NONE }
    public enum Heat { NORMAL, HOT, SUPERHEATED }
    public enum Pressure { NORMAL, LOW, HIGH, SUPER_HIGH, VACUUM }

    // 0..7 位保留给框架 Type ID。8..16 保留原始配方，17..27 为密度，28 区分旧值与显式零。
    public static final int OXYGEN_SHIFT = 8, HEAT_SHIFT = 10, PRESSURE_SHIFT = 12;
    public static final long OXYGEN_MASK = 3L << OXYGEN_SHIFT;
    public static final long HEAT_MASK = 3L << HEAT_SHIFT;
    public static final long PRESSURE_MASK = 7L << PRESSURE_SHIFT;
    public static final long COMBUSTION = 1L << 15, PRESSURIZED = 1L << 16;
    public static final long PROPERTIES_MASK = OXYGEN_MASK | HEAT_MASK | PRESSURE_MASK | COMBUSTION | PRESSURIZED;
    public static final AtmosphereType INSTANCE = new AtmosphereType();
    public static int vacuumDamage = 1;
    private byte id;
    private AtmosphereType() {}

    /** 只列出已确认规则的参数组合；不是独立注册的大气类型。 */
    private enum Preset {
        AIR("air", Oxygen.NORMAL, Heat.NORMAL, Pressure.NORMAL, true, false, 0, false, ""),
        PRESSURIZED_AIR("PressurizedAir", Oxygen.NORMAL, Heat.NORMAL, Pressure.NORMAL, true, true, 0, false, ""),
        LOW_OXYGEN("lowO2", Oxygen.LOW, Heat.NORMAL, Pressure.LOW, true, false, 20, true, "msg.noOxygen"),
        VACUUM("vacuum", Oxygen.NONE, Heat.NORMAL, Pressure.VACUUM, false, false, 10, false, "msg.noOxygen"),
        HIGH_PRESSURE("HighPressure", Oxygen.NORMAL, Heat.NORMAL, Pressure.HIGH, true, false, 20, false, "msg.tooDense"),
        SUPER_HIGH_PRESSURE("SuperHighPressure", Oxygen.NORMAL, Heat.NORMAL, Pressure.SUPER_HIGH, true, false, 20, false, "msg.muchTooDense"),
        VERY_HOT("VeryHot", Oxygen.NORMAL, Heat.HOT, Pressure.NORMAL, true, false, 20, false, "msg.tooHot"),
        SUPERHEATED("Superheated", Oxygen.NORMAL, Heat.SUPERHEATED, Pressure.NORMAL, true, false, 20, false, "msg.tooHot"),
        NO_OXYGEN("NoO2", Oxygen.NONE, Heat.NORMAL, Pressure.NORMAL, false, false, 10, true, "msg.noOxygen"),
        HIGH_PRESSURE_NO_OXYGEN("HighPressureNoO2", Oxygen.NONE, Heat.NORMAL, Pressure.HIGH, false, false, 10, false, "msg.lowOxygen"),
        SUPER_HIGH_PRESSURE_NO_OXYGEN("SuperHighPressureNoO2", Oxygen.NONE, Heat.NORMAL, Pressure.SUPER_HIGH, false, false, 10, false, "msg.noOxygen"),
        VERY_HOT_NO_OXYGEN("VeryHotNoO2", Oxygen.NONE, Heat.HOT, Pressure.NORMAL, false, false, 10, false, "msg.noOxygen"),
        SUPERHEATED_NO_OXYGEN("SuperheatedNoOxygen", Oxygen.NONE, Heat.SUPERHEATED, Pressure.NORMAL, false, false, 10, false, "msg.noOxygen");

        final String name, message;
        final long properties;
        final int interval;
        final boolean maskOnly;
        Preset(String name, Oxygen oxygen, Heat heat, Pressure pressure, boolean combustion,
               boolean pressurized, int interval, boolean maskOnly, String message) {
            this.name = name; this.message = message; this.interval = interval; this.maskOnly = maskOnly;
            this.properties = pack(oxygen, heat, pressure, combustion, pressurized);
        }
    }

    private static final Map<Long, Holder> HOLDERS = new HashMap<>();
    public static final Holder AIR = preset(Preset.AIR);
    public static final Holder PRESSURIZEDAIR = preset(Preset.PRESSURIZED_AIR);
    public static final Holder LOWOXYGEN = preset(Preset.LOW_OXYGEN);
    public static final Holder VACUUM = preset(Preset.VACUUM);
    public static final Holder HIGHPRESSURE = preset(Preset.HIGH_PRESSURE);
    public static final Holder SUPERHIGHPRESSURE = preset(Preset.SUPER_HIGH_PRESSURE);
    public static final Holder VERYHOT = preset(Preset.VERY_HOT);
    public static final Holder SUPERHEATED = preset(Preset.SUPERHEATED);
    public static final Holder NOO2 = preset(Preset.NO_OXYGEN);
    public static final Holder HIGHPRESSURENOO2 = preset(Preset.HIGH_PRESSURE_NO_OXYGEN);
    public static final Holder SUPERHIGHPRESSURENOO2 = preset(Preset.SUPER_HIGH_PRESSURE_NO_OXYGEN);
    public static final Holder VERYHOTNOO2 = preset(Preset.VERY_HOT_NO_OXYGEN);
    public static final Holder SUPERHEATEDNOO2 = preset(Preset.SUPERHEATED_NO_OXYGEN);

    private static Holder preset(Preset preset) {
        var holder = new Holder(preset.properties);
        HOLDERS.put(preset.properties, holder);
        return holder;
    }

    private static long pack(Oxygen oxygen, Heat heat, Pressure pressure, boolean combustion, boolean pressurized) {
        return ((long) Objects.requireNonNull(oxygen).ordinal() << OXYGEN_SHIFT)
                | ((long) Objects.requireNonNull(heat).ordinal() << HEAT_SHIFT)
                | ((long) Objects.requireNonNull(pressure).ordinal() << PRESSURE_SHIFT)
                | (combustion ? COMBUSTION : 0) | (pressurized ? PRESSURIZED : 0);
    }

    private static Preset requirePreset(long properties) {
        for (var preset : Preset.values()) if (preset.properties == properties) return preset;
        throw new IllegalArgumentException("Unsupported atmosphere parameter combination: oxygenCode="
                + ((properties & OXYGEN_MASK) >>> OXYGEN_SHIFT)
                + ", heatCode=" + ((properties & HEAT_MASK) >>> HEAT_SHIFT)
                + ", pressureCode=" + ((properties & PRESSURE_MASK) >>> PRESSURE_SHIFT)
                + ", combustion=" + ((properties & COMBUSTION) != 0)
                + ", pressurized=" + ((properties & PRESSURIZED) != 0));
    }

    public static final class Holder extends IAtmosphereHolder {
        private final long properties;
        private final Preset preset;
        private final int density;
        private final Pressure pressure;
        private static final long EXACT = 1L << 28;
        private static final long DENSITY_MASK = 2047L << 17;
        private static final Map<Long, Holder> precise = new java.util.concurrent.ConcurrentHashMap<>();

        public Holder(Oxygen oxygen, Heat heat, Pressure pressure, boolean combustion, boolean pressurized) {
            this(pack(oxygen, heat, pressure, combustion, pressurized));
        }

        private Holder(long properties) {
            this(requirePreset(properties), properties, -1);
        }

        private Holder(Preset base, long properties, int value) {
            super(INSTANCE);
            this.properties = properties;
            if (value < 0) {
                preset = base;
                pressure = Pressure.values()[(int)((properties & PRESSURE_MASK) >>> PRESSURE_SHIFT)];
                density = switch (pressure) {
                    case VACUUM -> 0;
                    case LOW -> 50;
                    case NORMAL -> 100;
                    case HIGH -> 300;
                    case SUPER_HIGH -> 1000;
                };
                return;
            }
            density = value;
            pressure = switch (Planet.AtmosphereTypes.getAtmosphereTypeFromValue(value)) {
                case NONE -> Pressure.VACUUM;
                case LOW -> Pressure.LOW;
                case NORMAL -> Pressure.NORMAL;
                case HIGHPRESSURE -> Pressure.HIGH;
                case SUPERHIGHPRESSURE -> Pressure.SUPER_HIGH;
            };
            boolean oxygen = (properties & COMBUSTION) != 0;
            if (pressure == Pressure.VACUUM) preset = Preset.VACUUM;
            else if ((properties & HEAT_MASK) != 0) preset = base;
            else preset = switch (pressure) {
                case SUPER_HIGH -> oxygen ? Preset.SUPER_HIGH_PRESSURE : Preset.SUPER_HIGH_PRESSURE_NO_OXYGEN;
                case HIGH -> oxygen ? Preset.HIGH_PRESSURE : Preset.HIGH_PRESSURE_NO_OXYGEN;
                case LOW -> oxygen ? Preset.LOW_OXYGEN : Preset.NO_OXYGEN;
                case NORMAL -> isPressurized() ? Preset.PRESSURIZED_AIR : oxygen ? Preset.AIR : Preset.NO_OXYGEN;
                case VACUUM -> Preset.VACUUM;
            };
        }

        public int density() { return density; }
        public boolean samePreset(Holder other) { return preset == other.preset; }

        public Holder withDensity(int value) {
            if (value < 0 || value > Planet.MAX_ATM_PRESSURE)
                throw new IllegalArgumentException("Invalid atmosphere density: " + value);
            if (density == value) return this;
            Holder base = HOLDERS.get(properties & PROPERTIES_MASK);
            if (base.density == value) return base;
            long key = base.properties | EXACT | ((long)value << 17);
            return precise.computeIfAbsent(key, k -> new Holder(base.preset, k, value));
        }

        public Oxygen oxygen() { return Oxygen.values()[(int) ((preset.properties & OXYGEN_MASK) >>> OXYGEN_SHIFT)]; }
        public Heat heat() { return Heat.values()[(int) ((preset.properties & HEAT_MASK) >>> HEAT_SHIFT)]; }
        public Pressure pressure() { return pressure; }
        public boolean hasOxygen() { return oxygen() != Oxygen.NONE; }
        public boolean isHot() { return heat() != Heat.NORMAL; }
        public boolean allowsCombustion() { return (preset.properties & COMBUSTION) != 0; }
        public boolean isPressurized() { return (properties & PRESSURIZED) != 0; }
        public boolean isBreathable() { return preset == Preset.AIR || preset == Preset.PRESSURIZED_AIR; }
        public Component displayName() { return Component.translatable("atmosphere." + preset.name); }

        public Component pressureText() {
            return Component.translatable("atmosphere.pressure." + pressure().name().toLowerCase(java.util.Locale.ROOT));
        }

        public String getUnlocalizedName() { return preset.name; }
        public String getDisplayMessage() { return preset.message; }
    }

    public static List<Holder> presets() {
        return List.of(AIR, PRESSURIZEDAIR, VACUUM, LOWOXYGEN, HIGHPRESSURE, SUPERHIGHPRESSURE,
                VERYHOT, SUPERHEATED, NOO2, HIGHPRESSURENOO2, SUPERHIGHPRESSURENOO2, VERYHOTNOO2, SUPERHEATEDNOO2);
    }

    @Override
    public long getAtmosphere(IAtmosphereHolder value) {
        if (!(value instanceof Holder holder) || holder.atmosphere != this || id == 0)
            throw new IllegalArgumentException("Unregistered/wrong atmosphere holder");
        return holder.properties | Byte.toUnsignedLong(id);
    }

    @Override
    public Holder fromLong(long data) {
        if (id == 0 || AtmosphereHandler.getID(data) != id
                || (data & ~(PROPERTIES_MASK | Holder.EXACT | Holder.DENSITY_MASK | AtmosphereHandler.ID_FILTER)) != 0)
            throw new IllegalArgumentException("Invalid atmosphere data: 0x" + Long.toHexString(data));
        Holder holder = HOLDERS.get(data & PROPERTIES_MASK);
        if (holder == null) requirePreset(data & PROPERTIES_MASK); // 明确拒绝尚未定义的组合。
        if ((data & Holder.EXACT) != 0) return holder.withDensity((int)((data & Holder.DENSITY_MASK) >>> 17));
        if ((data & Holder.DENSITY_MASK) != 0) throw new IllegalArgumentException("Missing density marker");
        return Objects.requireNonNull(holder);
    }

    @Override public void rememberID(byte id) { this.id = id; }
    @Override public Holder getDefaultHolder() { return AIR; }
    @Override public List<Level> getLevels() { return AtmosphereRegister.oxygenRequiredLevels(); }
    @Override public boolean supportsLevel(Level level) { return AtmosphereRegister.requiresOxygenSupport(level); }

    @Override
    public List<EntityDamage> affectEntity(LivingEntity entity, IAtmosphereHolder value) {
        if (!(value instanceof Holder holder) || value.atmosphere != this)
            throw new IllegalArgumentException("Wrong atmosphere holder");
        Preset preset = holder.preset;
        if (entity.level().isClientSide || !ARConfiguration.getCurrentConfig().enableOxygen
                || preset.interval == 0 || entity.level().getGameTime() % preset.interval != 0
                || entity.isInLava() || entity.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)
                || AtmosphereProtection.isProtected(entity, value, preset.maskOnly)) return List.of();
        List<EntityDamage> damage = new ArrayList<>(2);
        switch (preset) {
            case AIR, PRESSURIZED_AIR -> { }
            case LOW_OXYGEN -> {
                addDamage(damage, 1, AtmosphereRegister.LOW_OXYGEN);
                debuff(entity, 2, true);
            }
            case HIGH_PRESSURE -> debuff(entity, 2, true);
            case SUPER_HIGH_PRESSURE -> {
                debuff(entity, 3, true);
                addDamage(damage, 1, AtmosphereRegister.OXYGEN_TOXICITY);
            }
            case VERY_HOT, SUPERHEATED -> {
                entity.igniteForSeconds(1);
                addDamage(damage, holder.heat() == Heat.HOT ? 1 : 4, AtmosphereRegister.HEAT);
                debuff(entity, 3, false);
            }
            default -> {
                addDamage(damage, holder.pressure() == Pressure.VACUUM ? vacuumDamage : 1,
                        holder.pressure() == Pressure.VACUUM ? AtmosphereRegister.VACUUM : AtmosphereRegister.LOW_OXYGEN);
                if (entity.level().getGameTime() % 20 == 0 && holder.isHot())
                    addDamage(damage, holder.heat() == Heat.HOT ? 1 : 4, AtmosphereRegister.HEAT);
                debuff(entity, 4, true);
                if (holder.pressure() == Pressure.SUPER_HIGH)
                    entity.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 150));
                if (ARConfiguration.getCurrentConfig().enableNausea) {
                    int strength = holder.pressure() == Pressure.HIGH || holder.pressure() == Pressure.SUPER_HIGH ? 2 : 1;
                    entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 400, strength));
                }
            }
        }
        AtmosphereExposure.notifyPlayer(entity, holder);
        return List.copyOf(damage);
    }

    private static void debuff(LivingEntity entity, int amplifier, boolean fatigue) {
        entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, amplifier));
        if (fatigue) entity.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, amplifier));
    }

    private static void addDamage(List<EntityDamage> result, float amount,
                                  net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type) {
        if (amount > 0) result.add(new EntityDamage(amount, type));
    }
}
