package passplease.advancedRocketry.multiblock;

import java.util.*;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Option;
import passplease.advancedRocketry.multiblock.Projection.Part;

/** Assign distinct positions before printing. Only the extraction list is restricted. */
final class PortPlanner {
    private PortPlanner() {}

    static boolean reserve(Map<BlockPos, Part> parts, List<ResourceLocation> required,
                           Function<BlockPos, Option> installed) {
        if (required.isEmpty()) return true;
        var missing = new ArrayList<>(required);
        var available = new LinkedHashMap<BlockPos, Part>();
        for (var entry : parts.entrySet()) {
            var part = entry.getValue();
            if (part.rules().stream().noneMatch(o -> o.portRole() != null && required.contains(o.portRole()))) continue;
            var existing = installed.apply(entry.getKey());
            if (existing != null) missing.remove(existing.portRole());
            else available.put(entry.getKey(), part);
        }

        var candidates = new HashMap<ResourceLocation, List<BlockPos>>();
        for (var role : new LinkedHashSet<>(missing)) {
            var cells = new ArrayList<BlockPos>();
            for (var entry : available.entrySet()) {
                var part = entry.getValue();
                if (part.choices().stream().anyMatch(b -> role.equals(PartMatcher.portRole(part, b))))
                    cells.add(entry.getKey());
            }
            // Prefer dedicated sockets, then the preview's suggested positions.
            cells.sort(Comparator.comparingInt(pos -> {
                var part = available.get(pos);
                if (part.rules().size() == 1) return 0;
                return role.equals(PartMatcher.portRole(part, part.state().getBlock())) ? 1 : 2;
            }));
            candidates.put(role, cells);
        }
        var assigned = new HashMap<BlockPos, ResourceLocation>();
        for (var role : missing)
            if (!assign(role, candidates, assigned, new HashSet<>())) return false;

        available.forEach((pos, part) -> {
            var role = assigned.get(pos);
            var printable = role == null ? part.choices() : part.choices().stream()
                    .filter(b -> role.equals(PartMatcher.portRole(part, b))).toList();
            var state = printable.contains(part.state().getBlock()) ? part.state()
                    : printable.getLast().defaultBlockState();
            parts.put(pos, new Part(state, part.choices(), part.rules(), printable));
        });
        return true;
    }

    // An earlier reservation can move if a later port has fewer legal positions.
    private static boolean assign(ResourceLocation role, Map<ResourceLocation, List<BlockPos>> candidates,
                                  Map<BlockPos, ResourceLocation> assigned, Set<BlockPos> visited) {
        for (var pos : candidates.get(role)) {
            if (!assigned.containsKey(pos)) {
                assigned.put(pos, role);
                return true;
            }
        }
        for (var pos : candidates.get(role)) {
            if (visited.add(pos) && assign(assigned.get(pos), candidates, assigned, visited)) {
                assigned.put(pos, role);
                return true;
            }
        }
        return false;
    }
}
