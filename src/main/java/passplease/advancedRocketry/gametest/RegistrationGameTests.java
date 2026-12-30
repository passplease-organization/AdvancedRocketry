package passplease.advancedRocketry.gametest;

import passplease.advancedRocketry.material.Materials;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.SteelBlocks;
import passplease.advancedRocketry.item.ItemRegister;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class RegistrationGameTests {

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void blockItemMappings(GameTestHelper helper) {
        List<String> errors = new ArrayList<>();
        int checked = 0;
        for (Field field : BlockRegister.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != DeferredBlock.class) continue;
            DeferredBlock<?> holder;
            try {
                holder = (DeferredBlock<?>) field.get(null);
            } catch (ReflectiveOperationException e) {
                errors.add(field.getName() + ": reflection failed: " + e);
                continue;
            }
            if (!holder.isBound()) {
                errors.add(field.getName() + ": block is not bound");
                continue;
            }
            Block block = holder.get();
            ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
            if (!Constants.MODID.equals(blockId.getNamespace())) {
                errors.add(field.getName() + ": block id " + blockId + " is outside " + Constants.MODID);
                continue;
            }
            String expectedItemPath = expectedItemPath(blockId.getPath());
            if (expectedItemPath == null) {
                Item absent = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Constants.MODID, blockId.getPath()));
                if (block.asItem() != Items.AIR) {
                    errors.add(blockId + ": unexpected block item mapping " + block.asItem());
                }
                if (absent != Items.AIR) {
                    errors.add(blockId + ": technical block unexpectedly has item " + BuiltInRegistries.ITEM.getKey(absent));
                }
                checked++;
                continue;
            }
            ResourceLocation expectedItemId = ResourceLocation.fromNamespaceAndPath(Constants.MODID, expectedItemPath);
            Item item = BuiltInRegistries.ITEM.get(expectedItemId);
            if (item == Items.AIR) {
                errors.add(blockId + ": missing item " + expectedItemId);
                continue;
            }
            if (!(item instanceof BlockItem blockItem)) {
                errors.add(expectedItemId + ": expected BlockItem, got " + item.getClass().getSimpleName());
                continue;
            }
            boolean sharedWallForm = switch (blockId.getPath()) {
                case "wall_thermite_torch", "unlit_wall_torch", "lightwood_wall_sign", "lightwood_wall_hanging_sign" -> true;
                default -> false;
            };
            if (sharedWallForm && block.asItem() != item) {
                errors.add(blockId + ": wall form should share " + expectedItemId);
            } else if (!sharedWallForm && blockItem.getBlock() != block) {
                errors.add(expectedItemId + ": BlockItem points to " + BuiltInRegistries.BLOCK.getKey(blockItem.getBlock())
                        + ", expected " + blockId);
            }
            checked++;
        }
        helper.assertTrue(checked > 0, "no DeferredBlock fields were inspected");
        helper.assertTrue(errors.isEmpty(), String.join("; ", errors));
        helper.succeed();
    }

    private static String expectedItemPath(String blockPath) {
        return switch (blockPath) {
            case "airlock_door" -> "smallairlockdoor";
            case "thermitetorch", "wall_thermite_torch" -> "torch";
            case "lightwood_wall_sign" -> "lightwood_sign";
            case "lightwood_wall_hanging_sign" -> "lightwood_hanging_sign";
            case "unlit_wall_torch" -> "unlit_torch";
            case "forcefield", "rocketfire", "unlit_lantern" -> null;
            default -> blockPath;
        };
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void creativeTabEntries(GameTestHelper helper) {
        CreativeModeTab tab = ItemRegister.DEFAULT_TAB.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(FeatureFlags.REGISTRY.allFlags(),
                true, helper.getLevel().registryAccess()));
        Set<Item> displayed = new HashSet<>();
        for (ItemStack stack : tab.getDisplayItems()) displayed.add(stack.getItem());

        List<String> errors = new ArrayList<>();
        for (Field field : ItemRegister.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != DeferredItem.class) continue;
            try {
                DeferredItem<?> holder = (DeferredItem<?>) field.get(null);
                if (!holder.isBound()) {
                    errors.add(field.getName() + ": item not bound");
                } else if (!displayed.contains(holder.get())) {
                    errors.add(field.getName() + ": missing from creative tab (" + BuiltInRegistries.ITEM.getKey(holder.get()) + ")");
                }
            } catch (ReflectiveOperationException e) {
                errors.add(field.getName() + ": reflection failed: " + e);
            }
        }
        for (ItemRegister.RolledMetal metal : ItemRegister.ROLLED_METALS) {
            Item local = metal.item().get();
            boolean replaced = Materials.replacement(local) != local;
            if (displayed.contains(local) == replaced) {
                errors.add((replaced ? "replaced rolled metal visible: " : "rolled metal missing: ")
                        + BuiltInRegistries.ITEM.getKey(local));
            }
        }
        boolean fallbackSteel = SteelBlocks.useFallback();
        for (Field field : BlockRegister.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != DeferredBlock.class) continue;
            try {
                DeferredBlock<?> holder = (DeferredBlock<?>) field.get(null);
                if (!holder.isBound()) continue;
                Block block = holder.get();
                String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
                String expectedItemPath = expectedItemPath(path);
                if (expectedItemPath == null) continue;
                if (block == BlockRegister.STEEL_BLOCK.get() && !fallbackSteel) continue;
                Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(Constants.MODID, expectedItemPath));
                if (item != Items.AIR && !displayed.contains(item)) {
                    errors.add("block item missing from creative tab: " + BuiltInRegistries.ITEM.getKey(item));
                }
            } catch (ReflectiveOperationException e) {
                errors.add(field.getName() + ": reflection failed: " + e);
            }
        }
        for (String absentPath : List.of("wall_thermite_torch", "lightwood_wall_sign", "lightwood_wall_hanging_sign",
                "forcefield", "rocketfire", "unlit_wall_torch", "unlit_lantern")) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(Constants.MODID, absentPath);
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item != Items.AIR) {
                errors.add(id + ": should not have a standalone item, got " + item);
            } else if (tab.getDisplayItems().stream().anyMatch(stack -> stack.getItem() == item)) {
                errors.add(id + ": absent item unexpectedly shown in creative tab");
            }
        }
        helper.assertTrue(errors.isEmpty(), String.join("; ", errors));
        helper.succeed();
    }

    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void carbonScrubberCartridgeDurability(GameTestHelper helper) {
        ItemStack cartridge = new ItemStack(ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get());
        helper.assertTrue(cartridge.isDamageableItem(), "cartridge should be damageable");
        helper.assertTrue(cartridge.getMaxDamage() == 32766,
                "expected cartridge max damage 32766, got " + cartridge.getMaxDamage());
        helper.succeed();
    }
}
