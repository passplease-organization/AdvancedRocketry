package passplease.advancedRocketry.entity;

import net.neoforged.neoforge.common.NeoForge;
import passplease.advancedRocketry.api.RocketEvent;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.advancements.ARAdvancements;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.mission.MissionGasCollection;
import passplease.advancedRocketry.mission.MissionOreMining;
import passplease.advancedRocketry.mission.MissionResourceCollection;
import passplease.advancedRocketry.tile.TileUnmannedVehicleAssembler;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.rocket.RocketStats.Fuel;

/** Server-owned flight. Controls never supply position, speed, fuel, or a destination. */
final class RocketFlight {
    enum Phase { GROUNDED, COUNTDOWN, ASCENDING, ORBITING, DESCENDING, FALLING }
    private static final TicketType<UUID> FLIGHT = TicketType.create("advancedrocketry:flight", UUID::compareTo, 60);
    private final RocketEntity rocket;
    private Phase phase = Phase.GROUNDED;
    private int countdown;
    private boolean builderLaunch;

    int builderCountdown() { return builderLaunch ? countdownSeconds() : 0; }
    private UUID operator;
    UUID operator() { return operator; }
    private double velocity, acceleration;
    private int orbit;
    private BlockPos landing;
    private FlightPlan origin, target, returnTo, reserved;
    private BlockPos linkedPad;
    private BlockPos pad;
    boolean transferring;
    BlockPos hangar;
    Direction forward;
    ResourceLocation gas;
    private Vec3 berth;
    private boolean horizontal;
    private ResourceLocation missionPlanet;

    RocketFlight(RocketEntity rocket) { this.rocket = rocket; }
    boolean parked() { return phase == Phase.GROUNDED; }

    int countdownSeconds() { return phase == Phase.COUNTDOWN ? (countdown + 19) / 20 : 0; }

    int ignitionPercent() {
        return switch (phase) {
            case COUNTDOWN -> Math.clamp(100 - countdown, 0, 100);
            case ASCENDING -> 100;
            case DESCENDING -> hangar != null || rocket.getY() < 300
                    && ARConfiguration.getCurrentConfig().automaticRetroRockets ? 100 : 0;
            default -> 0;
        };
    }
    private FlightPlan.Range range() {
        // Saved creative motors share the monopropellant fuel type. Only count active engine positions.
        var engines = rocket.stats().engines();
        for (var part : rocket.parts()) {
            if (part.state().is(BlockRegister.CREATIVE_ROCKET_MOTOR.get())
                    && engines.stream().anyMatch(engine -> engine.position().equals(part.pos())))
                return FlightPlan.Range.UNLIMITED;
        }
        return engines.stream().anyMatch(e -> e.fuel() == Fuel.NUCLEAR)
                ? FlightPlan.Range.STAR_SYSTEM : FlightPlan.Range.PLANET;
    }

    private void phase(Phase next) {
        phase = next;
        rocket.syncPhase(next);
    }

    private void notifyCrew(String key, Object... args) {
        var message = Component.translatable("message.advancedrocketry.flight." + key, args);
        for (var rider : rocket.getPassengers()) if (rider instanceof ServerPlayer player)
            player.displayClientMessage(message, true);
        if (!rocket.isVehicle() && operator != null && rocket.level() instanceof ServerLevel level) {
            var player = level.getServer().getPlayerList().getPlayer(operator);
            if (player != null) player.displayClientMessage(message, true);
        }
    }

    private boolean launching;

    void cancelCountdown(RocketEvent.LaunchCancelled.Reason reason) {
        if (phase == Phase.COUNTDOWN) {
            phase(Phase.GROUNDED);
            countdown = 0;
            if (reason != RocketEvent.LaunchCancelled.Reason.VALIDATION_FAILED) notifyCrew("cancelled");
            NeoForge.EVENT_BUS.post(new RocketEvent.LaunchCancelled(rocket, reason));
        }
    }

    void command(ServerPlayer player) {
        var level = player.serverLevel();
        if (phase == Phase.COUNTDOWN) {
            cancelCountdown(RocketEvent.LaunchCancelled.Reason.MANUAL);
        } else if (phase == Phase.ORBITING) {
            descend();
        } else remoteLaunch(level, player);
    }

    void remoteLaunch(ServerLevel level, ServerPlayer player) {
        remoteLaunch(level, player, false);
    }

    void remoteLaunch(ServerLevel level, ServerPlayer player, boolean fromBuilder) {
        if (launching || !rocket.parked()) return;
        var previousOperator = operator;
        operator = player == null ? null : player.getUUID();
        launching = true;
        try {
            if (!prepare(level)) return;
            var event = NeoForge.EVENT_BUS.post(new RocketEvent.PreLaunch(rocket, player));
            if (event.isCanceled() || !rocket.parked() || rocket.level() != level
                    || (fromBuilder && (rocket.isVehicle() || rocket.isPassenger()))) {
                notifyCrew("cancelled");
                return;
            }
            builderLaunch = fromBuilder;
            countdown = 200;
            phase(Phase.COUNTDOWN);
            notifyCrew("countdown", 10);
        } finally {
            if (phase != Phase.COUNTDOWN) operator = previousOperator;
            launching = false;
        }
    }

    Component telemetry() {
        int fuel = 0;
        for (int i = 0; i < rocket.propulsion().getTanks(); i++) fuel += rocket.propulsion().getFluidInTank(i).getAmount();
        return Facility.text("telemetry", Facility.text("phase." + phase.name()), rocket.getBlockY(),
                Math.round(velocity * 100) / 100d, fuel);
    }

    private FlightPlan route(FlightPlan from, FlightPlan chip) {
        return from != null && chip != null && chip.target().equals(from.target()) && chip.station() == from.station()
                && returnTo != null ? returnTo : chip;
    }

    private FlightPlan plannedRoute(ServerLevel level, FlightPlan from) {
        var linked = passplease.advancedRocketry.tile.station.TileLandingPad.override(level, rocket.blockPosition());
        if (linked.isEmpty()) return route(from, rocket.destination());
        var targetLevel = level.getServer().getLevel(linked.get().dimension());
        return targetLevel == null ? null : FlightPlan.departure(targetLevel, linked.get().pos());
    }

    Component boardingMessage(ServerLevel level) {
        var message = Component.translatable("message.advancedrocketry.flight.boarded");
        var plan = plannedRoute(level, FlightPlan.departure(level, rocket.blockPosition()));
        if (plan == null) return message;
        message.append(" · ");
        if (plan.station() > 0) return message.append(Facility.text("station", plan.station()));
        var planet = DimensionManager.get(level).getPlanet(plan.target()).orElse(null);
        return message.append(planet == null ? plan.target().toString() : planet.getName())
                .append(" (" + plan.x() + ", " + plan.z() + ")");
    }

    private boolean prepare(ServerLevel level) {
        origin = FlightPlan.departure(level, rocket.blockPosition());
        linkedPad = null;
        target = rocket.destination();
        missionPlanet = null;
        boolean recovery = rocket.missionChip().is(passplease.advancedRocketry.item.ItemRegister.SATELLITE_CHIP.get());
        if (recovery) {
            if (hangar != null || !rocket.recoverSatellite(level, false)) {
                notifyCrew("destination");
                return false;
            }
            target = null;
        } else if (hangar != null || MissionOreMining.target(rocket.missionChip()) != null) {
            var planet = DimensionManager.getEffectivePlanet(level, rocket.blockPosition()).orElse(null);
            if (planet == null || origin == null || rocket.isVehicle() || rocket.hasPayload() || !rocket.stats().seats().isEmpty()) {
                notifyCrew("destination");
                return false;
            }
            missionPlanet = planet.getId();
            if (hangar != null) {
                if (level.hasChunkAt(hangar) && level.getBlockEntity(hangar) instanceof TileUnmannedVehicleAssembler bay)
                    gas = bay.gas();
                if (origin.station() <= 0 || !planet.isGasGiant() || gas == null
                        || ARConfiguration.getCurrentConfig().harvestableGases(planet.getHarvestableGasses()).stream().noneMatch(fluid -> gas.equals(BuiltInRegistries.FLUID.getKey(fluid)))) {
                    notifyCrew("destination");
                    return false;
                }
                if (!rocket.propulsion().burn(1, false)) { notifyCrew("fuel"); return false; }
                return true;
            }
            if (MissionOreMining.definition(level, rocket.missionChip()) == null) {
                notifyCrew("destination");
                return false;
            }
        }
        if (!recovery && missionPlanet == null) {
            var linked = passplease.advancedRocketry.tile.station.TileLandingPad.override(level, rocket.blockPosition());
            target = plannedRoute(level, origin);
            if (linked.isPresent()) {
                if (target == null) {
                    notifyCrew("destination");
                    return false;
                }
                if (target.station() > 0) {
                    linkedPad = linked.get().pos();
                    var station = target.resolveStation(DimensionManager.get(level));
                    if (station == null || station.getLandingPad(linkedPad).isEmpty()) {
                        notifyCrew("destination");
                        return false;
                    }
                }
            }
        }
        if (origin == null || target == null && missionPlanet == null && !recovery && !rocket.hasPayload()
                || target != null && target.resolve(level, rocket.blockPosition(), range()) == null) {
            notifyCrew("destination");
            return false;
        }
        var config = ARConfiguration.getCurrentConfig();
        double gravity = config.gravityAffectsFuel ? DimensionManager.getGravityMultiplier(level, rocket.blockPosition()) : 1;
        acceleration = (rocket.stats().thrust() - rocket.stats().mass() * gravity) / 10000d;
        orbit = origin.station() > 0 ? config.stationClearanceHeight : config.orbit;
        if (acceleration <= 0 || !Double.isFinite(acceleration) || orbit <= rocket.getY()) {
            notifyCrew("thrust");
            return false;
        }
        int needed = (int)Math.ceil(Math.sqrt(2 * (orbit - rocket.getY()) / acceleration));
        if (!rocket.propulsion().burn(needed, false)) {
            notifyCrew("fuel");
            return false;
        }
        return true;
    }

    void tick(ServerLevel level) {
        if (parked()) return;
        if (phase == Phase.COUNTDOWN) {
            if (!builderLaunch && !rocket.stats().seats().isEmpty() && !rocket.isVehicle()) {
                cancelCountdown(RocketEvent.LaunchCancelled.Reason.PILOT_LEFT);
                return;
            }
            if (--countdown > 0) {
                if (countdown % 20 == 0) notifyCrew("countdown", countdown / 20);
                return;
            }
            if (!prepare(level)) {
                cancelCountdown(RocketEvent.LaunchCancelled.Reason.VALIDATION_FAILED);
                return;
            }
            landing = rocket.blockPosition();
            if (hangar != null) {
                berth = rocket.position();
                horizontal = false;
            }
            release(level);
            velocity = 0;
            phase(Phase.ASCENDING);
            NeoForge.EVENT_BUS.post(new RocketEvent.Launch(rocket));
            if (rocket.isRemoved()) return;
        }
        if (rocket.tickCount % 20 == 0 || rocket.tickCount <= 1)
            level.getChunkSource().addRegionTicket(FLIGHT, rocket.chunkPosition(), 2, rocket.getUUID());
        if (hangar != null) {
            flyCollector(level);
            return;
        }
        if (phase == Phase.ORBITING) {
            if (!rocket.isVehicle()) descend();
            return;
        }
        if (phase == Phase.ASCENDING) {
            if (rocket.propulsion().burn(1, true)) velocity += acceleration;
            else phase(Phase.FALLING);
        }
        if (phase == Phase.FALLING) velocity = Math.max(-3, velocity - 0.04);
        if (phase == Phase.DESCENDING) {
            double distance = rocket.getY() - landing.getY();
            velocity = -Math.min(3, Math.max(0.12, Math.sqrt(Math.max(0, distance) * 0.06)));
        }
        if (phase == Phase.ASCENDING) velocity = Math.min(velocity, orbit - rocket.getY());
        rocket.setDeltaMovement(0, velocity, 0);
        rocket.move(MoverType.SELF, rocket.getDeltaMovement());
        rocket.fallDistance = 0;
        for (var passenger : rocket.getPassengers()) passenger.fallDistance = 0;
        if (rocket.verticalCollision) {
            if (velocity > 0) { phase(Phase.FALLING); velocity = 0; }
            else {
                boolean landed = phase == Phase.DESCENDING;
                phase(Phase.GROUNDED);
                if (landed) ARAdvancements.land(level, rocket.getPassengers());
                if (pad != null && Math.abs(rocket.getY() - pad.getY() - 1) > .01) release(level);
                velocity = 0;
                rocket.setDeltaMovement(Vec3.ZERO);
                notifyCrew(landed ? "landed" : "crashed");
                if (landed) NeoForge.EVENT_BUS.post(new RocketEvent.Landed(rocket));
                else NeoForge.EVENT_BUS.post(new RocketEvent.Crashed(rocket));
                return;
            }
            rocket.setDeltaMovement(Vec3.ZERO);
        } else if (phase == Phase.ASCENDING && rocket.getY() >= orbit - 1E-6) {
            velocity = 0;
            rocket.setDeltaMovement(Vec3.ZERO);
            phase(Phase.ORBITING);
            NeoForge.EVENT_BUS.post(new RocketEvent.InOrbit(rocket));
            if (!rocket.isRemoved() && phase == Phase.ORBITING) arrive(level);
        } else if (rocket.tickCount % 10 == 0) {
            var p = rocket.propulsion();
            notifyCrew("status", rocket.getBlockY(), p.amount(Fuel.MONOPROPELLANT) + p.amount(Fuel.BIPROPELLANT)
                    + p.amount(Fuel.NUCLEAR), p.amount(Fuel.OXIDIZER));
        }
    }

    private void descend() {
        if (phase == Phase.DESCENDING) return;
        phase(Phase.DESCENDING);
        velocity = 0;
        NeoForge.EVENT_BUS.post(new RocketEvent.Deorbiting(rocket));
    }

    void startReturn() {
        // 这里只构建任务快照，实际返航事件等实体成功入场后发布。
        missionPlanet = null;
        phase(Phase.DESCENDING);
        velocity = 0;
        if (hangar != null) {
            horizontal = true;
            rocket.setPos(berth.relative(forward, 64).add(0, -4d * rocket.size().getY(), 0));
        }
        rocket.setDeltaMovement(Vec3.ZERO);
    }

    // Depart below the station. On return, align with the bay before rising into the frame.
    private void flyCollector(ServerLevel level) {
        boolean returning = phase == Phase.DESCENDING;
        double drop = 4d * rocket.size().getY();
        Vec3 below = berth.add(0, -drop, 0);
        Vec3 targetPos = returning ? (horizontal ? below : berth)
                : (horizontal ? below.relative(forward, Math.sqrt(128 * 128 - drop * drop)) : below);
        Vec3 delta = targetPos.subtract(rocket.position());
        double distance = delta.length();
        if (distance < 0.001) {
            rocket.setPos(targetPos);
            rocket.setDeltaMovement(Vec3.ZERO);
            velocity = 0;
            if (horizontal == returning) {
                horizontal = !horizontal;
            } else if (returning) {
                phase(Phase.GROUNDED);
                notifyCrew("landed");
                NeoForge.EVENT_BUS.post(new RocketEvent.Landed(rocket));
            } else {
                var planet = DimensionManager.get(level).getPlanet(missionPlanet).orElse(null);
                if (planet != null) MissionResourceCollection.begin(level, planet, rocket, MissionGasCollection.TYPE,
                        MissionGasCollection.ticks(rocket));
                else descend();
            }
            return;
        }
        velocity = Math.min(Math.min(velocity + 0.01, 1.6), Math.sqrt(.02 * distance));
        var step = delta.scale(Math.min(1, velocity / distance));
        rocket.setDeltaMovement(step);
        rocket.move(MoverType.SELF, step);
        rocket.fallDistance = 0;
        if (rocket.verticalCollision || rocket.horizontalCollision) {
            rocket.setDeltaMovement(Vec3.ZERO);
            velocity = 0;
            if (!returning) descend();
        }
    }

    private void arrive(ServerLevel level) {
        if (missionPlanet != null) {
            var planet = DimensionManager.get(level).getPlanet(missionPlanet).orElse(null);
            var type = MissionOreMining.definition(level, rocket.missionChip());
            if (planet != null && type != null)
                MissionResourceCollection.begin(level, planet, rocket, MissionOreMining.TYPE,
                        MissionOreMining.ticks(type, rocket.stats().drillingPower()));
            else descend();
            return;
        }
        if (target == null) {
            if (rocket.missionChip().is(passplease.advancedRocketry.item.ItemRegister.SATELLITE_CHIP.get())) {
                if (!rocket.recoverSatellite(level, true)) notifyCrew("destination");
            } else DimensionManager.getEffectivePlanet(level, rocket.blockPosition()).ifPresent(rocket::deployPayload);
            descend();
            return;
        }
        var destination = target.resolve(level, rocket.blockPosition(), range());
        var base = destination == null ? null : destination.reserve(rocket.size(), rocket.getUUID(), linkedPad);
        if (base == null) {
            notifyCrew("return");
            descend();
            return;
        }
        var to = destination.level();
        var size = rocket.size();
        Vec3 entry = new Vec3(base.getX() + (size.getX() % 2) * .5,
                Math.max(base.getY() + 32, to.getMaxBuildHeight() + 16), base.getZ() + (size.getZ() % 2) * .5);
        var crew = rocket.getPassengers();
        var launchSite = landing;
        RocketEntity arrived = null;
        transferring = true;
        try {
            arrived = (RocketEntity)rocket.changeDimension(new DimensionTransition(to, entry, Vec3.ZERO,
                    rocket.getYRot(), 0, DimensionTransition.PLACE_PORTAL_TICKET));
        } finally {
            transferring = false;
            if (arrived == null && destination.dock() != null)
                destination.dock().releaseLandingPad(base.below(), rocket.getUUID());
        }
        if (arrived == null) { notifyCrew("return"); descend(); return; }
        // NeoForge can veto an individual passenger after the vehicle has been accepted.
        for (var passenger : crew) {
            if (passenger.getVehicle() == arrived || !(passenger instanceof ServerPlayer player)) continue;
            if (player.serverLevel() == level) {
                player.teleportTo(launchSite.getX() + .5, launchSite.getY(), launchSite.getZ() + .5);
                player.fallDistance = 0;
            }
        }
        arrived.pruneSeats();
        var next = arrived.flight;
        next.returnTo = origin;
        next.landing = base;
        if (destination.dock() != null) {
            next.reserved = target;
            next.pad = base.below();
        }
        NeoForge.EVENT_BUS.post(new RocketEvent.Reached(arrived, level.dimension()));
        if (arrived.isRemoved()) return;
        next.descend();
        if (destination.body() instanceof passplease.advancedRocketry.dimension.body.Planet planet)
            arrived.deployPayload(planet);
    }

    void release(ServerLevel level) {
        if (reserved != null && pad != null) {
            var station = reserved.resolveStation(DimensionManager.get(level));
            if (station != null) station.releaseLandingPad(pad, rocket.getUUID());
        }
        reserved = null;
        pad = null;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("phase", phase.name());
        if (missionPlanet != null) tag.putString("missionPlanet", missionPlanet.toString());
        if (hangar != null) {
            tag.putLong("hangar", hangar.asLong());
            tag.putString("forward", forward.getName());
            if (gas != null) tag.putString("gas", gas.toString());
            tag.putBoolean("horizontal", horizontal);
            if (berth != null) {
                tag.putDouble("berthX", berth.x);
                tag.putDouble("berthY", berth.y);
                tag.putDouble("berthZ", berth.z);
            }
        }
        if (operator != null) tag.putUUID("operator", operator);
        tag.putBoolean("builderLaunch", builderCountdown() > 0);
        tag.putInt("countdown", countdown);
        tag.putDouble("velocity", velocity);
        tag.putDouble("acceleration", acceleration);
        tag.putInt("orbit", orbit);
        if (landing != null) tag.putLong("landing", landing.asLong());
        if (origin != null) tag.put("origin", origin.save());
        if (target != null) tag.put("target", target.save());
        if (linkedPad != null) tag.putLong("linkedPad", linkedPad.asLong());
        if (returnTo != null) tag.put("return", returnTo.save());
        if (reserved != null) { tag.put("reserved", reserved.save()); tag.putLong("pad", pad.asLong()); }
        return tag;
    }

    void load(CompoundTag tag) {
        if (!tag.contains("phase")) return;
        phase(Phase.valueOf(tag.getString("phase")));
        missionPlanet = tag.contains("missionPlanet") ? ResourceLocation.tryParse(tag.getString("missionPlanet")) : null;
        if (tag.contains("hangar")) {
            hangar = BlockPos.of(tag.getLong("hangar"));
            forward = Direction.byName(tag.getString("forward"));
            gas = tag.contains("gas") ? ResourceLocation.tryParse(tag.getString("gas")) : null;
            horizontal = tag.getBoolean("horizontal");
            berth = new Vec3(tag.getDouble("berthX"), tag.getDouble("berthY"), tag.getDouble("berthZ"));
        }
        operator = tag.hasUUID("operator") ? tag.getUUID("operator") : null;
        builderLaunch = tag.getBoolean("builderLaunch");
        countdown = tag.getInt("countdown");
        velocity = tag.getDouble("velocity");
        acceleration = tag.getDouble("acceleration");
        orbit = tag.getInt("orbit");
        landing = BlockPos.of(tag.getLong("landing"));
        origin = FlightPlan.read(tag.getCompound("origin")).orElse(null);
        target = FlightPlan.read(tag.getCompound("target")).orElse(null);
        linkedPad = tag.contains("linkedPad") ? BlockPos.of(tag.getLong("linkedPad")) : null;
        returnTo = FlightPlan.read(tag.getCompound("return")).orElse(null);
        reserved = FlightPlan.read(tag.getCompound("reserved")).orElse(null);
        pad = reserved == null ? null : BlockPos.of(tag.getLong("pad"));
    }
}
