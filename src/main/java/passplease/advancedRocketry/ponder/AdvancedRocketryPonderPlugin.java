package passplease.advancedRocketry.ponder;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.function.Supplier;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;

public final class AdvancedRocketryPonderPlugin implements PonderPlugin {
    private final boolean create;

    public AdvancedRocketryPonderPlugin() {
        this(ModList.get().isLoaded("create"));
    }

    // Development check registers both projector branches without changing the mod list.
    public AdvancedRocketryPonderPlugin(boolean create) {
        this.create = create;
    }

    static void register(IEventBus modBus) {
        // Ponder owns the key mapping and rebuilds scene registrations on resource reload.
        modBus.addListener((FMLClientSetupEvent event) -> PonderIndex.addPlugin(new AdvancedRocketryPonderPlugin()));
    }

    @Override
    public String getModId() {
        return Constants.MODID;
    }

    private enum Topic {
        INDUSTRY(BlockRegister.LATHE, "Industrial processing",
                "Process metals, roll plates and turn wafers into circuits."),
        PROPELLANTS(BlockRegister.ELECTROLYSER, "Fluids and propellants",
                "Pump water, separate gases and fuel different rocket engines."),
        LIFE_SUPPORT(BlockRegister.OXYGEN_VENT, "Atmospheres and survival",
                "Seal a cabin, replenish oxygen and prepare for vacuum and storms."),
        ROCKETS(BlockRegister.ROCKET_BUILDER, "Rocket design and assembly",
                "Choose motors and tanks, fit guidance and seats, and check the launch pad."),
        LOGISTICS(BlockRegister.FUELING_STATION, "Launch and logistics",
                "Link launch facilities, dispatch rockets and transfer cargo and passengers."),
        PAYLOADS(BlockRegister.SATELLITE_BAY, "Payloads and uncrewed missions",
                "Deploy satellites and station modules or send out mining and gas collection craft."),
        STATIONS(BlockRegister.STATION_BUILDER, "Space station construction",
                "Pack and dock modules, then adjust orbit, gravity and rotation."),
        NAVIGATION(BlockRegister.WARP_MONITOR, "Star charts and warp",
                "Discover celestial bodies, set destinations and warp your station."),
        RESEARCH(BlockRegister.OBSERVATORY, "Satellites and research",
                "Gather and transmit research, operate satellites, mine from orbit and terraform planets."),
        POWER(BlockRegister.SOLAR_GENERATOR, "Power generation",
                "Power your base with sunlight, satellites or a black hole."),
        LINKABLE(ItemRegister.LINKER, "Linkable devices",
                "Pair supported devices with the linker. Rocket facilities link to rockets, builders or landing pads; transceivers link to transceivers; railguns link a formed receiver to the sender."),
        REQUIRES_POWER(BlockRegister.FUELING_STATION, "Machines requiring FE",
                "Machines that need Forge Energy (FE) to run. Single blocks take FE directly on any side; multiblocks need FE at an energy input port."),
        TOOLS(ItemRegister.PROJECTOR, "Tools",
                "Plan a build, link equipment, check a seal and survey a planet with handheld tools.");

        final ResourceLocation id;
        final Supplier<? extends ItemLike> icon;
        final String title;
        final String description;

        Topic(Supplier<? extends ItemLike> icon, String title, String description) {
            this.id = ResourceLocation.fromNamespaceAndPath(Constants.MODID, name().toLowerCase(Locale.ROOT));
            this.icon = icon;
            this.title = title;
            this.description = description;
        }
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        var members = new EnumMap<Topic, LinkedHashSet<ResourceLocation>>(Topic.class);
        for (var topic : Topic.values()) {
            helper.registerTag(topic.id).title(topic.title).description(topic.description)
                    .item(topic.icon.get()).addToIndex().register();
            members.put(topic, new LinkedHashSet<>());
        }
        // A block can have several scenes. List it only once per topic, in tutorial order.
        entries((item, scene, script, topics) -> {
            for (var topic : topics) members.get(topic).add(item);
        }, create);
        members.forEach((topic, items) -> items.forEach(item -> helper.addTagToComponent(item, topic.id)));
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        entries((item, scene, script, topics) -> {
            var highlights = new ResourceLocation[topics.length];
            for (int i = 0; i < topics.length; i++) highlights[i] = topics[i].id;
            var entry = helper.addStoryBoard(item, scene, script, highlights);
            if (scene.equals("aluminum_to_the_moon")) entry.orderBefore("station_to_the_stars");
        }, create);
    }

    @FunctionalInterface
    private interface Entries {
        void add(ResourceLocation item, String scene, PonderStoryBoard script, Topic... topics);
    }

    // Both registration callbacks use the same bindings and may run independently on reload.
    private static void entries(Entries entries, boolean create) {
        // 00 Handheld tools
        entries.add(ItemRegister.PROJECTOR.getId(), "holoprojector", ToolScenes::holoprojector,
                Topic.INDUSTRY, Topic.TOOLS);
        if (create)
            entries.add(ItemRegister.PROJECTOR.getId(), "holoprojector_create", ToolScenes::holoprojector_create,
                    Topic.INDUSTRY, Topic.TOOLS);
        else
            entries.add(ItemRegister.PROJECTOR.getId(), "holoprojector_manual", ToolScenes::holoprojector_manual,
                    Topic.INDUSTRY, Topic.TOOLS);
        entries.add(ItemRegister.LINKER.getId(), "linker", GroundScenes::linker,
                Topic.TOOLS, Topic.LINKABLE, Topic.LOGISTICS);
        entries.add(ItemRegister.SEAL_DETECTOR.getId(), "sealdetector", ToolScenes::sealdetector,
                Topic.LIFE_SUPPORT, Topic.TOOLS);
        entries.add(ItemRegister.ATMOSPHERE_ANALYZER.getId(), "atmanalyser", ToolScenes::atmanalyser,
                Topic.LIFE_SUPPORT, Topic.TOOLS);
        entries.add(ItemRegister.JACKHAMMER.getId(), "jackhammer", ToolScenes::jackhammer,
                Topic.INDUSTRY, Topic.TOOLS);
        entries.add(ItemRegister.BASIC_LASER_GUN.getId(), "basiclasergun", ToolScenes::basiclasergun,
                Topic.INDUSTRY, Topic.TOOLS);
        entries.add(ItemRegister.ORE_SCANNER_TOOL.getId(), "orescanner", ToolScenes::orescanner,
                Topic.RESEARCH, Topic.TOOLS);
        entries.add(ItemRegister.BIOME_CHANGER_REMOTE.getId(), "biomechanger", ToolScenes::biomechanger,
                Topic.RESEARCH, Topic.TOOLS);

        // 01 Industry
        entries.add(BlockRegister.PLATE_PRESS.getId(), "platepress", IndustryScenes::platepress,
                Topic.INDUSTRY);
        entries.add(BlockRegister.LATHE.getId(), "lathe", IndustryScenes::lathe,
                Topic.INDUSTRY, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.CUTTING_MACHINE.getId(), "cuttingmachine", IndustryScenes::cuttingmachine,
                Topic.INDUSTRY, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.CRYSTALLIZER.getId(), "crystallizer", IndustryScenes::crystallizer,
                Topic.INDUSTRY, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.ELECTROLYSER.getId(), "electrolyser", IndustryScenes::electrolyser,
                Topic.INDUSTRY, Topic.PROPELLANTS, Topic.LIFE_SUPPORT, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.ROLLING_MACHINE.getId(), "rollingmachine", IndustryScenes::rollingmachine,
                Topic.INDUSTRY, Topic.PROPELLANTS, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.PRECISION_LASER_ETCHER.getId(), "precisionlaseretcher", IndustryScenes::precisionlaseretcher,
                Topic.INDUSTRY, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.PRECISION_ASSEMBLER.getId(), "precisionassemblingmachine", IndustryScenes::precisionassemblingmachine,
                Topic.INDUSTRY, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.CHEMICAL_REACTOR.getId(), "chemicalreactor", IndustryScenes::chemicalreactor,
                Topic.INDUSTRY, Topic.PROPELLANTS, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.CENTRIFUGE.getId(), "centrifuge", IndustryScenes::centrifuge,
                Topic.INDUSTRY, Topic.PROPELLANTS, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.ELECTRIC_ARC_FURNACE.getId(), "arcfurnace", IndustryScenes::arcfurnace,
                Topic.INDUSTRY, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.PUMP.getId(), "blockpump", IndustryScenes::blockpump,
                Topic.INDUSTRY, Topic.PROPELLANTS, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.FLUID_TANK.getId(), "liquidtank", IndustryScenes::liquidTank,
                Topic.PROPELLANTS, Topic.LIFE_SUPPORT, Topic.LOGISTICS);

        // 02 Atmosphere
        entries.add(BlockRegister.OXYGEN_VENT.getId(), "oxygenvent_supply", AtmosphereScenes::oxygenvent_supply,
                Topic.LIFE_SUPPORT, Topic.STATIONS, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.OXYGEN_VENT.getId(), "oxygenvent_leak", AtmosphereScenes::oxygenvent_leak,
                Topic.LIFE_SUPPORT, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.CO2_SCRUBBER.getId(), "oxygenscrubber", AtmosphereScenes::oxygenscrubber,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.ATMOSPHERE_DETECTOR.getId(), "oxygendetection", AtmosphereScenes::oxygendetection,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.PIPE_SEAL.getId(), "pipesealer", AtmosphereScenes::pipesealer,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.AIRLOCK_DOOR_ITEM.getId(), "airlockdoor", AtmosphereScenes::airlockdoor,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.SUIT_WORKSTATION.getId(), "suitworkstation", AtmosphereScenes::suitworkstation,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.OXYGEN_CHARGER.getId(), "oxygencharger", AtmosphereScenes::oxygencharger,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.FORCE_FIELD_PROJECTOR.getId(), "forcefieldprojector", AtmosphereScenes::forcefieldprojector,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.TORCH.getId(), "thermitetorch", AtmosphereScenes::thermitetorch,
                Topic.LIFE_SUPPORT);
        entries.add(BlockRegister.ELECTRIC_MUSHROOM.getId(), "electricmushroom", AtmosphereScenes::electricmushroom,
                Topic.LIFE_SUPPORT);

        // 03 Rocket
        entries.add(BlockRegister.ROCKET_BUILDER.getId(), "rocketbuilder_scan", RocketScenes::rocketbuilder_scan,
                Topic.ROCKETS, Topic.LOGISTICS, Topic.LINKABLE, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.ROCKET_BUILDER.getId(), "rocketbuilder_assemble", RocketScenes::rocketbuilder_assemble,
                Topic.ROCKETS, Topic.LOGISTICS, Topic.PAYLOADS, Topic.LINKABLE, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.ROCKET_MOTOR.getId(), "monopropellant", RocketScenes::monopropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.ADVANCED_ROCKET_MOTOR.getId(), "monopropellant", RocketScenes::monopropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.FUEL_TANK.getId(), "monopropellant", RocketScenes::monopropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.BIPROPELLANT_ROCKET_MOTOR.getId(), "bipropellant", RocketScenes::bipropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.getId(), "bipropellant", RocketScenes::bipropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.BIPROPELLANT_FUEL_TANK.getId(), "bipropellant", RocketScenes::bipropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.OXIDIZER_FUEL_TANK.getId(), "bipropellant", RocketScenes::bipropellant,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.NUCLEAR_ROCKET_MOTOR.getId(), "nuclearpropulsion", RocketScenes::nuclearpropulsion,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.NUCLEAR_CORE.getId(), "nuclearpropulsion", RocketScenes::nuclearpropulsion,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.NUCLEAR_FUEL_TANK.getId(), "nuclearpropulsion", RocketScenes::nuclearpropulsion,
                Topic.PROPELLANTS, Topic.ROCKETS);
        entries.add(BlockRegister.CREATIVE_ROCKET_MOTOR.getId(), "creativerocketmotor", RocketScenes::creativerocketmotor,
                Topic.ROCKETS);
        entries.add(BlockRegister.SEAT.getId(), "seat", RocketScenes::seat,
                Topic.ROCKETS);
        entries.add(BlockRegister.GUIDANCE_COMPUTER.getId(), "guidancecomputer", RocketScenes::guidancecomputer,
                Topic.ROCKETS, Topic.LOGISTICS, Topic.NAVIGATION);
        entries.add(BlockRegister.SATELLITE_BAY.getId(), "satellitebay", RocketScenes::satellitebay,
                Topic.ROCKETS, Topic.PAYLOADS);
        entries.add(BlockRegister.DRILL.getId(), "drill", RocketScenes::drill,
                Topic.PAYLOADS, Topic.RESEARCH);
        entries.add(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.getId(), "deployablerocketbuilder_frame", RocketScenes::deployablerocketbuilder_frame,
                Topic.PAYLOADS, Topic.LINKABLE);
        entries.add(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.getId(), "gasintake", RocketScenes::gasintake,
                Topic.PROPELLANTS, Topic.PAYLOADS, Topic.LINKABLE);
        entries.add(BlockRegister.INTAKE.getId(), "gasintake", RocketScenes::gasintake,
                Topic.PROPELLANTS, Topic.PAYLOADS);
        entries.add(BlockRegister.STATION_BUILDER.getId(), "stationbuilder", RocketScenes::stationbuilder,
                Topic.PAYLOADS, Topic.STATIONS, Topic.LINKABLE);

        entries.add(ItemRegister.STATION_MODULE.getId(), "stationmodule_launch", RocketScenes::stationmodule_launch,
                Topic.STATIONS, Topic.PAYLOADS, Topic.ROCKETS);

        // 04 Ground
        entries.add(BlockRegister.FUELING_STATION.getId(), "fuelingstation", GroundScenes::fuelingstation,
                Topic.PROPELLANTS, Topic.ROCKETS, Topic.LOGISTICS, Topic.LINKABLE, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.MONITORING_STATION.getId(), "monitoringstation", GroundScenes::monitoringstation,
                Topic.ROCKETS, Topic.LOGISTICS, Topic.LINKABLE);
        entries.add(BlockRegister.ROCKET_LOADER.getId(), "rocketcargo", GroundScenes::rocketcargo,
                Topic.LOGISTICS, Topic.PAYLOADS, Topic.LINKABLE);
        entries.add(BlockRegister.ROCKET_UNLOADER.getId(), "rocketcargo", GroundScenes::rocketcargo,
                Topic.LOGISTICS, Topic.PAYLOADS, Topic.LINKABLE);
        entries.add(BlockRegister.ROCKET_FLUID_LOADER.getId(), "rocketfluidcargo", GroundScenes::rocketfluidcargo,
                Topic.PROPELLANTS, Topic.LOGISTICS, Topic.LINKABLE);
        entries.add(BlockRegister.ROCKET_FLUID_UNLOADER.getId(), "rocketfluidcargo", GroundScenes::rocketfluidcargo,
                Topic.PROPELLANTS, Topic.LOGISTICS, Topic.LINKABLE);
        entries.add(BlockRegister.GUIDANCE_HATCH.getId(), "guidancecomputeraccesshatch", GroundScenes::guidancecomputeraccesshatch,
                Topic.LOGISTICS, Topic.NAVIGATION, Topic.LINKABLE);
        entries.add(BlockRegister.LANDING_PAD.getId(), "landingpad", GroundScenes::landingpad,
                Topic.LOGISTICS, Topic.STATIONS, Topic.NAVIGATION, Topic.LINKABLE);
        entries.add(BlockRegister.SPACE_ELEVATOR.getId(), "spaceelevatorcontroller", GroundScenes::spaceelevatorcontroller,
                Topic.LOGISTICS, Topic.STATIONS, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.RAILGUN.getId(), "railgun", GroundScenes::railgun,
                Topic.LOGISTICS, Topic.LINKABLE, Topic.REQUIRES_POWER);

        // 05 Station & chart
        entries.add(BlockRegister.DOCKING_PORT.getId(), "stationmarker", StationScenes::stationmarker,
                Topic.STATIONS);
        entries.add(BlockRegister.ALTITUDE_CONTROLLER.getId(), "altitudecontroller", StationScenes::altitudecontroller,
                Topic.STATIONS);
        entries.add(BlockRegister.GRAVITY_CONTROLLER.getId(), "gravitycontroller", StationScenes::gravitycontroller,
                Topic.STATIONS);
        entries.add(BlockRegister.ORIENTATION_CONTROLLER.getId(), "orientationcontroller", StationScenes::orientationcontroller,
                Topic.STATIONS);
        entries.add(BlockRegister.WARP_CORE.getId(), "warpcore", StationScenes::warpcore,
                Topic.STATIONS, Topic.NAVIGATION);
        entries.add(BlockRegister.WARP_MONITOR.getId(), "warpmonitor_jump", StationScenes::warpmonitor_jump,
                Topic.STATIONS, Topic.NAVIGATION);
        entries.add(BlockRegister.WARP_MONITOR.getId(), "warpmonitor_learn", StationScenes::warpmonitor_learn,
                Topic.NAVIGATION, Topic.RESEARCH);
        entries.add(BlockRegister.PLANET_SELECTOR.getId(), "planetselector", StationScenes::planetselector,
                Topic.NAVIGATION);
        entries.add(BlockRegister.HOLOGRAM.getId(), "planetholoselector", StationScenes::planetholoselector,
                Topic.NAVIGATION);
        entries.add(BlockRegister.BEACON.getId(), "beacon", StationScenes::beacon,
                Topic.NAVIGATION);
        entries.add(BlockRegister.GRAVITY_MACHINE.getId(), "gravitymachine", StationScenes::gravitymachine,
                Topic.STATIONS);

        // 06 Science & terraforming
        entries.add(BlockRegister.SATELLITE_BUILDER.getId(), "satellitebuilder_build", ScienceScenes::satellitebuilder_build,
                Topic.PAYLOADS, Topic.RESEARCH, Topic.POWER, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.SATELLITE_BUILDER.getId(), "satellitebuilder_identity", ScienceScenes::satellitebuilder_identity,
                Topic.PAYLOADS, Topic.RESEARCH, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.SATELLITE_TERMINAL.getId(), "satellitecontrolcenter", ScienceScenes::satellitecontrolcenter,
                Topic.PAYLOADS, Topic.RESEARCH, Topic.POWER, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.OBSERVATORY.getId(), "observatory_observe", ScienceScenes::observatory_observe,
                Topic.NAVIGATION, Topic.RESEARCH, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.OBSERVATORY.getId(), "observatory_asteroid", ScienceScenes::observatory_asteroid,
                Topic.PAYLOADS, Topic.RESEARCH, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.PLANET_ANALYSER.getId(), "planetanalyser", ScienceScenes::planetanalyser,
                Topic.PAYLOADS, Topic.RESEARCH, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.DATA_BUS.getId(), "databus", ScienceScenes::databus,
                Topic.NAVIGATION, Topic.RESEARCH);
        entries.add(BlockRegister.WIRELESS.getId(), "wirelesstransciever", ScienceScenes::wirelesstransciever,
                Topic.RESEARCH, Topic.LINKABLE);
        entries.add(BlockRegister.BIOME_SCANNER.getId(), "biomescanner", ScienceScenes::biomescanner,
                Topic.RESEARCH);
        entries.add(BlockRegister.TERRAFORMER.getId(), "terraformer", ScienceScenes::terraformer,
                Topic.LIFE_SUPPORT, Topic.RESEARCH, Topic.REQUIRES_POWER);
        entries.add(BlockRegister.SPACE_LASER.getId(), "spacelaser", ScienceScenes::spacelaser,
                Topic.RESEARCH, Topic.REQUIRES_POWER);

        // 07 Power
        entries.add(BlockRegister.SOLAR_GENERATOR.getId(), "solargenerator", PowerScenes::solargenerator,
                Topic.POWER);
        entries.add(BlockRegister.SOLAR_ARRAY.getId(), "solararray", PowerScenes::solararray,
                Topic.POWER);
        entries.add(BlockRegister.MICROWAVE_RECEIVER.getId(), "microwavereciever", PowerScenes::microwavereciever,
                Topic.RESEARCH, Topic.POWER);
        entries.add(BlockRegister.BLACK_HOLE_GENERATOR.getId(), "blackholegenerator", PowerScenes::blackholegenerator,
                Topic.STATIONS, Topic.POWER);

        // 08 Aluminum mainline: only this mod's two ores, static entries.
        for (var ore : java.util.List.of(
                BlockRegister.MATERIAL_BLOCKS.get("aluminum_ore").getId(),
                BlockRegister.MATERIAL_BLOCKS.get("deepslate_aluminum_ore").getId())) {
            entries.add(ore, "aluminum_to_the_moon", IntroScenes::aluminum_to_the_moon,
                    Topic.INDUSTRY, Topic.ROCKETS);
            entries.add(ore, "station_to_the_stars", IntroScenes::station_to_the_stars,
                    Topic.STATIONS, Topic.NAVIGATION);
        }
    }
}
