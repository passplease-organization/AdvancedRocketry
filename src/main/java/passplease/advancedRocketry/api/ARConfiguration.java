package passplease.advancedRocketry.api;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import passplease.advancedRocketry.block.FluidsRegister;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.util.Asteroid;

import java.io.InvalidClassException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Field;
import java.util.*;

/**
 * Stores config variables
 */

public class ARConfiguration {
	public static final String configFolder = "advRocketry";
	private final static byte MAGIC_CODE = (byte)197;
	private final static long MAGIC_CODE_PT2 = 2932031007403L; // Prime

	private final static String WORLDGEN = "World and Ore Generation";
	private final static String ROCKET = "Rockets";
	private final static String STATION = "Station Configuration";
	private final static String PLANET = "Planet";
	private final static String OXYGEN = "Oxygen System";
	private final static String ENERGY = "Energy Production";
	private final static String MISSION = "Resource Collection Missions";
	private final static String PERFORMANCE = "Performance";
	private final static String CLIENT = "Client";
	public static Logger logger = LogManager.getLogger(Constants.MODID);

	private static List<String> spawnableGasses = List.of();
	private static String[] sealableBlockWhiteList, sealableBlockBlackList, breakableTorches,  blackListRocketBlocksStr, harvestableGasses, entityList, geodeOres, blackHoleGeneratorTiming, orbitalLaserOres;


	private static ARConfiguration currentConfig = new ARConfiguration();
	private static ARConfiguration diskConfig;
	private static boolean usingServerConfig = false;

	private static ModConfigSpec configSpec;
	private static final List<java.util.function.Consumer<ARConfiguration>> configBindings = new ArrayList<>();
	private static ModConfigSpec.ConfigValue<List<? extends String>> torchBlockConfig;
	private static ModConfigSpec.ConfigValue<List<? extends String>> sealableBlockConfig;
	private static ModConfigSpec.BooleanValue resetPlanetsConfig;
	public int suitPanelX = 8;
	public int suitPanelY = 8;
	public int suitPanelModeX = -1;
	public int suitPanelModeY = -1;
	public int oxygenBarX = -8;
	public int oxygenBarY = 57;
	public int oxygenBarModeX = 0;
	public int oxygenBarModeY = 1;
	public int hydrogenBarX = -8;
	public int hydrogenBarY = 74;
	public int hydrogenBarModeX = 0;
	public int hydrogenBarModeY = 1;
	public int atmBarX = 8;
	public int atmBarY = 27;
	public int atmBarModeX = -1;
	public int atmBarModeY = 1;
	public String[] biomeBlackList;
	public String[] biomeHighPressure;
	public String[] biomeSingle;
	public boolean resetOnlyOnce = true;
	public boolean resetPlanetsFromXML;
	private boolean generateOres = true;

	/** 注册公共配置项。读取配置值要等 Loading 事件，不能在构造阶段执行。 */
	public static void register(ModContainer modContainer) {
		if (configSpec != null) throw new IllegalStateException("AR configuration already registered");
		buildSpec();
		// COMMON 不由 NeoForge 自动同步，服务端规则通过 PacketConfigSync 下发。
		modContainer.getEventBus().addListener(ARConfiguration::onConfigLoading);
		modContainer.getEventBus().addListener(ARConfiguration::onConfigReloading);
		modContainer.registerConfig(ModConfig.Type.COMMON, configSpec, configFolder + "/advancedRocketry.toml");
	}

	private static void buildSpec() {
		ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

		builder.push("general");
		ModConfigSpec.BooleanValue valueMakeMaterialsForOtherMods = builder.comment("If true the machines from AdvancedRocketry will produce things like plates/rods for other mods even if Advanced Rocketry itself does not use the material (This can increase load time)").worldRestart().define("makeMaterialsForOtherMods", true);
		configBindings.add(arConfig -> arConfig.allowMakingItemsForOtherMods = valueMakeMaterialsForOtherMods.get());
		ModConfigSpec.BooleanValue valueSawMillCutVanillaWood = builder.comment("Should the cutting machine be able to cut vanilla wood into planks").worldRestart().define("sawMillCutVanillaWood", true);
		configBindings.add(arConfig -> arConfig.allowSawmillVanillaWood = valueSawMillCutVanillaWood.get());
		ModConfigSpec.BooleanValue valueLowGravityBoots = builder.comment("If true the boots only protect the player on planets with low gravity").worldRestart().define("lowGravityBoots", false);
		configBindings.add(arConfig -> arConfig.lowGravityBoots = valueLowGravityBoots.get());
		ModConfigSpec.DoubleValue valueJetPackForce = builder.comment("Amount of force the jetpack provides with respect to gravity, 1 is the same acceleration as caused by Earth's gravity, 2 is 2x the acceleration caused by Earth's gravity, etc.  To make jetpack only work on low gravity planets, simply set it to a value less than 1").worldRestart().defineInRange("jetPackForce", 1.3, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.jetPackThrust = valueJetPackForce.get().floatValue());
		ModConfigSpec.DoubleValue valueBuildSpeedMultiplier = builder.comment("Multiplier for the build speed of the Rocket Builder (0.5 is twice as fast 2 is half as fast").worldRestart().defineInRange("buildSpeedMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.buildSpeedMultiplier = valueBuildSpeedMultiplier.get().floatValue());
		ModConfigSpec.DoubleValue valueBlockTankCapacity = builder.comment("Multiplier for the pressurized tank's (block) capacity").worldRestart().defineInRange("blockTankCapacity", 1.0, 0, Float.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.blockTankCapacity = valueBlockTankCapacity.get().floatValue());
		ModConfigSpec.ConfigValue<List<? extends String>> valueLavaCentrifugeOutputs = builder.comment("Outputs and chances of objects from Enriched Lava in the Centrifuge.  Format: <oredictionaryEntry>:<weight>.  Larger weights are more frequent").worldRestart().defineListAllowEmpty("lavaCentrifugeOutputs", Arrays.asList("nuggetCopper:100", "nuggetIron:100", "nuggetTin:100", "nuggetLead:100", "nuggetSilver:100", "nuggetGold:75" ,"nuggetDiamond:10", "nuggetUranium:10", "nuggetIridium:1"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> arConfig.lavaCentrifugeOutputs = valueLavaCentrifugeOutputs.get().toArray(String[]::new));
		ModConfigSpec.DoubleValue valueCrystalliserMaximumGravity = builder.comment("Maximum gravity the crystalliser will function at. Use 0.0 to disable!").worldRestart().defineInRange("crystalliserMaximumGravity", 0.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.crystalliserMaximumGravity = valueCrystalliserMaximumGravity.get().floatValue());
		ModConfigSpec.BooleanValue valueEnableLaserDrill = builder.comment("Enables the laser drill machine").worldRestart().define("EnableLaserDrill", true);
		configBindings.add(arConfig -> arConfig.enableLaserDrill = valueEnableLaserDrill.get());
		ModConfigSpec.DoubleValue valueLaserDrillPowerMultiplier = builder.comment("Power multiplier for the laser drill machine").worldRestart().defineInRange("LaserDrillPowerMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.spaceLaserPowerMult = valueLaserDrillPowerMultiplier.get().floatValue());
		ModConfigSpec.BooleanValue valueLaserDrillPlanet = builder.comment("If true the orbital laser will actually mine blocks on the planet below").worldRestart().define("laserDrillPlanet", false);
		configBindings.add(arConfig -> arConfig.laserDrillPlanet = valueLaserDrillPlanet.get());
		ModConfigSpec.ConfigValue<List<? extends String>> valueSpaceLaserDimIdBlackList = builder.comment("Laser drill dimension blacklist. Use full namespace:path dimension IDs.").worldRestart().defineListAllowEmpty("spaceLaserDimIdBlackList", List.of(), () -> "minecraft:overworld",
                value -> value instanceof String id && id.indexOf(':') > 0 && !id.endsWith(":")
                        && ResourceLocation.tryParse(id) != null);
		configBindings.add(arConfig -> {
            arConfig.laserBlackListDims.clear();
            for (String id : valueSpaceLaserDimIdBlackList.get())
                arConfig.laserBlackListDims.add(ResourceLocation.parse(id));
        });
		ModConfigSpec.BooleanValue valueEnableTerraforming = builder.comment("Enables terraforming items and blocks").worldRestart().define("EnableTerraforming", true);
		configBindings.add(arConfig -> arConfig.enableTerraforming = valueEnableTerraforming.get());
		ModConfigSpec.IntValue valueBiomeUpdateSpeed = builder.comment("How many blocks have the biome changed per tick.  Large numbers can slow the server down").worldRestart().defineInRange("biomeUpdateSpeed", 1, 1, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.terraformingBlockSpeed = valueBiomeUpdateSpeed.get());
		ModConfigSpec.DoubleValue valueTerraformMult = builder.comment("Multplier for atmosphere change speed").worldRestart().defineInRange("terraformMult", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.terraformSpeed = valueTerraformMult.get());
		ModConfigSpec.IntValue valueTerraformBlockPerTick = builder.comment("Max number of blocks allowed to be changed per tick").worldRestart().defineInRange("terraformBlockPerTick", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.terraformPlanetSpeed = valueTerraformBlockPerTick.get());
		ModConfigSpec.BooleanValue valueTerraformerRequiresFluids = builder.comment("Whether the Terraformer should consume fluids at all, independent of rate").worldRestart().define("TerraformerRequiresFluids", true);
		configBindings.add(arConfig -> arConfig.terraformRequiresFluid = valueTerraformerRequiresFluids.get());
		ModConfigSpec.IntValue valueTerraformerFluidConsumeRate = builder.comment("how many millibuckets/t are required to keep the terraformer running").worldRestart().defineInRange("TerraformerFluidConsumeRate", 40, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.terraformliquidRate = valueTerraformerFluidConsumeRate.get());
		ModConfigSpec.BooleanValue valueAllowTerraformingNonARWorlds = builder.comment("If true dimensions not added by AR can be terraformed, including the overworld").worldRestart().define("allowTerraformingNonARWorlds", false);
		configBindings.add(arConfig -> arConfig.allowTerraformNonAR = valueAllowTerraformingNonARWorlds.get());
		ModConfigSpec.BooleanValue valueEnableGravityMachine = builder.comment("If false the gravity controller cannot be built or used").worldRestart().define("enableGravityMachine", true);
		configBindings.add(arConfig -> arConfig.enableGravityController = valueEnableGravityMachine.get());
		builder.pop();

		builder.push(OXYGEN);
		ModConfigSpec.BooleanValue valueEnableAtmosphericEffects = builder.comment("If true, allows players being hurt due to lack of oxygen and allows effects from non-standard atmosphere types").worldRestart().define("EnableAtmosphericEffects", true);
		configBindings.add(arConfig -> arConfig.enableOxygen = valueEnableAtmosphericEffects.get());
		ModConfigSpec.IntValue valueVacuumDamage = builder.comment("Amount of damage taken every second in a vacuum").worldRestart().defineInRange("vacuumDamage", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> AtmosphereType.vacuumDamage = valueVacuumDamage.get());
		ModConfigSpec.BooleanValue valueOverrideGCAir = builder.comment("If true Galacticcraft's air will be disabled entirely requiring use of Advanced Rocketry's Oxygen system on GC planets").worldRestart().define("OverrideGCAir", true);
		configBindings.add(arConfig -> arConfig.overrideGCAir = valueOverrideGCAir.get());
		ModConfigSpec.DoubleValue valueOxygenVentConsumptionMultiplier = builder.comment("Multiplier on how much O2 an oxygen vent consumes per tick").worldRestart().defineInRange("oxygenVentConsumptionMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenVentConsumptionMult = valueOxygenVentConsumptionMultiplier.get());
		ModConfigSpec.DoubleValue valueOxygenVentPowerMultiplier = builder.comment("Power consumption multiplier for the oxygen vent").worldRestart().defineInRange("OxygenVentPowerMultiplier", 1.0, 0, Float.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenVentPowerMultiplier = valueOxygenVentPowerMultiplier.get());
		ModConfigSpec.IntValue valueSpaceSuitO2Buffer = builder.comment("Maximum time in minutes that the spacesuit's internal buffer can store O2 for").worldRestart().defineInRange("spaceSuitO2Buffer", 30, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.spaceSuitOxygenTime = valueSpaceSuitO2Buffer.get());
		ModConfigSpec.DoubleValue valueSuitTankCapacity = builder.comment("Global multiplier for suit extra tank capacity").worldRestart().defineInRange("suitTankCapacity", 1.0, 0, Float.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.suitTankCapacity = valueSuitTankCapacity.get().floatValue());
		ModConfigSpec.BooleanValue valueScrubberRequiresCartrige = builder.comment("If true the Oxygen scrubbers require a consumable carbon collection cartridge").worldRestart().define("scrubberRequiresCartrige", true);
		configBindings.add(arConfig -> arConfig.scrubberRequiresCartrige = valueScrubberRequiresCartrige.get());
		ModConfigSpec.BooleanValue valueDropExtinguishedTorches = builder.comment("If true, breaking an extinguished torch will drop an extinguished torch instead of a vanilla torch").worldRestart().define("dropExtinguishedTorches", false);
		configBindings.add(arConfig -> arConfig.dropExTorches = valueDropExtinguishedTorches.get());
		ModConfigSpec.ConfigValue<List<? extends String>> valueSealableBlockWhiteList = builder.comment("Blocks that are not automatically detected as sealable but should seal.  Format \"Mod:Blockname\"  for example \"minecraft:chest\"").worldRestart().defineListAllowEmpty("sealableBlockWhiteList", Arrays.asList(), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> sealableBlockWhiteList = valueSealableBlockWhiteList.get().toArray(String[]::new));
		sealableBlockConfig = valueSealableBlockWhiteList;
		ModConfigSpec.ConfigValue<List<? extends String>> valueSealableBlockBlackList = builder.comment("Blocks that are automatically detected as sealable but should not seal.  Format \"Mod:Blockname\"  for example \"minecraft:chest\"").worldRestart().defineListAllowEmpty("sealableBlockBlackList", Arrays.asList(), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> sealableBlockBlackList = valueSealableBlockBlackList.get().toArray(String[]::new));
		ModConfigSpec.ConfigValue<List<? extends String>> valueTorchBlocks = builder.comment("Mod:Blockname  for example \"minecraft:chest\"").worldRestart().defineListAllowEmpty("torchBlocks", Arrays.asList(), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> breakableTorches = valueTorchBlocks.get().toArray(String[]::new));
		torchBlockConfig = valueTorchBlocks;
		ModConfigSpec.ConfigValue<List<? extends String>> valueEntityAtmBypass = builder.comment("list entities which should not be affected by atmosphere properties").worldRestart().defineListAllowEmpty("entityAtmBypass", Arrays.asList(), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> entityList = valueEntityAtmBypass.get().toArray(String[]::new));
		builder.pop();

		builder.push(STATION);
		ModConfigSpec.IntValue valueSpaceStationBuildRadius = builder.comment("Station side length in blocks, a multiple of 16 from 16 to 8388608. Locked when the world is initialized. Legacy worlds without layout markers will have the station dimension reset on first load.").worldRestart().defineInRange("SpaceStationBuildRadius", 1024, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.stationSize = valueSpaceStationBuildRadius.get());
		ModConfigSpec.BooleanValue valueAllowZeroGSpacestations = builder.comment("If true players will be able to completely disable gravity on spacestation.  It's possible to get stuck and require a teleport, you have been warned!").worldRestart().define("allowZeroGSpacestations", false);
		configBindings.add(arConfig -> arConfig.allowZeroGSpacestations = valueAllowZeroGSpacestations.get());
		ModConfigSpec.IntValue valuePointsPerDilithium = builder.comment("How many units of fuel should each Dilithium Crystal give to warp ships").worldRestart().defineInRange("pointsPerDilithium", 500, 1, 1000);
		configBindings.add(arConfig -> arConfig.fuelPointsPerDilithium = valuePointsPerDilithium.get());
		ModConfigSpec.DoubleValue valueWarpTravelTime = builder.comment("Multiplier for warp travel time").worldRestart().defineInRange("warpTravelTime", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.travelTimeMultiplier = valueWarpTravelTime.get().floatValue());
		builder.pop();

		builder.push(MISSION);
		ModConfigSpec.DoubleValue valueMiningMissionTmeMultiplier = builder.comment("Multiplier changing how long a mining mission takes").worldRestart().defineInRange("miningMissionTmeMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.asteroidMiningTimeMult = valueMiningMissionTmeMultiplier.get());
		ModConfigSpec.DoubleValue valueGasMissionMultiplier = builder.comment("Multiplier for the amount of time gas collection missions take").worldRestart().defineInRange("gasMissionMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.gasCollectionMult = valueGasMissionMultiplier.get());
		ModConfigSpec.ConfigValue<List<? extends String>> valueHarvestableGasses = builder.comment("list of fluid names that can be harvested as Gas from any gas giant").worldRestart().defineListAllowEmpty("harvestableGasses", Arrays.asList(), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> harvestableGasses = valueHarvestableGasses.get().toArray(String[]::new));
		ModConfigSpec.ConfigValue<List<? extends String>> valueSpawnableGasses = builder.comment("list of fluid names that can be spawned as a gas giant. Format is fluid;minGravity;maxGravity;chance").worldRestart().defineListAllowEmpty("spawnableGasses", Arrays.asList("hydrogen;125;1600;1.0", "helium;125;1600;0.9", "helium3;175;1600;0.2", "oxygen;0;124;1.0", "nitrogen;0;124;1.0", "ammonia;0;124;0.75", "methane;0;124;0.25"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> spawnableGasses = List.copyOf(valueSpawnableGasses.get()));
		builder.pop();

		builder.push(ENERGY);
		ModConfigSpec.IntValue valueSolarGeneratorMultiplier = builder.comment("Amount of power per tick the solar generator should produce").worldRestart().defineInRange("solarGeneratorMultiplier", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.solarGeneratorMult = valueSolarGeneratorMultiplier.get());
		ModConfigSpec.DoubleValue valueMicrowaveRecieverMultiplier = builder.comment("Multiplier for the amount of energy produced by the microwave reciever").worldRestart().defineInRange("MicrowaveRecieverMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.microwaveRecieverMulitplier = valueMicrowaveRecieverMultiplier.get().floatValue());
		ModConfigSpec.IntValue valueDefaultBurnTime = builder.comment("List of blocks and the amount of ticks they can power the black hole generator format: 'modname:item;number_of_ticks'").worldRestart().defineInRange("defaultBurnTime", 500, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.defaultItemTimeBlackHole = valueDefaultBurnTime.get());
		ModConfigSpec.IntValue valueBlackHoleGeneratorMultiplier = builder.comment("Multiplier for the amount of power per tick the black hole generator should produce").worldRestart().defineInRange("blackHoleGeneratorMultiplier", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.blackHolePowerMultiplier = valueBlackHoleGeneratorMultiplier.get().floatValue());
		ModConfigSpec.ConfigValue<List<? extends String>> valueBlackHoleTimings = builder.comment("List of blocks and the amount of ticks they can power the black hole generator format: 'modname:item;number_of_ticks'").worldRestart().defineListAllowEmpty("blackHoleTimings", Arrays.asList("minecraft:stone;1", "minecraft:dirt;1", "minecraft:netherrack;1", "minecraft:cobblestone;1"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> blackHoleGeneratorTiming = valueBlackHoleTimings.get().toArray(String[]::new));
		builder.pop();

		builder.push(PLANET);

		// 世界生成配置保留旧选项名；原版生物群系 ID 使用 1.21.1 对应项。
		ModConfigSpec.ConfigValue<List<? extends String>> valueBlacklistedBiomes = builder.comment("Biomes excluded from normal planet generation.").worldRestart().defineListAllowEmpty("BlacklistedBiomes", Arrays.asList("minecraft:river", "minecraft:the_end", "minecraft:nether_wastes", "minecraft:the_void", "advancedrocketry:alien_forest"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> arConfig.biomeBlackList = valueBlacklistedBiomes.get().toArray(String[]::new));
		ModConfigSpec.ConfigValue<List<? extends String>> valueHighPressureBiomes = builder.comment("Biomes restricted to planets with pressure over 125; overrides the blacklist.").worldRestart().defineListAllowEmpty("HighPressureBiomes", Arrays.asList("advancedrocketry:deepswamp", "advancedrocketry:stormland"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> arConfig.biomeHighPressure = valueHighPressureBiomes.get().toArray(String[]::new));
		ModConfigSpec.ConfigValue<List<? extends String>> valueSingleBiomes = builder.comment("Biomes eligible for single-biome planets. Removed vanilla biome IDs use their modern equivalents.").worldRestart().defineListAllowEmpty("SingleBiomes", Arrays.asList("advancedrocketry:volcanicbarren", "advancedrocketry:deepswamp", "advancedrocketry:crystalchasms", "advancedrocketry:alien_forest", "minecraft:desert", "minecraft:mushroom_fields", "minecraft:windswept_hills", "minecraft:snowy_plains"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> arConfig.biomeSingle = valueSingleBiomes.get().toArray(String[]::new));
		ModConfigSpec.BooleanValue valuePlanetsMustBeDiscovered = builder.comment("If true planets must be discovered in the warp controller before being visible").worldRestart().define("planetsMustBeDiscovered", false);
		configBindings.add(arConfig -> arConfig.planetsMustBeDiscovered = valuePlanetsMustBeDiscovered.get());
		ModConfigSpec.IntValue valuePlanetDiscoveryChance = builder.comment("Chance of planet discovery in the warp ship monitor is not all planets are initially discoved, chance is 1/n").worldRestart().defineInRange("planetDiscoveryChance", 5, 1, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.planetDiscoveryChance = valuePlanetDiscoveryChance.get());
		ModConfigSpec.BooleanValue valueResetOnlyOnce = builder.comment("setting this to false will will prevent resetPlanetsFromXML from being set to false upon world reload.  Recommended for those who want to force ALL saves to ALWAYS use the planetDefs XML in the /config folder.  Essentially that 'Are you sure you're sure' option.  If resetPlanetsFromXML is false, this option does nothing.").worldRestart().define("ResetOnlyOnce", true);
		configBindings.add(arConfig -> arConfig.resetOnlyOnce = valueResetOnlyOnce.get());
		ModConfigSpec.BooleanValue valueResetPlanetsFromXML = builder.comment("Whether the planets should be reset from the config XML on this restart").worldRestart().define("resetPlanetsFromXML", false);
		configBindings.add(arConfig -> arConfig.resetPlanetsFromXML = valueResetPlanetsFromXML.get());
		resetPlanetsConfig = valueResetPlanetsFromXML;
		ModConfigSpec.BooleanValue valueAllowPlanetRespawn = builder.comment("If true players will respawn near beds on planets IF the spawn location is in a breathable atmosphere").worldRestart().define("allowPlanetRespawn", false);
		configBindings.add(arConfig -> arConfig.canPlayerRespawnInSpace = valueAllowPlanetRespawn.get());
		ModConfigSpec.BooleanValue valueForcePlanetRespawn = builder.comment("If true players will respawn near beds on planets REGARDLESS of the spawn location being in a non-breathable atmosphere. Requires 'allowPlanetRespawn' being true.").worldRestart().define("forcePlanetRespawn", false);
		configBindings.add(arConfig -> arConfig.forcePlayerRespawnInSpace = valueForcePlanetRespawn.get());
		ModConfigSpec.BooleanValue valueBlackListVanillaBiomes = builder.comment("Prevents any vanilla biomes from spawning on planets").worldRestart().define("blackListVanillaBiomes", false);
		configBindings.add(arConfig -> arConfig.blackListAllVanillaBiomes = valueBlackListVanillaBiomes.get());
		ModConfigSpec.IntValue valueMaxBiomesPerPlanet = builder.comment("Maximum unique biomes per planet, -1 to disable").worldRestart().defineInRange("maxBiomesPerPlanet", 5, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.maxBiomesPerPlanet = valueMaxBiomesPerPlanet.get());
		builder.pop();

		builder.push(CLIENT);
		// HUD 布局仅在客户端应用，不参与服务端配置同步。
		ModConfigSpec.IntValue valuesuitPanelX = builder.worldRestart().defineInRange("suitPanelX", 8, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.suitPanelX = valuesuitPanelX.get());
		ModConfigSpec.IntValue valuesuitPanelY = builder.worldRestart().defineInRange("suitPanelY", 8, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.suitPanelY = valuesuitPanelY.get());
		ModConfigSpec.IntValue valuesuitPanelModeX = builder.worldRestart().defineInRange("suitPanelModeX", -1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.suitPanelModeX = valuesuitPanelModeX.get());
		ModConfigSpec.IntValue valuesuitPanelModeY = builder.worldRestart().defineInRange("suitPanelModeY", -1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.suitPanelModeY = valuesuitPanelModeY.get());
		ModConfigSpec.IntValue valueoxygenBarX = builder.worldRestart().defineInRange("oxygenBarX", -8, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenBarX = valueoxygenBarX.get());
		ModConfigSpec.IntValue valueoxygenBarY = builder.worldRestart().defineInRange("oxygenBarY", 57, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenBarY = valueoxygenBarY.get());
		ModConfigSpec.IntValue valueoxygenBarModeX = builder.worldRestart().defineInRange("oxygenBarModeX", 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenBarModeX = valueoxygenBarModeX.get());
		ModConfigSpec.IntValue valueoxygenBarModeY = builder.worldRestart().defineInRange("oxygenBarModeY", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenBarModeY = valueoxygenBarModeY.get());
		ModConfigSpec.IntValue valuehydrogenBarX = builder.worldRestart().defineInRange("hydrogenBarX", -8, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.hydrogenBarX = valuehydrogenBarX.get());
		ModConfigSpec.IntValue valuehydrogenBarY = builder.worldRestart().defineInRange("hydrogenBarY", 74, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.hydrogenBarY = valuehydrogenBarY.get());
		ModConfigSpec.IntValue valuehydrogenBarModeX = builder.worldRestart().defineInRange("hydrogenBarModeX", 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.hydrogenBarModeX = valuehydrogenBarModeX.get());
		ModConfigSpec.IntValue valuehydrogenBarModeY = builder.worldRestart().defineInRange("hydrogenBarModeY", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.hydrogenBarModeY = valuehydrogenBarModeY.get());
		ModConfigSpec.IntValue valueatmBarX = builder.worldRestart().defineInRange("atmBarX", 8, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.atmBarX = valueatmBarX.get());
		ModConfigSpec.IntValue valueatmBarY = builder.worldRestart().defineInRange("atmBarY", 27, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.atmBarY = valueatmBarY.get());
		ModConfigSpec.IntValue valueatmBarModeX = builder.worldRestart().defineInRange("atmBarModeX", -1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.atmBarModeX = valueatmBarModeX.get());
		ModConfigSpec.IntValue valueatmBarModeY = builder.worldRestart().defineInRange("atmBarModeY", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.atmBarModeY = valueatmBarModeY.get());

		ModConfigSpec.BooleanValue valueStationSkyOverride = builder.comment("If true, AR will use a custom skybox on space stations").worldRestart().define("StationSkyOverride", true);
		configBindings.add(arConfig -> arConfig.stationSkyOverride = valueStationSkyOverride.get());
		ModConfigSpec.BooleanValue valuePlanetSkyOverride = builder.comment("If true, AR will use a custom skybox on planets").worldRestart().define("PlanetSkyOverride", true);
		configBindings.add(arConfig -> arConfig.planetSkyOverride = valuePlanetSkyOverride.get());
		ModConfigSpec.BooleanValue valueOverworldSkyOverride = builder.worldRestart().define("overworldSkyOverride", true);
		configBindings.add(arConfig -> arConfig.skyOverride = valueOverworldSkyOverride.get());
		ModConfigSpec.BooleanValue valueAdvancedVFX = builder.comment("Advanced visual effects").worldRestart().define("advancedVFX", true);
		configBindings.add(arConfig -> arConfig.advancedVFX = valueAdvancedVFX.get());
		ModConfigSpec.BooleanValue valueEnableAtmosphericNausea = builder.comment("If true, allows players to experience nausea on non-standard atmosphere types").worldRestart().define("EnableAtmosphericNausea", true);
		configBindings.add(arConfig -> arConfig.enableNausea = valueEnableAtmosphericNausea.get());
		ModConfigSpec.BooleanValue valueElectricPlantsSpawnLightning = builder.comment("Should Electric Mushrooms be able to spawn lightning").worldRestart().define("electricPlantsSpawnLightning", true);
		configBindings.add(arConfig -> arConfig.electricPlantsSpawnLightning = valueElectricPlantsSpawnLightning.get());
		builder.pop();

		builder.push(PERFORMANCE);
		ModConfigSpec.IntValue valueAtmosphereCalculationMethod = builder.comment("BitMask: 0: no threading, radius based; 1: threading, radius based (EXP); 2: no threading volume based; 3: threading volume based (EXP)").worldRestart().defineInRange("atmosphereCalculationMethod", 3, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.atmosphereHandleBitMask = valueAtmosphereCalculationMethod.get());
		ModConfigSpec.IntValue valueOxygenVentSize = builder.comment("Radius of the O2 vent.  if atmosphereCalculationMethod is 2 or 3 then max volume is calculated from this radius.  WARNING: larger numbers can lead to lag").worldRestart().defineInRange("oxygenVentSize", 32, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.oxygenVentSize = valueOxygenVentSize.get());
		builder.pop();

		builder.push(ROCKET);
		ModConfigSpec.BooleanValue valueRocketsRequireFuel = builder.comment("Set to false if rockets should not require fuel to fly").worldRestart().define("rocketsRequireFuel", true);
		configBindings.add(arConfig -> arConfig.rocketRequireFuel = valueRocketsRequireFuel.get());
		ModConfigSpec.BooleanValue valueCanBeFueledByHand = builder.comment("Set to false if rockets should not be able to be fueled by and and will require a fueling station").worldRestart().define("canBeFueledByHand", true);
		configBindings.add(arConfig -> arConfig.canBeFueledByHand = valueCanBeFueledByHand.get());
		ModConfigSpec.DoubleValue valueThrustMultiplier = builder.comment("Multiplier for per-engine thrust").worldRestart().defineInRange("thrustMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.rocketThrustMultiplier = valueThrustMultiplier.get());
		ModConfigSpec.DoubleValue valueFuelCapacityMultiplier = builder.comment("Multiplier for per-tank capacity").worldRestart().defineInRange("fuelCapacityMultiplier", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.fuelCapacityMultiplier = valueFuelCapacityMultiplier.get());
		ModConfigSpec.DoubleValue valueNuclearCoreThrustRatio = builder.comment("The multiplier for the thrust of the nuclear core block. With default configuration, this value provides a (max) thrust of 1000 per core.").worldRestart().defineInRange("nuclearCoreThrustRatio", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.nuclearCoreThrustRatio = valueNuclearCoreThrustRatio.get());
		ModConfigSpec.BooleanValue valueAutoRetroRockets = builder.comment("Setting to false will disable the retrorockets that fire automatically on reentry on both player and automated rockets").worldRestart().define("autoRetroRockets", true);
		configBindings.add(arConfig -> arConfig.automaticRetroRockets = valueAutoRetroRockets.get());
		ModConfigSpec.IntValue valueOrbitHeight = builder.comment("How high the rocket has to go before it reaches orbit. This is used by itself when launching from a planet to LEO, which can be either a satellite, a space station, or another point on this planet's surface. It's used in conjunction with the TBI burn when launching to the moon or asteroids. Warp flights will need orbit height + 10x TBI to launch from planets").worldRestart().defineInRange("orbitHeight", 1000, 255, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.orbit = valueOrbitHeight.get());
		ModConfigSpec.IntValue valueStationClearance = builder.comment("How high the rocket has to go before it clears a space station and can enter its own orbit - WARNING: This property is not synced with orbitHeight and so will be displayed incorrectly on monitors if not equal to it. Burn length here is used by itself when launching from a station to either another station or the same station, or to the planet it is orbiting. it is used in conjunction with the TBI burn when launching to a moon or asteroid").worldRestart().defineInRange("stationClearance", 1000, 255, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.stationClearanceHeight = valueStationClearance.get());
		ModConfigSpec.IntValue valueTransBodyInjection = builder.comment("How long the burn for trans-body injection is - this is performed soley after entering orbit and is in blocks - WARNING: This property is not taken into account by any machines when determining whether the rocket is fit to fly or not - Rockets that can reach LEO and so are flightworthy may not make TBI and will fall back to the parent planet. When enabled, the burn sequence is [Burn to LEO], [TBI Burn] when launching from a planet to moons or asteroids; and the sequence is [Station clearance burn], [TBI Burn] when launching from a station to a moon or asteroid. This distance varies by object distance").worldRestart().defineInRange("transBodyInjection", 0, 0, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.transBodyInjection = valueTransBodyInjection.get());
		ModConfigSpec.DoubleValue valueAsteroidTBIBurnMult = builder.comment("The multiplier that asteroids should be considered as for TBI distance").worldRestart().defineInRange("asteroidTBIBurnMult", 1.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.asteroidTBIBurnMult = valueAsteroidTBIBurnMult.get());
		ModConfigSpec.DoubleValue valueWarpTBIBurnMult = builder.comment("The multiplier that warp rocket flights should be considered as for TBI distance").worldRestart().defineInRange("warpTBIBurnMult", 10.0, -Double.MAX_VALUE, Double.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.warpTBIBurnMult = valueWarpTBIBurnMult.get());
		ModConfigSpec.BooleanValue valueExperimentalSpaceFlight = builder.comment("Reserved compatibility setting. Experimental free flight is disabled in this version.").worldRestart().define("experimentalSpaceFlight", false);
		configBindings.add(arConfig -> arConfig.experimentalSpaceFlight = valueExperimentalSpaceFlight.get());
		ModConfigSpec.BooleanValue valueGravityAffectsFuels = builder.comment("If true planets with higher gravity require more fuel and lower gravity would require less").worldRestart().define("gravityAffectsFuels", true);
		configBindings.add(arConfig -> arConfig.gravityAffectsFuel = valueGravityAffectsFuels.get());
		ModConfigSpec.BooleanValue valueLaunchBlockDestruction = builder.comment("If true rocket launches will kill plants, glass soil, turn rock into lava, and more").worldRestart().define("launchBlockDestruction", false);
		configBindings.add(arConfig -> arConfig.launchingDestroysBlocks = valueLaunchBlockDestruction.get());
		ModConfigSpec.ConfigValue<List<? extends String>> valueRocketBlockBlackList = builder.comment("Mod:Blockname  for example \"minecraft:chest\"").worldRestart().defineListAllowEmpty("rocketBlockBlackList", Arrays.asList("minecraft:nether_portal","minecraft:bedrock", "minecraft:snow", "minecraft:water", "minecraft:lava", "minecraft:fire", "advancedrocketry:rocketfire"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> blackListRocketBlocksStr = valueRocketBlockBlackList.get().toArray(String[]::new));
		builder.pop();

		builder.push(WORLDGEN);
		ModConfigSpec.BooleanValue valueEnableOreGen = builder.worldRestart().define("EnableOreGen", true);
		configBindings.add(arConfig -> arConfig.generateOres = valueEnableOreGen.get());
		ModConfigSpec.BooleanValue valueGenerateCopper = builder.worldRestart().define("GenerateCopper", true);
		configBindings.add(arConfig -> arConfig.generateCopper = valueGenerateCopper.get());
		ModConfigSpec.IntValue valueCopperPerClump = builder.worldRestart().defineInRange("CopperPerClump", 6, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.copperClumpSize = valueCopperPerClump.get());
		ModConfigSpec.IntValue valueCopperPerChunk = builder.worldRestart().defineInRange("CopperPerChunk", 10, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.copperPerChunk = valueCopperPerChunk.get());
		ModConfigSpec.BooleanValue valueGenerateTin = builder.worldRestart().define("GenerateTin", true);
		configBindings.add(arConfig -> arConfig.generateTin = valueGenerateTin.get());
		ModConfigSpec.IntValue valueTinPerClump = builder.worldRestart().defineInRange("TinPerClump", 6, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.tinClumpSize = valueTinPerClump.get());
		ModConfigSpec.IntValue valueTinPerChunk = builder.worldRestart().defineInRange("TinPerChunk", 10, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.tinPerChunk = valueTinPerChunk.get());
		ModConfigSpec.BooleanValue valueGenerateDilithium = builder.worldRestart().define("generateDilithium", true);
		configBindings.add(arConfig -> arConfig.generateDilithium = valueGenerateDilithium.get());
		ModConfigSpec.IntValue valueDilithiumPerClump = builder.worldRestart().defineInRange("DilithiumPerClump", 16, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.dilithiumClumpSize = valueDilithiumPerClump.get());
		ModConfigSpec.IntValue valueDilithiumPerChunk = builder.worldRestart().defineInRange("DilithiumPerChunk", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.dilithiumPerChunk = valueDilithiumPerChunk.get());
		ModConfigSpec.IntValue valueDilithiumPerChunkLuna = builder.worldRestart().defineInRange("DilithiumPerChunkLuna", 10, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.dilithiumPerChunkMoon = valueDilithiumPerChunkLuna.get());
		ModConfigSpec.BooleanValue valueGenerateAluminum = builder.worldRestart().define("generateAluminum", true);
		configBindings.add(arConfig -> arConfig.generateAluminum = valueGenerateAluminum.get());
		ModConfigSpec.IntValue valueAluminumPerClump = builder.worldRestart().defineInRange("AluminumPerClump", 16, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.aluminumClumpSize = valueAluminumPerClump.get());
		ModConfigSpec.IntValue valueAluminumPerChunk = builder.worldRestart().defineInRange("AluminumPerChunk", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.aluminumPerChunk = valueAluminumPerChunk.get());
		ModConfigSpec.BooleanValue valueGenerateRutile = builder.worldRestart().define("GenerateRutile", true);
		configBindings.add(arConfig -> arConfig.generateRutile = valueGenerateRutile.get());
		ModConfigSpec.IntValue valueRutilePerClump = builder.worldRestart().defineInRange("RutilePerClump", 6, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.rutileClumpSize = valueRutilePerClump.get());
		ModConfigSpec.IntValue valueRutilePerChunk = builder.worldRestart().defineInRange("RutilePerChunk", 6, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.rutilePerChunk = valueRutilePerChunk.get());
		ModConfigSpec.BooleanValue valueGenerateIridium = builder.worldRestart().define("generateIridium", false);
		configBindings.add(arConfig -> arConfig.generateIridium = valueGenerateIridium.get());
		ModConfigSpec.IntValue valueIridiumPerClump = builder.worldRestart().defineInRange("IridiumPerClump", 16, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.IridiumClumpSize = valueIridiumPerClump.get());
		ModConfigSpec.IntValue valueIridiumPerChunk = builder.worldRestart().defineInRange("IridiumPerChunk", 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.IridiumPerChunk = valueIridiumPerChunk.get());
		ModConfigSpec.BooleanValue valueLaserDrillOres_blacklist = builder.comment("True if the ores in laserDrillOres should be a blacklist, false for whitelist").worldRestart().define("laserDrillOres_blacklist", false);
		configBindings.add(arConfig -> arConfig.laserDrillOresBlackList = valueLaserDrillOres_blacklist.get());
		ModConfigSpec.ConfigValue<List<? extends String>> valueLaserDrillOres = builder.comment("List of oredictionary names of ores allowed to be mined by the laser drill if surface drilling is disabled.  Ores can be specified by just the oreName:<size> or by <modname>:<blockname>:<meta>:<size> where size is optional").worldRestart().defineListAllowEmpty("laserDrillOres", Arrays.asList("oreIron", "oreGold", "oreCopper", "oreTin", "oreRedstone", "oreDiamond"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> orbitalLaserOres = valueLaserDrillOres.get().toArray(String[]::new));
		ModConfigSpec.BooleanValue valueGeodeOres_blacklist = builder.comment("True if the ores in geodeOres should be a blacklist, false for whitelist").worldRestart().define("geodeOres_blacklist", false);
		configBindings.add(arConfig -> arConfig.geodeOresBlackList = valueGeodeOres_blacklist.get());
		ModConfigSpec.BooleanValue valueGenerateGeodes = builder.comment("If true then ore-containing geodes are generated on high pressure planets").worldRestart().define("generateGeodes", true);
		configBindings.add(arConfig -> arConfig.generateGeodes = valueGenerateGeodes.get());
		ModConfigSpec.IntValue valueGeodeBaseSize = builder.comment("average size of the geodes").worldRestart().defineInRange("geodeBaseSize", 36, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.geodeBaseSize = valueGeodeBaseSize.get());
		ModConfigSpec.IntValue valueGeodeVariation = builder.comment("variation in geode size").worldRestart().defineInRange("geodeVariation", 24, Integer.MIN_VALUE, Integer.MAX_VALUE);
		configBindings.add(arConfig -> arConfig.geodeVariation = valueGeodeVariation.get());
		ModConfigSpec.ConfigValue<List<? extends String>> valueGeodeOres = builder.comment("Geode blocks or #namespace:tag entries (oreIron etc. also supported)").worldRestart().defineListAllowEmpty("geodeOres", Arrays.asList("oreIron", "oreGold", "oreCopper", "oreTin", "oreRedstone"), () -> "", value -> value instanceof String);
		configBindings.add(arConfig -> geodeOres = valueGeodeOres.get().toArray(String[]::new));
		ModConfigSpec.BooleanValue valueGenerateCraters = builder.comment("If true then low pressure planets will have meteor craters.  Note: setting this option to false overrides 'generageCraters' in the planetDefs.xml").worldRestart().define("generateCraters", true);
		configBindings.add(arConfig -> arConfig.generateCraters = valueGenerateCraters.get());
		ModConfigSpec.BooleanValue valueGenerateVolcanos = builder.comment("If true then very hot planets planets will volcanos.  Note: setting this option to false overrides 'generateVolcanos' in the planetDefs.xml").worldRestart().define("generateVolcanos", true);
		configBindings.add(arConfig -> arConfig.generateVolcanos = valueGenerateVolcanos.get());
		ModConfigSpec.BooleanValue valueGenerateVanillaStructures = builder.comment("Enable to allow structures like villages and mineshafts to generate on planets with a breathable atmosphere.  Note, setting this to false will override 'generateStructures' in the planetDefs.xml").worldRestart().define("generateVanillaStructures", false);
		configBindings.add(arConfig -> arConfig.generateVanillaStructures = valueGenerateVanillaStructures.get());
		builder.pop();
		configSpec = builder.build();

	}

	private static void onConfigLoading(ModConfigEvent.Loading event) {
		if (event.getConfig().getSpec() == configSpec) applyLoadedConfig();
	}

	private static void onConfigReloading(ModConfigEvent.Reloading event) {
		if (event.getConfig().getSpec() == configSpec) {
			logger.info("Advanced Rocketry configuration changed; restart the game/server to apply it.");
		}
	}

	/** 行星数据成功重建后调用，避免加载配置时提前清除本次重置请求。 */
	public static void finishPlanetReset() {
		ARConfiguration localConfig = usingServerConfig ? diskConfig : currentConfig;
		if (localConfig.resetOnlyOnce && localConfig.resetPlanetsFromXML) {
			resetPlanetsConfig.set(false);
			localConfig.resetPlanetsFromXML = false;
			configSpec.save();
		}
	}

	public ARConfiguration() {}

	/** 复制本地配置并隔离可变容器；未同步的客户端选项也必须保留。 */
	public ARConfiguration(ARConfiguration config) {
		Objects.requireNonNull(config);
		for (Field field : ARConfiguration.class.getDeclaredFields()) {
			if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
			try {
				Object value = field.get(config);
				if (value instanceof Map<?, ?> map) value = new HashMap<>(map);
				else if (value instanceof Set<?> set) value = new HashSet<>(set);
				else if (value instanceof List<?> list) value = new LinkedList<>(list);
				else if (value instanceof String[] array) value = array.clone();
				field.set(this, value);
			} catch (IllegalAccessException exception) {
				throw new IllegalStateException("Cannot copy AR configuration field " + field.getName(), exception);
			}
		}
	}

	private static final int MAX_NETWORK_ENTRIES = 65_536;

	private static List<Field> syncedFields() {
		List<Field> fields = new ArrayList<>();
		for (Field field : ARConfiguration.class.getDeclaredFields()) {
			if (field.isAnnotationPresent(ConfigProperty.class)
					&& field.getAnnotation(ConfigProperty.class).needsSync()) fields.add(field);
		}
		fields.sort(Comparator.comparing(Field::getName));
		return fields;
	}

	public void writeConfigToNetwork(RegistryFriendlyByteBuf out) {
		try {
			for (Field field : syncedFields()) {
				out.writeInt(field.getName().hashCode());
				writeDatum(out, field.getType(), field.get(this), field.getAnnotation(ConfigProperty.class));
			}
			out.writeByte(MAGIC_CODE);
			out.writeLong(MAGIC_CODE_PT2);
		} catch (ReflectiveOperationException | InvalidClassException exception) {
			throw new EncoderException("Cannot encode AR configuration", exception);
		}
	}

	private static void writeCount(RegistryFriendlyByteBuf out, int count) {
		if (count < 0 || count > MAX_NETWORK_ENTRIES) throw new EncoderException("AR configuration collection too large: " + count);
		out.writeVarInt(count);
	}

	private static int readCount(RegistryFriendlyByteBuf in) {
		int count = in.readVarInt();
		if (count < 0 || count > MAX_NETWORK_ENTRIES) throw new DecoderException("Invalid AR configuration collection size: " + count);
		return count;
	}

	private void writeDatum(RegistryFriendlyByteBuf out, Class<?> type, Object value, ConfigProperty property)
			throws InvalidClassException {
		if (type == Integer.class || type == int.class) out.writeInt((Integer) value);
		else if (type == Float.class || type == float.class) out.writeFloat((Float) value);
		else if (type == Double.class || type == double.class) out.writeDouble((Double) value);
		else if (type == Boolean.class || type == boolean.class) out.writeBoolean((Boolean) value);
		else if (type == String.class) out.writeUtf((String) value, 256);
		else if (type == Asteroid.class) {
			Asteroid asteroid = (Asteroid) value;
			out.writeUtf(asteroid.ID, 128);
			out.writeInt(asteroid.distance);
			out.writeInt(asteroid.mass);
			out.writeInt(asteroid.minLevel);
			out.writeFloat(asteroid.massVariability);
			out.writeFloat(asteroid.richness);
			out.writeFloat(asteroid.richnessVariability);
			out.writeFloat(asteroid.probability);
			out.writeFloat(asteroid.timeMultiplier);
			ItemStack.OPTIONAL_STREAM_CODEC.encode(out, asteroid.baseStack == null ? ItemStack.EMPTY : asteroid.baseStack);
			if (asteroid.itemStacks.size() != asteroid.stackProbabilities.size())
				throw new EncoderException("Mismatched asteroid stacks and probabilities: " + asteroid.ID);
			writeCount(out, asteroid.itemStacks.size());
			for (int i = 0; i < asteroid.itemStacks.size(); i++) {
				ItemStack.OPTIONAL_STREAM_CODEC.encode(out, asteroid.itemStacks.get(i));
				out.writeFloat(asteroid.stackProbabilities.get(i));
			}
		} else if (value instanceof Collection<?> collection) {
			writeCount(out, collection.size());
			for (Object entry : collection) writeDatum(out, property.internalType(), entry, property);
		} else if (value instanceof Map<?, ?> map) {
			writeCount(out, map.size());
			for (Map.Entry<?, ?> entry : map.entrySet()) {
				writeDatum(out, property.keyType(), entry.getKey(), property);
				writeDatum(out, property.valueType(), entry.getValue(), property);
			}
		} else throw new InvalidClassException("Cannot transmit class type " + type.getName());
	}

	private Object readDatum(RegistryFriendlyByteBuf in, Class<?> type, ConfigProperty property)
			throws ReflectiveOperationException, InvalidClassException {
		if (type == Integer.class || type == int.class) return in.readInt();
		if (type == Float.class || type == float.class) return in.readFloat();
		if (type == Double.class || type == double.class) return in.readDouble();
		if (type == Boolean.class || type == boolean.class) return in.readBoolean();
		if (type == String.class) return in.readUtf(256);
		if (type == Asteroid.class) {
			Asteroid asteroid = new Asteroid();
			asteroid.ID = in.readUtf(128);
			asteroid.distance = in.readInt();
			asteroid.mass = in.readInt();
			asteroid.minLevel = in.readInt();
			asteroid.massVariability = in.readFloat();
			asteroid.richness = in.readFloat();
			asteroid.richnessVariability = in.readFloat();
			asteroid.probability = in.readFloat();
			asteroid.timeMultiplier = in.readFloat();
			asteroid.baseStack = ItemStack.OPTIONAL_STREAM_CODEC.decode(in);
			int count = readCount(in);
			for (int i = 0; i < count; i++) {
				asteroid.itemStacks.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(in));
				asteroid.stackProbabilities.add(in.readFloat());
			}
			return asteroid;
		}
		if (Collection.class.isAssignableFrom(type)) {
			@SuppressWarnings("unchecked")
			Collection<Object> collection = (Collection<Object>) type.getDeclaredConstructor().newInstance();
			int count = readCount(in);
			for (int i = 0; i < count; i++) collection.add(readDatum(in, property.internalType(), property));
			return collection;
		}
		if (Map.class.isAssignableFrom(type)) {
			@SuppressWarnings("unchecked")
			Map<Object, Object> map = (Map<Object, Object>) type.getDeclaredConstructor().newInstance();
			int count = readCount(in);
			for (int i = 0; i < count; i++) {
				Object key = readDatum(in, property.keyType(), property);
				map.put(key, readDatum(in, property.valueType(), property));
			}
			return map;
		}
		throw new InvalidClassException("Cannot transmit class type " + type.getName());
	}

	public ARConfiguration readConfigFromNetwork(RegistryFriendlyByteBuf in) {
		// 完整解码并校验后再写回，字段不匹配/截断不能产生半份配置。
		Map<Field, Object> decoded = new LinkedHashMap<>();
		try {
			for (Field field : syncedFields()) {
				if (in.readInt() != field.getName().hashCode())
					throw new DecoderException("AR configuration field mismatch: " + field.getName());
				decoded.put(field, readDatum(in, field.getType(), field.getAnnotation(ConfigProperty.class)));
			}
			if (in.readByte() != MAGIC_CODE || in.readLong() != MAGIC_CODE_PT2)
				throw new DecoderException("Invalid AR configuration end marker");
			for (Map.Entry<Field, Object> entry : decoded.entrySet()) entry.getKey().set(this, entry.getValue());
		} catch (ReflectiveOperationException | InvalidClassException exception) {
			throw new DecoderException("Cannot decode AR configuration", exception);
		}
		return this;
	}

	public static ARConfiguration getCurrentConfig()
	{
		if(currentConfig == null)
		{
			logger.error("Had to generate a new config, this shouldn't happen");
			return new ARConfiguration();
		}
		return currentConfig;
	}

	public static void loadConfigFromServer(ARConfiguration config) {
		if(usingServerConfig)
			throw new IllegalStateException("Cannot load server config when already using server config!");

		diskConfig = currentConfig;
		currentConfig = config;
		usingServerConfig = true;
	}

	public static void useClientDiskConfig()
	{
		if(usingServerConfig)
		{
			currentConfig = diskConfig;
			usingServerConfig = false;
		}
	}

	public void save()
	{
		if (!usingServerConfig && configSpec != null && configSpec.isLoaded())
			configSpec.save();
	}

	public Set<Block> sealableBlocks = new HashSet<>(), unsealableBlocks = new HashSet<>();
	private List<Fluid> extraGases = new LinkedList<>();

	public List<Fluid> harvestableGases(List<Fluid> planetary) {
		var gases = new LinkedHashSet<>(planetary);
		gases.addAll(extraGases);
		return List.copyOf(gases);
	}

	private static <T> void resolve(Registry<T> registry, String[] names, Collection<T> target) {
		target.clear();
		for (String name : names) {
			var id = ResourceLocation.tryParse(name.trim());
			var value = id == null ? null : registry.getOptional(id).orElse(null);
			if (value == null) logger.warn("Unknown {} entry {}", registry.key().location(), name);
			else if (!target.contains(value)) target.add(value);
		}
	}

	public void addTorchblock(Block block) {
		if (!torchBlocks.contains(block)) torchBlocks.add(block);
		appendBlock(torchBlockConfig, block);
	}

	public void addSealedBlock(Block block) {
		sealableBlocks.add(block);
		appendBlock(sealableBlockConfig, block);
	}

	private static void appendBlock(ModConfigSpec.ConfigValue<List<? extends String>> option, Block block) {
		if (usingServerConfig) return;
		var names = new ArrayList<String>(option.get());
		String id = BuiltInRegistries.BLOCK.getKey(block).toString();
		if (names.contains(id)) return;
		names.add(id);
		option.set(names);
		configSpec.save();
	}

	private static void applyLoadedConfig() {
		if (configSpec == null || !configSpec.isLoaded()) {
			throw new IllegalStateException("AR configuration has not been loaded yet");
		}
		ARConfiguration arConfig = usingServerConfig ? diskConfig : currentConfig;
		for (java.util.function.Consumer<ARConfiguration> binding : configBindings) binding.accept(arConfig);
		arConfig.generateCopper &= arConfig.generateOres;
		arConfig.generateTin &= arConfig.generateOres;
		arConfig.generateDilithium &= arConfig.generateOres;
		arConfig.generateAluminum &= arConfig.generateOres;
		arConfig.generateRutile &= arConfig.generateOres;
		arConfig.generateIridium &= arConfig.generateOres;
		resolve(BuiltInRegistries.BLOCK, sealableBlockWhiteList, arConfig.sealableBlocks);
		resolve(BuiltInRegistries.BLOCK, sealableBlockBlackList, arConfig.unsealableBlocks);
		resolve(BuiltInRegistries.BLOCK, breakableTorches, arConfig.torchBlocks);
		resolve(BuiltInRegistries.BLOCK, blackListRocketBlocksStr, arConfig.blackListRocketBlocks);
		resolve(BuiltInRegistries.ENTITY_TYPE, entityList, arConfig.bypassEntity);
		arConfig.bypassEntity.add(EntityType.ARMOR_STAND);
		arConfig.standardGeodeOres = new LinkedList<>(Arrays.asList(geodeOres));
		arConfig.standardLaserDrillOres = new LinkedList<>(Arrays.asList(orbitalLaserOres));
		arConfig.extraGases.clear();
		for (String name : harvestableGasses)
			FluidsRegister.findRegisteredFluid(name.trim()).ifPresentOrElse(arConfig.extraGases::add,
					() -> logger.warn("Unknown harvestable fluid {}", name));
		arConfig.blackHoleGeneratorBlocks.clear();
		for (String entry : blackHoleGeneratorTiming) {
			String[] parts = entry.split(";", -1);
			try {
				if (parts.length != 2) throw new IllegalArgumentException();
				int ticks = Integer.parseInt(parts[1].trim());
				if (ticks <= 0) throw new IllegalArgumentException();
				var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(parts[0].trim())).orElseThrow(IllegalArgumentException::new);
				if (item == net.minecraft.world.item.Items.AIR) throw new IllegalArgumentException();
				arConfig.blackHoleGeneratorBlocks.entrySet().removeIf(e -> e.getKey().is(item));
				arConfig.blackHoleGeneratorBlocks.put(new ItemStack(item), ticks);
			} catch (IllegalArgumentException | net.minecraft.ResourceLocationException invalid) {
				logger.warn("Invalid black hole generator timing {}", entry);
			}
		}

	}


	/** 由 FluidsRegister 在服务端流体注册完成后解析。 */
	public static List<String> gasGiantConfig() {
		return spawnableGasses;
	}

	@ConfigProperty(needsSync=true)
	public int orbit = 1000;

	@ConfigProperty(needsSync=true)
	public int stationClearanceHeight = 1000;

	@ConfigProperty(needsSync=true)
	public int transBodyInjection = 0;

	@ConfigProperty(needsSync=true)
	public double asteroidTBIBurnMult = 1.0;

	@ConfigProperty(needsSync=true)
	public double warpTBIBurnMult = 10.0;

	public int fuelPointsPer10Mb = 10;

	@ConfigProperty(needsSync=true)
	public int stationSize = 1024;

	public double rocketThrustMultiplier;

	public double nuclearCoreThrustRatio;

	public double fuelCapacityMultiplier;

	public int maxBiomes = 512;

	public boolean rocketRequireFuel = true;

	public boolean canBeFueledByHand = true;

	public boolean enableNausea = true;

	public boolean enableOxygen = true;

	public boolean launchingDestroysBlocks;

	public float buildSpeedMultiplier = 1f;

	public boolean generateCopper;

	public int copperPerChunk;

	public int copperClumpSize;

	public boolean generateTin;

	public int tinPerChunk;

	public int tinClumpSize;

	public boolean generateDilithium;

	public int dilithiumClumpSize;

	public int dilithiumPerChunk;

	public int dilithiumPerChunkMoon;

	public int aluminumPerChunk;

	public int aluminumClumpSize;

	public boolean generateAluminum;

	public boolean generateIridium;

	public int IridiumClumpSize;

	public int IridiumPerChunk;

	public boolean generateRutile;

	public int rutilePerChunk;

	public int rutileClumpSize;

	public boolean allowMakingItemsForOtherMods;

	public boolean scrubberRequiresCartrige;

	public float EUMult;

	public float RFMult;

	public boolean overrideGCAir;

	public int fuelPointsPerDilithium;

	public boolean electricPlantsSpawnLightning;

	public boolean allowSawmillVanillaWood;

	public int atmosphereHandleBitMask;

	public boolean automaticRetroRockets;

	public boolean advancedVFX;

	public boolean enableLaserDrill;

	public int spaceSuitOxygenTime;

	public float suitTankCapacity;

	public float travelTimeMultiplier;

	public int maxBiomesPerPlanet;

	public boolean enableTerraforming;

	public double gasCollectionMult;

	public int terraformingBlockSpeed;

	public double terraformSpeed;

	public boolean terraformRequiresFluid;

	public float microwaveRecieverMulitplier;

	public boolean blackListAllVanillaBiomes;

	public double asteroidMiningTimeMult;

	public boolean canPlayerRespawnInSpace;

	public boolean forcePlayerRespawnInSpace;

	public float spaceLaserPowerMult;

	public float blockTankCapacity;

	public LinkedList<ResourceLocation> laserBlackListDims = new LinkedList<>();

	public LinkedList<String> standardLaserDrillOres = new LinkedList<>();

	public boolean laserDrillPlanet;

	/** list of entities of which atmospheric effects should not be applied **/
	public Set<EntityType<?>> bypassEntity = new HashSet<>();

	public LinkedList<Block> torchBlocks = new LinkedList<>();

	public LinkedList<Block> blackListRocketBlocks = new LinkedList<>();

	public LinkedList<String> standardGeodeOres = new LinkedList<>(List.of("oreIron", "oreGold", "oreCopper", "oreTin", "oreRedstone"));


	public boolean geodeOresBlackList;

	public boolean laserDrillOresBlackList;

	@ConfigProperty(needsSync=true, keyType=String.class, valueType= Asteroid.class)
	public HashMap<String, Asteroid> asteroidTypes = new HashMap<>();

	public int oxygenVentSize;

	public int solarGeneratorMult;

	public boolean gravityAffectsFuel;

	public boolean lowGravityBoots;

	public float jetPackThrust;

	public boolean enableGravityController;

	@ConfigProperty(needsSync=true)
	public boolean planetsMustBeDiscovered;

	public boolean generateGeodes;

	public int geodeBaseSize;

	public int geodeVariation;

	public int terraformliquidRate;

	public boolean dropExTorches;

	public double oxygenVentConsumptionMult;

	public int terraformPlanetSpeed;

	public int planetDiscoveryChance;

	public double oxygenVentPowerMultiplier;

	public boolean skyOverride;

	public boolean planetSkyOverride;

	public boolean stationSkyOverride;

	public boolean allowTerraformNonAR;

	public float crystalliserMaximumGravity;

	public boolean allowZeroGSpacestations;

	public float blackHolePowerMultiplier;

	public int defaultItemTimeBlackHole;

	public Map<ItemStack, Integer> blackHoleGeneratorBlocks = new HashMap<>();

	public String[] lavaCentrifugeOutputs;

	public boolean generateVanillaStructures;

	public boolean generateCraters;

	public boolean generateVolcanos;
	
	@ConfigProperty(needsSync=true)
	// 兼容字段。实验性自由飞行未启用，不影响火箭导航或空间站跃迁。
	public boolean experimentalSpaceFlight;


	@Retention(RetentionPolicy.RUNTIME)
	@Target(ElementType.FIELD)
	public @interface ConfigProperty
	{
		boolean needsSync() default false;
		Class internalType() default Object.class;
		Class keyType() default Object.class;
		Class valueType() default Object.class;
	}
}
