package passplease.advancedRocketry.ponder.datagen;

import com.google.common.hash.Hashing;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockDoor2;
import passplease.advancedRocketry.block.BlockForceFieldProjector;
import passplease.advancedRocketry.block.BlockRegister;

/** AI 生成 Ponder 场景的开发工具。只注册到 runData，不随模组分发。 */
@EventBusSubscriber(modid = Constants.MODID)
public record AiPonderProvider(PackOutput output, ExistingFileHelper files) implements DataProvider {
    private static final Direction NORTH = Direction.NORTH;

    @SubscribeEvent
    public static void gather(GatherDataEvent event) {
        var generator = event.getGenerator();
        generator.addProvider(event.includeClient(), new AiPonderProvider(generator.getPackOutput(), event.getExistingFileHelper()));
    }

    @Override public String getName() { return "Advanced Rocketry: AI Ponder scene generation tool (development only)"; }

    private static volatile Map<String, Block> commonDisplay;

    private static Map<String, Block> commonDisplay() {
        var map = commonDisplay;
        if (map == null) {
            map = Map.ofEntries(
            Map.entry("structure_type/advancedrocketry:energy_input", BlockRegister.ENERGY_INPUT_PORT.get()),
            Map.entry("structure_type/advancedrocketry:fluid_input", BlockRegister.FLUID_INPUT_PORT.get()),
            Map.entry("structure_type/advancedrocketry:fluid_output", BlockRegister.FLUID_OUTPUT_PORT.get()),
            Map.entry("structure_type/advancedrocketry:item_input", BlockRegister.ITEM_INPUT_PORT.get()),
            Map.entry("structure_type/advancedrocketry:item_output", BlockRegister.ITEM_OUTPUT_PORT.get()),
            Map.entry("structure_type/advancedrocketry:structure_block", BlockRegister.STRUCTURE_BLOCK.get()),
            Map.entry("structure_type/advancedrocketry:advanced_structure_block", BlockRegister.ADVANCED_STRUCTURE_BLOCK.get()),
            Map.entry("structure_type/advancedrocketry:motor", BlockRegister.MOTOR.get()),
            Map.entry("tag/advancedrocketry:coils", BlockRegister.COPPER_COIL.get()),
            Map.entry("tag/advancedrocketry:blast_bricks", BlockRegister.BLAST_BRICK.get()),
            Map.entry("tag/advancedrocketry:centrifuge_casings", BlockRegister.ADVANCED_STRUCTURE_BLOCK.get()),
            Map.entry("tag/c:storage_blocks/aluminum", BlockRegister.MATERIAL_BLOCKS.get("aluminum_block").get()),
            Map.entry("tag/c:storage_blocks/steel", BlockRegister.STEEL_BLOCK.get()),
            Map.entry("tag/c:storage_blocks/titanium", BlockRegister.MATERIAL_BLOCKS.get("titanium_block").get()),
            Map.entry("tag/c:coils/copper", BlockRegister.COPPER_COIL.get()),
            Map.entry("tag/minecraft:slabs", Blocks.STONE_SLAB));
            commonDisplay = map;
        }
        return map;
    }

    @Override public CompletableFuture<?> run(CachedOutput cache) {
        var scenes = new Scenes(cache);
        try {
            // 00 Handheld tools
            scenes.save("holoprojector", multiblock(BlockRegister.LATHE.get()), BlockRegister.LATHE.get());
            scenes.save("holoprojector_manual", multiblock(BlockRegister.LATHE.get()), BlockRegister.LATHE.get());
            scenes.save("holoprojector_repair", multiblock(BlockRegister.LATHE.get()), BlockRegister.LATHE.get());
            scenes.save("holoprojector_create", projectorCreatePad(), BlockRegister.LATHE.get(), createBlock("schematicannon"));
            scenes.save("holoprojector_print", projectorCreatePad(), BlockRegister.LATHE.get(), createBlock("schematicannon"));
            scenes.save("sealdetector", cabin(), BlockRegister.OXYGEN_VENT.get());
            scenes.save("atmanalyser", cabin(), BlockRegister.OXYGEN_VENT.get());
            scenes.save("jackhammer", miningWall(), BlockRegister.GEODE.get());
            scenes.save("basiclasergun", miningWall(), BlockRegister.GEODE.get());
            scenes.save("orescanner", satellitePad(true), BlockRegister.SATELLITE_BUILDER.get());
            scenes.save("orescanner_scan", satellitePad(true), BlockRegister.SATELLITE_BUILDER.get());
            scenes.save("biomechanger", satellitePad(false), BlockRegister.SATELLITE_BUILDER.get());
            scenes.save("biomechanger_apply", satellitePad(false), BlockRegister.SATELLITE_BUILDER.get());

            // 01 Industry
            var aluminumBlock = BlockRegister.MATERIAL_BLOCKS.get("aluminum_block").get();
            scenes.save("platepress", new PonderStructureBuilder().basePlate(5)
                    .block(2, 1, 2, Blocks.OBSIDIAN)
                    .block(2, 2, 2, aluminumBlock)
                    .block(new BlockPos(2, 3, 2), BlockRegister.PLATE_PRESS.get().defaultBlockState()
                            .setValue(BlockStateProperties.FACING, Direction.DOWN)
                            .setValue(BlockStateProperties.EXTENDED, false))
                    .block(new BlockPos(3, 3, 2), wallLever(Direction.EAST)),
                    BlockRegister.PLATE_PRESS.get());
            scenes.save("lathe", multiblock(BlockRegister.LATHE.get()), BlockRegister.LATHE.get());
            scenes.save("cuttingmachine", multiblock(BlockRegister.CUTTING_MACHINE.get()), BlockRegister.CUTTING_MACHINE.get());
            scenes.save("crystallizer", multiblock(BlockRegister.CRYSTALLIZER.get()), BlockRegister.CRYSTALLIZER.get());
            var electrolyser = new PonderStructureBuilder().basePlate(9)
                    .block(1, 1, 4, BlockRegister.FLUID_TANK.get())
                    .block(7, 1, 4, BlockRegister.FLUID_TANK.get());
            placeCells(electrolyser, BlockRegister.ELECTROLYSER.get(),
                    definition(BlockRegister.ELECTROLYSER.get()), new BlockPos(4, 1, 4), NORTH);
            scenes.save("electrolyser", electrolyser, BlockRegister.ELECTROLYSER.get());
            scenes.save("rollingmachine", multiblock(BlockRegister.ROLLING_MACHINE.get()), BlockRegister.ROLLING_MACHINE.get());
            scenes.save("precisionlaseretcher", multiblock(BlockRegister.PRECISION_LASER_ETCHER.get()), BlockRegister.PRECISION_LASER_ETCHER.get());
            scenes.save("precisionassemblingmachine", multiblock(BlockRegister.PRECISION_ASSEMBLER.get()), BlockRegister.PRECISION_ASSEMBLER.get());
            scenes.save("chemicalreactor", multiblock(BlockRegister.CHEMICAL_REACTOR.get()), BlockRegister.CHEMICAL_REACTOR.get());
            scenes.save("centrifuge", multiblock(BlockRegister.CENTRIFUGE.get()), BlockRegister.CENTRIFUGE.get());
            scenes.save("arcfurnace", multiblock(BlockRegister.ELECTRIC_ARC_FURNACE.get()), BlockRegister.ELECTRIC_ARC_FURNACE.get());
            scenes.save("blockpump", new PonderStructureBuilder().basePlate(7)
                    .fill(new BlockPos(2, 1, 2), new BlockPos(4, 1, 4), Blocks.WATER)
                    .block(3, 2, 3, BlockRegister.PUMP.get())
                    .block(4, 2, 3, BlockRegister.FLUID_TANK.get()), BlockRegister.PUMP.get());
            scenes.save("liquidtank", new PonderStructureBuilder().basePlate(5)
                    .block(2, 1, 2, BlockRegister.FLUID_TANK.get()), BlockRegister.FLUID_TANK.get());

            // 02 Atmosphere
            scenes.save("oxygenvent_supply", cabin(), BlockRegister.OXYGEN_VENT.get());
            scenes.save("oxygenvent_leak", cabin(), BlockRegister.OXYGEN_VENT.get());
            scenes.save("oxygenscrubber", new PonderStructureBuilder().basePlate(7)
                    .block(2, 1, 3, BlockRegister.OXYGEN_VENT.get())
                    .block(3, 1, 3, BlockRegister.CO2_SCRUBBER.get())
                    .block(5, 1, 3, BlockRegister.FLUID_TANK.get()), BlockRegister.CO2_SCRUBBER.get());
            scenes.save("oxygendetection", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.ATMOSPHERE_DETECTOR.get())
                    .block(4, 1, 3, Blocks.REDSTONE_LAMP), BlockRegister.ATMOSPHERE_DETECTOR.get());
            scenes.save("pipesealer", pipeSealerWall(), BlockRegister.PIPE_SEAL.get());
            scenes.save("airlockdoor", airlockWall(), BlockRegister.AIRLOCK_DOOR.get());
            scenes.save("suitworkstation", new PonderStructureBuilder().basePlate(5)
                    .block(2, 1, 2, BlockRegister.SUIT_WORKSTATION.get()), BlockRegister.SUIT_WORKSTATION.get());
            scenes.save("oxygencharger", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.OXYGEN_CHARGER.get())
                    .block(4, 1, 3, BlockRegister.FLUID_TANK.get()), BlockRegister.OXYGEN_CHARGER.get());
            scenes.save("forcefieldprojector", new PonderStructureBuilder().basePlate(9)
                    .block(new BlockPos(1, 1, 4), BlockRegister.FORCE_FIELD_PROJECTOR.get().defaultBlockState()
                            .setValue(BlockForceFieldProjector.FACING, Direction.EAST)
                            .setValue(BlockForceFieldProjector.POWERED, false)
                            .setValue(BlockForceFieldProjector.RANGE, 0))
                    .block(7, 1, 4, Blocks.IRON_BLOCK), BlockRegister.FORCE_FIELD_PROJECTOR.get());
            scenes.save("thermitetorch", new PonderStructureBuilder().basePlate(5)
                    .block(new BlockPos(2, 1, 2), BlockRegister.THERMITE_TORCH.get().defaultBlockState()
                            .setValue(BlockStateProperties.LIT, false)), BlockRegister.THERMITE_TORCH.get());
            scenes.save("electricmushroom", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.HOT_REGOLITH.get())
                    .block(3, 2, 3, BlockRegister.ELECTRIC_MUSHROOM.get()), BlockRegister.ELECTRIC_MUSHROOM.get());

            // 03 Rocket
            scenes.save("rocketbuilder_scan", launchArea(false), BlockRegister.ROCKET_BUILDER.get());
            scenes.save("rocketbuilder_assemble", launchArea(true), BlockRegister.ROCKET_BUILDER.get());
            scenes.save("monopropellant", new PonderStructureBuilder().basePlate(9)
                    .block(4, 1, 4, BlockRegister.LAUNCHPAD.get())
                    .block(4, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                    .block(4, 3, 4, BlockRegister.FUEL_TANK.get())
                    .block(6, 1, 6, BlockRegister.LAUNCHPAD.get())
                    .block(6, 2, 6, BlockRegister.ADVANCED_ROCKET_MOTOR.get()), BlockRegister.ROCKET_MOTOR.get());
            scenes.save("bipropellant", new PonderStructureBuilder().basePlate(9)
                    .block(4, 1, 4, BlockRegister.LAUNCHPAD.get())
                    .block(4, 2, 4, BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get())
                    .block(3, 3, 4, BlockRegister.BIPROPELLANT_FUEL_TANK.get())
                    .block(5, 3, 4, BlockRegister.OXIDIZER_FUEL_TANK.get())
                    .block(7, 1, 6, BlockRegister.LAUNCHPAD.get())
                    .block(7, 2, 6, BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get()),
                    BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get());
            scenes.save("nuclearpropulsion", new PonderStructureBuilder().basePlate(9)
                    .block(4, 1, 4, BlockRegister.LAUNCHPAD.get())
                    .block(4, 2, 4, BlockRegister.NUCLEAR_ROCKET_MOTOR.get())
                    .block(4, 3, 4, BlockRegister.NUCLEAR_CORE.get())
                    .block(4, 4, 4, BlockRegister.NUCLEAR_FUEL_TANK.get()), BlockRegister.NUCLEAR_ROCKET_MOTOR.get());
            scenes.save("creativerocketmotor", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.LAUNCHPAD.get())
                    .block(3, 2, 3, BlockRegister.CREATIVE_ROCKET_MOTOR.get())
                    .block(5, 1, 3, BlockRegister.LAUNCHPAD.get())
                    .block(5, 2, 3, BlockRegister.ROCKET_MOTOR.get()), BlockRegister.CREATIVE_ROCKET_MOTOR.get());
            scenes.save("seat", new PonderStructureBuilder().basePlate(7)
                    .block(2, 1, 3, BlockRegister.SEAT.get())
                    .block(5, 1, 3, BlockRegister.LAUNCHPAD.get())
                    .block(5, 2, 3, BlockRegister.ROCKET_MOTOR.get())
                    .block(5, 3, 3, BlockRegister.FUEL_TANK.get())
                    .block(5, 4, 3, BlockRegister.SEAT.get()), BlockRegister.SEAT.get());
            scenes.save("guidancecomputer", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.GUIDANCE_COMPUTER.get())
                    .block(5, 1, 3, Blocks.CHEST), BlockRegister.GUIDANCE_COMPUTER.get());
            scenes.save("satellitebay", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.SATELLITE_BAY.get()), BlockRegister.SATELLITE_BAY.get());
            scenes.save("drill", new PonderStructureBuilder().basePlate(9)
                    .block(4, 1, 4, BlockRegister.LAUNCHPAD.get())
                    .block(4, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                    .block(4, 3, 4, BlockRegister.FUEL_TANK.get())
                    .block(4, 4, 4, Blocks.BARREL)
                    .block(4, 5, 4, BlockRegister.GUIDANCE_COMPUTER.get())
                    .block(new BlockPos(5, 3, 4), directional(BlockRegister.DRILL.get(), Direction.DOWN)),
                    BlockRegister.DRILL.get());
            scenes.save("deployablerocketbuilder_frame", deployableFrame(false), BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get());
            scenes.save("gasintake", deployableFrame(true), BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get());
            scenes.save("stationbuilder", pad(BlockRegister.STATION_BUILDER.get())
                    .fill(new BlockPos(5, 2, 5), new BlockPos(6, 3, 5), Blocks.IRON_BLOCK), BlockRegister.STATION_BUILDER.get());
            scenes.save("stationmodule_launch", stationLaunch(), BlockRegister.ROCKET_BUILDER.get(),
                    BlockRegister.GUIDANCE_COMPUTER.get(), BlockRegister.LANDING_PAD.get(), BlockRegister.STATION_BUILDER.get());

            // 04 Ground
            scenes.save("linker", linkerPad(), BlockRegister.FUELING_STATION.get(), BlockRegister.ROCKET_BUILDER.get(), BlockRegister.LANDING_PAD.get());
            scenes.save("linker_fixed", linkerPad(), BlockRegister.FUELING_STATION.get(), BlockRegister.ROCKET_BUILDER.get(), BlockRegister.LANDING_PAD.get());
            scenes.save("fuelingstation", fuelingPad(), BlockRegister.FUELING_STATION.get());
            scenes.save("fuelingstation_checks", fuelingPad(), BlockRegister.FUELING_STATION.get());
            scenes.save("monitoringstation", rocketPad(BlockRegister.MONITORING_STATION.get(), false), BlockRegister.MONITORING_STATION.get());
            scenes.save("rocketcargo", new PonderStructureBuilder().basePlate(9)
                    .block(2, 1, 4, BlockRegister.ROCKET_LOADER.get())
                    .block(6, 1, 4, BlockRegister.ROCKET_UNLOADER.get())
                    .block(4, 1, 4, BlockRegister.LAUNCHPAD.get())
                    .block(4, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                    .block(4, 3, 4, BlockRegister.FUEL_TANK.get())
                    .block(4, 5, 4, BlockRegister.GUIDANCE_COMPUTER.get())
                    .block(4, 4, 4, Blocks.BARREL)
                    .block(2, 1, 5, Blocks.CHEST)
                    .block(6, 1, 5, Blocks.CHEST), BlockRegister.ROCKET_LOADER.get());
            scenes.save("rocketfluidcargo", new PonderStructureBuilder().basePlate(9)
                    .block(1, 1, 4, BlockRegister.FLUID_TANK.get())
                    .block(7, 1, 4, BlockRegister.FLUID_TANK.get())
                    .block(2, 1, 4, BlockRegister.ROCKET_FLUID_LOADER.get())
                    .block(6, 1, 4, BlockRegister.ROCKET_FLUID_UNLOADER.get())
                    .block(4, 1, 4, BlockRegister.LAUNCHPAD.get())
                    .block(4, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                    .block(4, 3, 4, BlockRegister.FUEL_TANK.get())
                    .block(4, 5, 4, BlockRegister.GUIDANCE_COMPUTER.get())
                    .block(4, 4, 4, BlockRegister.FLUID_TANK.get()), BlockRegister.ROCKET_FLUID_LOADER.get());
            scenes.save("guidancecomputeraccesshatch", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.GUIDANCE_HATCH.get())
                    .block(4, 1, 3, BlockRegister.GUIDANCE_COMPUTER.get())
                    .block(3, 1, 4, Blocks.CHEST), BlockRegister.GUIDANCE_HATCH.get());
            scenes.save("landingpad", new PonderStructureBuilder().basePlate(9)
                    .block(3, 1, 3, BlockRegister.LANDING_PAD.get())
                    .block(7, 1, 5, BlockRegister.LANDING_PAD.get()), BlockRegister.LANDING_PAD.get());
            scenes.save("spaceelevatorcontroller", multiblock(BlockRegister.SPACE_ELEVATOR.get()), BlockRegister.SPACE_ELEVATOR.get());
            scenes.save("railgun", multiblock(BlockRegister.RAILGUN.get()), BlockRegister.RAILGUN.get());

            // 05 Station
            scenes.save("stationmarker", stationModules(), BlockRegister.DOCKING_PORT.get());
            scenes.save("altitudecontroller", single(BlockRegister.ALTITUDE_CONTROLLER.get()), BlockRegister.ALTITUDE_CONTROLLER.get());
            scenes.save("gravitycontroller", single(BlockRegister.GRAVITY_CONTROLLER.get()), BlockRegister.GRAVITY_CONTROLLER.get());
            scenes.save("orientationcontroller", single(BlockRegister.ORIENTATION_CONTROLLER.get()), BlockRegister.ORIENTATION_CONTROLLER.get());
            scenes.save("warpcore", multiblock(BlockRegister.WARP_CORE.get()), BlockRegister.WARP_CORE.get());
            scenes.save("warpmonitor_jump", single(BlockRegister.WARP_MONITOR.get()), BlockRegister.WARP_MONITOR.get());
            scenes.save("warpmonitor_learn", single(BlockRegister.WARP_MONITOR.get()), BlockRegister.WARP_MONITOR.get());
            scenes.save("planetselector", single(BlockRegister.PLANET_SELECTOR.get()), BlockRegister.PLANET_SELECTOR.get());
            scenes.save("planetholoselector", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.HOLOGRAM.get()), BlockRegister.HOLOGRAM.get());
            scenes.save("beacon", multiblock(BlockRegister.BEACON.get()), BlockRegister.BEACON.get());
            scenes.save("gravitymachine", multiblock(BlockRegister.GRAVITY_MACHINE.get()), BlockRegister.GRAVITY_MACHINE.get());

            // 06 Science
            scenes.save("satellitebuilder_build", multiblock(BlockRegister.SATELLITE_BUILDER.get()), BlockRegister.SATELLITE_BUILDER.get());
            scenes.save("satellitebuilder_identity", multiblock(BlockRegister.SATELLITE_BUILDER.get()), BlockRegister.SATELLITE_BUILDER.get());
            scenes.save("satellitecontrolcenter", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.SATELLITE_TERMINAL.get())
                    .block(5, 1, 3, BlockRegister.SOLAR_GENERATOR.get()), BlockRegister.SATELLITE_TERMINAL.get());
            var observatoryRoof = multiblock(BlockRegister.OBSERVATORY.get());
            observatoryRoof.fill(new BlockPos(3, 6, 1), new BlockPos(5, 6, 3), Blocks.STONE);
            scenes.save("observatory_observe", observatoryRoof, BlockRegister.OBSERVATORY.get());
            scenes.save("observatory_asteroid", multiblock(BlockRegister.OBSERVATORY.get()), BlockRegister.OBSERVATORY.get());
            scenes.save("planetanalyser", multiblock(BlockRegister.PLANET_ANALYSER.get()), BlockRegister.PLANET_ANALYSER.get());
            scenes.save("databus", single(BlockRegister.DATA_BUS.get()), BlockRegister.DATA_BUS.get());
            scenes.save("wirelesstransciever", new PonderStructureBuilder().basePlate(9)
                    .block(2, 1, 4, BlockRegister.WIRELESS.get())
                    .block(6, 1, 4, BlockRegister.WIRELESS.get())
                    .block(2, 1, 5, BlockRegister.DATA_BUS.get())
                    .block(6, 1, 5, BlockRegister.DATA_BUS.get()), BlockRegister.WIRELESS.get());
            scenes.save("biomescanner", multiblock(BlockRegister.BIOME_SCANNER.get()), BlockRegister.BIOME_SCANNER.get());
            scenes.save("terraformer", multiblock(BlockRegister.TERRAFORMER.get()), BlockRegister.TERRAFORMER.get());
            scenes.save("spacelaser", multiblock(BlockRegister.SPACE_LASER.get()), BlockRegister.SPACE_LASER.get());

            // 07 Power
            scenes.save("solargenerator", new PonderStructureBuilder().basePlate(7)
                    .block(3, 1, 3, BlockRegister.SOLAR_GENERATOR.get())
                    .block(3, 3, 3, Blocks.STONE), BlockRegister.SOLAR_GENERATOR.get());
            scenes.save("solararray", multiblock(BlockRegister.SOLAR_ARRAY.get()), BlockRegister.SOLAR_ARRAY.get());
            scenes.save("microwavereciever", multiblock(BlockRegister.MICROWAVE_RECEIVER.get()), BlockRegister.MICROWAVE_RECEIVER.get());
            scenes.save("blackholegenerator", multiblock(BlockRegister.BLACK_HOLE_GENERATOR.get()), BlockRegister.BLACK_HOLE_GENERATOR.get());

            // 08 Aluminum mainline
            scenes.save("aluminum_to_the_moon", aluminumScene(),
                    BlockRegister.MATERIAL_BLOCKS.get("aluminum_ore").get(),
                    BlockRegister.MATERIAL_BLOCKS.get("deepslate_aluminum_ore").get());
            scenes.save("station_to_the_stars", stationStory(), BlockRegister.WARP_CORE.get(), BlockRegister.STATION_BUILDER.get());
            SceneCheck.finish(scenes.verified);
            return CompletableFuture.completedFuture(null);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private static Block createBlock(String path) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", path))
                .orElseThrow(() -> new IllegalStateException("Ponder datagen requires Create block: create:" + path));
    }

    private PonderStructureBuilder latheAt(PonderStructureBuilder scene, int x, int y, int z) {
        return scene
                .block(new BlockPos(x, y, z), horizontal(BlockRegister.LATHE.get(), NORTH))
                .block(x - 1, y, z, BlockRegister.MOTOR.get())
                .block(x - 3, y, z, BlockRegister.ITEM_INPUT_PORT.get())
                .block(x, y - 1, z, BlockRegister.ENERGY_INPUT_PORT.get())
                .block(x - 1, y - 1, z, BlockRegister.STRUCTURE_BLOCK.get())
                .block(x - 2, y - 1, z, BlockRegister.STRUCTURE_BLOCK.get())
                .block(x - 3, y - 1, z, BlockRegister.ITEM_OUTPUT_PORT.get());
    }

    private PonderStructureBuilder projectorCreatePad() {
        var scene = new PonderStructureBuilder().basePlate(11);
        latheAt(scene, 5, 2, 5);
        return scene
                .block(7, 1, 5, createBlock("schematicannon"))
                .block(8, 1, 5, Blocks.CHEST);
    }

    private PonderStructureBuilder miningWall() {
        return new PonderStructureBuilder().basePlate(7)
                .fill(new BlockPos(2, 1, 3), new BlockPos(4, 3, 3), Blocks.STONE)
                .replace(new BlockPos(3, 2, 3), BlockRegister.GEODE.get().defaultBlockState());
    }

    private PonderStructureBuilder satellitePad(boolean ores) {
        var scene = new PonderStructureBuilder().basePlate(9)
                .block(new BlockPos(4, 2, 4), horizontal(BlockRegister.SATELLITE_BUILDER.get(), NORTH))
                .block(4, 1, 4, BlockRegister.ENERGY_INPUT_PORT.get());
        if (ores) {
            scene.fill(new BlockPos(1, 1, 1), new BlockPos(3, 1, 3), Blocks.STONE)
                    .replace(new BlockPos(2, 1, 2),
                            BlockRegister.MATERIAL_BLOCKS.get("aluminum_ore").get().defaultBlockState());
        } else {
            scene.fill(new BlockPos(1, 1, 1), new BlockPos(3, 1, 3), BlockRegister.REGOLITH.get());
        }
        return scene;
    }

    private static BlockState airlockDoor(DoubleBlockHalf half) {
        return BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                .setValue(BlockDoor2.FACING, NORTH)
                .setValue(BlockDoor2.HALF, half)
                .setValue(BlockDoor2.OPEN, false);
    }

    // Separate sets share a local 11 × 11 stage. IntroScenes slides each set to the same origin.
    private static void apron(PonderStructureBuilder s, int x0, boolean moon) {
        for (int x = 0; x <= 10; x++) for (int z = 0; z <= 10; z++) {
            int edge = Math.abs(x - 5) + Math.abs(z - 5);
            if (edge > 8) continue;
            Block block = Blocks.SNOW_BLOCK;
            if (moon) {
                int grain = (x * 13 + z * 7 + x * z) % 11;
                block = grain < 3 ? BlockRegister.DARK_REGOLITH.get() : BlockRegister.REGOLITH.get();
                if (edge == 8 && grain < 4) continue;
            } else if (edge == 8) block = Blocks.SEA_LANTERN;
            else if (x == 0 || x == 10 || z == 0 || z == 10) block = Blocks.POLISHED_DEEPSLATE;
            else if (x == 1 || x == 9 || z == 1 || z == 9)
                block = (x + z) % 3 == 0 ? Blocks.YELLOW_CONCRETE : Blocks.GRAY_CONCRETE;
            s.block(x0 + x, 0, z, block);
        }
    }

    private static void storyPad(PonderStructureBuilder s, int x, Block builder) {
        apron(s, x, false);
        s.fill(new BlockPos(x + 3, 1, 3), new BlockPos(x + 7, 1, 7), BlockRegister.LAUNCHPAD.get())
                .fill(new BlockPos(x + 8, 1, 5), new BlockPos(x + 8, 6, 5), BlockRegister.STRUCTURE_TOWER.get())
                .block(x + 2, 1, 5, Blocks.POLISHED_DEEPSLATE)
                .block(new BlockPos(x + 2, 2, 5), horizontal(builder, Direction.WEST))
                .block(x + 2, 2, 6, BlockRegister.SOLAR_GENERATOR.get())
                .block(x + 2, 1, 6, Blocks.SMOOTH_STONE);
    }

    private static void storyRocket(PonderStructureBuilder s, int x, int y, int z, boolean cargo) {
        s.block(x, y, z, BlockRegister.ROCKET_MOTOR.get())
                .block(x, y + 1, z, BlockRegister.FUEL_TANK.get())
                .block(new BlockPos(x, y + 2, z), horizontal(BlockRegister.GUIDANCE_COMPUTER.get(), NORTH))
                .block(x, y + 3, z, cargo ? BlockRegister.SATELLITE_BAY.get() : BlockRegister.SEAT.get());
    }

    // White hull, copper trim and a pair of blue windows identify the cabin across both chapters.
    private static void storyCabin(PonderStructureBuilder s, int x, int y, int z) {
        s.hollow(new BlockPos(x - 1, y, z - 1), new BlockPos(x + 1, y + 3, z + 1), Blocks.SMOOTH_QUARTZ);
        for (int dx : new int[]{-1, 1}) for (int dz : new int[]{-1, 1}) {
            s.replace(new BlockPos(x + dx, y, z + dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState())
                    .replace(new BlockPos(x + dx, y + 3, z + dz), Blocks.CUT_COPPER.defaultBlockState());
        }
        for (int dx : new int[]{-1, 1})
            s.replace(new BlockPos(x + dx, y + 2, z - 1), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
        s.replace(new BlockPos(x, y + 1, z - 1), airlockDoor(DoubleBlockHalf.LOWER))
                .replace(new BlockPos(x, y + 2, z - 1), airlockDoor(DoubleBlockHalf.UPPER))
                .replace(new BlockPos(x + 1, y + 1, z - 1), horizontal(BlockRegister.OXYGEN_VENT.get(), NORTH))
                .replace(new BlockPos(x - 1, y + 1, z), directional(BlockRegister.DOCKING_PORT.get(), Direction.WEST))
                .replace(new BlockPos(x - 1, y + 2, z), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState())
                .replace(new BlockPos(x, y + 3, z), Blocks.SEA_LANTERN.defaultBlockState())
                .block(x + 1, y + 4, z, BlockRegister.SOLAR_GENERATOR.get());
    }

    private PonderStructureBuilder aluminumScene() {
        var s = new PonderStructureBuilder();
        var ore = BlockRegister.MATERIAL_BLOCKS.get("aluminum_ore").get();
        apron(s, 0, false);
        s.fill(new BlockPos(3, 1, 4), new BlockPos(7, 1, 6), Blocks.DEEPSLATE)
                .fill(new BlockPos(4, 2, 4), new BlockPos(7, 2, 6), Blocks.STONE)
                .fill(new BlockPos(5, 3, 5), new BlockPos(7, 3, 6), Blocks.GRASS_BLOCK)
                .replace(new BlockPos(4, 1, 4), BlockRegister.MATERIAL_BLOCKS.get("deepslate_aluminum_ore").get().defaultBlockState())
                .replace(new BlockPos(6, 2, 4), ore.defaultBlockState())
                .block(3, 1, 7, Blocks.OBSIDIAN)
                .block(3, 2, 7, ore)
                .block(new BlockPos(3, 3, 7), BlockRegister.PLATE_PRESS.get().defaultBlockState()
                        .setValue(BlockStateProperties.FACING, Direction.DOWN)
                        .setValue(BlockStateProperties.EXTENDED, false))
                .block(new BlockPos(2, 3, 7), wallLever(Direction.WEST));
        latheAt(s, 8, 2, 3);
        s.block(9, 1, 3, BlockRegister.SOLAR_GENERATOR.get());

        storyPad(s, 12, BlockRegister.ROCKET_BUILDER.get());
        storyRocket(s, 17, 2, 5, false);
        s.block(17, 1, 2, BlockRegister.FUELING_STATION.get())
                .block(18, 1, 2, BlockRegister.SOLAR_GENERATOR.get());

        apron(s, 24, true);
        storyCabin(s, 30, 1, 5);
        storyRocket(s, 26, 1, 6, false);
        s.block(31, 1, 3, BlockRegister.FLUID_TANK.get())
                .block(32, 1, 7, BlockRegister.DARK_REGOLITH.get())
                .block(33, 1, 7, BlockRegister.REGOLITH.get())
                .block(32, 1, 8, BlockRegister.REGOLITH.get())
                .block(26, 1, 4, BlockRegister.DARK_REGOLITH.get())
                .block(28, 1, 3, Blocks.TORCH);
        return s;
    }

    private PonderStructureBuilder stationLaunch() {
        var s = new PonderStructureBuilder();
        storyPad(s, 0, BlockRegister.ROCKET_BUILDER.get());
        storyRocket(s, 5, 2, 5, false);
        s.block(new BlockPos(5, 1, 1), horizontal(BlockRegister.STATION_BUILDER.get(), NORTH));

        // A separate orbital view lets the carrier leave while the deployed room stays behind.
        storyRocket(s, 20, 2, 3, false);
        storyCabin(s, 16, 1, 5);
        s.fill(new BlockPos(15, 0, 3), new BlockPos(17, 0, 6), Blocks.SMOOTH_QUARTZ)
                .block(16, 1, 3, BlockRegister.LANDING_PAD.get());
        globe(s, 27, false);
        return s;
    }

    private PonderStructureBuilder stationStory() {
        var s = new PonderStructureBuilder();
        storyPad(s, 0, BlockRegister.STATION_BUILDER.get());
        storyCabin(s, 5, 2, 5);
        s.block(5, 2, 3, BlockRegister.LANDING_PAD.get());
        storyRocket(s, 29, 2, 5, true);

        // The orbital deck is open to space. The center line leads straight to the airlock.
        s.fill(new BlockPos(16, 0, 2), new BlockPos(18, 0, 6), Blocks.SMOOTH_QUARTZ)
                .fill(new BlockPos(19, 0, 3), new BlockPos(21, 0, 5), Blocks.POLISHED_DEEPSLATE)
                .block(18, 1, 2, BlockRegister.WARP_MONITOR.get())
                .fill(new BlockPos(19, 0, 1), new BlockPos(20, 0, 2), Blocks.SMOOTH_QUARTZ)
                .block(18, 0, 1, Blocks.YELLOW_CONCRETE)
                .block(19, 1, 1, BlockRegister.LANDING_PAD.get());
        for (int x : new int[]{16, 18}) {
            s.replace(new BlockPos(x, 0, 2), Blocks.SEA_LANTERN.defaultBlockState())
                    .replace(new BlockPos(x, 0, 3), Blocks.YELLOW_CONCRETE.defaultBlockState());
        }
        storyCabin(s, 17, 1, 5);
        storyRocket(s, 19, 2, 1, false);
        warpCoreAt(s, 20, 1, 3);
        s.fill(new BlockPos(13, 1, 4), new BlockPos(15, 3, 6), Blocks.SMOOTH_QUARTZ)
                .replace(new BlockPos(15, 2, 5), directional(BlockRegister.DOCKING_PORT.get(), Direction.EAST))
                .replace(new BlockPos(14, 2, 4), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState())
                .replace(new BlockPos(13, 2, 5), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
        for (int x = 13; x <= 15; x++)
            s.replace(new BlockPos(x, 3, 4), Blocks.CUT_COPPER.defaultBlockState());
        s.fill(new BlockPos(12, 1, 7), new BlockPos(23, 1, 7), Blocks.POLISHED_DEEPSLATE)
                .fill(new BlockPos(11, 1, 8), new BlockPos(14, 1, 9), BlockRegister.SOLAR_GENERATOR.get())
                .fill(new BlockPos(22, 1, 5), new BlockPos(24, 1, 6), BlockRegister.SOLAR_GENERATOR.get());
        // Two small globes on separate tracks let the station stay still throughout the warp.
        globe(s, 27, false);
        globe(s, 34, true);
        return s;
    }

    private static void globe(PonderStructureBuilder s, int center, boolean warm) {
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
            if (x * x + y * y + z * z > 5) continue;
            int stripe = Math.floorMod(x + 2 * z + y, 5);
            Block ocean = stripe < 2 ? Blocks.LIGHT_BLUE_CONCRETE : Blocks.BLUE_CONCRETE;
            Block desert = stripe < 2 ? Blocks.RED_SANDSTONE : Blocks.ORANGE_TERRACOTTA;
            Block surface = warm ? (y == -1 ? Blocks.TERRACOTTA : desert)
                    : (stripe == 3 ? Blocks.GREEN_TERRACOTTA : ocean);
            if (y == 2 || (!warm && y == -2)) surface = Blocks.SNOW_BLOCK;
            s.block(center + x, 3 + y, 11 + z, surface);
        }
    }

    private void warpCoreAt(PonderStructureBuilder scene, int cx, int y, int cz) {
        var titanium = BlockRegister.MATERIAL_BLOCKS.get("titanium_block").get();
        var structure = BlockRegister.STRUCTURE_BLOCK.get();
        var input = BlockRegister.ITEM_INPUT_PORT.get();
        scene.block(new BlockPos(cx, y, cz), horizontal(BlockRegister.WARP_CORE.get(), NORTH))
                .block(cx + 1, y + 2, cz, titanium)
                .block(cx, y + 2, cz, titanium)
                .block(cx - 1, y + 2, cz, titanium)
                .block(cx + 1, y + 2, cz + 1, titanium)
                .block(cx, y + 2, cz + 1, input)
                .block(cx - 1, y + 2, cz + 1, titanium)
                .block(cx + 1, y + 2, cz + 2, titanium)
                .block(cx, y + 2, cz + 2, titanium)
                .block(cx - 1, y + 2, cz + 2, titanium)
                .block(cx, y + 1, cz, structure)
                .block(cx + 1, y + 1, cz + 1, structure)
                .block(cx, y + 1, cz + 1, Blocks.GOLD_BLOCK)
                .block(cx - 1, y + 1, cz + 1, structure)
                .block(cx, y + 1, cz + 2, structure)
                .block(cx + 1, y, cz, titanium)
                .block(cx - 1, y, cz, titanium)
                .block(cx + 1, y, cz + 1, titanium)
                .block(cx, y, cz + 1, Blocks.GOLD_BLOCK)
                .block(cx - 1, y, cz + 1, titanium)
                .block(cx + 1, y, cz + 2, titanium)
                .block(cx, y, cz + 2, titanium)
                .block(cx - 1, y, cz + 2, titanium);
    }

    private PonderStructureBuilder single(Block block) {
        return new PonderStructureBuilder().basePlate(5).block(2, 1, 2, block);
    }

    private PonderStructureBuilder cabin() {
        var room = new PonderStructureBuilder().basePlate(9)
                .hollow(new BlockPos(2, 1, 2), new BlockPos(6, 3, 6), Blocks.IRON_BLOCK)
                .replace(new BlockPos(4, 2, 6), horizontal(BlockRegister.OXYGEN_VENT.get(), NORTH))
                .block(7, 1, 5, BlockRegister.FLUID_TANK.get());
        for (int x = 3; x <= 5; x++) for (int z = 3; z <= 5; z++)
            room.replace(new BlockPos(x, 3, z), Blocks.GLASS.defaultBlockState());
        return room;
    }

    private PonderStructureBuilder pipeSealerWall() {
        var scene = new PonderStructureBuilder().basePlate(7)
                .fill(new BlockPos(1, 1, 3), new BlockPos(5, 5, 3), Blocks.IRON_BLOCK)
                .replace(new BlockPos(3, 3, 3), Blocks.GLASS.defaultBlockState());
        for (BlockPos pos : new BlockPos[]{new BlockPos(3, 4, 3), new BlockPos(3, 2, 3),
                new BlockPos(2, 3, 3), new BlockPos(4, 3, 3)}) {
            scene.replace(pos, BlockRegister.PIPE_SEAL.get().defaultBlockState());
        }
        return scene;
    }

    private PonderStructureBuilder airlockWall() {
        var scene = new PonderStructureBuilder().basePlate(7)
                .fill(new BlockPos(1, 1, 3), new BlockPos(5, 4, 3), Blocks.IRON_BLOCK);
        scene.replace(new BlockPos(3, 1, 3), BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                .setValue(BlockDoor2.FACING, NORTH).setValue(BlockDoor2.HALF, DoubleBlockHalf.LOWER)
                .setValue(BlockDoor2.OPEN, false));
        scene.replace(new BlockPos(3, 2, 3), BlockRegister.AIRLOCK_DOOR.get().defaultBlockState()
                .setValue(BlockDoor2.FACING, NORTH).setValue(BlockDoor2.HALF, DoubleBlockHalf.UPPER)
                .setValue(BlockDoor2.OPEN, false));
        return scene;
    }

    // LaunchPad.scan starts one block down and behind the controller. Towers sit outside the floor.
    private PonderStructureBuilder pad(Block controller) {
        return new PonderStructureBuilder().basePlate(11)
                .block(new BlockPos(3, 2, 5), horizontal(controller, Direction.WEST))
                .fill(new BlockPos(4, 1, 3), new BlockPos(8, 1, 7), BlockRegister.LAUNCHPAD.get())
                .fill(new BlockPos(9, 1, 5), new BlockPos(9, 6, 5), BlockRegister.STRUCTURE_TOWER.get());
    }

    private PonderStructureBuilder launchArea(boolean rocket) {
        var scene = pad(BlockRegister.ROCKET_BUILDER.get());
        if (rocket) {
            scene.block(6, 2, 5, BlockRegister.ROCKET_MOTOR.get())
                    .block(6, 3, 5, BlockRegister.FUEL_TANK.get())
                    .block(6, 4, 5, BlockRegister.GUIDANCE_COMPUTER.get())
                    .block(6, 5, 5, BlockRegister.SEAT.get());
        }
        return scene;
    }

    private PonderStructureBuilder deployableFrame(boolean intake) {
        var tower = BlockRegister.STRUCTURE_TOWER.get();
        var scene = new PonderStructureBuilder().basePlate(11)
                .block(new BlockPos(5, 1, 2), horizontal(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get(), NORTH))
                .fill(new BlockPos(3, 1, 2), new BlockPos(4, 1, 2), tower)
                .fill(new BlockPos(6, 1, 2), new BlockPos(7, 1, 2), tower)
                .fill(new BlockPos(5, 2, 2), new BlockPos(5, 6, 2), tower)
                .fill(new BlockPos(5, 6, 3), new BlockPos(5, 6, 7), tower);
        if (intake) scene.block(5, 2, 5, BlockRegister.INTAKE.get())
                .block(5, 3, 5, BlockRegister.FLUID_TANK.get());
        return scene;
    }

    private PonderStructureBuilder rocketPad(Block facility, boolean withCargo) {
        var scene = new PonderStructureBuilder().basePlate(9)
                .block(2, 1, 4, facility)
                .block(5, 1, 4, BlockRegister.LAUNCHPAD.get())
                .block(5, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                .block(5, 3, 4, BlockRegister.FUEL_TANK.get())
                .block(5, 4, 4, BlockRegister.GUIDANCE_COMPUTER.get());
        if (!withCargo) scene.block(5, 5, 4, BlockRegister.SEAT.get());
        return scene;
    }

    private PonderStructureBuilder fuelingPad() {
        return rocketPad(BlockRegister.FUELING_STATION.get(), true)
                .block(3, 1, 5, BlockRegister.ROCKET_BUILDER.get())
                .block(3, 2, 5, BlockRegister.SOLAR_GENERATOR.get());
    }

    private PonderStructureBuilder linkerPad() {
        return new PonderStructureBuilder().basePlate(17)
                .block(2, 1, 4, BlockRegister.FUELING_STATION.get())
                .block(5, 1, 4, BlockRegister.LAUNCHPAD.get())
                .block(5, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                .block(5, 3, 4, BlockRegister.FUEL_TANK.get())
                .block(5, 4, 4, BlockRegister.GUIDANCE_COMPUTER.get())
                .block(5, 5, 4, BlockRegister.SEAT.get())
                .block(new BlockPos(3, 2, 13), horizontal(BlockRegister.ROCKET_BUILDER.get(), Direction.WEST))
                .fill(new BlockPos(4, 1, 11), new BlockPos(8, 1, 15), BlockRegister.LAUNCHPAD.get())
                .fill(new BlockPos(9, 1, 13), new BlockPos(9, 6, 13), BlockRegister.STRUCTURE_TOWER.get())
                .block(4, 1, 8, BlockRegister.LANDING_PAD.get())
                .block(14, 1, 4, BlockRegister.LAUNCHPAD.get())
                .block(14, 2, 4, BlockRegister.ROCKET_MOTOR.get())
                .block(14, 3, 4, BlockRegister.FUEL_TANK.get())
                .block(14, 4, 4, BlockRegister.GUIDANCE_COMPUTER.get());
    }

    private PonderStructureBuilder stationModules() {
        var scene = new PonderStructureBuilder().basePlate(9)
                .fill(new BlockPos(1, 1, 3), new BlockPos(2, 3, 5), Blocks.IRON_BLOCK)
                .fill(new BlockPos(7, 1, 3), new BlockPos(8, 3, 5), Blocks.IRON_BLOCK)
                .block(new BlockPos(3, 2, 4), directional(BlockRegister.DOCKING_PORT.get(), Direction.EAST))
                .block(new BlockPos(6, 2, 4), directional(BlockRegister.DOCKING_PORT.get(), Direction.WEST));
        return scene;
    }

    private static BlockState horizontal(Block block, Direction facing) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        } else if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, facing);
        }
        return state;
    }

    private static BlockState directional(Block block, Direction facing) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, facing);
        } else if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        return state;
    }

    private static BlockState wallLever(Direction facing) {
        return Blocks.LEVER.defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.WALL)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, facing)
                .setValue(BlockStateProperties.POWERED, false);
    }

    private JsonObject definition(Block controller) throws IOException {
        var id = BuiltInRegistries.BLOCK.getKey(controller);
        var resource = files.getResource(id, PackType.SERVER_DATA, ".json", "multiblock");
        try (var reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private PonderStructureBuilder multiblock(Block controller) throws IOException {
        var definition = definition(controller);
        var cells = definition.getAsJsonArray("cells");
        int minX = 0, maxX = 0;
        int minY = 0, maxY = 0;
        int minZ = 0, maxZ = 0;
        for (var element : cells) {
            var cell = element.getAsJsonObject();
            validateCell(controller, cell);
            var offset = cell.getAsJsonArray("offset");
            if (offset == null || offset.size() != 3) throw new IllegalArgumentException(controller + ": invalid offset " + cell);
            if (cell.has("any") && cell.get("any").getAsBoolean()) continue;
            int x = offset.get(0).getAsInt(), y = offset.get(1).getAsInt(), z = offset.get(2).getAsInt();
            minX = Math.min(minX, x); maxX = Math.max(maxX, x);
            minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
        }
        int width = maxX - minX + 1, depth = maxZ - minZ + 1;
        int side = Math.max(Math.max(width + 4, depth + 4), 5);
        var origin = new BlockPos((side - width) / 2 - minX, 1 - minY, (side - depth) / 2 + maxZ);
        var scene = new PonderStructureBuilder();
        placeCells(scene, controller, definition, origin, NORTH);
        scene.basePlate(side);
        return scene;
    }

    private static final Set<String> CELL_KEYS = Set.of(
            "offset", "role", "structure_type", "tag", "block", "air", "any", "to", "any_of");
    private static final Set<String> OPTION_KEYS = Set.of(
            "offset", "role", "structure_type", "tag", "block", "air", "any", "to", "min_tier");
    private static final Set<String> OPTION_CONDITIONS = Set.of("structure_type", "tag", "block", "air", "any");

    private void validateCell(Block controller, JsonObject cell) {
        if (!cell.has("offset") || !CELL_KEYS.containsAll(cell.keySet()))
            throw new IllegalArgumentException(controller + ": unsupported Ponder cell " + cell);
        if (cell.has("any_of")) {
            var alternatives = cell.getAsJsonArray("any_of");
            if (alternatives == null || alternatives.isEmpty())
                throw new IllegalArgumentException(controller + ": empty any_of " + cell);
            for (var element : alternatives) validateOption(controller, element.getAsJsonObject());
            return;
        }
        validateOption(controller, cell);
    }

    private void validateOption(Block controller, JsonObject option) {
        long conditions = OPTION_CONDITIONS.stream().filter(option::has).count();
        if (conditions != 1 || !OPTION_KEYS.containsAll(option.keySet()))
            throw new IllegalArgumentException(controller + ": unsupported Ponder cell " + option);
    }

    private void placeCells(PonderStructureBuilder scene, Block controller, JsonObject definition,
                            BlockPos origin, Direction facing) {
        scene.block(origin, horizontal(controller, facing));
        // As in Projection.populate, give flexible cells distinct roles before using filler.
        var assigned = new java.util.HashSet<String>();
        for (var element : definition.getAsJsonArray("cells")) {
            var cell = element.getAsJsonObject();
            if (!cell.has("any_of") && cell.has("role")) assigned.add(cell.get("role").getAsString());
        }
        for (var element : definition.getAsJsonArray("cells")) {
            var cell = element.getAsJsonObject();
            validateCell(controller, cell);
            var state = cellState(controller, cell, assigned);
            if (state == null) continue;
            var offset = cell.getAsJsonArray("offset");
            // Same right/up/forward convention as MultiblockDefinitions.Cell.worldPos.
            var pos = origin.relative(facing.getClockWise(), offset.get(0).getAsInt())
                    .above(offset.get(1).getAsInt()).relative(facing, offset.get(2).getAsInt());
            scene.block(pos, state);
        }
    }

    private BlockState cellState(Block controller, JsonObject cell, Set<String> assigned) {
        if (cell.has("any_of")) {
            for (var element : cell.getAsJsonArray("any_of")) {
                var option = element.getAsJsonObject();
                if (!option.has("role") || assigned.contains(option.get("role").getAsString())) continue;
                var state = optionState(controller, option);
                if (state == null) continue;
                assigned.add(option.get("role").getAsString());
                return state;
            }
            for (var element : cell.getAsJsonArray("any_of")) {
                var state = optionState(controller, element.getAsJsonObject());
                if (state != null) return state;
            }
            return null;
        }
        return optionState(controller, cell);
    }

    private BlockState optionState(Block controller, JsonObject option) {
        if (option.has("air") && option.get("air").getAsBoolean()) return null;
        if (option.has("any") && option.get("any").getAsBoolean()) return null;
        if (option.has("block")) {
            Block part = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(option.get("block").getAsString()))
                    .orElseThrow(() -> new IllegalArgumentException(controller + ": unknown block " + option));
            return part.defaultBlockState();
        }
        String kind = option.has("tag") ? "tag" : "structure_type";
        String value = option.get(kind).getAsString();
        Block part = commonDisplay().get(kind + "/" + value);
        if (part == null) throw new IllegalArgumentException(controller + ": missing display choice " + option);
        return part.defaultBlockState();
    }

    private final class Scenes {
        private final CachedOutput cache;
        private final Set<String> verified = new java.util.HashSet<>();

        Scenes(CachedOutput cache) { this.cache = cache; }

        void save(String name, PonderStructureBuilder scene, Block... subjects) throws IOException {
            var location = ResourceLocation.fromNamespaceAndPath(Constants.MODID, name);
            var path = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "ponder").file(location, "nbt");
            var buffer = new ByteArrayOutputStream();
            NbtIo.writeCompressed(scene.build(), buffer);
            byte[] bytes = buffer.toByteArray();
            var template = new StructureTemplate();
            template.load(BuiltInRegistries.BLOCK.asLookup(),
                    NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.unlimitedHeap()));
            var settings = new StructurePlaceSettings();
            boolean found = false;
            for (Block subject : subjects) {
                if (!template.filterBlocks(BlockPos.ZERO, settings, subject).isEmpty()) {
                    found = true;
                    break;
                }
            }
            if (!found) throw new IOException("Ponder scene is missing its subject: " + path);
            SceneCheck.verify(name, scene.snapshot());
            verified.add(name);
            cache.writeIfNeeded(path, bytes, Hashing.sha1().hashBytes(bytes));
        }
    }
}
