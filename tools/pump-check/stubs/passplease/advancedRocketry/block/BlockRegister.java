package passplease.advancedRocketry.block;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import passplease.advancedRocketry.tile.*;
public class BlockRegister {
public static Supplier<BlockPump> PUMP;
public static Supplier<BlockEntityType<TilePump>> PUMP_ENTITY;
public static Supplier<BlockSolarGenerator> SOLAR_GENERATOR;
public static Supplier<BlockEntityType<TileSolarPanel>> SOLAR_GENERATOR_ENTITY;
public static Supplier<BlockPressurizedFluidTank> FLUID_TANK;
public static Supplier<BlockEntityType<TileFluidTank>> FLUID_TANK_ENTITY;
}
