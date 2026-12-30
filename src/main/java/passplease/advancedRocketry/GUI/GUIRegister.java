package passplease.advancedRocketry.GUI;

import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;

public final class GUIRegister {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Constants.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<ProjectorMenu>> PROJECTOR =
            MENUS.register("holoprojector", () -> IMenuTypeExtension.create(ProjectorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<RocketBuilderMenu>> ROCKET_BUILDER =
            MENUS.register("rocketbuilder", () -> new MenuType<>(RocketBuilderMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<BiomeChangerMenu>> BIOME_CHANGER =
            MENUS.register("biomechanger", () -> IMenuTypeExtension.create(BiomeChangerMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<ChartMenu>> STAR_CHART =
            MENUS.register("star_chart", () -> IMenuTypeExtension.create(ChartMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<OreMapMenu>> ORE_MAP =
            MENUS.register("ore_map", () -> IMenuTypeExtension.create(OreMapMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<FacilityMenu>> FACILITY =
            MENUS.register("facility", () -> IMenuTypeExtension.create(FacilityMenu::new));
    public static final DeferredHolder<MenuType<?>,MenuType<LandingPadMenu>> LANDING_PAD = MENUS.register("landing_pad",() -> IMenuTypeExtension.create(LandingPadMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<GuidanceComputerMenu>> GUIDANCE_COMPUTER =
            MENUS.register("guidance_computer", () -> new MenuType<>(GuidanceComputerMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<SuitWorkstationMenu>> SUIT_WORKSTATION =
            MENUS.register("suitworkstation", () -> new MenuType<>(SuitWorkstationMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<DockingPortMenu>> DOCKING_PORT =
            MENUS.register("docking_port", () -> IMenuTypeExtension.create(DockingPortMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<CO2ScrubberMenu>> CO2_SCRUBBER =
            MENUS.register("co2_scrubber", () -> new MenuType<>(CO2ScrubberMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<OxygenVentMenu>> OXYGEN_VENT =
            MENUS.register("oxygen_vent", () -> IMenuTypeExtension.create(OxygenVentMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<SpaceElevatorMenu>> SPACE_ELEVATOR =
            MENUS.register("spaceelevatorcontroller", () -> new MenuType<>(SpaceElevatorMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LaserDrillMenu>> SPACE_LASER =
            MENUS.register("spacelaser", () -> new MenuType<>(LaserDrillMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<RailgunMenu>> RAILGUN =
            MENUS.register("railgun", () -> new MenuType<>(RailgunMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<GravityMenu>> GRAVITY_MACHINE =
            MENUS.register("gravitymachine", () -> new MenuType<>(GravityMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<ResearchMenu>> SATELLITE_BUILDER =
            MENUS.register("satellitebuilder", () -> new MenuType<>((id, inv) ->
                    new ResearchMenu(id, inv, GUIRegister.SATELLITE_BUILDER.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<ResearchMenu>> OBSERVATORY =
            MENUS.register("observatory", () -> new MenuType<>((id, inv) ->
                    new ResearchMenu(id, inv, GUIRegister.OBSERVATORY.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<ResearchMenu>> PLANET_ANALYSER =
            MENUS.register("planetanalyser", () -> new MenuType<>((id, inv) ->
                    new ResearchMenu(id, inv, GUIRegister.PLANET_ANALYSER.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PlanetMachineMenu>> BEACON =
            MENUS.register("beacon", () -> new MenuType<>((id, inv) ->
                    new PlanetMachineMenu(id, inv, GUIRegister.BEACON.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PlanetMachineMenu>> WARP_CORE =
            MENUS.register("warpcore", () -> new MenuType<>((id, inv) ->
                    new PlanetMachineMenu(id, inv, GUIRegister.WARP_CORE.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PlanetMachineMenu>> BIOME_SCANNER =
            MENUS.register("biomescanner", () -> new MenuType<>((id, inv) ->
                    new PlanetMachineMenu(id, inv, GUIRegister.BIOME_SCANNER.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PlanetMachineMenu>> TERRAFORMER =
            MENUS.register("terraformer", () -> new MenuType<>((id, inv) ->
                    new PlanetMachineMenu(id, inv, GUIRegister.TERRAFORMER.get(), null), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PowerProducerMenu>> POWER_PRODUCER =
            MENUS.register("power_producer", () -> new MenuType<>((id, inv) -> new PowerProducerMenu(id, inv, false), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<PowerProducerMenu>> POWER_PRODUCER_INPUT =
            MENUS.register("power_producer_input", () -> new MenuType<>((id, inv) -> new PowerProducerMenu(id, inv, true), FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<SolarGeneratorMenu>> SOLAR_GENERATOR =
            MENUS.register("solar_generator", () -> new MenuType<>(SolarGeneratorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<FluidTankMenu>> FLUID_TANK =
            MENUS.register("fluid_tank", () -> new MenuType<>(FluidTankMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<AtmosphereDetectorMenu>> ATMOSPHERE_DETECTOR =
            MENUS.register("atmosphere_detector", () -> IMenuTypeExtension.create(AtmosphereDetectorMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> LATHE =
            MENUS.register("lathe", () -> new MenuType<>(LatheMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> CUTTING_MACHINE =
            MENUS.register("cuttingmachine", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.CUTTER), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> CRYSTALLIZER =
            MENUS.register("crystallizer", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.CRYSTALLIZER), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> ELECTROLYSER =
            MENUS.register("electrolyser", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.ELECTROLYSER), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> ROLLING_MACHINE =
            MENUS.register("rollingmachine", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.ROLLING_MACHINE), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> PRECISION_LASER_ETCHER =
            MENUS.register("precisionlaseretcher", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.PRECISION_LASER_ETCHER), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> PRECISION_ASSEMBLER =
            MENUS.register("precisionassemblingmachine", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.PRECISION_ASSEMBLER), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> CHEMICAL_REACTOR =
            MENUS.register("chemicalreactor", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.CHEMICAL_REACTOR), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> CENTRIFUGE =
            MENUS.register("centrifuge", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.CENTRIFUGE), FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LatheMenu>> ELECTRIC_ARC_FURNACE =
            MENUS.register("arcfurnace", () -> new MenuType<>((id, inv) -> new LatheMenu(id, inv, LatheMenu.Kind.ELECTRIC_ARC_FURNACE), FeatureFlags.DEFAULT_FLAGS));

    public static void register(IEventBus modBus){
        MENUS.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientEvents.register(modBus);
        }
    }

    private static final class ClientEvents {
        private static void register(IEventBus modBus) {
            modBus.addListener(ClientEvents::registerScreen);
        }

        private static void registerScreen(RegisterMenuScreensEvent event){
            event.register(BIOME_CHANGER.get(), BiomeChangerScreen::new);
            event.register(STAR_CHART.get(), ChartScreen::new);
            event.register(ORE_MAP.get(), OreMapScreen::new);
            event.register(FACILITY.get(), FacilityScreen::new);
            event.register(PROJECTOR.get(), ProjectorScreen::new);
            event.register(ROCKET_BUILDER.get(), RocketBuilderScreen::new);
            event.register(LANDING_PAD.get(),LandingPadScreen::new);
            event.register(GUIDANCE_COMPUTER.get(), GuidanceComputerScreen::new);
            event.register(SUIT_WORKSTATION.get(), SuitWorkstationScreen::new);
            event.register(DOCKING_PORT.get(), DockingPortScreen::new);
            event.register(CO2_SCRUBBER.get(), CO2ScrubberScreen::new);
            event.register(OXYGEN_VENT.get(), OxygenVentScreen::new);
            event.register(ATMOSPHERE_DETECTOR.get(), AtmosphereDetectorScreen::new);
            event.register(FLUID_TANK.get(), FluidTankScreen::new);
            event.register(SPACE_ELEVATOR.get(), SpaceElevatorScreen::new);
            event.register(SPACE_LASER.get(), LaserDrillScreen::new);
            event.register(RAILGUN.get(), RailgunScreen::new);
            event.register(GRAVITY_MACHINE.get(), GravityScreen::new);
            event.register(SATELLITE_BUILDER.get(), ResearchScreen::new);
            event.register(OBSERVATORY.get(), ResearchScreen::new);
            event.register(PLANET_ANALYSER.get(), ResearchScreen::new);
            event.register(BEACON.get(), PlanetMachineScreen::new);
            event.register(WARP_CORE.get(), PlanetMachineScreen::new);
            event.register(BIOME_SCANNER.get(), PlanetMachineScreen::new);
            event.register(TERRAFORMER.get(), PlanetMachineScreen::new);
            event.register(POWER_PRODUCER.get(), PowerProducerScreen::new);
            event.register(POWER_PRODUCER_INPUT.get(), PowerProducerScreen::new);
            event.register(SOLAR_GENERATOR.get(), SolarGeneratorScreen::new);
            event.register(PRECISION_LASER_ETCHER.get(), PrecisionLaserEtcherScreen::new);
            event.register(PRECISION_ASSEMBLER.get(), PrecisionAssemblerScreen::new);
            event.register(CHEMICAL_REACTOR.get(), ChemicalReactorScreen::new);
            event.register(CENTRIFUGE.get(), CentrifugeScreen::new);
            event.register(ELECTRIC_ARC_FURNACE.get(), ElectricArcFurnaceScreen::new);
            event.register(ROLLING_MACHINE.get(), LatheScreen::new);
            event.register(ELECTROLYSER.get(), LatheScreen::new);
            event.register(CRYSTALLIZER.get(), LatheScreen::new);
            event.register(CUTTING_MACHINE.get(), LatheScreen::new);
            event.register(LATHE.get(), LatheScreen::new);
        }
    }
}
