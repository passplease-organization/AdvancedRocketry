package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Cell;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Definition;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Option;
import passplease.advancedRocketry.multiblock.PartTier;

/**
 * Reads the loaded data-pack multiblock definitions and places the same cells the server will
 * validate. Tests use this instead of hard-coding large structures or structure labels.
 */
final class MultiblockGameTestSupport {
    @FunctionalInterface
    interface Chooser {
        /** Returning null uses the first valid option in the cell. */
        @Nullable BlockState choose(BlockPos offset, List<Option> options);
    }

    static final Chooser DEFAULT = (offset, options) -> null;

    record Placed(BlockPos controller, List<BlockPos> members, List<BlockPos> air) {}

    private MultiblockGameTestSupport() {}

    static BlockPos local(BlockPos controller, Direction facing, BlockPos offset) {
        return GameTestSupport.local(controller, facing, offset.getX(), offset.getY(), offset.getZ());
    }

    @SuppressWarnings("unchecked")
    static List<Definition> definitions(String structure) {
        try {
            Field field = MultiblockDefinitions.class.getDeclaredField("definitions");
            field.setAccessible(true);
            Map<ResourceLocation, List<Definition>> loaded =
                    (Map<ResourceLocation, List<Definition>>) field.get(MultiBlockRegister.DEFINITIONS);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Constants.MODID, structure);
            List<Definition> definitions = loaded.get(id);
            if (definitions == null || definitions.isEmpty()) {
                throw new IllegalStateException("no loaded multiblock definition for " + id);
            }
            return definitions;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not read multiblock definitions", e);
        }
    }

    static Block controllerBlock(String structure) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Constants.MODID, structure);
        Block block = BuiltInRegistries.BLOCK.get(id);
        if (block == Blocks.AIR) throw new IllegalStateException("missing controller block " + id);
        return block;
    }

    static BlockState controllerState(String structure, Direction facing) {
        return controllerBlock(structure).defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    static BlockState resolveOption(Option option) {
        if (option.air()) return Blocks.AIR.defaultBlockState();
        if (option.block().isPresent()) {
            return BuiltInRegistries.BLOCK.get(option.block().get()).defaultBlockState();
        }
        if (option.tag().isPresent()) {
            TagKey<Block> tag = TagKey.create(Registries.BLOCK, option.tag().get());
            var holders = BuiltInRegistries.BLOCK.getTagOrEmpty(tag);
            if (!holders.iterator().hasNext()) {
                throw new IllegalStateException("block tag " + tag + " is empty");
            }
            return holders.iterator().next().value().defaultBlockState();
        }
        if (option.structureType().isPresent()) {
            return structureBlock(option.structureType().get(), option.minTier()).defaultBlockState();
        }
        if (option.any()) return Blocks.AIR.defaultBlockState();
        throw new IllegalStateException("unsupported multiblock option " + option);
    }

    private static Block structureBlock(ResourceLocation type, PartTier tier) {
        return switch (type.getPath()) {
            // Decoding normalizes tiered names into a base type and a minimum tier.
            case "structure_block" -> switch (tier) {
                case BASIC -> BlockRegister.STRUCTURE_BLOCK.get();
                case ADVANCED -> BlockRegister.ADVANCED_STRUCTURE_BLOCK.get();
                default -> throw new IllegalStateException("No test casing for tier " + tier);
            };
            case "item_input" -> BlockRegister.ITEM_INPUT_PORT.get();
            case "item_output" -> BlockRegister.ITEM_OUTPUT_PORT.get();
            case "energy_input", "energy_output" -> BlockRegister.ENERGY_INPUT_PORT.get();
            case "fluid_input" -> BlockRegister.FLUID_INPUT_PORT.get();
            case "fluid_output" -> BlockRegister.FLUID_OUTPUT_PORT.get();
            case "motor" -> switch (tier) {
                case BASIC -> BlockRegister.MOTOR.get();
                case ADVANCED -> BlockRegister.ADVANCED_MOTOR.get();
                case ENHANCED -> BlockRegister.ENHANCED_MOTOR.get();
                case ELITE -> BlockRegister.ELITE_MOTOR.get();
            };
            default -> throw new IllegalStateException("unknown structure type " + type);
        };
    }

    static BlockState choose(ServerLevel level, BlockPos offset, List<Option> options, Chooser chooser) {
        BlockState chosen = chooser.choose(offset, options);
        if (chosen != null) return chosen;
        for (Option option : options) {
            BlockState state = resolveOption(option);
            if (state != null) return state;
        }
        throw new IllegalStateException("no option resolved at " + offset);
    }

    private static List<Option> options(Cell cell) {
        return cell.alternatives().map(List::copyOf).orElseGet(() -> List.of(cell.single()));
    }

    static Placed placeTemplate(GameTestHelper helper, BlockPos controller, Direction facing,
                                String structure, Chooser chooser) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(controller, controllerState(structure, facing));
        List<BlockPos> members = new ArrayList<>();
        List<BlockPos> air = new ArrayList<>();
        for (Definition definition : definitions(structure)) {
            for (Cell cell : definition.cells()) {
                BlockPos pos = local(controller, facing, cell.offset());
                BlockState state = choose(level, cell.offset(), options(cell), chooser);
                helper.setBlock(pos, state);
                if (state.isAir()) air.add(pos); else members.add(pos);
            }
        }
        return new Placed(controller.immutable(), List.copyOf(members), List.copyOf(air));
    }

    static Placed placeLevel(ServerLevel level, BlockPos controller, Direction facing,
                             String structure, Chooser chooser) {
        List<Definition> definitions = definitions(structure);
        int minX = controller.getX(), maxX = minX, minZ = controller.getZ(), maxZ = minZ;
        for (Definition definition : definitions) {
            for (Cell cell : definition.cells()) {
                BlockPos pos = local(controller, facing, cell.offset());
                minX = Math.min(minX, pos.getX());
                maxX = Math.max(maxX, pos.getX());
                minZ = Math.min(minZ, pos.getZ());
                maxZ = Math.max(maxZ, pos.getZ());
            }
        }
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        level.setBlock(controller, controllerState(structure, facing), Block.UPDATE_ALL);
        List<BlockPos> members = new ArrayList<>();
        List<BlockPos> air = new ArrayList<>();
        for (Definition definition : definitions) {
            for (Cell cell : definition.cells()) {
                BlockPos pos = local(controller, facing, cell.offset());
                BlockState state = choose(level, cell.offset(), options(cell), chooser);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                if (state.isAir()) air.add(pos); else members.add(pos);
            }
        }
        return new Placed(controller.immutable(), List.copyOf(members), List.copyOf(air));
    }

    /** Places only definition cells; the controller block must already exist at its position. */
    static Placed placeMembers(ServerLevel level, BlockPos controller, Direction facing, String structure,
                               Chooser chooser) {
        List<Definition> definitions = definitions(structure);
        int minX = controller.getX(), maxX = minX, minZ = controller.getZ(), maxZ = minZ;
        for (Definition definition : definitions) {
            for (Cell cell : definition.cells()) {
                BlockPos pos = local(controller, facing, cell.offset());
                minX = Math.min(minX, pos.getX());
                maxX = Math.max(maxX, pos.getX());
                minZ = Math.min(minZ, pos.getZ());
                maxZ = Math.max(maxZ, pos.getZ());
            }
        }
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, true);
            }
        }
        List<BlockPos> members = new ArrayList<>();
        List<BlockPos> air = new ArrayList<>();
        for (Definition definition : definitions) {
            for (Cell cell : definition.cells()) {
                BlockPos pos = local(controller, facing, cell.offset());
                BlockState state = choose(level, cell.offset(), options(cell), chooser);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                if (state.isAir()) air.add(pos); else members.add(pos);
            }
        }
        return new Placed(controller.immutable(), List.copyOf(members), List.copyOf(air));
    }

    /** Clears a world-space multiblock placed with {@link #placeLevel}. */
    static void clearLevel(ServerLevel level, Placed placed, String structure, Direction facing) {
        for (Definition definition : definitions(structure)) {
            for (Cell cell : definition.cells()) {
                level.setBlock(local(placed.controller(), facing, cell.offset()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(placed.controller(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Clears the controller and every definition cell, including air cells. */
    static void clearTemplate(GameTestHelper helper, BlockPos controller, Direction facing, String structure) {
        List<Definition> definitions = definitions(structure);
        for (Definition definition : definitions) {
            for (Cell cell : definition.cells()) {
                helper.setBlock(local(controller, facing, cell.offset()), Blocks.AIR);
            }
        }
        helper.setBlock(controller, Blocks.AIR);
    }

    static BlockPos firstMember(GameTestHelper helper, Placed placed, String structure, Direction facing,
                                java.util.function.Predicate<Option> predicate) {
        for (Definition definition : definitions(structure)) {
            for (Cell cell : definition.cells()) {
                List<Option> options = options(cell);
                if (options.stream().anyMatch(predicate)) return local(placed.controller(), facing, cell.offset());
            }
        }
        throw new IllegalStateException("no matching cell in " + structure);
    }

    static BlockPos memberAt(BlockPos controller, Direction facing, int right, int up, int forward) {
        return GameTestSupport.local(controller, facing, right, up, forward);
    }
}
