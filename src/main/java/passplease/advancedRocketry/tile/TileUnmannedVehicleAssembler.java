package passplease.advancedRocketry.tile;

import passplease.advancedRocketry.api.ARConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.multiblock.LaunchPad;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Member;
import passplease.advancedRocketry.rocket.RocketScanner;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;
import static passplease.advancedRocketry.tile.Facility.text;

/** A hanging bay. Only the three arms of the frame are structure members. */
public final class TileUnmannedVehicleAssembler extends TileRocketBuilder implements Facility {
    private static final ResourceLocation FRAME = ResourceLocation.parse("advancedrocketry:hangar_frame");
    private final ItemStackHandler empty = new ItemStackHandler(0);
    private ResourceLocation selected;
    private Component result = Component.empty();

    public TileUnmannedVehicleAssembler(BlockPos pos, BlockState state) {
        super(BlockRegister.DEPLOYABLE_BUILDER_ENTITY.get(), pos, state);
    }

    @Override public ItemStackHandler items() { return empty; }

    @Override protected Validation scanPad(BoundingBox bounds, Function<BlockPos, Block> read, List<Member> members) {
        return scanFrame(worldPosition, structureFacing(), bounds, read, BlockRegister.STRUCTURE_TOWER.get(), members);
    }

    static Validation scanFrame(BlockPos worldPosition, Direction front, BoundingBox bounds, Function<BlockPos, Block> read,
                                Block tower, List<Member> members) {
        var frame = new ArrayList<BlockPos>();
        int height = arm(worldPosition, Direction.UP, 17, tower, read, frame);
        if (height < 0) return Validation.UNLOADED;
        int depth = arm(worldPosition.above(height), front.getOpposite(), 16, tower, read, frame);
        int left = arm(worldPosition, front.getCounterClockWise(), 16, tower, read, frame);
        if (left < 0 || depth < 0) return Validation.UNLOADED;
        int right = arm(worldPosition, front.getClockWise(), 16 - left, tower, read, frame);
        if (right < 0) return Validation.UNLOADED;
        if (height < 3 || depth < 2 || left + right < 2) return Validation.INVALID;
        for (var pos : frame) {
            if (!bounds.isInside(pos)) return Validation.INVALID;
            members.add(LaunchPad.member(pos, tower, FRAME));
        }
        return Validation.VALID;
    }

    private static int arm(BlockPos base, Direction direction, int max, Block tower,
                           Function<BlockPos, Block> read, List<BlockPos> frame) {
        for (int i = 1; i <= max; i++) {
            var pos = base.relative(direction, i);
            var block = read.apply(pos);
            if (block == null) return -1;
            if (block != tower) return i - 1;
            frame.add(pos);
        }
        return max;
    }

    @Override protected LaunchPad resolvePad(Layout layout) {
        return interior(worldPosition, structureFacing(), layout.members());
    }

    static LaunchPad interior(BlockPos worldPosition, Direction front, List<Member> members) {
        var frame = BoundingBox.encapsulatingPositions(members.stream().map(Member::pos).toList()).orElseThrow();
        var min = new BlockPos(frame.minX(), worldPosition.getY(), frame.minZ());
        var max = new BlockPos(frame.maxX(), frame.maxY() - 1, frame.maxZ());
        var inward = front.getOpposite();
        if (inward.getAxisDirection() == Direction.AxisDirection.POSITIVE) min = min.relative(inward);
        else max = max.relative(inward);
        return new LaunchPad(min, max);
    }

    public static List<Fluid> gases(ServerLevel world, BlockPos pos) {
        if (SpaceStation.at(world, pos).filter(s -> !s.isWarping()).isEmpty()) return List.of();
        return DimensionManager.getEffectivePlanet(world, pos).filter(Planet::isGasGiant)
                .map(Planet::getHarvestableGasses)
                .map(ARConfiguration.getCurrentConfig()::harvestableGases).orElse(List.of());
    }

    public ResourceLocation gas() {
        var gases = gases((ServerLevel)level, worldPosition);
        if (gases.isEmpty()) return null;
        if (selected != null && gases.stream().anyMatch(f -> BuiltInRegistries.FLUID.getKey(f).equals(selected)))
            return selected;
        return BuiltInRegistries.FLUID.getKey(gases.getFirst());
    }

    @Override public boolean press(ServerPlayer player, int button) {
        var world = player.serverLevel();
        if (button == 0 || button == 1) {
            var gases = gases(world, worldPosition);
            if (gases.isEmpty()) return false;
            int index = gases.indexOf(BuiltInRegistries.FLUID.get(gas()));
            selected = BuiltInRegistries.FLUID.getKey(gases.get(Math.floorMod(index + (button == 0 ? -1 : 1), gases.size())));
            result = Component.empty();
            setChanged();
        } else if (button == 2) {
            if (refresh(world) != Validation.VALID) result = text("frame");
            else {
                var stats = RocketScanner.scan(world, worldPosition, pad(), true);
                result = stats.canAssemble() && stats.seats().isEmpty() ? text("craft", stats.mass(), stats.thrust()) : text("invalid");
            }
        } else if (button == 3) {
            result = Component.translatable("message.advancedrocketry.flight." +
                    (RocketEntity.assemble(player, this).isPresent() ? "assembled" : "failed"));
        } else return false;
        return true;
    }

    @Override public Component status() {
        var gas = gas();
        return Component.empty().append(gas == null ? text("no_gas")
                : text("gas", new FluidStack(BuiltInRegistries.FLUID.get(gas), 1).getHoverName())).append(" ").append(result);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (selected != null) tag.putString("gas", selected.toString());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        selected = ResourceLocation.tryParse(tag.getString("gas"));
    }
}
