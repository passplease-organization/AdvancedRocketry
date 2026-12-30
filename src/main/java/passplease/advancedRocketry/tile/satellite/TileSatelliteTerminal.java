package passplease.advancedRocketry.tile.satellite;

import passplease.advancedRocketry.tile.ResearchPort;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.OreMapMenu;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.satellite.orbit.*;
import passplease.advancedRocketry.tile.Facility;
import static passplease.advancedRocketry.tile.Facility.text;

public final class TileSatelliteTerminal extends BlockEntity implements Facility, ResearchPort {
    private final ItemStackHandler slots = new ItemStackHandler(2) {
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 ? stack.is(ItemRegister.SATELLITE_CHIP.get()) : stack.is(ItemRegister.DATA_UNIT.get());
        }
        @Override protected void onContentsChanged(int slot) {
            if (slot == 0) pending = null;
            setChanged();
        }
    };
    public final Power power = new Power();
    public final class Power extends EnergyStorage {
        Power() { super(10000, 10000, 0); }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            int accepted = super.receiveEnergy(amount, simulate);
            if (!simulate && accepted > 0) setChanged();
            return accepted;
        }
        void spend() { if (energy > 0) { energy--; setChanged(); } }
    }

    private int stored;
    private Research research = Research.DISTANCE;
    private record Link(Planet planet, PoweredSatellite satellite, boolean reachable) {}

    public TileSatelliteTerminal(BlockPos pos, BlockState state) {
        super(BlockRegister.SATELLITE_TERMINAL_ENTITY.get(), pos, state);
    }
    @Override public ItemStackHandler items() { return slots; }

    private Link link() {
        if (!(level instanceof ServerLevel world)) return null;
        var chip = slots.getStackInSlot(0);
        var id = chip.get(ItemRegister.SATELLITE_ID.get());
        if (id == null || !chip.is(ItemRegister.SATELLITE_CHIP.get())) return null;
        var manager = DimensionManager.get(world);
        var here = DimensionManager.getEffectivePlanet(world, worldPosition).orElse(null);
        for (var planet : manager.getPlanets()) {
            if (planet.getSatellite(id) instanceof PoweredSatellite satellite && !satellite.isRemoved())
                return new Link(planet, satellite, here != null && manager.arePlanetsInSamePlanetMoonSystem(here.getId(), planet.getId()));
        }
        return null;
    }

    public boolean connected(OreMappingSatellite satellite) {
        var link = link();
        return power.getEnergyStored() > 0 && link != null && link.satellite == satellite && link.reachable;
    }
    @Override public void tick(ServerLevel world) {
        if (world.getGameTime() % 16 == 0 && link() != null) power.spend();
    }

    @Override public int take(Research type, int limit) {
        if (limit <= 0) return 0;
        if (stored == 0 && power.getEnergyStored() > 0) {
            var link = link();
            if (link != null && link.reachable && link.satellite instanceof ResearchSatellite source
                    && source.getResearch() == type) {
                int pulled = source.extract(link.planet, 1000, false);
                if (pulled == 0) return 0;
                research = type;
                stored = pulled;
            }
        }
        if (stored == 0 || type != research) return 0;
        int moved = Math.min(stored, limit);
        stored -= moved;
        setChanged();
        return moved;
    }
    @Override public int put(Research type, int limit) {
        if (limit <= 0 || stored == 1000 || stored > 0 && type != research) return 0;
        research = type;
        int moved = Math.min(limit, 1000 - stored);
        stored += moved;
        setChanged();
        return moved;
    }

    private java.util.UUID pending;
    private long pendingId, deadline;

    @Override public boolean press(ServerPlayer player, int id) {
        if (id == 1) {
            var unit = slots.getStackInSlot(1);
            if (!unit.is(ItemRegister.DATA_UNIT.get()) || stored == 0) return false;
            stored -= ItemRegister.DATA_UNIT.get().addData(unit, stored, research);
            setChanged();
            return true;
        }
        var link = link();
        if (id == 2) {
            var chip = slots.getStackInSlot(0);
            var number = chip.get(ItemRegister.SATELLITE_ID.get());
            if (number == null) return false;
            if (link != null) {
                if (!link.satellite.belongsTo(player.getUUID())) {
                    player.displayClientMessage(text("owner"), true);
                    return false;
                }
                if (!player.getUUID().equals(pending) || pendingId != number || level.getGameTime() > deadline) {
                    pending = player.getUUID();
                    pendingId = number;
                    deadline = level.getGameTime() + 60;
                    player.displayClientMessage(text("confirm_destroy"), true);
                    return true;
                }
                link.planet.removeSatellite(number);
            }
            pending = null;
            chip.remove(ItemRegister.SATELLITE_ID.get());
            setChanged();
            return true;
        }
        if (id != 0 || link == null || !link.reachable || power.getEnergyStored() < 1) return false;
        if (link.satellite instanceof OreMappingSatellite mapper) {
            if (OreMapMenu.open(player, mapper, this, null)) return true;
            player.displayClientMessage(text("scanner_link"), true);
            return false;
        }
        if (link.satellite instanceof ResearchSatellite source) {
            if (stored != 0 && research != source.getResearch()) {
                player.displayClientMessage(text("empty_buffer"), true);
                return false;
            }
            research = source.getResearch();
            stored += source.extract(link.planet, 1000 - stored, false);
            setChanged();
            return true;
        }
        player.displayClientMessage(text("passive"), true);
        return true;
    }

    @Override public Component status() {
        var link = link();
        var status = Component.literal(power.getEnergyStored() + " FE   ");
        if (link == null) status.append(text("no_link"));
        else {
            var sat = link.satellite;
            status.append(link.planet.getName() + " #" + sat.getId() + " ").append(text("sat." + sat.getType().getPath()));
            if (!link.reachable) status.append(text("too_far"));
            else if (power.getEnergyStored() == 0) status.append(text("power"));
            else status.append(" " + sat.getEnergyStored() + " FE");
        }
        return status.append("\n").append(text("buffer", stored, stored == 0 ? "—" : text("research." + research.getId().getPath())));
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("items", slots.serializeNBT(lookup));
        tag.put("power", power.serializeNBT(lookup));
        tag.putInt("points", stored);
        tag.putString("type", research.name());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        if (tag.getCompound("items").getInt("Size") == 2) slots.deserializeNBT(lookup, tag.getCompound("items"));
        if (tag.contains("power", 3)) power.deserializeNBT(lookup, tag.get("power"));
        for (var type : Research.values()) if (type.name().equals(tag.getString("type"))) {
            research = type;
            stored = Math.clamp(tag.getInt("points"), 0, 1000);
        }
    }
}
