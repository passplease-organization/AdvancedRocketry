package passplease.advancedRocketry;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import passplease.advancedRocketry.GUI.GUIRegister;
import passplease.advancedRocketry.advancements.ARAdvancements;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.FluidsRegister;
import passplease.advancedRocketry.command.ARCommand;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.entity.EntityRegister;
import passplease.advancedRocketry.event.EventRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.network.NetworkRegister;
import passplease.advancedRocketry.ponder.PonderBootstrap;
import passplease.advancedRocketry.recipe.RecipeRegister;
import passplease.advancedRocketry.world.biome.BiomeRegister;
import passplease.advancedRocketry.world.gen.WorldGenAlienTree;

@Mod(Constants.MODID)
public class AdvancedRocketry {
	public static final Logger logger = LogManager.getLogger(Constants.MODID);
	public static String version;

	public AdvancedRocketry(ModContainer modContainer, IEventBus modBus) {
		version = modContainer.getModInfo().getVersion().toString();
		ARConfiguration.register(modContainer);
		ARAdvancements.register(modBus);
		modBus.addListener(NetworkRegister::register);
		ItemRegister.register(modBus);
		BlockRegister.register(modBus);
		EntityRegister.register(modBus);
		AtmosphereRegister.register(modBus);
		passplease.advancedRocketry.client.VentEffects.register(modBus);
		GUIRegister.register(modBus);
		WorldGenAlienTree.register(modBus);
		FluidsRegister.register(modBus);
		BiomeRegister.register();
		DimensionManager.register(modBus);
		RecipeRegister.register(modBus);
		EventRegister.register(modBus);
		DataGeneratorRegister.register(modBus);
		MultiBlockRegister.register(modBus);
		PonderBootstrap.register(modBus);
		ARCommand.register();
	}
}
