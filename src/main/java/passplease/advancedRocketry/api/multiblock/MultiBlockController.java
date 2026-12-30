package passplease.advancedRocketry.api.multiblock;

import java.util.List;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;
import passplease.advancedRocketry.multiblock.MultiblockBindings;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;

public interface MultiBlockController extends MultiBlockStructure {
    @Override
    default List<ResourceLocation> getStructureType() {
        return List.of(getMultiType());
    }

    @Override
    default MultiBlockController getController() {
        return this;
    }

    @Override
    default void setController(@Nullable MultiBlockController controller) {}

    enum Validation {
        VALID, UNLOADED, INVALID
    }

    /** Additional read-only constraints on a fully matched data-pack layout. */
    Validation validate(ServerLevel level, Layout layout);

    default Direction structureFacing() {
        return getControllerBE().getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    /** Called only after all bindings have been published successfully. */
    void onAssembled(ServerLevel level, Layout layout);

    @Nullable Layout boundLayout();

    ResourceLocation getMultiType();

    default void addStructure(MultiBlockStructure structure, BlockPos memberPos) {
        BlockPos member = memberPos.immutable();
        addStructListener((level, pos, state) -> {
            if (member.equals(pos)) structure.onDeconstruct(level, pos, state);
        });
    }

    /** The controller chooses when to dispatch its listeners. */
    void addStructListener(StructureListener listener);

    @FunctionalInterface
    interface StructureListener {
        /** The position and state refer to the associated member. */
        void accept(ServerLevel level, BlockPos pos, BlockState state);
    }

    BlockEntity getControllerBE();

    default @Nullable IItemHandler getItemHandler() { return null; }

    default @Nullable IFluidHandler getFluidHandler() { return null; }

    default @Nullable IEnergyStorage getEnergyHandler() { return null; }

    /** Withdraw runtime bindings while retaining saved membership. */
    default void suspendBindings(ServerLevel level) {
        MultiblockBindings.unbind(level, this);
    }

    @OnlyIn(Dist.CLIENT)
    BlockEntityRenderer<?> getRenderer();

    static boolean construct(MultiBlockController controller) {
        return controller.getControllerBE().getLevel() instanceof ServerLevel level
                && construct(level, controller) == Validation.VALID;
    }

    /** Shared by initial construction, saved machines and live revalidation. */
    static Validation construct(ServerLevel level, MultiBlockController controller) {
        return MultiblockBindings.assemble(level, controller);
    }
}
