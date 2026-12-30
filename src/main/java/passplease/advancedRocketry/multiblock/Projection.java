package passplease.advancedRocketry.multiblock;

import java.util.*;
import java.util.function.UnaryOperator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.*;

/** Positions in a projection are relative to the controller, facing north. */
public record Projection(ResourceLocation id, Map<BlockPos, Part> parts, BlockPos min, BlockPos size) {
    public record Part(BlockState state, List<Block> choices, List<Option> rules, List<Block> printable) {
        Part(BlockState state, List<Block> choices, List<Option> rules) {
            this(state, choices, rules, choices);
        }
    }
    private static final ResourceLocation BUILDER = ResourceLocation.parse("advancedrocketry:rocketbuilder");

    public static List<ResourceLocation> machines() {
        var ids = new TreeSet<>(MultiBlockRegister.DEFINITIONS.controllers());
        if (ids.contains(BUILDER)) {
            ids.add(BlockRegister.STATION_BUILDER.getId());
            ids.add(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.getId());
        }
        return ids.stream().filter(BuiltInRegistries.BLOCK::containsKey).limit(128).toList();
    }

    public static Projection build(ResourceLocation id) {
        return build(id, null, UnaryOperator.identity());
    }

    public static Projection build(ResourceLocation id, ServerLevel level, UnaryOperator<BlockPos> toWorld) {
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) return null;
        boolean hangar = id.equals(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.getId());
        var type = hangar || id.equals(BlockRegister.STATION_BUILDER.getId()) ? BUILDER : id;
        for (var definition : MultiBlockRegister.DEFINITIONS.templates(type)) {
            var parts = new LinkedHashMap<BlockPos, Part>();
            fixed(parts, BlockPos.ZERO, BuiltInRegistries.BLOCK.get(id));
            if (type.equals(BUILDER)) frame(parts, hangar);
            else if (!populate(parts, definition)) continue;
            var box = BoundingBox.encapsulatingPositions(parts.keySet()).orElseThrow();
            var size = new BlockPos(box.getXSpan(), box.getYSpan(), box.getZSpan());
            if (size.getX() > 256 || size.getY() > 256 || size.getZ() > 256
                    || (long)size.getX()*size.getY()*size.getZ() > 262144) continue;
            var min = new BlockPos(box.minX(),box.minY(),box.minZ());
            var state = parts.get(BlockPos.ZERO).state();
            if (!type.equals(BUILDER) && state.hasBlockEntity()
                    && ((EntityBlock) state.getBlock()).newBlockEntity(BlockPos.ZERO, state) instanceof PortRequirements controller) {
                var ports = controller.requiredPorts();
                if (!PortPlanner.reserve(parts, ports, pos -> null)) continue;
                if (level != null && !ports.isEmpty()) {
                    // Unknown sockets cannot safely be treated as empty. Never force-load a chunk.
                    var installed = new HashMap<BlockPos, Option>();
                    for (var entry : parts.entrySet()) {
                        var rules = entry.getValue().rules();
                        if (rules.stream().noneMatch(o -> o.portRole() != null && ports.contains(o.portRole()))) continue;
                        var target = toWorld.apply(entry.getKey().subtract(min));
                        if (!level.hasChunkAt(target)) return null;
                        var existing = PartMatcher.resolve(level, target, rules);
                        if (existing != null) installed.put(entry.getKey(), existing);
                    }
                    if (!installed.isEmpty() && !PortPlanner.reserve(parts, ports, installed::get)) return null;
                }
            }
            return new Projection(id, Collections.unmodifiableMap(parts), min, size);
        }
        return null;
    }

    private static void fixed(Map<BlockPos,Part> parts, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        parts.put(pos, new Part(state, List.of(block), List.of()));
    }

    private static void frame(Map<BlockPos,Part> parts, boolean hangar) {
        var tower = BlockRegister.STRUCTURE_TOWER.get();
        if (hangar) {
            for (int i=1; i<=2; i++) {
                fixed(parts, new BlockPos(i,0,0),tower);
                fixed(parts, new BlockPos(-i,0,0),tower);
            }
            for (int i=1; i<=5; i++) {
                fixed(parts,new BlockPos(0,i,0),tower);
                fixed(parts,new BlockPos(0,5,i),tower);
            }
        } else {
            for (int x=-2; x<=2; x++) for (int z=1; z<=5; z++)
                fixed(parts,new BlockPos(x,-1,z),BlockRegister.LAUNCHPAD.get());
            for (int y=-1; y<7; y++) fixed(parts,new BlockPos(3,y,1),tower);
        }
    }

    private static boolean populate(Map<BlockPos,Part> parts, Definition definition) {
        var assigned = new HashSet<ResourceLocation>();
        for (var cell : definition.cells())
            if (cell.alternatives().isEmpty()) cell.single().role().ifPresent(assigned::add);
        var cache = new HashMap<Option,List<Block>>();
        for (var cell : definition.cells()) {
            if (cell.single().any()) continue;
            var choices = cell.alternatives().orElseGet(() -> List.of(cell.single()));
            // The preview suggests a useful port layout. It must never restrict the player's substitutions.
            var selected = choices.stream().filter(o -> o.role().isPresent() && !assigned.contains(o.role().get()))
                    .findFirst().orElse(choices.getFirst());
            // An air fallback (solar panels) is not an inventory item or an already installed part.
            // A wildcard fallback similarly must not suppress printing a concrete option.
            var rules = choices.stream().filter(o -> !o.any() && !o.air()).toList();
            if (rules.isEmpty()) {
                if (selected.any()) continue;
                rules = List.of(selected);
            }
            var candidates = new LinkedHashSet<Block>();
            for (var rule : rules) candidates.addAll(cache.computeIfAbsent(rule, PartMatcher::candidates));
            if (candidates.isEmpty()) {
                if (choices.stream().anyMatch(o -> o.any() || o.air())) continue;
                return false;
            }
            var preferred = cache.getOrDefault(selected, List.of());
            var display = preferred.isEmpty() ? candidates.getFirst() : preferred.getFirst();
            if (!preferred.isEmpty()) selected.role().ifPresent(assigned::add);
            var state = display.defaultBlockState();
            // Stable order for equal tiers, preferring the suggested socket when available.
            var ranked = new ArrayList<>(candidates);
            ranked.remove(display);
            ranked.addFirst(display);
            ranked.sort(Comparator.comparing((Block b) -> PartTier.of(b.defaultBlockState())).reversed());
            parts.put(cell.worldPos(BlockPos.ZERO,Direction.NORTH),new Part(state,List.copyOf(ranked),rules));
        }
        return true;
    }

    private static ListTag xyz(BlockPos pos) {
        var list = new ListTag();
        for (int value : new int[]{pos.getX(),pos.getY(),pos.getZ()}) list.add(IntTag.valueOf(value));
        return list;
    }

    /** Vanilla template plus a separate palette of acceptable blocks for the standalone preview. */
    public CompoundTag preview() {
        var result = new CompoundTag();
        var blocks = new ListTag();
        var palette = new ListTag();
        var accepted = new ListTag();
        var indices = new HashMap<Part,Integer>();
        parts.forEach((pos, part) -> {
            var entry = new CompoundTag();
            entry.put("pos", xyz(pos.subtract(min)));
            entry.putInt("state", indices.computeIfAbsent(part, p -> {
                palette.add(NbtUtils.writeBlockState(p.state()));
                var options = new ListTag();
                for (var block : p.choices()) options.add(StringTag.valueOf(BuiltInRegistries.BLOCK.getKey(block).toString()));
                accepted.add(options);
                return palette.size()-1;
            }));
            blocks.add(entry);
        });
        result.put("palette", palette);
        result.put("accepted", accepted);
        result.put("blocks", blocks);
        result.put("size", xyz(size));
        result.putLong("min",min.asLong());
        return result;
    }
}
