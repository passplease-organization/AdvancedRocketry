package passplease.advancedRocketry.integration.viewer;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import passplease.advancedRocketry.GUI.GUIRegister;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.recipe.RecipeRegister;

enum Process {
    PLATE_PRESS(BlockRegister.PLATE_PRESS, RecipeRegister.PRESS_RECIPE, null),
    LATHE(BlockRegister.LATHE, RecipeRegister.LATHE_RECIPE, GUIRegister.LATHE),
    CUTTING_MACHINE(BlockRegister.CUTTING_MACHINE, RecipeRegister.CUTTING_MACHINE_RECIPE, GUIRegister.CUTTING_MACHINE),
    CRYSTALLIZER(BlockRegister.CRYSTALLIZER, RecipeRegister.CRYSTALLIZER_RECIPE, GUIRegister.CRYSTALLIZER),
    ELECTROLYSER(BlockRegister.ELECTROLYSER, RecipeRegister.ELECTROLYSER_RECIPE, GUIRegister.ELECTROLYSER),
    ROLLING_MACHINE(BlockRegister.ROLLING_MACHINE, RecipeRegister.ROLLING_MACHINE_RECIPE, GUIRegister.ROLLING_MACHINE),
    PRECISION_LASER_ETCHER(BlockRegister.PRECISION_LASER_ETCHER, RecipeRegister.PRECISION_LASER_ETCHER_RECIPE, GUIRegister.PRECISION_LASER_ETCHER),
    PRECISION_ASSEMBLER(BlockRegister.PRECISION_ASSEMBLER, RecipeRegister.PRECISION_ASSEMBLER_RECIPE, GUIRegister.PRECISION_ASSEMBLER),
    ELECTRIC_ARC_FURNACE(BlockRegister.ELECTRIC_ARC_FURNACE, RecipeRegister.ELECTRIC_ARC_FURNACE_RECIPE, GUIRegister.ELECTRIC_ARC_FURNACE),
    CHEMICAL_REACTOR(BlockRegister.CHEMICAL_REACTOR, RecipeRegister.CHEMICAL_REACTOR_RECIPE, GUIRegister.CHEMICAL_REACTOR),
    CENTRIFUGE(BlockRegister.CENTRIFUGE, RecipeRegister.CENTRIFUGE_RECIPE, GUIRegister.CENTRIFUGE),
    FUEL(BlockRegister.FUELING_STATION),
    GAS(BlockRegister.DEPLOYABLE_ROCKET_BUILDER),
    LASER(BlockRegister.SPACE_LASER),
    ASTEROID(BlockRegister.ROCKET_BUILDER),
    SATELLITE(BlockRegister.SATELLITE_BUILDER),
    BIND(BlockRegister.SATELLITE_BUILDER),
    BLACK_HOLE(BlockRegister.BLACK_HOLE_GENERATOR),
    DATA(BlockRegister.DATA_BUS),
    MICROWAVE(BlockRegister.MICROWAVE_RECEIVER),
    WARP(BlockRegister.WARP_CORE);

    final Supplier<? extends Block> block;
    final Supplier<? extends RecipeType<?>> type;
    final Supplier<MenuType<LatheMenu>> menu;
    final ResourceLocation id;

    Process(Supplier<? extends Block> block) { this(block, null, null); }

    Process(Supplier<? extends Block> block, Supplier<? extends RecipeType<?>> type, Supplier<MenuType<LatheMenu>> menu) {
        this.block = block;
        this.type = type;
        this.menu = menu;
        id = ResourceLocation.fromNamespaceAndPath(Constants.MODID, name().toLowerCase(java.util.Locale.ROOT));
    }

    net.minecraft.network.chat.Component title() {
        return type == null ? net.minecraft.network.chat.Component.translatable("viewer.advancedrocketry.category." + id.getPath())
                : icon().getHoverName();
    }

    ItemStack icon() { return new ItemStack(block.get()); }
    boolean accepts(LatheMenu open) { return menu != null && menu.get() == open.getType(); }
    static Process of(RecipeType<?> type) {
        for (var process : values()) if (process.type != null && process.type.get() == type) return process;
        return null;
    }
}
