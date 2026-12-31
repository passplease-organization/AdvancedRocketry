package passplease.advancedRocketry.rocket;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;

/** One read-only scan. All component coordinates are relative to the actual structure origin. */
public record RocketStats(BlockPos origin, BlockPos size, int mass, int thrust, double acceleration,
                          float drillingPower, List<BlockPos> seats, List<Engine> engines,
                          Map<Fuel, Supply> supplies, Set<Problem> problems, List<BlockPos> forbidden) {
    public enum Fuel { MONOPROPELLANT, BIPROPELLANT, OXIDIZER, NUCLEAR }
    public enum Problem {
        OCCUPIED, EMPTY, FORBIDDEN, UNKNOWN_FUEL, MIXED_PROPULSION, NO_THRUST, FUEL_CAPACITY, OXIDIZER_CAPACITY, NO_GUIDANCE
    }

    public record Engine(BlockPos position, Fuel fuel) {}
    /** Capacity and required volume are in mB. Rate is in mB per tick. */
    public record Supply(int capacity, int rate, long required, int baseRate) {
        public Supply(int capacity, int rate, long required) { this(capacity, rate, required, rate); }
    }

    private static final Codec<Fuel> FUEL = Codec.STRING.xmap(Fuel::valueOf, Fuel::name);
    private static final Codec<Engine> ENGINE = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Engine::position),
            FUEL.fieldOf("fuel").forGetter(Engine::fuel)
    ).apply(i, Engine::new));
    private static final Codec<Supply> SUPPLY = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("capacity").forGetter(Supply::capacity),
            Codec.INT.fieldOf("rate").forGetter(Supply::rate),
            Codec.LONG.fieldOf("required").forGetter(Supply::required),
            Codec.INT.fieldOf("base_rate").forGetter(Supply::baseRate)
    ).apply(i, Supply::new));

    public static final Codec<RocketStats> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("origin").forGetter(RocketStats::origin),
            BlockPos.CODEC.fieldOf("size").forGetter(RocketStats::size),
            Codec.INT.fieldOf("mass").forGetter(RocketStats::mass),
            Codec.INT.fieldOf("thrust").forGetter(RocketStats::thrust),
            Codec.DOUBLE.fieldOf("acceleration").forGetter(RocketStats::acceleration),
            Codec.FLOAT.fieldOf("drilling").forGetter(RocketStats::drillingPower),
            BlockPos.CODEC.listOf().fieldOf("seats").forGetter(RocketStats::seats),
            ENGINE.listOf().fieldOf("engines").forGetter(RocketStats::engines),
            Codec.unboundedMap(FUEL, SUPPLY).fieldOf("supplies").forGetter(RocketStats::supplies),
            Codec.STRING.xmap(Problem::valueOf, Problem::name).listOf().xmap(Set::copyOf, List::copyOf)
                    .fieldOf("problems").forGetter(RocketStats::problems),
            BlockPos.CODEC.listOf().fieldOf("forbidden").forGetter(RocketStats::forbidden)
    ).apply(i, RocketStats::new));

    public RocketStats {
        seats = List.copyOf(seats);
        engines = List.copyOf(engines);
        supplies = Map.copyOf(supplies);
        problems = Set.copyOf(problems);
        forbidden = List.copyOf(forbidden);
    }

    public boolean canAssemble() { return problems.isEmpty(); }
}
