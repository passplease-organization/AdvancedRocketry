package passplease.advancedRocketry.block;

import passplease.advancedRocketry.tile.atmosphere.TileGasChargePad;
import passplease.advancedRocketry.tile.hatch.TileDataBus;
import passplease.advancedRocketry.tile.cables.TileWirelessTransciever;
import passplease.advancedRocketry.tile.satellite.TileSatelliteTerminal;
import passplease.advancedRocketry.tile.multiblock.TilePlanetSelector;
import passplease.advancedRocketry.tile.station.TileHolographicPlanetSelector;
import passplease.advancedRocketry.tile.Facility.Kind;
import passplease.advancedRocketry.tile.infrastructure.RocketPort;
import passplease.advancedRocketry.tile.hatch.TileSatelliteHatch;
import passplease.advancedRocketry.tile.TileStationAssembler;
import passplease.advancedRocketry.tile.station.StationControl;

import passplease.advancedRocketry.multiblock.MultiblockPorts;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.registries.DeferredItem;
import java.util.List;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import passplease.advancedRocketry.world.gen.WorldGenAlienTree;
import java.util.Optional;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.tile.station.TileLandingPad;
import passplease.advancedRocketry.tile.station.TileDockingPort;
import passplease.advancedRocketry.tile.atmosphere.TileCO2Scrubber;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import javax.annotation.Nonnull;

public final class BlockRegister {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Constants.MODID);
    private static final DeferredRegister.Items BLOCK_ITEMS = DeferredRegister.createItems(Constants.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Constants.MODID);

    public static final DeferredBlock<BlockRedstoneEmitter> ATMOSPHERE_DETECTOR = registerBlock("oxygendetection",
            () -> new BlockRedstoneEmitter(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<BlockOxygenVent> OXYGEN_VENT = registerBlock("oxygenvent",
            () -> new BlockOxygenVent(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileOxygenVent>> OXYGEN_VENT_ENTITY =
            BLOCK_ENTITY_TYPES.register("oxygenvent", () -> BlockEntityType.Builder.of(
                    TileOxygenVent::new, OXYGEN_VENT.get()).build(null));

    public static final DeferredBlock<BlockCO2Scrubber> CO2_SCRUBBER = registerBlock("oxygenscrubber",
            () -> new BlockCO2Scrubber(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileCO2Scrubber>> CO2_SCRUBBER_ENTITY =
            BLOCK_ENTITY_TYPES.register("oxygenscrubber", () -> BlockEntityType.Builder.of(
                    TileCO2Scrubber::new, CO2_SCRUBBER.get()).build(null));

    public static final DeferredBlock<BlockSuitWorkstation> SUIT_WORKSTATION = registerBlock("suitworkstation",
            () -> new BlockSuitWorkstation(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<BlockStationModuleDockingPort> DOCKING_PORT = registerBlock("stationmarker",
            () -> new BlockStationModuleDockingPort(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileDockingPort>> DOCKING_PORT_ENTITY =
            BLOCK_ENTITY_TYPES.register("stationmarker", () -> BlockEntityType.Builder.of(
                    TileDockingPort::new, DOCKING_PORT.get()).build(null));

    public static final DeferredBlock<BlockLandingPad> LANDING_PAD = registerBlock("landingpad",
            () -> new BlockLandingPad(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(3.0F).sound(SoundType.STONE)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileLandingPad>> LANDING_PAD_ENTITY =
            BLOCK_ENTITY_TYPES.register("landingpad", () -> BlockEntityType.Builder.of(
                    TileLandingPad::new, LANDING_PAD.get()).build(null));

    public static final DeferredBlock<BlockHorizontalTimeModifier> SAW_BLADE = registerBlock("sawblade",
            () -> new BlockHorizontalTimeModifier(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()) {
                @Override
                public float getTimeMult() {
                    return 1.0F;
                }
            });

    public static final DeferredBlock<BlockSmallPlatePress> PLATE_PRESS = registerBlock("platepress",
            () -> new BlockSmallPlatePress(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(2.0F).sound(SoundType.STONE)));

    public static final DeferredBlock<BlockElectricMushroom> ELECTRIC_MUSHROOM = registerBlock("electricmushroom",
            () -> new BlockElectricMushroom(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                    .instabreak().sound(SoundType.GRASS).noCollission().noOcclusion().randomTicks()
                    .pushReaction(PushReaction.DESTROY)));

    // 沿用旧座椅硬度 0.5 和普通 Block 的默认石头声音，无最低工具要求。
    public static final DeferredBlock<BlockSeat> SEAT = registerBlock("seat",
            () -> new BlockSeat(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL)
                    .strength(0.5F).sound(SoundType.STONE)));

    // 火箭尾焰生成的技术方块，无物品、无创造栏、无配方。
    public static final DeferredBlock<BlockRocketFire> ROCKET_FIRE = registerBlockOnly("rocketfire",
            () -> new BlockRocketFire(BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).instabreak()
                    .noCollission().noOcclusion().replaceable().randomTicks().pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<BlockFullyRotatable> VACUUM_LASER = registerBlock("vacuumlaser",
            () -> new BlockFullyRotatable(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<BlockLathe> LATHE = registerBlock("lathe", () -> new BlockLathe(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileLathe>> LATHE_ENTITY =
            BLOCK_ENTITY_TYPES.register("lathe", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileLathe::new, LATHE.get()).build(null));
    public static final DeferredBlock<BlockCuttingMachine> CUTTING_MACHINE = registerBlock("cuttingmachine", () -> new BlockCuttingMachine(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileCuttingMachine>> CUTTING_MACHINE_ENTITY =
            BLOCK_ENTITY_TYPES.register("cuttingmachine", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileCuttingMachine::new, CUTTING_MACHINE.get()).build(null));
    public static final DeferredBlock<BlockCrystallizer> CRYSTALLIZER = registerBlock("crystallizer", () -> new BlockCrystallizer(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileCrystallizer>> CRYSTALLIZER_ENTITY =
            BLOCK_ENTITY_TYPES.register("crystallizer", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileCrystallizer::new, CRYSTALLIZER.get()).build(null));
    public static final DeferredBlock<BlockElectrolyser> ELECTROLYSER = registerBlock("electrolyser", () -> new BlockElectrolyser(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileElectrolyser>> ELECTROLYSER_ENTITY =
            BLOCK_ENTITY_TYPES.register("electrolyser", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileElectrolyser::new, ELECTROLYSER.get()).build(null));
    public static final DeferredBlock<BlockRollingMachine> ROLLING_MACHINE = registerBlock("rollingmachine", () -> new BlockRollingMachine(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileRollingMachine>> ROLLING_MACHINE_ENTITY =
            BLOCK_ENTITY_TYPES.register("rollingmachine", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileRollingMachine::new, ROLLING_MACHINE.get()).build(null));
    public static final DeferredBlock<BlockPrecisionLaserEtcher> PRECISION_LASER_ETCHER = registerBlock("precisionlaseretcher", () -> new BlockPrecisionLaserEtcher(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionLaserEtcher>> PRECISION_LASER_ETCHER_ENTITY =
            BLOCK_ENTITY_TYPES.register("precisionlaseretcher", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionLaserEtcher::new, PRECISION_LASER_ETCHER.get()).build(null));
    public static final DeferredBlock<BlockPrecisionAssembler> PRECISION_ASSEMBLER = registerBlock("precisionassemblingmachine", () -> new BlockPrecisionAssembler(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler>> PRECISION_ASSEMBLER_ENTITY =
            BLOCK_ENTITY_TYPES.register("precisionassemblingmachine", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TilePrecisionAssembler::new, PRECISION_ASSEMBLER.get()).build(null));
    public static final DeferredBlock<BlockChemicalReactor> CHEMICAL_REACTOR = registerBlock("chemicalreactor", () -> new BlockChemicalReactor(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileChemicalReactor>> CHEMICAL_REACTOR_ENTITY =
            BLOCK_ENTITY_TYPES.register("chemicalreactor", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileChemicalReactor::new, CHEMICAL_REACTOR.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> BEACON =
            registerBlock("beacon", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.BEACON_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileBeacon>> BEACON_ENTITY =
            BLOCK_ENTITY_TYPES.register("beacon", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileBeacon::new, BEACON.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> WARP_CORE =
            registerBlock("warpcore", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.WARP_CORE_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileWarpCore>> WARP_CORE_ENTITY =
            BLOCK_ENTITY_TYPES.register("warpcore", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileWarpCore::new, WARP_CORE.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> BIOME_SCANNER =
            registerBlock("biomescanner", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.BIOME_SCANNER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileBiomeScanner>> BIOME_SCANNER_ENTITY =
            BLOCK_ENTITY_TYPES.register("biomescanner", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileBiomeScanner::new, BIOME_SCANNER.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> SATELLITE_BUILDER =
            registerBlock("satellitebuilder", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.SATELLITE_BUILDER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder>> SATELLITE_BUILDER_ENTITY =
            BLOCK_ENTITY_TYPES.register("satellitebuilder", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder::new, SATELLITE_BUILDER.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> PLANET_ANALYSER =
            registerBlock("planetanalyser", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.PLANET_ANALYSER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileAstrobodyDataProcessor>> PLANET_ANALYSER_ENTITY =
            BLOCK_ENTITY_TYPES.register("planetanalyser", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileAstrobodyDataProcessor::new, PLANET_ANALYSER.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> OBSERVATORY =
            registerBlock("observatory", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.OBSERVATORY_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileObservatory>> OBSERVATORY_ENTITY =
            BLOCK_ENTITY_TYPES.register("observatory", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileObservatory::new, OBSERVATORY.get()).build(null));
    public static final DeferredBlock<BlockLathePart> ADVANCED_MOTOR = registerBlock("advancedmotor", () -> new BlockLathePart(lathePartProperties(), "motor"));
    public static final DeferredBlock<BlockLathePart> ENHANCED_MOTOR = registerBlock("enhancedmotor", () -> new BlockLathePart(lathePartProperties(), "motor"));
    public static final DeferredBlock<BlockLathePart> ELITE_MOTOR = registerBlock("elitemotor", () -> new BlockLathePart(lathePartProperties(), "motor"));

    public static final DeferredBlock<BlockPoweredController> TERRAFORMER =
            registerBlock("terraformer", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.TERRAFORMER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileAtmosphereTerraformer>> TERRAFORMER_ENTITY =
            BLOCK_ENTITY_TYPES.register("terraformer", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileAtmosphereTerraformer::new, TERRAFORMER.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> SPACE_ELEVATOR =
            registerBlock("spaceelevatorcontroller", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.SPACE_ELEVATOR_ENTITY.get()));
    public static final DeferredBlock<BlockPoweredController> SPACE_LASER =
            registerBlock("spacelaser", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.SPACE_LASER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileSpaceElevator>> SPACE_ELEVATOR_ENTITY =
            BLOCK_ENTITY_TYPES.register("spaceelevatorcontroller", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileSpaceElevator::new, SPACE_ELEVATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill>> SPACE_LASER_ENTITY =
            BLOCK_ENTITY_TYPES.register("spacelaser", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.orbitallaserdrill.TileOrbitalLaserDrill::new, SPACE_LASER.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> RAILGUN =
            registerBlock("railgun", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.RAILGUN_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileRailgun>> RAILGUN_ENTITY =
            BLOCK_ENTITY_TYPES.register("railgun", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileRailgun::new, RAILGUN.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> GRAVITY_MACHINE =
            registerBlock("gravitymachine", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.GRAVITY_MACHINE_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileAreaGravityController>> GRAVITY_MACHINE_ENTITY =
            BLOCK_ENTITY_TYPES.register("gravitymachine", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileAreaGravityController::new, GRAVITY_MACHINE.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> SOLAR_ARRAY =
            registerBlock("solararray", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.SOLAR_ARRAY_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.energy.TileSolarArray>> SOLAR_ARRAY_ENTITY =
            BLOCK_ENTITY_TYPES.register("solararray", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.energy.TileSolarArray::new, SOLAR_ARRAY.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> MICROWAVE_RECEIVER =
            registerBlock("microwavereciever", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.MICROWAVE_RECEIVER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.energy.TileMicrowaveReciever>> MICROWAVE_RECEIVER_ENTITY =
            BLOCK_ENTITY_TYPES.register("microwavereciever", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.energy.TileMicrowaveReciever::new, MICROWAVE_RECEIVER.get()).build(null));
    public static final DeferredBlock<BlockPoweredController> BLACK_HOLE_GENERATOR =
            registerBlock("blackholegenerator", () -> new BlockPoweredController(lathePartProperties(), () -> BlockRegister.BLACK_HOLE_GENERATOR_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.energy.TileBlackHoleGenerator>> BLACK_HOLE_GENERATOR_ENTITY =
            BLOCK_ENTITY_TYPES.register("blackholegenerator", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.energy.TileBlackHoleGenerator::new, BLACK_HOLE_GENERATOR.get()).build(null));
    public static final DeferredBlock<BlockCentrifuge> CENTRIFUGE = registerBlock("centrifuge", () -> new BlockCentrifuge(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileCentrifuge>> CENTRIFUGE_ENTITY =
            BLOCK_ENTITY_TYPES.register("centrifuge", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileCentrifuge::new, CENTRIFUGE.get()).build(null));
    public static final DeferredBlock<BlockElectricArcFurnace> ELECTRIC_ARC_FURNACE = registerBlock("arcfurnace", () -> new BlockElectricArcFurnace(lathePartProperties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.machine.TileElectricArcFurnace>> ELECTRIC_ARC_FURNACE_ENTITY =
            BLOCK_ENTITY_TYPES.register("arcfurnace", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.machine.TileElectricArcFurnace::new, ELECTRIC_ARC_FURNACE.get()).build(null));
    public static final DeferredBlock<BlockLathePart> MOTOR = registerBlock("motor", () -> new BlockLathePart(lathePartProperties(), "motor"));
    public static final DeferredBlock<BlockLathePart> STRUCTURE_BLOCK = registerBlock("structure_block", () -> new BlockLathePart(lathePartProperties(), "structure_block"));
    public static final DeferredBlock<BlockLathePart> ADVANCED_STRUCTURE_BLOCK = registerBlock("advanced_structure_block", () -> new BlockLathePart(lathePartProperties(), "structure_block"));
    public static final DeferredBlock<BlockLathePart> ITEM_INPUT_PORT = registerBlock("item_input_port", () -> new BlockLathePart(lathePartProperties(), "item_input"));
    public static final DeferredBlock<BlockLathePart> ITEM_OUTPUT_PORT = registerBlock("item_output_port", () -> new BlockLathePart(lathePartProperties(), "item_output"));
    public static final DeferredBlock<BlockLathePart> ENERGY_INPUT_PORT = registerBlock("energy_input_port", () -> new BlockLathePart(lathePartProperties(), "energy_input"));
    public static final DeferredBlock<BlockLathePart> FLUID_INPUT_PORT = registerBlock("fluid_input_port", () -> new BlockLathePart(lathePartProperties(), "fluid_input"));
    public static final DeferredBlock<BlockLathePart> FLUID_OUTPUT_PORT = registerBlock("fluid_output_port", () -> new BlockLathePart(lathePartProperties(), "fluid_output"));

    public static final java.util.Map<String, DeferredBlock<Block>> MATERIAL_BLOCKS = materialBlocks();

    private static java.util.Map<String, DeferredBlock<Block>> materialBlocks() {
        var blocks = new java.util.LinkedHashMap<String, DeferredBlock<Block>>();
        for (String metal : List.of("tin", "titanium", "aluminum", "iridium", "titanium_aluminide", "titanium_iridium")) {
            String name = metal + "_block";
            blocks.put(name, registerBlock(name, () -> new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK))));
        }
        for (String name : List.of("rutile_ore", "dilithium_ore", "tin_ore", "aluminum_ore", "iridium_ore")) {
            blocks.put(name, registerBlock(name, () -> new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_ORE))));
            String deep = "deepslate_" + name;
            blocks.put(deep, registerBlock(deep, () -> new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_IRON_ORE))));
        }
        return java.util.Collections.unmodifiableMap(blocks);
    }

    public static final DeferredBlock<BlockLathePart> STEEL_BLOCK = registerBlock("steel_block",
            () -> new BlockLathePart(lathePartProperties().strength(4).sound(SoundType.METAL), "steel_block"));

    public static final TagKey<Block> COILS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "coils"));
    public static final DeferredBlock<BlockLathePart> COPPER_COIL = coil("copper_coil");
    public static final DeferredBlock<BlockLathePart> GOLD_COIL = coil("gold_coil");
    public static final DeferredBlock<BlockLathePart> ALUMINUM_COIL = coil("aluminum_coil");
    public static final DeferredBlock<BlockLathePart> TITANIUM_COIL = coil("titanium_coil");
    public static final DeferredBlock<BlockLathePart> IRIDIUM_COIL = coil("iridium_coil");

    private static DeferredBlock<BlockLathePart> coil(String id) {
        return registerBlock(id, () -> new BlockLathePart(lathePartProperties().strength(4), "coil"));
    }

    public static List<Block> coils() {
        return List.of(COPPER_COIL.get(), GOLD_COIL.get(), ALUMINUM_COIL.get(), TITANIUM_COIL.get(), IRIDIUM_COIL.get());
    }

    private static BlockBehaviour.Properties lathePartProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion();
    }

    public static List<Block> machineBlocks() {
        return List.of(LATHE.get(), CUTTING_MACHINE.get(), CRYSTALLIZER.get(), ELECTROLYSER.get(), ROLLING_MACHINE.get(), PRECISION_LASER_ETCHER.get(), PRECISION_ASSEMBLER.get(), CHEMICAL_REACTOR.get(), CENTRIFUGE.get(), BEACON.get(), WARP_CORE.get(), BIOME_SCANNER.get(), TERRAFORMER.get(), SPACE_ELEVATOR.get(), SPACE_LASER.get(), RAILGUN.get(), GRAVITY_MACHINE.get(), SOLAR_ARRAY.get(), MICROWAVE_RECEIVER.get(), BLACK_HOLE_GENERATOR.get(), ELECTRIC_ARC_FURNACE.get(), STEEL_BLOCK.get(), SATELLITE_BUILDER.get(), PLANET_ANALYSER.get(), OBSERVATORY.get(),
                ADVANCED_MOTOR.get(), ENHANCED_MOTOR.get(), ELITE_MOTOR.get(), MOTOR.get(), STRUCTURE_BLOCK.get(), ADVANCED_STRUCTURE_BLOCK.get(), ITEM_INPUT_PORT.get(),
                ITEM_OUTPUT_PORT.get(), FLUID_INPUT_PORT.get(), FLUID_OUTPUT_PORT.get(), ENERGY_INPUT_PORT.get());
    }

    public static final DeferredBlock<BlockPump> PUMP = registerBlock("blockpump",
            () -> new BlockPump(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.TilePump>> PUMP_ENTITY =
            BLOCK_ENTITY_TYPES.register("blockpump", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.TilePump::new, PUMP.get()).build(null));

    public static final DeferredBlock<BlockSolarGenerator> SOLAR_GENERATOR = registerBlock("solargenerator",
            () -> new BlockSolarGenerator(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.TileSolarPanel>> SOLAR_GENERATOR_ENTITY =
            BLOCK_ENTITY_TYPES.register("solargenerator", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.TileSolarPanel::new, SOLAR_GENERATOR.get()).build(null));

    public static final DeferredBlock<Block> PIPE_SEAL = registerBlock("pipesealer",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.5F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<BlockPressurizedFluidTank> FLUID_TANK = registerBlock("liquidtank",
            () -> new BlockPressurizedFluidTank(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.TileFluidTank>> FLUID_TANK_ENTITY =
            BLOCK_ENTITY_TYPES.register("liquidtank", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.TileFluidTank::new, FLUID_TANK.get()).build(null));

    public static final DeferredBlock<BlockDoor2> AIRLOCK_DOOR = registerBlockOnly("airlock_door",
            () -> new BlockDoor2(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 4.8F)
                    .requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<DoubleHighBlockItem> AIRLOCK_DOOR_ITEM = BLOCK_ITEMS.register("smallairlockdoor",
            () -> new DoubleHighBlockItem(AIRLOCK_DOOR.get(), new Item.Properties()));

    public static final DeferredBlock<BlockForceFieldProjector> FORCE_FIELD_PROJECTOR = registerBlock("forcefieldprojector",
            () -> new BlockForceFieldProjector(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)));

    // 力场由投射器生成，仅注册方块。
    // 旧 setResistance(6000000) 对应实际抗爆值 3600000。
    public static final DeferredBlock<BlockForceField> FORCE_FIELD = registerBlockOnly("forcefield",
            () -> new BlockForceField(BlockBehaviour.Properties.of().mapColor(MapColor.NONE)
                    .strength(-1.0F, 3600000.0F).sound(SoundType.STONE)
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<BlockRocketMotor> ROCKET_MOTOR = registerBlock("rocketmotor",
            () -> new BlockRocketMotor(rocketMotorProperties()));
    public static final DeferredBlock<BlockRocketMotor> CREATIVE_ROCKET_MOTOR = registerBlock("creativerocketmotor",
            () -> new BlockRocketMotor(rocketMotorProperties()) {
                @Override public int getThrust(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos) {
                    return 100000;
                }
                @Override public int getFuelConsumptionRate(net.minecraft.world.level.Level level, int x, int y, int z) {
                    return 0;
                }
            });
    public static final DeferredBlock<BlockAdvancedRocketMotor> ADVANCED_ROCKET_MOTOR = registerBlock("advrocketmotor",
            () -> new BlockAdvancedRocketMotor(rocketMotorProperties()));
    public static final DeferredBlock<BlockNuclearRocketMotor> NUCLEAR_ROCKET_MOTOR = registerBlock("nuclearrocketmotor",
            () -> new BlockNuclearRocketMotor(rocketMotorProperties()));

    public static final DeferredBlock<BlockBipropellantRocketMotor> BIPROPELLANT_ROCKET_MOTOR = registerBlock("bipropellantrocketmotor",
            () -> new BlockBipropellantRocketMotor(rocketMotorProperties()));
    public static final DeferredBlock<BlockAdvancedBipropellantRocketMotor> ADVANCED_BIPROPELLANT_ROCKET_MOTOR = registerBlock("advbipropellantrocketmotor",
            () -> new BlockAdvancedBipropellantRocketMotor(rocketMotorProperties()));

    /** 仅供创造栏和数据生成遍历，不改变各类发动机的业务继承关系。 */
    public static List<Block> rocketMotors() {
        return List.of(ROCKET_MOTOR.get(), ADVANCED_ROCKET_MOTOR.get(), NUCLEAR_ROCKET_MOTOR.get(),
                BIPROPELLANT_ROCKET_MOTOR.get(), ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get(), CREATIVE_ROCKET_MOTOR.get());
    }

    private static BlockBehaviour.Properties rocketMotorProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(2.0F).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    public static final DeferredBlock<BlockNuclearCore> NUCLEAR_CORE = registerBlock("nuclearcore",
            () -> new BlockNuclearCore(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<BlockFuelTankBase> FUEL_TANK = registerBlock("fueltank",
            () -> new BlockFuelTankBase(fuelTankProperties()));
    public static final DeferredBlock<BlockFuelTankBase> BIPROPELLANT_FUEL_TANK = registerBlock("bipropellantfueltank",
            () -> new BlockFuelTankBase(fuelTankProperties()));
    public static final DeferredBlock<BlockFuelTankBase> OXIDIZER_FUEL_TANK = registerBlock("oxidizerfueltank",
            () -> new BlockFuelTankBase(fuelTankProperties()));
    public static final DeferredBlock<BlockFuelTankBase> NUCLEAR_FUEL_TANK = registerBlock("nuclearfueltank",
            () -> new BlockFuelTankBase(fuelTankProperties()));

    /** 四种箱体采用旧版相同的基础属性；连接与容量由共同基类处理。 */
    public static List<BlockFuelTankBase> fuelTanks() {
        return List.of(FUEL_TANK.get(), BIPROPELLANT_FUEL_TANK.get(),
                OXIDIZER_FUEL_TANK.get(), NUCLEAR_FUEL_TANK.get());
    }

    private static BlockBehaviour.Properties fuelTankProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(2.0F).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    // 沿用旧钻头硬度 3 和默认石头声音；朝向由 BlockFullyRotatable 管理。
    public static final DeferredBlock<BlockMiningDrill> DRILL = registerBlock("drill",
            () -> new BlockMiningDrill(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    // 旧进气口：Material.IRON、硬度 3，未单独指定声音或最低工具等级。
    public static final DeferredBlock<BlockIntake> INTAKE = registerBlock("intake",
            () -> new BlockIntake(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));

    public static final DeferredBlock<BlockRocketComputer> GUIDANCE_COMPUTER = registerBlock("guidancecomputer",
            () -> new BlockRocketComputer(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3).requiresCorrectToolForDrops()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.RocketComputer>> GUIDANCE_COMPUTER_ENTITY =
            BLOCK_ENTITY_TYPES.register("guidancecomputer", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.RocketComputer::new, GUIDANCE_COMPUTER.get()).build(null));

    public static final DeferredBlock<BlockFacility> OXYGEN_CHARGER = registerBlock("oxygencharger",
            () -> new BlockFacility(lathePartProperties().noOcclusion(), Kind.GAS_PAD, () -> BlockRegister.OXYGEN_CHARGER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileGasChargePad>> OXYGEN_CHARGER_ENTITY =
            BLOCK_ENTITY_TYPES.register("oxygencharger", () -> BlockEntityType.Builder.of(TileGasChargePad::new, OXYGEN_CHARGER.get()).build(null));
    public static final DeferredBlock<BlockFacility> DATA_BUS = registerBlock("databus",
            () -> new BlockFacility(lathePartProperties(), Kind.DATA_BUS, () -> BlockRegister.DATA_BUS_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileDataBus>> DATA_BUS_ENTITY =
            BLOCK_ENTITY_TYPES.register("databus", () -> BlockEntityType.Builder.of(TileDataBus::new, DATA_BUS.get()).build(null));
    public static final DeferredBlock<BlockFacility> WIRELESS = registerBlock("wirelesstransciever",
            () -> new BlockFacility(lathePartProperties().noOcclusion(), Kind.WIRELESS, () -> BlockRegister.WIRELESS_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileWirelessTransciever>> WIRELESS_ENTITY =
            BLOCK_ENTITY_TYPES.register("wirelesstransciever", () -> BlockEntityType.Builder.of(TileWirelessTransciever::new, WIRELESS.get()).build(null));
    public static final DeferredBlock<BlockFacility> SATELLITE_TERMINAL = registerBlock("satellitecontrolcenter",
            () -> new BlockFacility(lathePartProperties(), Kind.TERMINAL, () -> BlockRegister.SATELLITE_TERMINAL_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileSatelliteTerminal>> SATELLITE_TERMINAL_ENTITY =
            BLOCK_ENTITY_TYPES.register("satellitecontrolcenter", () -> BlockEntityType.Builder.of(TileSatelliteTerminal::new, SATELLITE_TERMINAL.get()).build(null));

    public static final DeferredBlock<BlockFacility> PLANET_SELECTOR = registerBlock("planetselector",
            () -> new BlockFacility(lathePartProperties(), Kind.CHART, () -> BlockRegister.PLANET_SELECTOR_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TilePlanetSelector>> PLANET_SELECTOR_ENTITY =
            BLOCK_ENTITY_TYPES.register("planetselector", () -> BlockEntityType.Builder.of(TilePlanetSelector::new, PLANET_SELECTOR.get()).build(null));

    public static final DeferredBlock<BlockFacility> HOLOGRAM = registerBlock("planetholoselector",
            () -> new BlockFacility(lathePartProperties().noOcclusion(), Kind.HOLO, () -> BlockRegister.HOLOGRAM_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileHolographicPlanetSelector>> HOLOGRAM_ENTITY =
            BLOCK_ENTITY_TYPES.register("planetholoselector", () -> BlockEntityType.Builder.of(TileHolographicPlanetSelector::new, HOLOGRAM.get()).build(null));

    public static final DeferredBlock<BlockFacility> ALTITUDE_CONTROLLER = registerBlock("altitudecontroller",
            () -> new BlockFacility(lathePartProperties(), Kind.ALTITUDE, () -> BlockRegister.STATION_CONTROL_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> GRAVITY_CONTROLLER = registerBlock("gravitycontroller",
            () -> new BlockFacility(lathePartProperties(), Kind.GRAVITY, () -> BlockRegister.STATION_CONTROL_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> ORIENTATION_CONTROLLER = registerBlock("orientationcontroller",
            () -> new BlockFacility(lathePartProperties(), Kind.ORIENTATION, () -> BlockRegister.STATION_CONTROL_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> WARP_MONITOR = registerBlock("warpmonitor",
            () -> new BlockFacility(lathePartProperties(), Kind.WARP, () -> BlockRegister.STATION_CONTROL_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationControl>> STATION_CONTROL_ENTITY =
            BLOCK_ENTITY_TYPES.register("station_control", () -> BlockEntityType.Builder.of(StationControl::new,
                    ALTITUDE_CONTROLLER.get(), GRAVITY_CONTROLLER.get(), ORIENTATION_CONTROLLER.get(), WARP_MONITOR.get()).build(null));

    public static final DeferredBlock<BlockFacility> STATION_BUILDER = registerBlock("stationbuilder",
            () -> new BlockFacility(lathePartProperties(), Kind.BUILDER, () -> BlockRegister.STATION_BUILDER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileStationAssembler>> STATION_BUILDER_ENTITY =
            BLOCK_ENTITY_TYPES.register("station_builder", () -> BlockEntityType.Builder.of(TileStationAssembler::new,
                    STATION_BUILDER.get()).build(null));

    public static final DeferredBlock<BlockFacility> SATELLITE_BAY = registerBlock("satellitebay",
            () -> new BlockFacility(lathePartProperties(), Kind.BAY, () -> BlockRegister.SATELLITE_BAY_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileSatelliteHatch>> SATELLITE_BAY_ENTITY =
            BLOCK_ENTITY_TYPES.register("satellite_bay", () -> BlockEntityType.Builder.of(TileSatelliteHatch::new,
                    SATELLITE_BAY.get()).build(null));

    public static final DeferredBlock<BlockFacility> FUELING_STATION = registerBlock("fuelingstation",
            () -> new BlockFacility(lathePartProperties(), Kind.FUEL, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> MONITORING_STATION = registerBlock("monitoringstation",
            () -> new BlockFacility(lathePartProperties(), Kind.MONITOR, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> ROCKET_LOADER = registerBlock("rocketloader",
            () -> new BlockFacility(lathePartProperties(), Kind.LOAD, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> ROCKET_UNLOADER = registerBlock("rocketunloader",
            () -> new BlockFacility(lathePartProperties(), Kind.UNLOAD, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> ROCKET_FLUID_LOADER = registerBlock("rocketfluidloader",
            () -> new BlockFacility(lathePartProperties(), Kind.FILL, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> ROCKET_FLUID_UNLOADER = registerBlock("rocketfluidunloader",
            () -> new BlockFacility(lathePartProperties(), Kind.DRAIN, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredBlock<BlockFacility> GUIDANCE_HATCH = registerBlock("guidancecomputeraccesshatch",
            () -> new BlockFacility(lathePartProperties(), Kind.GUIDANCE, () -> BlockRegister.ROCKET_PORT_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketPort>> ROCKET_PORT_ENTITY =
            BLOCK_ENTITY_TYPES.register("rocket_port", () -> BlockEntityType.Builder.of(RocketPort::new,
                    FUELING_STATION.get(), MONITORING_STATION.get(), ROCKET_LOADER.get(), ROCKET_UNLOADER.get(), ROCKET_FLUID_LOADER.get(), ROCKET_FLUID_UNLOADER.get(), GUIDANCE_HATCH.get()).build(null));

    public static java.util.List<Block> facilities() {
        return java.util.List.of(OXYGEN_CHARGER.get(), DATA_BUS.get(), WIRELESS.get(),
                SATELLITE_TERMINAL.get(), PLANET_SELECTOR.get(), HOLOGRAM.get(),
                DEPLOYABLE_ROCKET_BUILDER.get(), ALTITUDE_CONTROLLER.get(),
                GRAVITY_CONTROLLER.get(),
                ORIENTATION_CONTROLLER.get(),
                WARP_MONITOR.get(),
                STATION_BUILDER.get(),
                SATELLITE_BAY.get(),
                FUELING_STATION.get(),
                MONITORING_STATION.get(),
                ROCKET_LOADER.get(),
                ROCKET_UNLOADER.get(),
                ROCKET_FLUID_LOADER.get(),
                ROCKET_FLUID_UNLOADER.get(),
                GUIDANCE_HATCH.get());
    }

    public static final DeferredBlock<BlockFacility> DEPLOYABLE_ROCKET_BUILDER = registerBlock("deployablerocketbuilder",
            () -> new BlockFacility(lathePartProperties(), Kind.GAS_BUILDER, () -> BlockRegister.DEPLOYABLE_BUILDER_ENTITY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.TileUnmannedVehicleAssembler>>
            DEPLOYABLE_BUILDER_ENTITY = BLOCK_ENTITY_TYPES.register("deployablerocketbuilder", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.TileUnmannedVehicleAssembler::new, DEPLOYABLE_ROCKET_BUILDER.get()).build(null));

    public static final DeferredBlock<BlockRocketBuilder> ROCKET_BUILDER = registerBlock("rocketbuilder",
            () -> new BlockRocketBuilder(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F).requiresCorrectToolForDrops()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<passplease.advancedRocketry.tile.multiblock.TileRocketBuilder>> ROCKET_BUILDER_ENTITY =
            BLOCK_ENTITY_TYPES.register("rocketbuilder", () -> BlockEntityType.Builder.of(
                    passplease.advancedRocketry.tile.multiblock.TileRocketBuilder::new, ROCKET_BUILDER.get()).build(null));

    // 旧 setResistance(x) 的实际抗爆值是 x * 3 / 5，新属性直接填写实际值。
    public static final DeferredBlock<BlockLinkedHorizontalTexture> LAUNCHPAD = registerBlock("launchpad",
            () -> new BlockLinkedHorizontalTexture(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(2.0F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    @Deprecated // 忘了原版加了混凝土了
    public static final DeferredBlock<Block> CONCRETE = registerBlock("concrete",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.0F, 9.6F)));
    public static final DeferredBlock<Block> LANDING_FLOAT = registerBlock("landingfloat",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F, 0.6F)));
    public static final DeferredBlock<Block> CIRCLE_LIGHT = registerBlock("circlelight",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2.0F).lightLevel(state -> 15)));
    public static final DeferredBlock<Block> VITRIFIED_SAND = registerBlock("vitrifiedsand",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5F)));
    public static final DeferredBlock<Block> GEODE = registerBlock("geode",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(6.0F, 1200.0F).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> SOLAR_PANEL = registerBlock("solarpanel",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F).requiresCorrectToolForDrops()));
    // 阵列结构组件；旧成型、主控制器指针和拆除通知待多方块系统迁移。
    public static final DeferredBlock<Block> SOLAR_ARRAY_PANEL = registerBlock("solararraypanel",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(1.0F, 0.6F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    // 普通结构材料；旧成型状态、TilePointer 和拆除通知待新多方块系统统一接管。
    public static final DeferredBlock<Block> BLAST_BRICK = registerBlock("blastbrick",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(3.0F, 9.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()));
    public static final DeferredBlock<Block> STRUCTURE_TOWER = registerBlock("structuretower",
            () -> new BlockPadMember(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(2.0F).requiresCorrectToolForDrops().noOcclusion()));
    // 旧类未设置硬度/抗爆值，保留默认值；锅形碰撞由 CauldronBlock 提供。
    public static final DeferredBlock<BlockQuartzCrucible> QUARTZ_CRUCIBLE = registerBlock("quartzcrucible",
            () -> new BlockQuartzCrucible(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).noOcclusion()));
    // 原 BlockLog 默认硬度 2、木头声音；不设置可燃参数，也不加入 logs_that_burn。
    public static final DeferredBlock<RotatedPillarBlock> CHARCOAL_LOG = registerBlock("charcoallog",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(2.0F).sound(SoundType.WOOD)));
    // 没有最低工具或专用采掘标签要求，不加入镐子等工具标签。
    public static final DeferredBlock<TorchBlock> UNLIT_TORCH = registerBlockOnly("unlit_torch", () -> new UnlitLights.Standing());
    public static final DeferredBlock<WallTorchBlock> UNLIT_WALL_TORCH = registerBlockOnly("unlit_wall_torch", () -> new UnlitLights.Wall());
    public static final DeferredItem<BlockItem> UNLIT_TORCH_ITEM = BLOCK_ITEMS.register("unlit_torch", () ->
            new StandingAndWallBlockItem(UNLIT_TORCH.get(), UNLIT_WALL_TORCH.get(), new Item.Properties(), Direction.DOWN));
    public static final DeferredBlock<net.minecraft.world.level.block.LanternBlock> UNLIT_LANTERN =
            registerBlockOnly("unlit_lantern", () -> new UnlitLights.Lantern());
    public static final DeferredBlock<TorchBlock> THERMITE_TORCH = registerBlockOnly("thermitetorch",
            () -> new ARTorchStanding(thermiteTorchProperties()));
    public static final DeferredBlock<WallTorchBlock> WALL_THERMITE_TORCH = registerBlockOnly("wall_thermite_torch",
            () -> new ARTorchWall(thermiteTorchProperties()));
    public static final DeferredItem<BlockItem> TORCH = BLOCK_ITEMS.register("torch",() ->
            new StandingAndWallBlockItem(THERMITE_TORCH.get(),WALL_THERMITE_TORCH.get(),new Item.Properties(), Direction.DOWN));
    public static final DeferredBlock<Block> REGOLITH = registerBlock("moonturf",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.SNOW)
                    .strength(0.5F).sound(SoundType.SAND)));
    public static final DeferredBlock<Block> DARK_REGOLITH = registerBlock("moonturf_dark",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.CLAY)
                    .strength(0.5F).sound(SoundType.SAND)));
    public static final DeferredBlock<Block> HOT_REGOLITH = registerBlock("hotturf",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.NETHER)
                    .strength(0.5F).sound(SoundType.SAND)));
    public static final DeferredBlock<TransparentBlock> LENS = registerBlock("blocklens",
            () -> new TransparentBlock(BlockBehaviour.Properties.of().strength(0.3F)
                    .sound(SoundType.GLASS).noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));
    public static final DeferredBlock<BlockCrystal> CRYSTAL = registerBlockOnly("crystal",
            () -> new BlockCrystal(BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.GLASS)));
    public static final DeferredItem<BlockCrystal.ItemBlockCrystal> CRYSTAL_ITEM = BLOCK_ITEMS.register("crystal",
            () -> new BlockCrystal.ItemBlockCrystal(CRYSTAL.get(), new Item.Properties()));
    public static final DeferredBlock<RotatedPillarBlock> LIGHTWOOD_LOG = registerBlock("alienwood",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(3.0F).sound(SoundType.WOOD).ignitedByLava()));
    public static final DeferredBlock<LeavesBlock> LIGHTWOOD_LEAVES = registerBlock("alienleaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                    .strength(3.0F).sound(SoundType.GRASS).lightLevel(state -> 8)
                    .randomTicks().noOcclusion().ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)
                    .isValidSpawn((state, level, pos, type) -> type == EntityType.OCELOT || type == EntityType.PARROT)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));
    public static final TreeGrower LIGHTWOOD_GROWER = new TreeGrower(Constants.MODID + ":alien_tree",
            Optional.empty(), Optional.of(WorldGenAlienTree.CONFIGURED), Optional.empty());
    public static final DeferredBlock<SaplingBlock> LIGHTWOOD_SAPLING = registerBlock("aliensapling",
            () -> new SaplingBlock(LIGHTWOOD_GROWER, BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                    .strength(3.0F).sound(SoundType.GRASS).noCollission().randomTicks()
                    .pushReaction(PushReaction.DESTROY)));
    // 旧木板没有调用 setSoundType，保留普通 Block 的 STONE 声音；亮度 4 经用户明确确认。
    public static final DeferredBlock<Block> LIGHTWOOD_PLANKS = registerBlock("planks", () -> new Block(lightwoodProperties()));
    public static final BlockSetType LIGHTWOOD_SET = BlockSetType.register(new BlockSetType(Constants.MODID + ":lightwood"));
    public static final WoodType LIGHTWOOD_TYPE = WoodType.register(new WoodType(Constants.MODID + ":lightwood", LIGHTWOOD_SET));
    public static final DeferredBlock<RotatedPillarBlock> LIGHTWOOD_WOOD = registerBlock("lightwood_wood",
            () -> new RotatedPillarBlock(lightwoodLogProperties(false)));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_LIGHTWOOD_LOG = registerBlock("stripped_lightwood_log",
            () -> new RotatedPillarBlock(lightwoodLogProperties(true)));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_LIGHTWOOD_WOOD = registerBlock("stripped_lightwood_wood",
            () -> new RotatedPillarBlock(lightwoodLogProperties(true)));
    public static final DeferredBlock<StairBlock> LIGHTWOOD_STAIRS = registerBlock("lightwood_stairs",
            () -> new StairBlock(LIGHTWOOD_PLANKS.get().defaultBlockState(), lightwoodProperties()));
    public static final DeferredBlock<SlabBlock> LIGHTWOOD_SLAB = registerBlock("lightwood_slab", () -> new SlabBlock(lightwoodProperties()));
    public static final DeferredBlock<FenceBlock> LIGHTWOOD_FENCE = registerBlock("lightwood_fence", () -> new FenceBlock(lightwoodProperties()));
    public static final DeferredBlock<FenceGateBlock> LIGHTWOOD_FENCE_GATE = registerBlock("lightwood_fence_gate",
            () -> new FenceGateBlock(LIGHTWOOD_TYPE, lightwoodProperties()));
    public static final DeferredBlock<DoorBlock> LIGHTWOOD_DOOR = registerBlockOnly("lightwood_door",
            () -> new DoorBlock(LIGHTWOOD_SET, lightwoodProperties().noOcclusion()));
    public static final DeferredItem<DoubleHighBlockItem> LIGHTWOOD_DOOR_ITEM = BLOCK_ITEMS.register("lightwood_door",
            () -> new DoubleHighBlockItem(LIGHTWOOD_DOOR.get(), new Item.Properties()));
    public static final DeferredBlock<TrapDoorBlock> LIGHTWOOD_TRAPDOOR = registerBlock("lightwood_trapdoor",
            () -> new TrapDoorBlock(LIGHTWOOD_SET, lightwoodProperties().noOcclusion()));
    public static final DeferredBlock<ButtonBlock> LIGHTWOOD_BUTTON = registerBlock("lightwood_button",
            () -> new ButtonBlock(LIGHTWOOD_SET, 30, lightwoodProperties().noCollission()));
    public static final DeferredBlock<PressurePlateBlock> LIGHTWOOD_PRESSURE_PLATE = registerBlock("lightwood_pressure_plate",
            () -> new PressurePlateBlock(LIGHTWOOD_SET, lightwoodProperties().noCollission()));
    public static final DeferredBlock<StandingSignBlock> LIGHTWOOD_SIGN = registerBlockOnly("lightwood_sign",
            () -> new StandingSignBlock(LIGHTWOOD_TYPE, lightwoodProperties().noCollission().forceSolidOn()));
    public static final DeferredBlock<WallSignBlock> LIGHTWOOD_WALL_SIGN = registerBlockOnly("lightwood_wall_sign",
            () -> new WallSignBlock(LIGHTWOOD_TYPE, lightwoodProperties().noCollission().forceSolidOn()));
    public static final DeferredItem<SignItem> LIGHTWOOD_SIGN_ITEM = BLOCK_ITEMS.register("lightwood_sign",
            () -> new SignItem(new Item.Properties().stacksTo(16), LIGHTWOOD_SIGN.get(), LIGHTWOOD_WALL_SIGN.get()));
    public static final DeferredBlock<CeilingHangingSignBlock> LIGHTWOOD_HANGING_SIGN = registerBlockOnly("lightwood_hanging_sign",
            () -> new CeilingHangingSignBlock(LIGHTWOOD_TYPE, lightwoodProperties().noCollission().forceSolidOn()));
    public static final DeferredBlock<WallHangingSignBlock> LIGHTWOOD_WALL_HANGING_SIGN = registerBlockOnly("lightwood_wall_hanging_sign",
            () -> new WallHangingSignBlock(LIGHTWOOD_TYPE, lightwoodProperties().noCollission().forceSolidOn()));
    public static final DeferredItem<HangingSignItem> LIGHTWOOD_HANGING_SIGN_ITEM = BLOCK_ITEMS.register("lightwood_hanging_sign",
            () -> new HangingSignItem(LIGHTWOOD_HANGING_SIGN.get(), LIGHTWOOD_WALL_HANGING_SIGN.get(), new Item.Properties().stacksTo(16)));

    /** 本轮新增木制品，供创造栏、标签和掉落生成共用；墙面告示牌没有独立物品。 */
    public static List<Block> lightwoodAdditions() {
        return List.of(LIGHTWOOD_WOOD.get(), STRIPPED_LIGHTWOOD_LOG.get(), STRIPPED_LIGHTWOOD_WOOD.get(),
                LIGHTWOOD_STAIRS.get(), LIGHTWOOD_SLAB.get(), LIGHTWOOD_FENCE.get(), LIGHTWOOD_FENCE_GATE.get(),
                LIGHTWOOD_DOOR.get(), LIGHTWOOD_TRAPDOOR.get(), LIGHTWOOD_BUTTON.get(), LIGHTWOOD_PRESSURE_PLATE.get(),
                LIGHTWOOD_SIGN.get(), LIGHTWOOD_WALL_SIGN.get(), LIGHTWOOD_HANGING_SIGN.get(), LIGHTWOOD_WALL_HANGING_SIGN.get());
    }

    public static final ResourceLocation REGOLITH_TAG_RL = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "regolith");
    public static final TagKey<Block> REGOLITH_TAG = TagKey.create(Registries.BLOCK,REGOLITH_TAG_RL);
    public static final ResourceLocation HAMMER_FAST_RL = ResourceLocation.fromNamespaceAndPath(Constants.MODID,"hammer_fast");
    public static final TagKey<Block> HAMMER_FAST = TagKey.create(Registries.BLOCK,HAMMER_FAST_RL);
    public static final TagKey<Block> LIGHTWOOD_LOGS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "lightwood_logs"));
    public static final TagKey<Item> LIGHTWOOD_LOG_ITEMS = TagKey.create(Registries.ITEM, LIGHTWOOD_LOGS.location());

    public static void register(IEventBus modBus) {
        modBus.addListener(passplease.advancedRocketry.util.AsteroidDefinition::register);
        BLOCKS.register(modBus);
        BLOCK_ITEMS.register(modBus);
        BLOCK_ENTITY_TYPES.register(modBus);
        modBus.addListener(BlockRegister::registerCapabilities);
        modBus.addListener(BlockRegister::commonSetup);
        modBus.addListener(BlockRegister::addSignBlocks);
        NeoForge.EVENT_BUS.addListener(BlockRegister::stripLightwood);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, OXYGEN_CHARGER_ENTITY.get(), (tile, side) -> tile.tank);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DATA_BUS_ENTITY.get(), (tile, side) -> tile.automation);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SATELLITE_TERMINAL_ENTITY.get(), (tile, side) -> tile.power);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, SATELLITE_BAY_ENTITY.get(), (tile, side) -> tile.items());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STATION_CONTROL_ENTITY.get(),
                (tile, side) -> tile.kind() == Kind.WARP ? tile.items() : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ROCKET_PORT_ENTITY.get(),
                (tile, side) -> tile.kind().slots > 0 ? tile.items() : null);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ROCKET_PORT_ENTITY.get(),
                (tile, side) -> tile.kind().liquid() ? tile.tank : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ROCKET_PORT_ENTITY.get(),
                (tile, side) -> tile.kind() == Kind.FUEL ? tile.energy : null);
        for (var part : List.of(COPPER_COIL, GOLD_COIL, ALUMINUM_COIL, TITANIUM_COIL, IRIDIUM_COIL,
                MOTOR, ADVANCED_MOTOR, ENHANCED_MOTOR, ELITE_MOTOR, STRUCTURE_BLOCK, ADVANCED_STRUCTURE_BLOCK, ITEM_INPUT_PORT, ITEM_OUTPUT_PORT, FLUID_INPUT_PORT, FLUID_OUTPUT_PORT, ENERGY_INPUT_PORT)) {
            part.get().registerStructureCapability(event);
        }
        SAW_BLADE.get().registerStructureCapability(event);
        MultiblockPorts.register(event);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ROCKET_BUILDER_ENTITY.get(),
                (builder, side) -> builder.energy);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PUMP_ENTITY.get(), (tile, side) -> tile.getEnergyStorage());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PUMP_ENTITY.get(), (tile, side) -> tile);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SOLAR_GENERATOR_ENTITY.get(), (tile, side) -> tile.getEnergyStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GUIDANCE_COMPUTER_ENTITY.get(), (computer, side) -> computer.chip);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLUID_TANK_ENTITY.get(), (tank, side) -> tank);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FLUID_TANK_ENTITY.get(), (tank, side) -> tank.getAutomation());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, OXYGEN_VENT_ENTITY.get(),
                (tile, side) -> tile.getEnergyStorage());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, OXYGEN_VENT_ENTITY.get(),
                (tile, side) -> tile.getFluidHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CO2_SCRUBBER_ENTITY.get(),
                (tile, side) -> tile.getItemHandler());
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FireBlock fire = (FireBlock) Blocks.FIRE;
            fire.setFlammable(LIGHTWOOD_LOG.get(), 50, 50);
            fire.setFlammable(LIGHTWOOD_LEAVES.get(), 50, 50);
            fire.setFlammable(LIGHTWOOD_WOOD.get(), 50, 50);
            fire.setFlammable(STRIPPED_LIGHTWOOD_LOG.get(), 50, 50);
            fire.setFlammable(STRIPPED_LIGHTWOOD_WOOD.get(), 50, 50);
            for (Block block : List.of(LIGHTWOOD_STAIRS.get(), LIGHTWOOD_SLAB.get(), LIGHTWOOD_FENCE.get(), LIGHTWOOD_FENCE_GATE.get()))
                fire.setFlammable(block, 5, 20);
        });
    }

    private static BlockBehaviour.Properties lightwoodProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.LAPIS).strength(3.0F)
                .sound(SoundType.STONE).lightLevel(state -> 4).ignitedByLava();
    }

    private static BlockBehaviour.Properties lightwoodLogProperties(boolean stripped) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(3.0F)
                .sound(SoundType.WOOD).lightLevel(state -> stripped ? 4 : 0).ignitedByLava();
    }

    private static void addSignBlocks(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.SIGN, LIGHTWOOD_SIGN.get(), LIGHTWOOD_WALL_SIGN.get());
        event.modify(BlockEntityType.HANGING_SIGN, LIGHTWOOD_HANGING_SIGN.get(), LIGHTWOOD_WALL_HANGING_SIGN.get());
    }

    private static void stripLightwood(BlockEvent.BlockToolModificationEvent event) {
        if (event.getItemAbility() != ItemAbilities.AXE_STRIP
                || !event.getHeldItemStack().canPerformAction(ItemAbilities.AXE_STRIP)) return;
        BlockState original = event.getState();
        Block target = original.getBlock() == LIGHTWOOD_LOG.get() ? STRIPPED_LIGHTWOOD_LOG.get()
                : original.getBlock() == LIGHTWOOD_WOOD.get() ? STRIPPED_LIGHTWOOD_WOOD.get() : null;
        if (target != null) event.setFinalState(target.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, original.getValue(RotatedPillarBlock.AXIS)));
    }

    private static <B extends Block> DeferredBlock<B> registerBlockOnly(String name, java.util.function.Supplier<B> block) {
        return BLOCKS.register(name, block);
    }

    private static BlockBehaviour.Properties thermiteTorchProperties() {
        return BlockBehaviour.Properties.of().noCollission().strength(0.1F)
                .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 15 : 0).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY);
    }

    private static <B extends Block> DeferredBlock<B> registerBlock(String name, java.util.function.Supplier<B> b,@Nonnull Item.Properties properties){
        DeferredBlock<B> block = BLOCKS.register(name, b);
        BLOCK_ITEMS.register(name,() -> new BlockItem(block.get(),properties));
        return block;
    }

    private static <B extends Block> DeferredBlock<B> registerBlock(String name, java.util.function.Supplier<B> b){
        DeferredBlock<B> block = BLOCKS.register(name, b);
        BLOCK_ITEMS.register(name,() -> new BlockItem(block.get(),new Item.Properties()));
        return block;
    }
}
