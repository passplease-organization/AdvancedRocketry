package passplease.advancedRocketry.mission;

import net.neoforged.neoforge.common.NeoForge;
import passplease.advancedRocketry.api.RocketEvent;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.satellite.ISatellite;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.entity.EntityRegister;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.tile.Facility;

/** The planet owns the only copy of a deployed vehicle until the return entity is accepted. */
public abstract class MissionResourceCollection implements ISatellite {
    private static final TicketType<Long> RETURN = TicketType.create("advancedrocketry:mission_return", Long::compare, 80);
    private final DimensionManager manager;
    private final long id;
    private long start, duration, nextAttempt;
    private boolean settled, removed;
    private ResourceKey<Level> origin;
    private UUID vehicle;
    private CompoundTag snapshot;

    protected MissionResourceCollection(DimensionManager manager, long id) {
        this.manager = manager;
        this.id = id;
    }
    public static void register(DimensionManager manager) {
        manager.registerSatellite(MissionOreMining.TYPE, id -> new MissionOreMining(manager, id));
        manager.registerSatellite(MissionGasCollection.TYPE, id -> new MissionGasCollection(manager, id));
    }
    public static void begin(ServerLevel level, Planet planet, RocketEntity rocket, ResourceLocation type, double ticks) {
        var manager = DimensionManager.get(level);
        var mission = (MissionResourceCollection)manager.createSatellite(type);
        mission.start = manager.getGameTime();
        mission.duration = Math.max(1L, (long)ticks);
        mission.origin = level.dimension();
        mission.vehicle = rocket.getUUID();
        mission.snapshot = rocket.saveWithoutId(new CompoundTag());
        planet.addSatellite(mission);
        rocket.discard();
        NeoForge.EVENT_BUS.post(new RocketEvent.Reached(rocket, level.dimension()));
        NeoForge.EVENT_BUS.post(new RocketEvent.MissionStarted(rocket, mission.id, type));
    }
    @Override public final long getId() { return id; }
    @Override public final boolean isRemoved() { return removed; }
    public boolean tracks(UUID uuid) { return uuid != null && uuid.equals(vehicle); }
    public long remaining() { return Math.max(0, duration - Math.max(0, manager.getGameTime() - start)); }
    public Component status() {
        if (remaining() == 0) return Facility.text("returning");
        return Facility.text("mission", Facility.text(getType().getPath()), (int)(100d * (duration - remaining()) / duration),
                Math.ceilDiv(remaining(), 20L));
    }
    protected abstract void collect(ServerLevel level, RocketEntity rocket);

    @Override public final void tick(ISmallCelestialBody body) {
        if (removed || snapshot == null || remaining() > 0 || manager.getGameTime() < nextAttempt) return;
        nextAttempt = manager.getGameTime() + 20;
        var server = manager.missionServer();
        if (server == null || origin == null) return;
        var level = server.getLevel(origin);
        if (level == null) return;
        var rocket = new RocketEntity(EntityRegister.ROCKET.get(), level);
        rocket.load(snapshot.copy());
        if (!settled) {
            collect(level, rocket);
            rocket.startMissionReturn();
            snapshot = rocket.saveWithoutId(new CompoundTag());
            settled = true;
            if (body instanceof Planet planet) planet.update();
        }
        var chunk = new ChunkPos(rocket.blockPosition());
        level.getChunkSource().addRegionTicket(RETURN, chunk, 3, id);
        if (!level.hasChunkAt(rocket.blockPosition()) || level.getEntity(vehicle) != null
                || !level.noCollision(rocket, rocket.getBoundingBox())) return;
        if (level.addFreshEntity(rocket) && !rocket.isRemoved()) {
            removed = true;
            NeoForge.EVENT_BUS.post(new RocketEvent.MissionReturned(rocket, id, getType()));
            if (!rocket.isRemoved()) NeoForge.EVENT_BUS.post(new RocketEvent.Deorbiting(rocket));
        }
    }

    public CompoundTag summary() {
        var tag = new CompoundTag();
        tag.putLong("start", start);
        tag.putLong("duration", duration);
        return tag;
    }
    @Override public CompoundTag serializeNBT(HolderLookup.Provider lookup) {
        var tag = summary();
        if (snapshot != null) {
            tag.putString("origin", origin.location().toString());
            tag.putUUID("vehicle", vehicle);
            tag.put("rocket", snapshot.copy());
            tag.putBoolean("settled", settled);
        }
        return tag;
    }
    @Override public void deserializeNBT(HolderLookup.Provider lookup, CompoundTag tag) {
        start = tag.getLong("start");
        duration = Math.max(1, tag.getLong("duration"));
        if (!tag.contains("rocket")) return; // Public planet update
        origin = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(tag.getString("origin")));
        vehicle = tag.getUUID("vehicle");
        snapshot = tag.getCompound("rocket").copy();
        settled = tag.getBoolean("settled");
    }
}
