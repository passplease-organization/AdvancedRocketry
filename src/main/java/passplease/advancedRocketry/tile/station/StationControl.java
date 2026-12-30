package passplease.advancedRocketry.tile.station;

import passplease.advancedRocketry.tile.ResearchPort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.Facility;
import static passplease.advancedRocketry.tile.Facility.text;

public final class StationControl extends BlockEntity implements Facility, ResearchPort {
    private final ItemStackHandler artifacts;
    private final PlanetSearch search = new PlanetSearch();
    private int mode;
    private int lastSignal;

    public StationControl(BlockPos pos, BlockState state) {
        super(BlockRegister.STATION_CONTROL_ENTITY.get(), pos, state);
        artifacts = new ItemStackHandler(kind().slots) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return search.accepts(slot, stack); }
            @Override protected void onContentsChanged(int slot) { setChanged(); }
        };
    }

    @Override public ItemStackHandler items() { return artifacts; }
    private SpaceStation station() { return SpaceStation.at(level, worldPosition).orElse(null); }
    private static int minGravity() { return ARConfiguration.getCurrentConfig().allowZeroGSpacestations ? 0 : 10; }
    private static double approach(double current, double target, double step) {
        return current + Math.clamp(target - current, -step, step);
    }

    public static int altitude(int signal, boolean inverted) {
        return Math.min(190, 4 + (inverted ? 15 - signal : signal) * 13);
    }

    @Override public void tick(ServerLevel world) {
        if (kind() == Kind.WARP) {
            if (search.running() && search.tick(world, station(), artifacts, offerings())) setChanged();
            return;
        }
        var station = station();
        if (station == null || station.isWarping()) return;
        int power = world.getBestNeighborSignal(worldPosition);
        switch (kind()) {
            case ALTITUDE -> {
                if (station.isAnchored()) return;
                if (mode != 0) station.setTargetOrbitalDistance(altitude(power, mode == 2));
                double current = station.getOrbitalDistance();
                station.setOrbitalDistance((float) approach(current, station.getTargetOrbitalDistance(),
                        .1 * Math.max(1, 191 - current) / 190));
            }
            case GRAVITY -> {
                if (mode != 0) station.setTargetGravity(10 + 6 * (mode == 2 ? 15 - power : power));
                double target = Math.max(minGravity(), station.getTargetGravity()) / 100d;
                station.setGravitationalMultiplier((float) approach(station.getGravitationalMultiplier(), target, .001));
            }
            case ORIENTATION -> {
                if (station.isAnchored()) return;
                for (var axis : Direction.Axis.values()) {
                    var rotation = station.getRotationState(axis);
                    double speed = approach(rotation.getAngularVelocity(), rotation.getTargetAngularVelocity(),
                            station.getMaxRotationalAcceleration());
                    station.setAngularVelocity(axis, speed, world.getGameTime());
                }
            }
            default -> { }
        }
        int signal = comparator();
        if (signal != lastSignal) {
            lastSignal = signal;
            world.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override public int comparator() {
        var s = station();
        if (s == null) return 0;
        return switch (kind()) {
            case ALTITUDE -> Math.clamp((int)(s.getOrbitalDistance() + 5) / 13, 0, 15);
            case GRAVITY -> Math.clamp((int)((s.getGravitationalMultiplier() - .1) / .059), 0, 15);
            default -> 0;
        };
    }

    @Override public int take(passplease.advancedRocketry.item.BaseDataItem.Research type, int limit) {
        return transferResearch(type, limit, false);
    }
    @Override public int put(passplease.advancedRocketry.item.BaseDataItem.Research type, int limit) {
        return transferResearch(type, limit, true);
    }
    private int transferResearch(passplease.advancedRocketry.item.BaseDataItem.Research type, int limit, boolean load) {
        if (kind() != Kind.WARP) return 0;
        int moved = search.transfer(type, limit, load);
        if (moved > 0) setChanged();
        return moved;
    }

    private List<ItemStack> offerings() {
        return IntStream.range(0, 5).mapToObj(artifacts::getStackInSlot).toList();
    }

    private boolean warpButton(SpaceStation s, ServerPlayer player, int id) {
        if (id == 3) return passplease.advancedRocketry.GUI.ChartMenu.open(player, this);
        if (id >= 4 && id <= 7) {
            boolean ok = search.press(id, artifacts, s, player.serverLevel());
            if (ok) setChanged();
            else player.displayClientMessage(text("search_help"), true);
            return ok;
        }
        if (id == 2) {
            var result = s.beginWarp(offerings());
            player.displayClientMessage(text("warp." + result.name()), true);
            return true;
        }
        if (id != 0 && id != 1) return false;
        var manager = DimensionManager.get(level);
        var choices = new ArrayList<IOrbitable>();
        manager.getPlanets().stream().filter(s::isPlanetKnown).forEach(choices::add);
        choices.addAll(manager.getStars());
        choices.remove(s.getOrbitingBody());
        if (choices.isEmpty()) return false;
        choices.sort(Comparator.comparing(body -> body.getId().toString()));
        int index = choices.indexOf(s.getDestination().orElse(null));
        int next = index == -1 ? (id == 0 ? choices.size() - 1 : 0)
                : Math.floorMod(index + (id == 0 ? -1 : 1), choices.size());
        return s.setDestination(choices.get(next));
    }

    @Override public boolean press(ServerPlayer player, int button) {
        var s = station();
        if (s == null || s.isWarping()) return false;
        if (kind() == Kind.WARP) return warpButton(s, player, button);
        if (s.isAnchored() && kind() != Kind.GRAVITY) return false;
        if (kind() == Kind.ORIENTATION) {
            if (button == 6) {
                for (var axis : Direction.Axis.values()) s.setTargetRotationsPerHour(axis, 0);
            } else {
                if (button < 0 || button > 5) return false;
                var axis = Direction.Axis.values()[button / 2];
                int old = s.getRotationState(axis).getTargetRotationsPerHour();
                s.setTargetRotationsPerHour(axis, Math.clamp(old + (button % 2 == 0 ? -1 : 1), -60, 60));
            }
        } else if (button == 4) {
            mode = (mode + 1) % 3;
            setChanged();
        } else {
            if (button < 0 || button > 3 || mode != 0) return false;
            int delta = switch (button) { case 0 -> -10; case 1 -> -1; case 2 -> 1; default -> 10; };
            if (kind() == Kind.ALTITUDE)
                s.setTargetOrbitalDistance(Math.clamp(s.getTargetOrbitalDistance() + delta, 4, 190));
            else s.setTargetGravity(Math.clamp(s.getTargetGravity() + delta, minGravity(), 100));
        }
        return true;
    }

    @Override public Component status() {
        var s = station();
        if (s == null) return text("no_station");
        if (s.isWarping()) return text("warping", s.getRemainingWarpTime(level.getGameTime()));
        if (s.isAnchored() && kind() != Kind.GRAVITY) return text("warp.ANCHORED");
        return switch (kind()) {
            case ALTITUDE -> text("altitude", Math.round(s.getAltitude()), 200 * s.getTargetOrbitalDistance() + 100, text("mode." + mode));
            case GRAVITY -> text("gravity", Math.round(s.getGravitationalMultiplier() * 100), s.getTargetGravity(), text("mode." + mode));
            case ORIENTATION -> {
                var lines = Component.empty();
                for (var axis : Direction.Axis.values()) {
                    var r = s.getRotationState(axis);
                    lines.append(text("axis", axis.name(), Math.round(360 * r.getRotation(level.getGameTime(), 0)),
                            Math.round(72000 * r.getAngularVelocity()), r.getTargetRotationsPerHour())).append("\n");
                }
                yield lines;
            }
            case WARP -> {
                var dest = s.getDestination();
                yield Component.empty().append(text("warp", dest.map(IOrbitable::getName).orElse("—"), s.getFuelAmount(),
                        dest.map(s::getTravelCost).orElse(0), text("warp." + s.canWarp(offerings()).name()))).append("\n").append(search.status());
            }
            default -> Component.empty();
        };
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (kind() == Kind.WARP) search.save(tag);
        tag.putInt("control", mode);
        tag.put("artifacts", artifacts.serializeNBT(lookup));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        mode = Math.floorMod(tag.getInt("control"), 3);
        var data = tag.getCompound("artifacts");
        if (kind() == Kind.WARP) {
            search.load(tag);
            if (data.getInt("Size") == 5) {
                data = data.copy();
                data.putInt("Size", 9);
            }
        }
        if (data.getInt("Size") == kind().slots) artifacts.deserializeNBT(lookup, data);
    }
}
