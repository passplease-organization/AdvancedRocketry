package passplease.advancedRocketry.world.biome;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import passplease.advancedRocketry.dimension.PlanetChunkGenerator;

/** 未提供专用行为的群系。只生成对照数据，不向实际区块执行任何生成阶段。 */
enum GeneratedEnvironment implements EnvironmentChange {
    INSTANCE;

    @Override
    public boolean tick(Context context) {
        var level = context.level();
        var origin = context.origin();
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var before = biomes.getHolder(context.previous());
        var after = biomes.getHolder(context.target());
        if (before.isEmpty() || after.isEmpty()) return true;
        var source = level.getChunkSource();
        var chunk = source.getChunkNow(origin.getX() >> 4, origin.getZ() >> 4);
        if (chunk == null) return false;
        if (!context.legacyCell())
            return replace(level, origin, 1, chunk, before.get(), after.get(), biomes);

        // 已保存的旧任务继续按原位图处理尚未完成的列。
        int remaining = context.progress().contains("remaining") ? context.progress().getInt("remaining") & 65535 : 65535;
        if (remaining == 0) return true;
        int index = context.random().nextInt(16);
        while ((remaining & (1 << index)) == 0) index = (index + 1) & 15;
        var base = origin.offset(index & 3, 0, index >> 2);
        replace(level, base, 4, chunk, before.get(), after.get(), biomes);
        remaining &= ~(1 << index);
        context.progress().putInt("remaining", remaining);
        return remaining == 0;
    }

    record Columns(NoiseColumn before, NoiseColumn after) {
        boolean replace(ServerLevel level, LevelChunk chunk, BlockPos pos) {
            var oldState = before.getBlock(pos.getY());
            var newState = after.getBlock(pos.getY());
            if (!replaceable(chunk.getBlockState(pos), oldState, newState)
                    || chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) != null
                    || protectedStructure(level, chunk, pos)) return false;
            return level.setBlock(pos, newState, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private boolean replace(ServerLevel level, BlockPos base, int height, LevelChunk chunk,
                            Holder<Biome> before, Holder<Biome> after, Registry<Biome> biomes) {
        var columns = columns(level, base, height, before, after, biomes);
        if (columns != null) {
            for (int dy = 0; dy < height; dy++) {
                var pos = base.above(dy);
                if (!level.isOutsideBuildHeight(pos)) columns.replace(level, chunk, pos);
            }
        }
        return true;
    }

    static Columns columns(ServerLevel level, BlockPos base, int height,
                           Holder<Biome> before, Holder<Biome> after, Registry<Biome> biomes) {
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        NoiseColumn oldColumn, newColumn;
        if (generator instanceof PlanetChunkGenerator planet) {
            oldColumn = planet.environmentColumn(base.getX(), base.getZ(), before);
            newColumn = planet.environmentColumn(base.getX(), base.getZ(), after);
        } else if (generator instanceof NoiseBasedChunkGenerator noise) {
            var state = source.randomState();
            var column = noise.getBaseColumn(base.getX(), base.getZ(), level, state);
            oldColumn = surface(noise, state, level, biomes, base, column, before, height);
            newColumn = surface(noise, state, level, biomes, base, column, after, height);
        } else {
            // 其他生成器的 getBaseColumn 不接受群系，无法推断两种生成状态的差异。
            return null;
        }
        return new Columns(oldColumn, newColumn);
    }

    static boolean replaceable(BlockState actual, BlockState previous, BlockState target) {
        return actual == previous && actual != target && !actual.hasBlockEntity() && !target.hasBlockEntity();
    }

    private static boolean protectedStructure(ServerLevel level, LevelChunk chunk, BlockPos pos) {
        for (var start : chunk.getAllStarts().values())
            if (start.isValid() && start.getBoundingBox().isInside(pos)) return true;
        for (var entry : chunk.getAllReferences().entrySet()) {
            for (long ref : entry.getValue()) {
                var owner = level.getChunkSource().getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
                // 不强载结构起点。范围未知时保留现状。
                if (owner == null) return true;
                var start = owner.getStartForStructure(entry.getKey());
                if (start == null || start.isValid() && start.getBoundingBox().isInside(pos)) return true;
            }
        }
        return false;
    }

    /** 原版噪声列不含表面规则。用独立临时区块套用同一维度的规则，包括地下表面。 */
    static NoiseColumn surface(NoiseBasedChunkGenerator generator, RandomState state, LevelHeightAccessor level,
                               Registry<Biome> registry, BlockPos pos, NoiseColumn column, Holder<Biome> biome, int height) {
        var scratch = new ProtoChunk(new ChunkPos(pos), UpgradeData.EMPTY, level, registry, null);
        var top = scratch.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        var cursor = pos.mutable();
        for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
            var block = column.getBlock(y);
            if (block.isAir()) continue;
            scratch.setBlockState(cursor.setY(y), block, false);
            top.update(pos.getX() & 15, y, pos.getZ() & 15, block);
        }
        var settings = generator.generatorSettings().value();
        var lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
        var ocean = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
        var emptyStructures = new Beardifier(new ObjectArrayList<Beardifier.Rigid>().listIterator(),
                new ObjectArrayList<JigsawJunction>().listIterator());
        var noise = NoiseChunk.forChunk(scratch, state, emptyStructures, settings,
                (x, y, z) -> y < Math.min(-54, settings.seaLevel()) ? lava : ocean, Blender.empty());
        state.surfaceSystem().buildSurface(state, new BiomeManager((x, y, z) -> biome, 0L), registry,
                settings.useLegacyRandomSource(), new WorldGenerationContext(generator, level), scratch,
                noise, settings.surfaceRule());
        var result = new BlockState[height];
        for (int dy = 0; dy < height; dy++) result[dy] = scratch.getBlockState(pos.above(dy));
        return new NoiseColumn(pos.getY(), result);
    }
}
