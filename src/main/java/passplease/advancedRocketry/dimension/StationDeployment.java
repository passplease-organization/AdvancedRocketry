package passplease.advancedRocketry.dimension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.stations.SpaceLayout;
import passplease.advancedRocketry.stations.SpaceStation;

/** 一次服务端放置。原版处理器在写入首个方块前收到完整的变换后坐标。 */
final class StationDeployment extends BlockIgnoreProcessor {
    private final ServerLevel level;
    private final SpaceLayout layout;
    private final SpaceStation station;
    private final StructureTemplate template = new StructureTemplate();
    private final StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
    private final List<BlockSnapshot> snapshots = new ArrayList<>();
    private List<StructureBlockInfo> blocks = List.of();
    private BlockPos origin;
    private BlockPos stationPort;
    private BlockPos modulePort;

    StationDeployment(ServerLevel level, SpaceLayout layout, SpaceStation station) {
        super(List.of(Blocks.AIR, Blocks.CAVE_AIR, Blocks.VOID_AIR, Blocks.STRUCTURE_VOID));
        this.level = level;
        this.layout = layout;
        this.station = station;
        settings.addProcessor(this);
    }

    boolean prepare(CompoundTag tag, boolean extension) {
        var registry = level.registryAccess().registryOrThrow(Registries.BLOCK);
        var palette = tag.getList("palette", Tag.TAG_COMPOUND);
        if (palette.isEmpty() || tag.contains("palettes")) return false;
        for (int i = 0; i < palette.size(); i++) {
            var id = ResourceLocation.tryParse(palette.getCompound(i).getString("Name"));
            if (id == null || !registry.containsKey(id)) return false;
        }
        // 原版加载器会把无效调色板索引退化为空气，投放前拒绝残缺的物品数据。
        var entries = tag.getList("blocks", Tag.TAG_COMPOUND);
        if (entries.isEmpty() || tag.getList("size", Tag.TAG_INT).size() != 3) return false;
        for (int i = 0; i < entries.size(); i++) {
            var block = entries.getCompound(i);
            if (block.getList("pos", Tag.TAG_INT).size() != 3 || !block.contains("state", Tag.TAG_INT)
                    || block.getInt("state") < 0 || block.getInt("state") >= palette.size()) return false;
        }
        template.load(registry.asLookup(), tag);
        var size = template.getSize();
        if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1
                || size.getX() > layout.size() || size.getZ() > layout.size() || size.getY() > level.getHeight())
            return false;
        if (!extension) {
            origin = station.getSpawnLocation().offset(-size.getX() / 2, -size.getY() / 2, -size.getZ() / 2);
            return true;
        }

        var ports = template.filterBlocks(BlockPos.ZERO, settings, BlockRegister.DOCKING_PORT.get());
        // 同名端口按模板顺序、站内坐标顺序选取，避免依赖存档键的遍历顺序。
        for (var source : ports) {
            if (source.nbt() == null) continue;
            var target = source.nbt().getString("targetId");
            if (target.isBlank()) continue;
            var from = source.state().getValue(BlockStateProperties.FACING);
            for (var dest : station.findDockingPorts(target).stream().sorted().toList()) {
                if (!inside(dest)) continue;
                var state = level.getBlockState(dest);
                if (!state.is(BlockRegister.DOCKING_PORT.get())) continue;
                var port = level.getBlockEntity(dest, BlockRegister.DOCKING_PORT_ENTITY.get());
                if (port.isEmpty() || !target.equals(port.get().getMyId())) continue;
                var facing = state.getValue(BlockStateProperties.FACING);
                var rotation = rotationFor(from, facing);
                if (rotation == null) continue;
                settings.setRotation(rotation);
                stationPort = dest;
                modulePort = dest.relative(facing);
                origin = modulePort.subtract(StructureTemplate.calculateRelativePosition(settings, source.pos()));
                return true;
            }
        }
        return false;
    }

    static Rotation rotationFor(Direction source, Direction destination) {
        for (var rotation : Rotation.values())
            if (rotation.rotate(source) == destination.getOpposite()) return rotation;
        return null;
    }

    private boolean inside(BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && layout.idAt(pos) == station.getId();
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor world, BlockPos offset, BlockPos pivot,
            List<StructureBlockInfo> original, List<StructureBlockInfo> transformed, StructurePlaceSettings placement) {
        var bounds = template.getBoundingBox(settings, origin);
        Set<BlockPos> positions = new HashSet<>();
        for (var info : transformed) {
            var pos = info.pos();
            if (!bounds.isInside(pos) || !inside(pos) || !positions.add(pos) || !level.isEmptyBlock(pos))
                return List.of();
        }
        if (modulePort != null && !positions.contains(modulePort)) return List.of();
        if (stationPort != null) snapshots.add(BlockSnapshot.create(level.dimension(), level, stationPort));
        for (var pos : positions) snapshots.add(BlockSnapshot.create(level.dimension(), level, pos));
        blocks = transformed;
        return transformed;
    }

    boolean place() {
        if (!template.placeInWorld(level, origin, origin, settings, level.random, Block.UPDATE_CLIENTS)
                || blocks.isEmpty()) return false;
        // placeInWorld 返回 true 并不保证每个 setBlock 都成功。
        for (var info : blocks) {
            if (!level.getBlockState(info.pos()).is(info.state().getBlock())
                    || info.nbt() != null && level.getBlockEntity(info.pos()) == null) return false;
        }
        if (stationPort != null) {
            if (!level.removeBlock(modulePort, false) || !level.removeBlock(stationPort, false)) return false;
            station.removeDockingPort(stationPort);
        }
        for (var info : blocks) {
            var pos = info.pos();
            if (pos.equals(modulePort)) continue;
            if (info.state().is(BlockRegister.DOCKING_PORT.get()))
                level.getBlockEntity(pos, BlockRegister.DOCKING_PORT_ENTITY.get()).orElseThrow()
                        .registerTileWithStation(level, pos);
            if (info.state().is(BlockRegister.LANDING_PAD.get()))
                level.getBlockEntity(pos, BlockRegister.LANDING_PAD_ENTITY.get()).orElseThrow()
                        .registerTileWithStation(level, pos);
        }
        return true;
    }

    void rollback() {
        boolean previous = level.restoringBlockSnapshots;
        level.restoringBlockSnapshots = true;
        try {
            for (var snapshot : snapshots.reversed()) {
                if (level.getBlockState(snapshot.getPos()) != snapshot.getState()
                        && !snapshot.restoreToLocation(level, snapshot.getPos(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS))
                    throw new IllegalStateException("Failed to restore station block " + snapshot.getPos());
            }
        } finally {
            level.restoringBlockSnapshots = previous;
        }
    }
}
