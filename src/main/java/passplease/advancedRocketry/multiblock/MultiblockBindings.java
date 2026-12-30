package passplease.advancedRocketry.multiblock;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockController.Validation;

/** Runtime lookup. The controller owns and persists the membership. Server thread only. */
public final class MultiblockBindings {
    private static final Map<ServerLevel, Map<BlockPos, Binding>> LEVELS = new IdentityHashMap<>();

    private record Binding(Block block, MultiBlockController controller, @Nullable ResourceLocation role) {}

    private MultiblockBindings() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(MultiblockBindings::registerCapabilities);
        NeoForge.EVENT_BUS.addListener(MultiblockBindings::onLevelUnload);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // A data-pack definition can select any registered block as a member.
        Block[] blocks = BuiltInRegistries.BLOCK.stream().toArray(Block[]::new);
        event.registerBlock(MultiBlockRegister.CONTROLLER,
                (level, pos, state, entity, context) -> {
                    if (!(level instanceof ServerLevel server) || !server.hasChunkAt(pos)) return null;
                    Map<BlockPos, Binding> bindings = LEVELS.get(server);
                    Binding binding = bindings == null ? null : bindings.get(pos);
                    if (binding == null || binding.block() != state.getBlock()) return null;
                    MultiBlockController controller = binding.controller();
                    var master = controller.getControllerBE();
                    return master.getLevel() == server && !master.isRemoved()
                            && server.hasChunkAt(master.getBlockPos()) && controller.constructed()
                            && server.getBlockEntity(master.getBlockPos()) == master ? controller : null;
                }, blocks);
    }

    /** onRemove runs after the state has changed, so the old binding cannot be found via capability. */
    public static void memberRemoved(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState before,
                                     net.minecraft.world.level.block.state.BlockState after) {
        if (before.getBlock() == after.getBlock() || !(level instanceof ServerLevel server)) return;
        var bindings = LEVELS.get(server);
        var binding = bindings == null ? null : bindings.get(pos);
        if (binding != null && binding.block() == before.getBlock())
            binding.controller().byChanged(server, pos, before, after);
    }

    public static boolean isBound(ServerLevel level, BlockPos pos, MultiBlockController controller) {
        var bindings = LEVELS.get(level);
        Binding existing = bindings == null ? null : bindings.get(pos);
        return existing != null && existing.controller() == controller
                && existing.block() == level.getBlockState(pos).getBlock();
    }

    static boolean canBind(ServerLevel level, BlockPos pos, MultiBlockController controller) {
        var bindings = LEVELS.get(level);
        Binding existing = bindings == null ? null : bindings.get(pos);
        return existing == null || existing.controller() == controller;
    }

    static @Nullable ResourceLocation portRole(Level level, BlockPos pos, MultiBlockController controller) {
        var bindings = LEVELS.get(level);
        Binding binding = bindings == null ? null : bindings.get(pos);
        return binding != null && binding.controller() == controller ? binding.role() : null;
    }

    /** The resolved options are the sole source of binding roles. */
    public static Validation assemble(ServerLevel level, MultiBlockController controller) {
        var master = controller.getControllerBE();
        if (master.getLevel() != level || master.isRemoved()) return Validation.INVALID;
        if (!level.hasChunkAt(master.getBlockPos())) return Validation.UNLOADED;
        if (level.getBlockEntity(master.getBlockPos()) != master) return Validation.INVALID;
        var match = MultiBlockRegister.DEFINITIONS.match(level, controller, controller.structureFacing());
        if (match.validation() != Validation.VALID) {
            if (controller.constructed()) controller.suspendBindings(level);
            return match.validation();
        }
        var layout = match.layout();
        var origin = master.getBlockPos();
        var old = controller.boundLayout();
        if (old != null && old.definition() == layout.definition() && old.facing() == layout.facing()
                && old.members().equals(layout.members()) && isBound(level, origin, controller)
                && layout.members().stream().allMatch(member -> isBound(level, member.pos(), controller))) {
            return Validation.VALID;
        }
        if (old != null) controller.suspendBindings(level);
        if (!bind(level, origin, controller, null)) return Validation.INVALID;
        for (var member : layout.members()) {
            if (!bind(level, member.pos(), controller, member.option().role().orElse(null))) {
                unbind(level, controller);
                return Validation.INVALID;
            }
        }
        controller.onAssembled(level, layout);
        level.invalidateCapabilities(origin);
        for (var member : layout.members()) level.invalidateCapabilities(member.pos());
        return Validation.VALID;
    }

    private static boolean bind(ServerLevel level, BlockPos pos, MultiBlockController controller,
                               @Nullable ResourceLocation role) {
        var master = controller.getControllerBE();
        if (master.getLevel() != level || master.isRemoved() || !level.hasChunkAt(pos)
                || level.isOutsideBuildHeight(pos)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir()) return false;
        if (!canBind(level, pos, controller)) return false;
        var bindings = LEVELS.computeIfAbsent(level, ignored -> new HashMap<>());
        bindings.put(pos.immutable(), new Binding(state.getBlock(), controller, role));
        return true;
    }

    public static void unbind(ServerLevel level, BlockPos pos, MultiBlockController controller) {
        var bindings = LEVELS.get(level);
        if (bindings == null) return;
        Binding binding = bindings.get(pos);
        if (binding != null && binding.controller() == controller) {
            bindings.remove(pos);
            if (bindings.isEmpty()) LEVELS.remove(level);
            level.invalidateCapabilities(pos);
        }
    }

    public static void unbind(ServerLevel level, MultiBlockController controller) {
        var bindings = LEVELS.get(level);
        if (bindings == null) return;
        var positions = bindings.entrySet().stream()
                .filter(entry -> entry.getValue().controller() == controller)
                .map(Map.Entry::getKey).toList();
        positions.forEach(pos -> unbind(level, pos, controller));
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel server) LEVELS.remove(server);
    }
}
