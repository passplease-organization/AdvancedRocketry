package passplease.advancedRocketry.tile;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.item.ItemStationChip;
import passplease.advancedRocketry.rocket.RocketScanner;
import passplease.advancedRocketry.stations.StationModule;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;
import static passplease.advancedRocketry.tile.Facility.text;

/** Uses the same pad selection and invalidation as the rocket builder. */
public final class TileStationAssembler extends TileRocketBuilder implements Facility {
    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && stack.is(BlockRegister.SATELLITE_BAY.get().asItem())
                    || slot == 1 && stack.is(ItemRegister.STATION_CHIP.get());
        }
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private Component message = text("builder");
    private boolean packing;

    public TileStationAssembler(BlockPos pos, BlockState state) {
        super(BlockRegister.STATION_BUILDER_ENTITY.get(), pos, state);
    }
    @Override public ItemStackHandler items() { return inventory; }
    @Override public Component status() { return message; }
    @Override public boolean press(ServerPlayer player, int button) {
        if (packing || button < 0 || button > 1) return false;
        packing = true;
        try {
            message = process(player, button == 1);
        } finally {
            packing = false;
        }
        return true;
    }

    public Component bindChip(ServerPlayer player, SpaceStation station) {
        if (packing || level != player.serverLevel() || !player.mayBuild()
                || !level.mayInteract(player, worldPosition)
                || !station.canBindChip(player.getUUID())
                || DimensionManager.get(level).getStationManager()
                    .getSpaceObject(DimensionManager.SPACE_STATION, station.getId()).orElse(null) != station)
            return text("owner_only");
        var chip = inventory.getStackInSlot(1).copyWithCount(1);
        if (!inventory.getStackInSlot(3).isEmpty()) return text("clear_chip_output");
        if (!ItemStationChip.bind(chip, station, player)) return text("need_blank");
        inventory.extractItem(1, 1, false);
        inventory.setStackInSlot(3, chip);
        return text("bound", station.getId());
    }

    private Component process(ServerPlayer player, boolean pack) {
        var world = player.serverLevel();
        if (refresh(world) != Validation.VALID) return text("pad");
        var pad = pad();
        var positions = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(pad.min(), pad.max())) {
            if (!world.hasChunkAt(pos) || !world.getWorldBorder().isWithinBounds(pos)) return text("pad");
            var state = world.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.getDestroySpeed(world, pos) < 0 || RocketScanner.blacklisted(state)
                    || !world.mayInteract(player, pos) || !player.mayUseItemAt(pos, net.minecraft.core.Direction.UP, ItemStack.EMPTY))
                return text("invalid");
            positions.add(pos.immutable());
        }
        var chip = inventory.getStackInSlot(1);
        var destination = ItemStationChip.address(chip);
        if (destination.isEmpty() && chip.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag().contains(passplease.advancedRocketry.rocket.FlightPlan.KEY))
            return text("extension");
        if (destination.isEmpty()) {
            boolean found = false;
            boolean clear = false;
            // Only packed blocks move into orbit. The arriving rocket's footprint is checked at landing.
            for (var pos : positions) {
                if (!world.getBlockState(pos).is(BlockRegister.LANDING_PAD.get())) continue;
                found = true;
                var above = pos.mutable().move(net.minecraft.core.Direction.UP);
                while (above.getY() <= pad.max().getY() && world.getBlockState(above).isAir())
                    above.move(net.minecraft.core.Direction.UP);
                if (above.getY() > pad.max().getY()) {
                    clear = true;
                    break;
                }
            }
            if (!found) return text("station_pad_missing");
            if (!clear) return text("station_pad_blocked");
        }
        if (positions.isEmpty()) return text("invalid");
        var bounds = BoundingBox.encapsulatingPositions(positions).orElseThrow();
        if (!pack) return text("scan", bounds.getXSpan(), bounds.getYSpan(), bounds.getZSpan(), positions.size());
        if (!inventory.isItemValid(0, inventory.getStackInSlot(0)) || (!chip.isEmpty() && !inventory.isItemValid(1, chip))
                || !inventory.getStackInSlot(2).isEmpty() || !inventory.getStackInSlot(3).isEmpty()) return text("builder");
        var module = new ItemStack(ItemRegister.STATION_MODULE.get());
        var template = new StructureTemplate();
        template.fillFromWorld(world, new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ()),
                new BlockPos(bounds.getXSpan(), bounds.getYSpan(), bounds.getZSpan()), false, Blocks.AIR);
        if (destination.isPresent()) {
            var station = destination.get().resolveStation(DimensionManager.get(world));
            if (station == null || station.isWarping() || !station.getLevelKey().equals(DimensionManager.SPACE_STATION)
                    || positions.stream().noneMatch(pos -> world.getBlockState(pos).is(BlockRegister.DOCKING_PORT.get())))
                return text("extension");
            if (!StationModule.packExtension(module, template, station)) return text("module_encoding_failed");
        } else if (!StationModule.pack(module, template, player.getUUID())) return text("module_encoding_failed");

        var backups = positions.stream().map(p -> BlockSnapshot.create(world.dimension(), world, p)).toList();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        int removed = 0;
        boolean success = false;
        try {
            for (var entry : backups) {
                if (entry.getCurrentState() != entry.getState()) return text("invalid");
                removed++;
                world.removeBlockEntity(entry.getPos());
                if (!world.setBlock(entry.getPos(), Blocks.AIR.defaultBlockState(), flags)) return text("invalid");
            }
            inventory.setStackInSlot(3, inventory.extractItem(1, 1, false));
            inventory.extractItem(0, 1, false);
            inventory.setStackInSlot(2, module);
            success = true;
            return text("packed");
        } finally {
            if (!success) for (int i = removed - 1; i >= 0; i--) {
                var entry = backups.get(i);
                if (entry.getCurrentState() != entry.getState()) entry.restore(flags);
                else if (entry.getTag() != null && !entry.restoreBlockEntity(world, entry.getPos())) {
                    var original = entry.recreateBlockEntity(world.registryAccess());
                    if (original != null) world.setBlockEntity(original);
                }
            }
        }
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("inventory", inventory.serializeNBT(lookup));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        var data = tag.getCompound("inventory");
        if (data.getInt("Size") == 4) inventory.deserializeNBT(lookup, data);
    }
}
