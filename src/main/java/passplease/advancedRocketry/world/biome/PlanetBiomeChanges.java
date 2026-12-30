package passplease.advancedRocketry.world.biome;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.Biome;
import passplease.advancedRocketry.api.dimension.PlanetBiome;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;

/** 方块范围决定环境任务。只有原版群系写入按实际采样源去重。 */
public final class PlanetBiomeChanges {
    private PlanetBiomeChanges() {}

    /** 复用原版种子和采样算法，仅记录最终选中的坐标，不加载邻区块。 */
    public static BlockPos storagePosition(ServerLevel level, BlockPos pos) {
        var source = new BlockPos.MutableBlockPos();
        level.getBiomeManager().withDifferentSource((x, y, z) -> {
            source.set(QuartPos.toBlock(x),
                    Mth.clamp(QuartPos.toBlock(y), level.getMinBuildHeight(), level.getMaxBuildHeight() - 4),
                    QuartPos.toBlock(z));
            return level.getNoiseBiome(x, y, z);
        }).getBiome(pos);
        return source.immutable();
    }

    static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    public static boolean changeBiome(Planet planet, ServerLevel level, BlockPos pos, ResourceKey<Biome> target) {
        return changeBiomes(planet, level, List.of(pos), target, ignored -> true);
    }

    /** 在写入前采样整个范围，避免同一存储源中的后续方块误判为已完成。 */
    public static boolean changeBiomes(Planet planet, ServerLevel level, Iterable<BlockPos> positions,
                                       ResourceKey<Biome> target, Predicate<BlockPos> mayEdit) {
        if (!level.getServer().isSameThread() || DimensionManager.getPlanet(level).orElse(null) != planet
                || level.getServer().getLevel(level.dimension()) != level) return false;
        int limit = level.getGameRules().getInt(GameRules.RULE_COMMAND_MODIFICATION_BLOCK_LIMIT);
        var next = BiomeRegister.getDetails(target);
        var holder = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(target);
        if (next == null || holder.isEmpty() || !planet.allowsBiome(next) || !next.canTerraformInto(planet)) return false;

        record Change(PlanetBiome previous, List<BlockPos> points) {}
        var seen = new HashSet<BlockPos>();
        var changes = new LinkedHashMap<BlockPos, Change>();
        int count = 0;
        for (var point : positions) {
            if (++count > limit) return false;
            var pos = point.immutable();
            if (!seen.add(pos)) continue;
            if (level.isOutsideBuildHeight(pos) || !loaded(level, pos) || !mayEdit.test(pos)) return false;
            var source = storagePosition(level, pos);
            if (!loaded(level, source) || !mayEdit.test(source)) return false;
            var current = level.getBiome(pos);
            if (current.is(target)) continue;
            var previous = current.unwrapKey().map(BiomeRegister::getDetails).orElse(null);
            if (previous == null || !previous.canTerraformFrom(planet)) return false;
            changes.computeIfAbsent(source, ignored -> new Change(previous, new ArrayList<>())).points().add(pos);
        }
        for (var entry : changes.entrySet()) {
            var source = entry.getKey();
            var change = entry.getValue();
            var previous = change.previous();
            for (var pos : change.points()) previous.onExit(planet, level, pos, next);
            if (FillBiomeCommand.fill(level, source, source, holder.get()).left().orElse(0) == 0) return false;
            for (var pos : change.points()) {
                planet.environment().schedule(pos, previous.getBiome(), target);
                next.onEnter(planet, level, pos, previous);
            }
        }
        return !changes.isEmpty();
    }
}
