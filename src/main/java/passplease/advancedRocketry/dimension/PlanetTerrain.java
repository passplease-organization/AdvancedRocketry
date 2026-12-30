package passplease.advancedRocketry.dimension;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.world.biome.BiomeRegister;

/** 只依赖世界坐标和绑定时的参数，不访问相邻区块。高度查询与实际填充共用同一列。 */
final class PlanetTerrain {
    static final int DEPTH = 320;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState BASALT = Blocks.BASALT.defaultBlockState();
    private final BlockState lava;
    private final PlanetGeneration settings;
    private final BlockState stone, ocean, surface, regolith, darkRegolith, hotTurf;
    private final SimplexNoise land, hills, detail, waterway, tunnels, fractures;
    private final long seed;
    private final AsteroidTerrain asteroids;
    private final boolean craters, volcanoes, geodes, unused;
    private final int geodeSize, geodeVariation;

    private final List<BlockState> ores;
    private final BlockState shell;

    PlanetTerrain(PlanetGeneration settings, Block surface, long worldSeed, boolean unused, ResourceLocation planetId) {
        this(settings, surface, worldSeed, unused, planetId, false);
    }

    PlanetTerrain(PlanetGeneration settings, Block surface, long worldSeed, boolean unused, ResourceLocation planetId,
                  boolean asteroidBelt) {
        this.settings = settings;
        this.unused = unused;
        this.seed = worldSeed + settings.seedOffset();
        var random = RandomSource.create(seed);
        land = new SimplexNoise(random);
        hills = new SimplexNoise(random);
        detail = new SimplexNoise(random);
        waterway = new SimplexNoise(random);
        tunnels = new SimplexNoise(random);
        fractures = new SimplexNoise(random);
        this.surface = surface.defaultBlockState();
        stone = block(settings.stone());
        asteroids = asteroidBelt ? new AsteroidTerrain(seed, stone) : null;
        ocean = block(settings.ocean());
        regolith = soil("moonturf");
        darkRegolith = soil("moonturf_dark");
        hotTurf = soil("hotturf");
        var config = ARConfiguration.getCurrentConfig();
        craters = config.generateCraters && settings.craters();
        volcanoes = config.generateVolcanos && settings.volcanoes();
        lava = volcanoes ? FluidsRegister.volcanoLava() : Blocks.LAVA.defaultBlockState();
        geodes = config.generateGeodes && settings.geodes();
        ores = geodes ? GeodeOres.resolve(planetId, config.geodeOresBlackList) : List.of();
        shell = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "geode"))
                .orElse(Blocks.SMOOTH_BASALT).defaultBlockState();
        geodeSize = Mth.clamp(config.geodeBaseSize, 6, 56);
        geodeVariation = Mth.clamp(config.geodeVariation, 0, 64);
    }

    private static BlockState block(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.getOptional(id).orElseThrow(
                () -> new IllegalArgumentException("Unknown terrain block " + id)).defaultBlockState();
    }

    private BlockState soil(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(Constants.MODID, name))
                .map(Block::defaultBlockState).orElse(surface);
    }

    private double riverDistance(int x, int z) {
        return Math.abs(waterway.getValue(waterway.xo + x / 320.0, waterway.zo + z / 320.0)
                + .12 * detail.getValue(x / 77.0, z / 77.0));
    }

    boolean river(int x, int z) {
        return settings.rivers() && !ocean.isAir() && riverDistance(x, z) < .043;
    }

    private double elevation(int x, int z) {
        double continent = land.getValue(land.xo + x / 510.0, land.zo + z / 510.0);
        double ridge = 1 - Math.abs(hills.getValue(hills.xo + x / 151.0, hills.zo + z / 151.0));
        double mountains = Math.max(0, continent + .12) * ridge * ridge;
        double h = 66 + 24 * continent + 64 * mountains
                + 7 * hills.getValue(x / 83.0, z / 83.0)
                + 2.3 * detail.getValue(x / 31.0, z / 31.0)
                + .9 * detail.getValue(x / 9.0, z / 9.0);
        if (settings.rivers() && !ocean.isAir()) {
            double bank = Mth.smoothstep(Mth.clamp((riverDistance(x, z) - .025) / .085, 0, 1));
            h = Mth.lerp(bank, Math.min(h, settings.seaLevel() - 5), h);
        }
        return h;
    }

    /** 单元中心限制在格子中央一半，最大影响半径小于格宽的 3/4，检查九格即可覆盖跨区块边界。 */
    private record Landform(double distance, double radius, int depth) {
        double ratio() { return distance / radius; }
    }

    private Landform nearby(int x, int z, int size, long salt, double chance, int minRadius, int maxRadius) {
        if (chance <= 0) return null;
        Landform closest = null;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = Math.floorDiv(x, size) + dx;
                int cz = Math.floorDiv(z, size) + dz;
                long bits = HashCommon.murmurHash3(seed ^ salt ^ ChunkPos.asLong(cx, cz));
                if ((bits & 65535) / 65536.0 >= chance) continue;
                int radius = minRadius + (int) ((bits >>> 16) & 65535) % (maxRadius - minRadius + 1);
                double rx = x - (cx * size + size * .25 + ((bits >>> 32) & 1023) * size / 2048.0);
                double rz = z - (cz * size + size * .25 + ((bits >>> 42) & 1023) * size / 2048.0);
                double d2 = rx * rx + rz * rz;
                if (d2 > 1.56 * radius * radius) continue;
                var form = new Landform(Math.sqrt(d2), radius, 19 + (int) ((bits >>> 52) % 19));
                if (closest == null || form.ratio() < closest.ratio()) closest = form;
            }
        }
        return closest;
    }

    private static double crater(Landform form) {
        if (form == null) return 0;
        double r = form.ratio();
        double rim = Math.max(0, 1 - Math.abs(r - .96) * 4);
        return Math.min(45, form.radius()) * (.16 * rim * rim - .38 * Math.max(0, 1 - r * r));
    }

    private BlockState top(Holder<Biome> biome, int height) {
        if (!surface.is(Blocks.STONE)) return surface;
        if (biome.is(BiomeRegister.MOON)) return regolith;
        if (biome.is(BiomeRegister.MOON_DARK)) return darkRegolith;
        if (biome.is(BiomeRegister.HOT_DRY_ROCK)) return hotTurf;
        if (biome.is(BiomeRegister.VOLCANIC) || biome.is(BiomeRegister.VOLCANIC_BARREN)) return BASALT;
        if (biome.is(BiomeRegister.CRYSTAL_CHASMS)) return Blocks.SNOW_BLOCK.defaultBlockState();
        if (biome.is(BiomeRegister.OCEAN_SPIRES) || biome.is(Biomes.RIVER)) return Blocks.GRAVEL.defaultBlockState();
        if (biome.is(Biomes.DESERT) || biome.is(Biomes.BEACH)) return Blocks.SAND.defaultBlockState();
        if (ocean.isAir() || ocean.is(Blocks.LAVA)) return stone;
        if (height < settings.seaLevel()) return Blocks.GRAVEL.defaultBlockState();
        return Blocks.GRASS_BLOCK.defaultBlockState();
    }

    BlockState[] column(int x, int z, Holder<Biome> biome) {
        if (asteroids != null) return asteroids.column(x, z);
        var blocks = new BlockState[DEPTH];
        Arrays.fill(blocks, AIR);
        blocks[0] = Blocks.BEDROCK.defaultBlockState();
        if (unused) {
            Arrays.fill(blocks, 1, 64, stone);
            return blocks;
        }
        double h = elevation(x, z);
        if (biome.is(BiomeRegister.OCEAN_SPIRES)) h = settings.seaLevel() - 18 + (h - 66) * .14;
        if (biome.is(BiomeRegister.MARSH) || biome.is(BiomeRegister.DEEP_SWAMP))
            h = settings.seaLevel() - 1 + detail.getValue(x * .25, z * .25) * 2;
        if (craters) {
            double frequency = settings.craterMultiplier();
            h += crater(nearby(x, z, 128, 1747, .32 * frequency, 8, 45));
            if (settings.pressure() <= 5) h += crater(nearby(x, z, 32, 2347, .22 * frequency, 3, 9));
            if (settings.pressure() == 0) h += crater(nearby(x, z, 512, 5179, .46 * frequency, 66, 160));
        }
        var volcano = volcanoes ? nearby(x, z, 384, 9283, .67 * settings.volcanoMultiplier(), 60, 108) : null;
        if (volcano != null) {
            double r = volcano.ratio();
            h += Math.max(0, 1 - r) * volcano.radius() * .86 - Math.max(0, .16 - r) * 185;
        }
        int height = Mth.clamp((int) Math.floor(h), 6, DEPTH - 2);
        int sea = Mth.clamp(settings.seaLevel(), 0, DEPTH);
        var top = volcano != null && volcano.ratio() < 1 ? BASALT : top(biome, height);
        var sub = top.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState()
                : top.is(Blocks.SNOW_BLOCK) ? Blocks.PACKED_ICE.defaultBlockState() : top;
        Arrays.fill(blocks, 1, height - 2, stone);
        Arrays.fill(blocks, height - 2, height, sub);
        blocks[height] = top;
        if (height + 1 < sea) Arrays.fill(blocks, height + 1, sea, ocean);
        if (settings.caves() || settings.caveWorld()) carve(blocks, x, z, height);
        if (geodes) {
            int lo = Mth.clamp(geodeSize - geodeVariation / 2, 5, 56);
            int hi = Mth.clamp(geodeSize + geodeVariation / 2, lo, 64);
            var geode = nearby(x, z, 256, 7561, .58 * settings.geodeMultiplier(), lo, hi);
            if (geode != null) geode(blocks, height, geode, x, z);
        }
        if (volcano != null && volcano.distance() < 6) {
            Arrays.fill(blocks, 3, height + 1, volcano.distance() < 4 ? lava : BASALT);
        }
        return blocks;
    }

    private void carve(BlockState[] blocks, int x, int z, int height) {
        boolean ravine = Math.abs(fractures.getValue(x / 171.0, z / 171.0)) < .025
                && land.getValue(x / 94.0, z / 94.0) > .32;
        int limit = ravine && height >= settings.seaLevel() ? height : height - 5;
        for (int y = 5; y <= limit; y++) {
            if (ravine && y > height - 32
                    || settings.caveWorld() && y > 12 && y < height - 9
                        && hills.getValue(x / 71.0, y / 32.0, z / 71.0) > -.24
                    || Math.abs(tunnels.getValue(x / 59.0, y / 36.0, z / 59.0)) < .105
                        && Math.abs(fractures.getValue(x / 49.0, y / 40.0, z / 49.0)) < .14)
                blocks[y] = AIR;
        }
    }

    private void geode(BlockState[] blocks, int height, Landform geode, int x, int z) {
        double r = geode.ratio();
        if (r >= 1) return;
        int extent = (int) (Math.sqrt(1 - r * r) * geode.radius() * .4);
        int index = Math.floorDiv(x, 4) + Math.floorDiv(z, 4);
        var ore = ores.isEmpty() ? null : ores.get(Math.floorMod(index, ores.size()));
        int length = Math.min(extent - 1, 3 + (int) (HashCommon.murmurHash3(seed ^ ChunkPos.asLong(x, z)) & 3));
        boolean ceiling = (x & 3) != 0 && (z & 3) != 0;
        boolean floor = (x & 3) != 2 && (z & 3) != 2;
        for (int dy = -extent; dy <= extent; dy++) {
            int y = geode.depth() + dy;
            if (y < 2 || y >= height - 3) continue;
            int inward = extent - Math.abs(dy);
            if (ore != null && extent > 4 && inward > 0 && inward <= length && (dy > 0 ? ceiling : floor)) {
                blocks[y] = ore;
                continue;
            }
            blocks[y] = switch (inward) {
                case 0 -> shell;
                case 1 -> Blocks.CALCITE.defaultBlockState();
                case 2 -> Blocks.AMETHYST_BLOCK.defaultBlockState();
                default -> AIR;
            };
        }
    }
}
