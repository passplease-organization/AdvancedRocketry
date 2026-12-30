package passplease.advancedRocketry.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.api.multiblock.MultiBlockStructure;
import passplease.advancedRocketry.multiblock.MultiblockBindings;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;

public class BlockLathePart extends Block implements MultiBlockStructure.Model {
    public static final BooleanProperty HIDDEN = BooleanProperty.create("hidden");

    private final List<ResourceLocation> structureTypes;

    public BlockLathePart(Properties properties, String structureType) {
        super(properties);
        structureTypes = List.of(ResourceLocation.fromNamespaceAndPath("advancedrocketry", structureType));
        registerDefaultState(defaultBlockState().setValue(HIDDEN, false));
    }

    void registerStructureCapability(RegisterCapabilitiesEvent event) {
        passplease.advancedRocketry.multiblock.PartMatcher.register(this, structureTypes);
        event.registerBlock(MultiBlockRegister.STRUCTURE,
                (level, pos, state, entity, context) -> level instanceof ServerLevel server
                        ? structureAt(server, pos) : null, this);
    }

    private MultiBlockStructure structureAt(ServerLevel level, BlockPos pos) {
        BlockPos member = pos.immutable();
        return new MultiBlockStructure() {
            @Override public List<ResourceLocation> getStructureType() { return structureTypes; }

            @Override public MultiBlockController getController() {
                return level.getCapability(MultiBlockRegister.CONTROLLER, member, null);
            }

            @Override public void setController(MultiBlockController controller) {
                if (controller != null) {
                    if (controller.getControllerBE().getLevel() == level) MultiBlockController.construct(controller);
                } else {
                    var previous = getController();
                    if (previous != null) MultiblockBindings.unbind(level, member, previous);
                }
            }

            @Override public boolean constructed() { return getController() != null; }

            @Override public void onDeconstruct(ServerLevel world, BlockPos pos, BlockState state) {
                setController(null);
            }

            @Override public void byChanged(ServerLevel world, BlockPos pos, BlockState previous, BlockState current) {
                var controller = getController();
                if (controller != null) controller.byChanged(world, pos, previous, current);
            }
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HIDDEN);
    }

    @Override
    public RenderShape structureRenderShape(BlockState state) {
        return state.getValue(HIDDEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        checkVisibility(state, level, pos);
    }

    static void checkVisibility(BlockState state, ServerLevel level, BlockPos pos) {
        if (!state.getValue(HIDDEN)) return;
        if (level.getCapability(MultiBlockRegister.CONTROLLER, pos, null) == null) {
            updateVisibility(level, pos, false);
        } else {
            level.scheduleTick(pos, state.getBlock(), 20);
        }
    }

    public static void updateVisibility(ServerLevel level, BlockPos pos, boolean hidden) {
        if (!level.hasChunkAt(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock().getStateDefinition().getProperty(HIDDEN.getName()) != HIDDEN
                || state.getValue(HIDDEN) == hidden) return;
        level.setBlock(pos, state.setValue(HIDDEN, hidden), Block.UPDATE_CLIENTS);
        if (hidden) {
            // A saved member can load independently of its controller.
            level.scheduleTick(pos, state.getBlock(), 20);
        }
    }
}
