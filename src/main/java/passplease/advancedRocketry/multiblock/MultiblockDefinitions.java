package passplease.advancedRocketry.multiblock;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;

public final class MultiblockDefinitions extends SimpleJsonResourceReloadListener {
    private Map<ResourceLocation, List<Definition>> definitions = Map.of();

    public MultiblockDefinitions() {
        super(new Gson(), "multiblock");
    }

    public List<Definition> templates(ResourceLocation type) {
        return definitions.getOrDefault(type, List.of());
    }

    public java.util.Set<ResourceLocation> controllers() { return definitions.keySet(); }

    public record Member(BlockPos pos, Option option) {}

    /** The actual choices at world coordinates, excluding air and the controller. */
    public record Layout(Definition definition, Direction facing, List<Member> members) {
        public Layout { members = List.copyOf(members); }

        public int countRole(ResourceLocation role) {
            int count = 0;
            for (Member member : members) {
                if (role.equals(member.option().portRole())) count++;
            }
            return count;
        }
    }

    /** A wildcard never claims blocks on its own. Controllers can select actual members inside it. */
    public interface MemberSelector {
        Validation select(ServerLevel level, BoundingBox bounds,
                          List<Member> selected);
    }

    public record Match(Validation validation, Layout layout) {}

    public Match match(ServerLevel level, MultiBlockController controller, Direction facing) {
        boolean unloaded = false;
        for (Definition definition : definitions.getOrDefault(controller.getMultiType(), List.of())) {
            var members = new ArrayList<Member>(definition.cells().size());
            Validation validation = definition.resolve(level, controller, facing, members);
            if (validation == Validation.VALID) {
                Layout layout = new Layout(definition, facing, members);
                validation = controller.validate(level, layout);
                if (validation == Validation.VALID) return new Match(validation, layout);
            }
            unloaded |= validation == Validation.UNLOADED;
        }
        return new Match(unloaded ? Validation.UNLOADED : Validation.INVALID, null);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, List<Definition>> loaded = new HashMap<>();
        // Stable precedence when several packs supply matching layouts.
        files.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            var id = entry.getKey();
            Definition.CODEC.parse(JsonOps.INSTANCE, entry.getValue())
                    .ifError(error -> LogUtils.getLogger().error("Invalid multiblock {}: {}", id, error.message()))
                    .result()
                    .filter(Definition::valid)
                    .ifPresentOrElse(definition -> loaded.computeIfAbsent(definition.controller().orElse(id),
                                    ignored -> new ArrayList<>()).add(definition),
                            () -> LogUtils.getLogger().error("Skipping invalid multiblock {}", id));
        });
        loaded.replaceAll((id, candidates) -> List.copyOf(candidates));
        definitions = Map.copyOf(loaded);
    }

    public record Option(Optional<ResourceLocation> block, Optional<ResourceLocation> tag,
                         boolean air, boolean any, Optional<ResourceLocation> role, Optional<ResourceLocation> structureType,
                         PartTier minTier) {
        // Legacy lathes and cutters expose bidirectional handlers on directional parts.
        ResourceLocation portRole() {
            var actual = role.orElse(null);
            return MultiblockPorts.ITEM.equals(actual) ? structureType.orElse(actual) : actual;
        }

        public Option {
            // Legacy typed cells retain their minimum even in external packs.
            if (structureType.isPresent() && structureType.get().getNamespace().equals("advancedrocketry")) {
                String path = structureType.get().getPath();
                PartTier implicit = switch (path) {
                    case "advanced_structure_block", "advancedmotor" -> PartTier.ADVANCED;
                    case "enhancedmotor" -> PartTier.ENHANCED;
                    case "elitemotor" -> PartTier.ELITE;
                    default -> PartTier.BASIC;
                };
                if (implicit != PartTier.BASIC) {
                    structureType = Optional.of(structureType.get().withPath(
                            path.equals("advanced_structure_block") ? "structure_block" : "motor"));
                    if (!minTier.satisfies(implicit)) minTier = implicit;
                }
            }
        }

        public Option(Optional<ResourceLocation> block, Optional<ResourceLocation> tag, boolean air, boolean any,
                      Optional<ResourceLocation> role, Optional<ResourceLocation> structureType) {
            this(block, tag, air, any, role, structureType, PartTier.BASIC);
        }

        public Option(Optional<ResourceLocation> block, Optional<ResourceLocation> tag, boolean air,
                      Optional<ResourceLocation> role, Optional<ResourceLocation> structureType) {
            this(block, tag, air, false, role, structureType);
        }

        private static final MapCodec<Option> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.optionalFieldOf("block").forGetter(Option::block),
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(Option::tag),
                Codec.BOOL.optionalFieldOf("air", false).forGetter(Option::air),
                Codec.BOOL.optionalFieldOf("any", false).forGetter(Option::any),
                ResourceLocation.CODEC.optionalFieldOf("role").forGetter(Option::role),
                ResourceLocation.CODEC.optionalFieldOf("structure_type").forGetter(Option::structureType),
                PartTier.CODEC.optionalFieldOf("min_tier", PartTier.BASIC).forGetter(Option::minTier)
        ).apply(instance, Option::new));

        private boolean valid() {
            int conditions = (block.isPresent() ? 1 : 0) + (tag.isPresent() ? 1 : 0) + (air ? 1 : 0)
                    + (structureType.isPresent() ? 1 : 0) + (any ? 1 : 0);
            return conditions == 1 && (!(air || any) || role.isEmpty() && minTier == PartTier.BASIC)
                    && block.map(BuiltInRegistries.BLOCK::containsKey).orElse(true);
        }

        private boolean empty() {
            return minTier == PartTier.BASIC && !air && !any && block.isEmpty() && tag.isEmpty() && role.isEmpty() && structureType.isEmpty();
        }
    }

    /**
     * any ignores a coordinate, including occupied blocks. In any_of it acts as an ordered fallback.
     * A standalone any with to defines an inclusive search volume for a MemberSelector.
     * Only the selected positions need to be loaded and available for binding.
     */
    public record Cell(BlockPos offset, Option single, Optional<List<Option>> alternatives, Optional<BlockPos> to) {
        public Cell(BlockPos offset, Option single, Optional<List<Option>> alternatives) {
            this(offset, single, alternatives, Optional.empty());
        }

        private static final Codec<Cell> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("offset").forGetter(Cell::offset),
                Option.CODEC.forGetter(Cell::single),
                Option.CODEC.codec().listOf().optionalFieldOf("any_of").forGetter(Cell::alternatives),
                BlockPos.CODEC.optionalFieldOf("to").forGetter(Cell::to)
        ).apply(instance, Cell::new));

        private boolean valid() {
            if (to.isPresent() && !single.any()) return false;
            if (offset.equals(BlockPos.ZERO) && !single.any()) return false;
            if (alternatives.isEmpty()) return single.valid();
            var options = alternatives.get();
            return single.empty() && !options.isEmpty() && options.stream().allMatch(Option::valid);
        }

        private Option resolve(ServerLevel level, BlockPos pos) {
            return PartMatcher.resolve(level, pos, alternatives.orElseGet(() -> List.of(single)));
        }

        /** Offsets are right, up, and forward relative to the controller. */
        public BlockPos worldPos(BlockPos controller, Direction facing) {
            return transform(controller, facing, offset);
        }

        private static BlockPos transform(BlockPos controller, Direction facing, BlockPos offset) {
            if (!facing.getAxis().isHorizontal()) throw new IllegalArgumentException("Expected horizontal facing");
            return controller.relative(facing.getClockWise(), offset.getX())
                    .above(offset.getY()).relative(facing, offset.getZ());
        }
    }

    public record Definition(Optional<ResourceLocation> controller, List<Cell> cells) {
        private static final Codec<Definition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.optionalFieldOf("controller").forGetter(Definition::controller),
                Cell.CODEC.listOf().fieldOf("cells").forGetter(Definition::cells)
        ).apply(instance, Definition::new));

        public Definition {
            cells = List.copyOf(cells);
        }

        private boolean valid() {
            var positions = new HashSet<BlockPos>();
            return !cells.isEmpty() && cells.stream().allMatch(cell -> cell.valid() && positions.add(cell.offset()));
        }

        private Validation resolve(ServerLevel level, MultiBlockController controller, Direction facing, List<Member> members) {
            boolean unloaded = false;
            for (Cell cell : cells) {
                BlockPos pos = cell.worldPos(controller.getControllerBE().getBlockPos(), facing);
                if (cell.single().any()) {
                    if (cell.to().isPresent() && controller instanceof MemberSelector selector) {
                        var origin = controller.getControllerBE().getBlockPos();
                        var end = Cell.transform(origin, facing, cell.to().get());
                        var bounds = BoundingBox.fromCorners(pos, end);
                        var selected = new ArrayList<Member>();
                        Validation result = selector.select(level, bounds, selected);
                        if (result != Validation.VALID) return result;
                        for (Member member : selected) {
                            var at = member.pos();
                            if (!bounds.isInside(at) || origin.equals(at) || level.isOutsideBuildHeight(at)
                                    || !level.getWorldBorder().isWithinBounds(at)) return Validation.INVALID;
                            if (!level.hasChunkAt(at)) return Validation.UNLOADED;
                            if (member.option().air() || member.option().any() || !member.option().valid()
                                    || !MultiblockBindings.canBind(level, at, controller)) return Validation.INVALID;
                            members.add(member);
                        }
                    }
                    continue;
                }
                if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
                    return Validation.INVALID;
                }
                if (!level.hasChunkAt(pos)) {
                    unloaded = true;
                } else {
                    Option choice = cell.resolve(level, pos);
                    if (choice == null) return Validation.INVALID;
                    if (!choice.air() && !choice.any()) {
                        if (!MultiblockBindings.canBind(level, pos, controller)) return Validation.INVALID;
                        members.add(new Member(pos, choice));
                    }
                }
            }
            if (controller instanceof MemberSelector && members.stream().map(Member::pos).distinct().count() != members.size())
                return Validation.INVALID;
            return unloaded ? Validation.UNLOADED : Validation.VALID;
        }
    }
}
