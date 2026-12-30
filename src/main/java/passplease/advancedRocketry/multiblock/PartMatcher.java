package passplease.advancedRocketry.multiblock;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Option;

/** Static part types are available before placement. In the real world the capability is authoritative. */
public final class PartMatcher {
    private static final Map<Block,List<ResourceLocation>> TYPES = new IdentityHashMap<>();
    private PartMatcher() {}

    public static void register(Block block, List<ResourceLocation> types) {
        TYPES.put(block,List.copyOf(types));
    }

    static boolean accepts(Option option, BlockState state, List<ResourceLocation> types) {
        if (option.any()) return true;
        if (option.air()) return state.isAir();
        if (state.isAir() || !PartTier.of(state).satisfies(option.minTier())) return false;
        if (option.structureType().isPresent()) return types.contains(option.structureType().get());
        if (option.block().isPresent()) return state.is(BuiltInRegistries.BLOCK.get(option.block().get()));
        return state.is(TagKey.create(Registries.BLOCK,option.tag().orElseThrow()));
    }

    public static Option resolve(ServerLevel level, BlockPos pos, List<Option> options) {
        var state = level.getBlockState(pos);
        List<ResourceLocation> types = null;
        for (var option : options) {
            if (types == null && option.structureType().isPresent() && !state.isAir()) {
                var capability = level.getCapability(MultiBlockRegister.STRUCTURE,pos,null);
                types = capability == null ? List.of() : capability.getStructureType();
            }
            if (accepts(option,state,types)) return option;
        }
        return null;
    }

    public static boolean placed(ServerLevel level, BlockPos pos, Projection.Part part) {
        if (part.rules().isEmpty()) return false; // Retain Create's exact facing/state checks for controllers.
        return resolve(level,pos,part.rules()) != null;
    }

    static ResourceLocation portRole(Projection.Part part, Block block) {
        for (var option : part.rules())
            if (accepts(option, block.defaultBlockState(), TYPES.getOrDefault(block, List.of())))
                return option.portRole();
        return null;
    }

    static List<Block> candidates(Option option) {
        if (option.air()) return List.of(Blocks.AIR);
        if (option.any()) return List.of();
        var result = new ArrayList<Block>();
        for (var block : BuiltInRegistries.BLOCK) {
            var state = block.defaultBlockState();
            if (block.asItem() != Items.AIR && accepts(option,state,TYPES.getOrDefault(block,List.of())))
                result.add(block);
        }
        result.sort(Comparator.comparing((Block block) -> PartTier.of(block.defaultBlockState()))
                .thenComparing(block -> BuiltInRegistries.BLOCK.getKey(block)));
        return List.copyOf(result);
    }
}
