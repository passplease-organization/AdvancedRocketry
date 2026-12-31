package passplease.advancedRocketry;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.conditions.NotCondition;
import net.neoforged.neoforge.common.conditions.TagEmptyCondition;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Items;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import passplease.advancedRocketry.atmosphere.AtmosphereRegister;
import passplease.advancedRocketry.atmosphere.SealableBlockHandler;
import passplease.advancedRocketry.world.gen.WorldGenAlienTree;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import org.jetbrains.annotations.NotNull;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.PartTier;
import passplease.advancedRocketry.block.BlockLinkedHorizontalTexture;
import passplease.advancedRocketry.block.BlockFuelTankBase;
import net.neoforged.neoforge.client.model.generators.loaders.ObjModelBuilder;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.CelestialDataProvider;
import passplease.advancedRocketry.gametest.GameTestTemplateProvider;
import passplease.advancedRocketry.recipe.PlatePressRecipe;
import passplease.advancedRocketry.block.SteelBlocks;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.world.biome.BiomeRegister;

import java.util.List;
import java.util.Set;

/** 开发阶段运行 runData 时生成数据包 JSON，普通游戏启动时不会写文件。 */
public final class DataGeneratorRegister {
    private DataGeneratorRegister() {}

    private static ResourceLocation materialTag(String id) {
        id = id.replaceFirst("^deepslate_", "");
        boolean ore = id.endsWith("_ore");
        return ResourceLocation.parse("c:" + (ore ? "ores/" : "storage_blocks/") + id.substring(0, id.lastIndexOf('_')));
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(DataGeneratorRegister::gatherData);
    }

    private static void gatherData(GatherDataEvent event) {
        AtmosphereRegister.generateEntityTags(event);
        event.getGenerator().addProvider(event.includeServer(), new CelestialDataProvider(event.getGenerator().getPackOutput()));
        event.getGenerator().addProvider(event.includeServer(), new GameTestTemplateProvider(event.getGenerator().getPackOutput()));
        var registryData = event.getGenerator().addProvider(event.includeServer(),
                new DatapackBuiltinEntriesProvider(
                        event.getGenerator().getPackOutput(),
                        event.getLookupProvider(),
                        createRegistries(),
                        Set.of(Constants.MODID)
                )
        );
        AtmosphereRegister.generateDamageTags(event, registryData.getRegistryProvider());
        AtmosphereRegister.generateAtmosphereLevelTags(event, registryData.getRegistryProvider());
        event.getGenerator().addProvider(event.includeServer(), new DataMapProvider(
                event.getGenerator().getPackOutput(), event.getLookupProvider()) {
            @Override
            protected void gather(HolderLookup.Provider provider) {
                builder(NeoForgeDataMaps.FURNACE_FUELS)
                        .add(ItemRegister.THERMITE.getId(), new FurnaceFuel(6000), false);
            }
        });
        var blockTags = event.getGenerator().addProvider(event.includeServer(),
                new BlockTagsProvider(
                        event.getGenerator().getPackOutput(),
                        event.getLookupProvider(),
                        Constants.MODID,
                        event.getExistingFileHelper()
                ) {
                    @Override
                    protected void addTags(HolderLookup.@NotNull Provider provider) {
                        // 旧非密封材质分类：现代标签为主，缺少分类标签的植物等显式列入。
                        tag(SealableBlockHandler.SEALABLE);
                        var unsealable = tag(SealableBlockHandler.UNSEALABLE);
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("leaves"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("saplings"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("flowers"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("crops"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("sand"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("fire"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("corals"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("coral_blocks"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("wall_corals"));
                        unsealable.addOptionalTag(net.minecraft.resources.ResourceLocation.withDefaultNamespace("snow"));
                        unsealable.add(net.minecraft.world.level.block.Blocks.AIR);
                        unsealable.add(net.minecraft.world.level.block.Blocks.CAVE_AIR);
                        unsealable.add(net.minecraft.world.level.block.Blocks.VOID_AIR);
                        unsealable.add(net.minecraft.world.level.block.Blocks.CACTUS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.SPONGE);
                        unsealable.add(net.minecraft.world.level.block.Blocks.WET_SPONGE);
                        unsealable.add(net.minecraft.world.level.block.Blocks.COBWEB);
                        unsealable.add(net.minecraft.world.level.block.Blocks.NETHER_PORTAL);
                        unsealable.add(net.minecraft.world.level.block.Blocks.END_PORTAL);
                        unsealable.add(net.minecraft.world.level.block.Blocks.END_GATEWAY);
                        unsealable.add(net.minecraft.world.level.block.Blocks.VINE);
                        unsealable.add(net.minecraft.world.level.block.Blocks.GLOW_LICHEN);
                        unsealable.add(net.minecraft.world.level.block.Blocks.SHORT_GRASS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.TALL_GRASS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.FERN);
                        unsealable.add(net.minecraft.world.level.block.Blocks.LARGE_FERN);
                        unsealable.add(net.minecraft.world.level.block.Blocks.DEAD_BUSH);
                        unsealable.add(net.minecraft.world.level.block.Blocks.SEAGRASS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.TALL_SEAGRASS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.KELP);
                        unsealable.add(net.minecraft.world.level.block.Blocks.KELP_PLANT);
                        unsealable.add(net.minecraft.world.level.block.Blocks.SUGAR_CANE);
                        unsealable.add(net.minecraft.world.level.block.Blocks.BAMBOO);
                        unsealable.add(net.minecraft.world.level.block.Blocks.BAMBOO_SAPLING);
                        unsealable.add(net.minecraft.world.level.block.Blocks.LILY_PAD);
                        unsealable.add(net.minecraft.world.level.block.Blocks.HANGING_ROOTS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.MOSS_CARPET);
                        unsealable.add(net.minecraft.world.level.block.Blocks.PINK_PETALS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.AZALEA);
                        unsealable.add(net.minecraft.world.level.block.Blocks.FLOWERING_AZALEA);
                        unsealable.add(net.minecraft.world.level.block.Blocks.CRIMSON_ROOTS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.WARPED_ROOTS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.NETHER_SPROUTS);
                        unsealable.add(net.minecraft.world.level.block.Blocks.WEEPING_VINES);
                        unsealable.add(net.minecraft.world.level.block.Blocks.WEEPING_VINES_PLANT);
                        unsealable.add(net.minecraft.world.level.block.Blocks.TWISTING_VINES);
                        unsealable.add(net.minecraft.world.level.block.Blocks.TWISTING_VINES_PLANT);
                        unsealable.add(net.minecraft.world.level.block.Blocks.RED_MUSHROOM);
                        unsealable.add(net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM);
                        unsealable.add(net.minecraft.world.level.block.Blocks.CHORUS_PLANT);
                        unsealable.add(net.minecraft.world.level.block.Blocks.CHORUS_FLOWER);
                        tag(BlockTags.FIRE).add(BlockRegister.ROCKET_FIRE.get());
                        tag(BlockTags.DOORS).add(BlockRegister.AIRLOCK_DOOR.get());
                        BlockRegister.MATERIAL_BLOCKS.forEach((id, holder) -> {
                            Block block = holder.get();
                            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block);
                            tag(id.endsWith("dilithium_ore") ? BlockTags.NEEDS_DIAMOND_TOOL :
                                    (id.equals("iridium_block") || id.endsWith("iridium_ore")) ? BlockTags.NEEDS_IRON_TOOL : BlockTags.NEEDS_STONE_TOOL).add(block);
                            tag(TagKey.create(Registries.BLOCK, materialTag(id))).add(block);
                            if (id.endsWith("_ore")) {
                                tag(Tags.Blocks.ORES).add(block);
                                tag(id.startsWith("deepslate_") ? Tags.Blocks.ORES_IN_GROUND_DEEPSLATE
                                        : Tags.Blocks.ORES_IN_GROUND_STONE).add(block);
                            }
                        });
                        tag(SteelBlocks.BLOCKS).add(BlockRegister.STEEL_BLOCK.get());
                        tag(TagKey.create(Registries.BLOCK, ResourceLocation.parse("advancedrocketry:centrifuge_casings")))
                                .add(BlockRegister.ADVANCED_STRUCTURE_BLOCK.get());
                        BlockRegister.coils().forEach(block -> {
                            String metal = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath().replace("_coil", "");
                            var key = TagKey.create(Registries.BLOCK, ResourceLocation.parse("c:coils/" + metal));
                            tag(key).add(block);
                            tag(BlockRegister.COILS).addTag(key);
                            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block);
                        });
                        tag(PartTier.BASIC.tag).add(BlockRegister.MOTOR.get(), BlockRegister.STRUCTURE_BLOCK.get());
                        tag(PartTier.ADVANCED.tag).add(BlockRegister.ADVANCED_MOTOR.get(), BlockRegister.ADVANCED_STRUCTURE_BLOCK.get());
                        tag(PartTier.ENHANCED.tag).add(BlockRegister.ENHANCED_MOTOR.get());
                        tag(PartTier.ELITE.tag).add(BlockRegister.ELITE_MOTOR.get());
                        BlockRegister.machineBlocks().forEach(block -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block));
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.VACUUM_LASER.get(), BlockRegister.PUMP.get(), BlockRegister.SOLAR_GENERATOR.get(), BlockRegister.PIPE_SEAL.get(), BlockRegister.FLUID_TANK.get(), BlockRegister.AIRLOCK_DOOR.get(), BlockRegister.PLATE_PRESS.get(), BlockRegister.SAW_BLADE.get(), BlockRegister.FORCE_FIELD_PROJECTOR.get());
                        // 不可采掘的技术方块，无采掘工具标签。
                        tag(BlockTags.DRAGON_IMMUNE).add(BlockRegister.FORCE_FIELD.get());
                        tag(BlockTags.WITHER_IMMUNE).add(BlockRegister.FORCE_FIELD.get());
                        tag(passplease.advancedRocketry.rocket.RocketScanner.BLACKLIST)
                                .add(net.minecraft.world.level.block.Blocks.NETHER_PORTAL, net.minecraft.world.level.block.Blocks.BEDROCK,
                                        net.minecraft.world.level.block.Blocks.SNOW, net.minecraft.world.level.block.Blocks.WATER,
                                        net.minecraft.world.level.block.Blocks.LAVA, net.minecraft.world.level.block.Blocks.FIRE,
                                        BlockRegister.ROCKET_FIRE.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.LAUNCHPAD.get());
                        BlockRegister.facilities().forEach(block -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block));
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.ROCKET_BUILDER.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.GUIDANCE_COMPUTER.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.LANDING_PAD.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.DOCKING_PORT.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.CO2_SCRUBBER.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.SUIT_WORKSTATION.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.OXYGEN_VENT.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.ATMOSPHERE_DETECTOR.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.INTAKE.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.DRILL.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.NUCLEAR_CORE.get());
                        BlockRegister.rocketMotors().forEach(motor -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(motor));
                        BlockRegister.fuelTanks().forEach(tank -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(tank));
                        tag(BlockRegister.REGOLITH_TAG).add(
                                BlockRegister.REGOLITH.get(),
                                BlockRegister.DARK_REGOLITH.get(),
                                BlockRegister.HOT_REGOLITH.get()
                        );
                        tag(BlockTags.MINEABLE_WITH_SHOVEL).addTag(BlockRegister.REGOLITH_TAG);
                        tag(BlockTags.IMPERMEABLE).add(BlockRegister.LENS.get());
                        tag(BlockTags.WALL_POST_OVERRIDE).add(BlockRegister.THERMITE_TORCH.get(), BlockRegister.UNLIT_TORCH.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.UNLIT_LANTERN.get());
                        tag(passplease.advancedRocketry.atmosphere.Combustion.MAGMA_STONES)
                                .addTag(BlockTags.BASE_STONE_OVERWORLD).addTag(BlockTags.BASE_STONE_NETHER)
                                .add(net.minecraft.world.level.block.Blocks.COBBLESTONE, net.minecraft.world.level.block.Blocks.COBBLED_DEEPSLATE);
                        tag(BlockRegister.HAMMER_FAST).add(BlockRegister.GEODE.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.GEODE.get(), BlockRegister.SOLAR_PANEL.get(), BlockRegister.STRUCTURE_TOWER.get(), BlockRegister.QUARTZ_CRUCIBLE.get());
                        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegister.BLAST_BRICK.get(), BlockRegister.SOLAR_ARRAY_PANEL.get());
                        tag(Tags.Blocks.NEEDS_NETHERITE_TOOL).add(BlockRegister.GEODE.get());
                        tag(BlockRegister.LIGHTWOOD_LOGS).add(BlockRegister.LIGHTWOOD_LOG.get(), BlockRegister.LIGHTWOOD_WOOD.get(),
                                BlockRegister.STRIPPED_LIGHTWOOD_LOG.get(), BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get());
                        tag(BlockTags.LOGS).addTag(BlockRegister.LIGHTWOOD_LOGS);
                        tag(BlockTags.LOGS).add(BlockRegister.CHARCOAL_LOG.get());
                        tag(BlockTags.MINEABLE_WITH_AXE).add(BlockRegister.CHARCOAL_LOG.get());
                        tag(BlockTags.LOGS_THAT_BURN).addTag(BlockRegister.LIGHTWOOD_LOGS);
                        tag(BlockTags.PLANKS).add(BlockRegister.LIGHTWOOD_PLANKS.get());
                        tag(BlockTags.LEAVES).add(BlockRegister.LIGHTWOOD_LEAVES.get());
                        tag(BlockTags.SAPLINGS).add(BlockRegister.LIGHTWOOD_SAPLING.get());
                        tag(BlockTags.MINEABLE_WITH_AXE).add(BlockRegister.LIGHTWOOD_LOG.get(), BlockRegister.LIGHTWOOD_PLANKS.get());
                        for (Block block : BlockRegister.lightwoodAdditions()) tag(BlockTags.MINEABLE_WITH_AXE).add(block);
                        tag(BlockTags.WOODEN_STAIRS).add(BlockRegister.LIGHTWOOD_STAIRS.get());
                        tag(BlockTags.WOODEN_SLABS).add(BlockRegister.LIGHTWOOD_SLAB.get());
                        tag(BlockTags.WOODEN_FENCES).add(BlockRegister.LIGHTWOOD_FENCE.get());
                        tag(BlockTags.FENCE_GATES).add(BlockRegister.LIGHTWOOD_FENCE_GATE.get());
                        tag(BlockTags.WOODEN_DOORS).add(BlockRegister.LIGHTWOOD_DOOR.get());
                        tag(BlockTags.WOODEN_TRAPDOORS).add(BlockRegister.LIGHTWOOD_TRAPDOOR.get());
                        tag(BlockTags.WOODEN_BUTTONS).add(BlockRegister.LIGHTWOOD_BUTTON.get());
                        tag(BlockTags.WOODEN_PRESSURE_PLATES).add(BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get());
                        tag(BlockTags.STANDING_SIGNS).add(BlockRegister.LIGHTWOOD_SIGN.get());
                        tag(BlockTags.WALL_SIGNS).add(BlockRegister.LIGHTWOOD_WALL_SIGN.get());
                        tag(BlockTags.CEILING_HANGING_SIGNS).add(BlockRegister.LIGHTWOOD_HANGING_SIGN.get());
                        tag(BlockTags.WALL_HANGING_SIGNS).add(BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get());
                    }
                }
        );
        event.getGenerator().addProvider(event.includeServer(), new ItemTagsProvider(
                event.getGenerator().getPackOutput(), event.getLookupProvider(), blockTags.contentsGetter(),
                Constants.MODID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                // 物品成员独立声明，只操作本模组的物品，不与方块标签自动同步。
                BlockRegister.MATERIAL_BLOCKS.forEach((id, holder) -> {
                    tag(TagKey.create(Registries.ITEM, materialTag(id))).add(holder.get().asItem());
                    if (id.endsWith("_ore")) {
                        tag(Tags.Items.ORES).add(holder.get().asItem());
                        tag(id.startsWith("deepslate_") ? Tags.Items.ORES_IN_GROUND_DEEPSLATE
                                : Tags.Items.ORES_IN_GROUND_STONE).add(holder.get().asItem());
                    }
                });
                ItemRegister.MATERIAL_ITEMS.forEach(product ->
                        tag(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:" + product.form() + "s/" + product.metal())))
                                .add(product.item().get()));
                tag(SteelBlocks.ITEMS).add(BlockRegister.STEEL_BLOCK.get().asItem());
                tag(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:motors"))).add(BlockRegister.MOTOR.get().asItem(),
                        BlockRegister.ADVANCED_MOTOR.get().asItem(), BlockRegister.ENHANCED_MOTOR.get().asItem(), BlockRegister.ELITE_MOTOR.get().asItem());
                for (Block coil : BlockRegister.coils()) {
                    String metal = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(coil).getPath().replace("_coil", "");
                    tag(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:coils/" + metal))).add(coil.asItem());
                }
                tag(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/carbon"))).add(ItemRegister.CARBON_BRICK.get());
                tag(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:fans/steel"))).add(ItemRegister.STEEL_FAN.get());
                tag(ItemTags.HEAD_ARMOR).add(ItemRegister.SPACE_HELMET.get());
                tag(ItemTags.CHEST_ARMOR).add(ItemRegister.SPACE_CHESTPLATE.get());
                tag(ItemTags.LEG_ARMOR).add(ItemRegister.SPACE_LEGGINGS.get());
                tag(ItemTags.FOOT_ARMOR).add(ItemRegister.SPACE_BOOTS.get());
                tag(ItemTags.DYEABLE).add(ItemRegister.SPACE_HELMET.get(), ItemRegister.SPACE_CHESTPLATE.get(),
                        ItemRegister.SPACE_LEGGINGS.get(), ItemRegister.SPACE_BOOTS.get());
                tag(ItemRegister.SUIT_HEAD).add(ItemRegister.HOVER_UPGRADE.get(), ItemRegister.ANTI_FOG_VISOR.get(),
                        ItemRegister.EARTHBRIGHT_VISOR.get(), ItemRegister.ATMOSPHERE_ANALYZER.get(),
                        ItemRegister.BEACON_FINDER.get());
                tag(ItemRegister.SUIT_CHEST).add(ItemRegister.JETPACK.get(), ItemRegister.LOW_PRESSURE_TANK.get(), ItemRegister.PRESSURE_TANK.get(),
                        ItemRegister.HIGH_PRESSURE_TANK.get(), ItemRegister.SUPER_HIGH_PRESSURE_TANK.get());
                tag(ItemRegister.SUIT_LEGS).add(ItemRegister.FLIGHT_SPEED_UPGRADE.get(), ItemRegister.BIONIC_LEGS.get());
                tag(ItemRegister.SUIT_FEET).add(ItemRegister.LANDING_BOOTS.get());
                tag(ItemTags.PICKAXES).add(ItemRegister.JACKHAMMER.get());
                tag(ItemRegister.ETCHER_LENSES).add(ItemRegister.LENS.get());
                tag(BlockRegister.LIGHTWOOD_LOG_ITEMS).add(BlockRegister.LIGHTWOOD_LOG.get().asItem(),
                        BlockRegister.LIGHTWOOD_WOOD.get().asItem(), BlockRegister.STRIPPED_LIGHTWOOD_LOG.get().asItem(),
                        BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get().asItem());
                tag(ItemTags.LOGS).addTag(BlockRegister.LIGHTWOOD_LOG_ITEMS);
                tag(ItemTags.LOGS).add(BlockRegister.CHARCOAL_LOG.get().asItem());
                tag(ItemTags.LOGS_THAT_BURN).addTag(BlockRegister.LIGHTWOOD_LOG_ITEMS);
                tag(ItemTags.PLANKS).add(BlockRegister.LIGHTWOOD_PLANKS.get().asItem());
                tag(ItemTags.LEAVES).add(BlockRegister.LIGHTWOOD_LEAVES.get().asItem());
                tag(ItemTags.SAPLINGS).add(BlockRegister.LIGHTWOOD_SAPLING.get().asItem());
                tag(ItemTags.WOODEN_STAIRS).add(BlockRegister.LIGHTWOOD_STAIRS.get().asItem());
                tag(ItemTags.WOODEN_SLABS).add(BlockRegister.LIGHTWOOD_SLAB.get().asItem());
                tag(ItemTags.WOODEN_FENCES).add(BlockRegister.LIGHTWOOD_FENCE.get().asItem());
                tag(ItemTags.FENCE_GATES).add(BlockRegister.LIGHTWOOD_FENCE_GATE.get().asItem());
                tag(ItemTags.DOORS).add(BlockRegister.AIRLOCK_DOOR_ITEM.get());
                tag(ItemTags.WOODEN_DOORS).add(BlockRegister.LIGHTWOOD_DOOR_ITEM.get());
                tag(ItemTags.WOODEN_TRAPDOORS).add(BlockRegister.LIGHTWOOD_TRAPDOOR.get().asItem());
                tag(ItemTags.WOODEN_BUTTONS).add(BlockRegister.LIGHTWOOD_BUTTON.get().asItem());
                tag(ItemTags.WOODEN_PRESSURE_PLATES).add(BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get().asItem());
                tag(ItemTags.SIGNS).add(BlockRegister.LIGHTWOOD_SIGN_ITEM.get());
                tag(ItemTags.HANGING_SIGNS).add(BlockRegister.LIGHTWOOD_HANGING_SIGN_ITEM.get());
            }
        });
        event.getGenerator().addProvider(event.includeServer(), new LootTableProvider(
                event.getGenerator().getPackOutput(), Set.of(), List.of(new LootTableProvider.SubProviderEntry(
                        registries -> new BlockLootSubProvider(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries) {
                            @Override
                            protected void generate() {
                                dropSelf(BlockRegister.PLATE_PRESS.get());
                                add(BlockRegister.FLUID_TANK.get(), createSingleItemTable(BlockRegister.FLUID_TANK.get())
                                        .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponents(
                                                net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.Source.BLOCK_ENTITY)
                                                .include(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA)));
                                dropSelf(BlockRegister.VACUUM_LASER.get());
                                BlockRegister.coils().forEach(this::dropSelf);
                                BlockRegister.machineBlocks().forEach(this::dropSelf);
                                dropSelf(BlockRegister.PUMP.get());
                                dropSelf(BlockRegister.SOLAR_GENERATOR.get());
                                dropSelf(BlockRegister.PIPE_SEAL.get());
                                dropSelf(BlockRegister.FORCE_FIELD_PROJECTOR.get());
                                add(BlockRegister.AIRLOCK_DOOR.get(), createDoorTable(BlockRegister.AIRLOCK_DOOR.get()));
                                dropSelf(BlockRegister.SAW_BLADE.get());
                                dropSelf(BlockRegister.ELECTRIC_MUSHROOM.get());
                                dropSelf(BlockRegister.SEAT.get());
                                add(BlockRegister.ROCKET_FIRE.get(), noDrop());
                                add(BlockRegister.FORCE_FIELD.get(), noDrop());
                                dropSelf(BlockRegister.LAUNCHPAD.get());
                                BlockRegister.facilities().forEach(this::dropSelf);
                                dropSelf(BlockRegister.ROCKET_BUILDER.get());
                                dropSelf(BlockRegister.GUIDANCE_COMPUTER.get());
                                dropSelf(BlockRegister.LANDING_PAD.get());
                                dropSelf(BlockRegister.DOCKING_PORT.get());
                                dropSelf(BlockRegister.CO2_SCRUBBER.get());
                                dropSelf(BlockRegister.SUIT_WORKSTATION.get());
                                dropSelf(BlockRegister.OXYGEN_VENT.get());
                                dropSelf(BlockRegister.ATMOSPHERE_DETECTOR.get());
                                dropSelf(BlockRegister.INTAKE.get());
                                dropSelf(BlockRegister.DRILL.get());
                                BlockRegister.fuelTanks().forEach(this::dropSelf);
                                dropSelf(BlockRegister.NUCLEAR_CORE.get());
                                BlockRegister.rocketMotors().forEach(this::dropSelf);
                                BlockRegister.MATERIAL_BLOCKS.values().forEach(holder -> dropSelf(holder.get()));
                                dropSelf(BlockRegister.GEODE.get());
                                dropSelf(BlockRegister.SOLAR_PANEL.get());
                                dropSelf(BlockRegister.SOLAR_ARRAY_PANEL.get());
                                dropSelf(BlockRegister.STRUCTURE_TOWER.get());
                                dropSelf(BlockRegister.BLAST_BRICK.get());
                                dropSelf(BlockRegister.QUARTZ_CRUCIBLE.get());
                                // 按用户选择采用原版煤矿的精准采集/时运公式，只将产物换成木炭；不再复刻旧随机函数。
                                add(BlockRegister.CHARCOAL_LOG.get(), createOreDrop(BlockRegister.CHARCOAL_LOG.get(), Items.CHARCOAL));
                                // 对应物品尚未注册：先生成空掉落表，后续统一掉落火把物品。
                                dropOther(BlockRegister.THERMITE_TORCH.get(), BlockRegister.TORCH.get());
                                dropOther(BlockRegister.WALL_THERMITE_TORCH.get(), BlockRegister.TORCH.get());
                                dropSelf(BlockRegister.LIGHTWOOD_LOG.get());
                                dropSelf(BlockRegister.LIGHTWOOD_PLANKS.get());
                                dropSelf(BlockRegister.LIGHTWOOD_SAPLING.get());
                                for (Block block : BlockRegister.lightwoodAdditions()) {
                                    if (block == BlockRegister.LIGHTWOOD_SLAB.get()) add(block, createSlabItemTable(block));
                                    else if (block == BlockRegister.LIGHTWOOD_DOOR.get()) add(block, createDoorTable(block));
                                    else if (block == BlockRegister.LIGHTWOOD_WALL_SIGN.get()) dropOther(block, BlockRegister.LIGHTWOOD_SIGN_ITEM.get());
                                    else if (block == BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get()) dropOther(block, BlockRegister.LIGHTWOOD_HANGING_SIGN_ITEM.get());
                                    else dropSelf(block);
                                }
                                // 旧 Forge getDrops 使用 20、16、12、10 的分母；quantityDropped 的 1/100 不在该路径。
                                add(BlockRegister.LIGHTWOOD_LEAVES.get(), createLeavesDrops(
                                        BlockRegister.LIGHTWOOD_LEAVES.get(), BlockRegister.LIGHTWOOD_SAPLING.get(),
                                        1.0F / 20, 1.0F / 16, 1.0F / 12, 1.0F / 10));
                            }

                            @Override
                            protected Iterable<Block> getKnownBlocks() {
                                var blocks = new java.util.ArrayList<Block>(List.of(BlockRegister.GEODE.get(), BlockRegister.SOLAR_PANEL.get(), BlockRegister.STRUCTURE_TOWER.get(),
                                        BlockRegister.LIGHTWOOD_LOG.get(), BlockRegister.LIGHTWOOD_LEAVES.get(),
                                        BlockRegister.LIGHTWOOD_SAPLING.get(), BlockRegister.LIGHTWOOD_PLANKS.get()));
                                blocks.add(BlockRegister.BLAST_BRICK.get());
                                blocks.add(BlockRegister.SOLAR_ARRAY_PANEL.get());
                                BlockRegister.MATERIAL_BLOCKS.values().forEach(holder -> blocks.add(holder.get()));
                                blocks.addAll(BlockRegister.lightwoodAdditions());
                                blocks.add(BlockRegister.LAUNCHPAD.get());
                                blocks.addAll(BlockRegister.facilities());
                                blocks.add(BlockRegister.ROCKET_BUILDER.get());
                                blocks.add(BlockRegister.GUIDANCE_COMPUTER.get());
                                blocks.add(BlockRegister.LANDING_PAD.get());
                                blocks.add(BlockRegister.DOCKING_PORT.get());
                                blocks.add(BlockRegister.CO2_SCRUBBER.get());
                                blocks.add(BlockRegister.SUIT_WORKSTATION.get());
                                blocks.add(BlockRegister.OXYGEN_VENT.get());
                                blocks.add(BlockRegister.ATMOSPHERE_DETECTOR.get());
                                blocks.add(BlockRegister.INTAKE.get());
                                blocks.add(BlockRegister.DRILL.get());
                                blocks.addAll(BlockRegister.fuelTanks());
                                blocks.add(BlockRegister.PLATE_PRESS.get());
                                blocks.add(BlockRegister.ROCKET_FIRE.get());
                                blocks.add(BlockRegister.VACUUM_LASER.get());
                                blocks.addAll(BlockRegister.coils());
                                blocks.addAll(BlockRegister.machineBlocks());
                                blocks.add(BlockRegister.PUMP.get());
                                blocks.add(BlockRegister.SOLAR_GENERATOR.get());
                                blocks.add(BlockRegister.PIPE_SEAL.get());
                                blocks.add(BlockRegister.FLUID_TANK.get());
                                blocks.add(BlockRegister.FORCE_FIELD_PROJECTOR.get());
                                blocks.add(BlockRegister.AIRLOCK_DOOR.get());
                                blocks.add(BlockRegister.SAW_BLADE.get());
                                blocks.add(BlockRegister.ELECTRIC_MUSHROOM.get());
                                blocks.add(BlockRegister.SEAT.get());
                                blocks.add(BlockRegister.FORCE_FIELD.get());
                                blocks.add(BlockRegister.NUCLEAR_CORE.get());
                                blocks.addAll(BlockRegister.rocketMotors());
                                blocks.add(BlockRegister.CHARCOAL_LOG.get());
                                blocks.add(BlockRegister.QUARTZ_CRUCIBLE.get());
                                blocks.add(BlockRegister.THERMITE_TORCH.get());
                                blocks.add(BlockRegister.WALL_THERMITE_TORCH.get());
                                return blocks;
                            }
                        }, LootContextParamSets.BLOCK)), event.getLookupProvider()));
        event.getGenerator().addProvider(event.includeServer(), new RecipeProvider(
                event.getGenerator().getPackOutput(), event.getLookupProvider()) {
            private TagKey<Item> commonItem(String path) {
                return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
            }

            private RecipeOutput whenPresent(RecipeOutput output, TagKey<Item> tag) {
                return output.withConditions(new NotCondition(new TagEmptyCondition(tag)));
            }

            private void materialRecipes(RecipeOutput output) {
                var products = new java.util.HashMap<String, Item>();
                for (var product : ItemRegister.MATERIAL_ITEMS)
                    products.put(product.metal() + "_" + product.form(), product.item().get());
                products.put("silicon_ingot", ItemRegister.SILICON_INGOT.get());
                products.put("silicon_nugget", ItemRegister.SILICON_NUGGET.get());
                products.put("iron_ingot", Items.IRON_INGOT);
                products.put("gold_ingot", Items.GOLD_INGOT);
                products.put("copper_ingot", Items.COPPER_INGOT);
                products.put("steel_block", BlockRegister.STEEL_BLOCK.get().asItem());
                BlockRegister.MATERIAL_BLOCKS.forEach((id, block) -> products.put(id, block.get().asItem()));
                for (var part : ItemRegister.ROLLED_METALS) {
                    if (!part.form().equals("plate")) continue;
                    String metal = part.metal();
                    Item ingot = java.util.Objects.requireNonNull(products.get(metal + "_ingot"), metal);
                    var ingots = commonItem("ingots/" + metal);
                    Item dust = products.get(metal + "_dust");
                    net.minecraft.data.recipes.SimpleCookingRecipeBuilder.smelting(Ingredient.of(dust),
                            RecipeCategory.MISC, ingot, 0, 200)
                            .unlockedBy("has_dust", has(dust)).save(output, materialId(metal + "_ingot_from_dust"));
                    if (products.containsKey(metal + "_ore")) {
                        var ores = commonItem("ores/" + metal);
                        net.minecraft.data.recipes.SimpleCookingRecipeBuilder.smelting(Ingredient.of(ores),
                                RecipeCategory.MISC, ingot, 0, 200)
                                .unlockedBy("has_ore", has(ores)).save(output, materialId(metal + "_ingot_from_ore"));
                    }
                    Item rod = products.get(metal + "_rod");
                    if (rod != null) {
                        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, rod, 4)
                                .pattern("i  ").pattern(" i ").pattern("  i").define('i', ingots)
                                .unlockedBy("has_ingot", has(ingots)).save(output);
                        output.accept(materialId("lathe/" + metal + "_rod"),
                                new passplease.advancedRocketry.recipe.LatheRecipe(Ingredient.of(ingots),
                                        new net.minecraft.world.item.ItemStack(rod, 2), 300, 20), null);
                    }
                    Item gear = products.get(metal + "_gear");
                    if (gear != null)
                        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, gear)
                                .pattern("sps").pattern(" r ").pattern("sps")
                                .define('s', commonItem("rods/" + metal)).define('p', commonItem("plates/" + metal))
                                .define('r', ingots).unlockedBy("has_ingot", has(ingots)).save(output);
                    Item nugget = products.get(metal + "_nugget");
                    if (nugget != null) {
                        compact(output, nugget, ingot, metal + "_ingot_from_nuggets");
                        unpack(output, ingot, nugget, metal + "_nugget");
                    }
                    Item block = products.get(metal + "_block");
                    if (block != null) {
                        // Steel has its own tag-based recipe. Vanilla handles copper storage.
                        if (!metal.equals("steel")) compact(output, ingot, block, metal + "_block");
                        unpack(output, block, ingot, metal + "_ingot_from_block");
                    }
                }
            }

            private ResourceLocation materialId(String path) {
                return ResourceLocation.fromNamespaceAndPath(Constants.MODID, path);
            }

            private void compact(RecipeOutput output, Item small, Item large, String path) {
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, large)
                        .pattern("iii").pattern("iii").pattern("iii").define('i', small)
                        .unlockedBy("has_small", has(small)).save(output, materialId(path));
            }

            private void unpack(RecipeOutput output, Item large, Item small, String path) {
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, small, 9)
                        .requires(large).unlockedBy("has_large", has(large)).save(output, materialId(path));
            }

            private void equipmentCrafting(RecipeOutput output) {
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ELECTRIC_ARC_FURNACE.get())
                        .pattern("aga").pattern("ice").pattern("aba")
                        .define('a', Items.NETHER_BRICKS)
                        .define('g', ItemRegister.USER_INTERFACE.get())
                        .define('i', ItemRegister.ITEM_IO_CIRCUIT.get())
                        .define('e', ItemRegister.CONTROL_IO_CIRCUIT.get())
                        .define('c', BlockRegister.BLAST_BRICK.get())
                        .define('b', commonItem("ingots/copper"))
                        .unlockedBy("has_ingredient", has(Items.NETHER_BRICKS)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.PUMP.get())
                        .pattern("psp").pattern("aba").pattern("iti")
                        .define('t', commonItem("fans/steel"))
                        .define('s', ItemRegister.USER_INTERFACE.get())
                        .define('a', ItemRegister.LIQUID_IO_CIRCUIT.get())
                        .define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('p', commonItem("gears/steel"))
                        .define('i', commonItem("plates/iron"))
                        .unlockedBy("has_ingredient", has(commonItem("fans/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.CARBON_SCRUBBER_CARTRIDGE.get())
                        .pattern("xix").pattern("xix").pattern("xix")
                        .define('x', commonItem("sheets/iron"))
                        .define('i', Items.IRON_BARS)
                        .unlockedBy("has_ingredient", has(commonItem("sheets/iron"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.FORCE_FIELD_PROJECTOR.get())
                        .pattern(" c ").pattern("pdp").pattern("psp")
                        .define('c', commonItem("coils/copper"))
                        .define('s', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('p', commonItem("plates/aluminum"))
                        .define('d', commonItem("gems/dilithium"))
                        .unlockedBy("has_ingredient", has(commonItem("coils/copper"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.FLUID_TANK.get())
                        .pattern("tgt").pattern("tgt").pattern("tgt")
                        .define('t', ItemRegister.SUPER_HIGH_PRESSURE_TANK.get())
                        .define('g', commonItem("glass_panes/colorless"))
                        .unlockedBy("has_ingredient", has(ItemRegister.SUPER_HIGH_PRESSURE_TANK.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ATMOSPHERE_DETECTOR.get())
                        .pattern("pip").pattern("gbf").pattern("pcp")
                        .define('c', ItemRegister.BASIC_CIRCUIT.get())
                        .define('i', ItemRegister.USER_INTERFACE.get())
                        .define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('p', commonItem("plates/steel"))
                        .define('f', commonItem("fans/steel"))
                        .define('g', Items.IRON_BARS)
                        .unlockedBy("has_ingredient", has(ItemRegister.BASIC_CIRCUIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.CO2_SCRUBBER.get())
                        .pattern("bfb").pattern("bmb").pattern("btb")
                        .define('f', commonItem("fans/steel"))
                        .define('b', Items.IRON_BARS)
                        .define('m', commonItem("motors"))
                        .define('t', commonItem("ingots/carbon"))
                        .unlockedBy("has_ingredient", has(commonItem("fans/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.OXYGEN_VENT.get())
                        .pattern("bfb").pattern("bmb").pattern("btb")
                        .define('f', commonItem("fans/steel"))
                        .define('b', Items.IRON_BARS)
                        .define('m', commonItem("motors"))
                        .define('t', BlockRegister.FUEL_TANK.get())
                        .unlockedBy("has_ingredient", has(commonItem("fans/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.PIPE_SEAL.get())
                        .pattern(" c ").pattern("csc").pattern(" c ")
                        .define('s', commonItem("rods/iron"))
                        .define('c', Items.CLAY_BALL)
                        .unlockedBy("has_ingredient", has(commonItem("rods/iron"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.AIRLOCK_DOOR_ITEM.get())
                        .pattern("pp").pattern("pp").pattern("pp")
                        .define('p', commonItem("plates/steel"))
                        .unlockedBy("has_ingredient", has(commonItem("plates/steel"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.SOLAR_GENERATOR.get())
                        .requires(commonItem("batteries/basic"))
                        .requires(BlockRegister.SOLAR_PANEL.get())
                        .requires(BlockRegister.ENERGY_INPUT_PORT.get())
                        .unlockedBy("has_ingredient", has(commonItem("batteries/basic"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.VACUUM_LASER.get())
                        .pattern(" l ").pattern("pcp").pattern("psp")
                        .define('c', net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false,
                                net.minecraft.core.component.DataComponents.BLOCK_STATE,
                                new net.minecraft.world.item.component.BlockItemStateProperties(java.util.Map.of("type", "ruby")),
                                BlockRegister.CRYSTAL_ITEM.get()))
                        .define('s', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('p', commonItem("plates/aluminum"))
                        .define('l', BlockRegister.LENS.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.STRUCTURE_BLOCK.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.PLATE_PRESS.get())
                        .pattern(" a ").pattern("iii")
                        .define('a', Items.PISTON)
                        .define('i', commonItem("ingots/iron"))
                        .unlockedBy("has_ingredient", has(Items.PISTON)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SEAT.get())
                        .pattern("xsx")
                        .define('x', ItemTags.WOOL)
                        .define('s', commonItem("plates/steel"))
                        .unlockedBy("has_ingredient", has(ItemTags.WOOL)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.INTAKE.get())
                        .pattern("rhr").pattern("hbh").pattern("rhr")
                        .define('h', Items.HOPPER)
                        .define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('r', commonItem("rods/titanium"))
                        .unlockedBy("has_ingredient", has(Items.HOPPER)).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.DRILL.get())
                        .requires(BlockRegister.STRUCTURE_BLOCK.get())
                        .requires(Items.IRON_PICKAXE)
                        .unlockedBy("has_ingredient", has(BlockRegister.STRUCTURE_BLOCK.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.CIRCLE_LIGHT.get())
                        .pattern("p  ").pattern(" l ")
                        .define('p', commonItem("sheets/iron"))
                        .define('l', Items.GLOWSTONE)
                        .unlockedBy("has_ingredient", has(commonItem("sheets/iron"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.CONCRETE.get(), 16)
                        .requires(ItemTags.SAND)
                        .requires(Items.GRAVEL)
                        .requires(Items.WATER_BUCKET)
                        .unlockedBy("has_ingredient", has(ItemTags.SAND)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.FUEL_TANK.get())
                        .pattern("s s").pattern("p p").pattern("sSs")
                        .define('s', commonItem("rods/steel"))
                        .define('S', commonItem("sheets/steel"))
                        .define('p', commonItem("plates/steel"))
                        .unlockedBy("has_ingredient", has(commonItem("rods/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.BIPROPELLANT_FUEL_TANK.get())
                        .pattern("s s").pattern("pSp").pattern("s s")
                        .define('s', commonItem("rods/steel"))
                        .define('S', commonItem("sheets/steel"))
                        .define('p', commonItem("plates/steel"))
                        .unlockedBy("has_ingredient", has(commonItem("rods/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.OXIDIZER_FUEL_TANK.get())
                        .pattern("sSs").pattern("p p").pattern("s s")
                        .define('s', commonItem("rods/steel"))
                        .define('S', commonItem("sheets/steel"))
                        .define('p', commonItem("plates/steel"))
                        .unlockedBy("has_ingredient", has(commonItem("rods/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.NUCLEAR_FUEL_TANK.get())
                        .pattern("s s").pattern("pSp").pattern("s s")
                        .define('s', commonItem("rods/steel"))
                        .define('S', commonItem("sheets/titanium"))
                        .define('p', commonItem("plates/titanium"))
                        .unlockedBy("has_ingredient", has(commonItem("rods/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SAW_BLADE.get())
                        .pattern("s s").pattern("pbp").pattern("p p")
                        .define('s', commonItem("rods/iron"))
                        .define('p', commonItem("plates/iron"))
                        .define('b', ItemRegister.IRON_SAW_BLADE.get())
                        .unlockedBy("has_ingredient", has(commonItem("rods/iron"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ADVANCED_BIPROPELLANT_ROCKET_MOTOR.get())
                        .pattern("sss").pattern(" t ").pattern("t t")
                        .define('s', commonItem("ingots/titanium_iridium"))
                        .define('t', commonItem("plates/titanium_aluminide"))
                        .unlockedBy("has_ingredient", has(commonItem("ingots/titanium_iridium"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ADVANCED_ROCKET_MOTOR.get())
                        .pattern("sss").pattern(" t ").pattern("t t")
                        .define('s', commonItem("ingots/titanium_aluminide"))
                        .define('t', commonItem("plates/titanium_iridium"))
                        .unlockedBy("has_ingredient", has(commonItem("ingots/titanium_aluminide"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.BIPROPELLANT_ROCKET_MOTOR.get())
                        .pattern("sss").pattern(" t ").pattern("t t")
                        .define('s', commonItem("ingots/titanium"))
                        .define('t', commonItem("plates/steel"))
                        .unlockedBy("has_ingredient", has(commonItem("ingots/titanium"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ROCKET_MOTOR.get())
                        .pattern("sss").pattern(" t ").pattern("t t")
                        .define('s', commonItem("ingots/steel"))
                        .define('t', commonItem("plates/titanium"))
                        .unlockedBy("has_ingredient", has(commonItem("ingots/steel"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.NUCLEAR_ROCKET_MOTOR.get())
                        .pattern("sss").pattern("tdt").pattern("t t")
                        .define('s', commonItem("ingots/titanium_iridium"))
                        .define('t', commonItem("plates/titanium_aluminide"))
                        .define('d', commonItem("gems/dilithium"))
                        .unlockedBy("has_ingredient", has(commonItem("ingots/titanium_iridium"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.ASTEROID_CHIP.get())
                        .requires(ItemRegister.DATA_UNIT.get())
                        .requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .unlockedBy("has_ingredient", has(ItemRegister.DATA_UNIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.BASIC_SOLAR_PANEL.get())
                        .pattern("xxx").pattern("yyy").pattern("zzz")
                        .define('x', commonItem("dusts/redstone"))
                        .define('y', commonItem("dusts/glowstone"))
                        .define('z', commonItem("plates/gold"))
                        .unlockedBy("has_ingredient", has(commonItem("dusts/redstone"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.LARGE_SOLAR_PANEL.get())
                        .requires(ItemRegister.BASIC_SOLAR_PANEL.get())
                        .requires(ItemRegister.BASIC_SOLAR_PANEL.get())
                        .requires(ItemRegister.BASIC_SOLAR_PANEL.get())
                        .requires(ItemRegister.BASIC_SOLAR_PANEL.get())
                        .requires(ItemRegister.BASIC_SOLAR_PANEL.get())
                        .requires(ItemRegister.BASIC_SOLAR_PANEL.get())
                        .unlockedBy("has_ingredient", has(ItemRegister.BASIC_SOLAR_PANEL.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.SEAL_DETECTOR.get())
                        .pattern("tgt").pattern(" f ").pattern(" c ")
                        .define('t', Items.REDSTONE_TORCH)
                        .define('c', Items.COMPARATOR)
                        .define('g', commonItem("glass_panes"))
                        .define('f', commonItem("fans/steel"))
                        .unlockedBy("has_ingredient", has(Items.REDSTONE_TORCH)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.IRON_SAW_BLADE.get())
                        .pattern(" s ").pattern("sps").pattern(" s ")
                        .define('s', commonItem("rods/iron"))
                        .define('p', commonItem("plates/iron"))
                        .unlockedBy("has_ingredient", has(commonItem("rods/iron"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.CARBON_BRICK.get())
                        .requires(Items.CHARCOAL)
                        .requires(Items.CHARCOAL)
                        .requires(Items.CHARCOAL)
                        .requires(Items.CHARCOAL)
                        .requires(Items.CHARCOAL)
                        .requires(Items.CHARCOAL)
                        .unlockedBy("has_ingredient", has(Items.CHARCOAL)).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.THERMITE.get(), 3)
                        .requires(commonItem("dusts/aluminum"))
                        .requires(commonItem("dusts/iron"))
                        .requires(commonItem("dusts/iron"))
                        .unlockedBy("has_ingredient", has(commonItem("dusts/aluminum"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.TORCH.get(), 4)
                        .requires(Items.STICK)
                        .requires(ItemRegister.THERMITE.get())
                        .unlockedBy("has_ingredient", has(Items.STICK)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.JACKHAMMER.get())
                        .pattern(" pt").pattern("imp").pattern("di ")
                        .define('d', commonItem("gems/diamond"))
                        .define('t', commonItem("rods/titanium"))
                        .define('i', commonItem("rods/iron"))
                        .define('p', commonItem("plates/aluminum"))
                        .define('m', commonItem("motors"))
                        .unlockedBy("has_ingredient", has(commonItem("gems/diamond"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.SATELLITE.get())
                        .pattern("sss").pattern("rcr").pattern("sss")
                        .define('c', ItemRegister.CONTROL_IO_CIRCUIT.get())
                        .define('s', commonItem("sheets/aluminum"))
                        .define('r', commonItem("rods/titanium"))
                        .unlockedBy("has_ingredient", has(ItemRegister.CONTROL_IO_CIRCUIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.MICROWAVE_TRANSMITTER.get())
                        .pattern("owo").pattern("rpr")
                        .define('o', ItemRegister.LENS.get())
                        .define('w', ItemRegister.TRACKING_CIRCUIT.get())
                        .define('p', ItemRegister.BASIC_CIRCUIT.get())
                        .define('r', ItemRegister.WAFER.get())
                        .unlockedBy("has_ingredient", has(ItemRegister.LENS.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.SPACE_HELMET.get())
                        .pattern("prp").pattern("rgr").pattern("www")
                        .define('w', ItemTags.WOOL)
                        .define('g', commonItem("glass_panes/colorless"))
                        .define('r', commonItem("rods/iron"))
                        .define('p', commonItem("plates/iron"))
                        .unlockedBy("has_ingredient", has(ItemTags.WOOL)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.SPACE_CHESTPLATE.get())
                        .pattern("wrw").pattern("wtw").pattern("wfw")
                        .define('w', ItemTags.WOOL)
                        .define('t', BlockRegister.FUEL_TANK.get())
                        .define('r', commonItem("rods/iron"))
                        .define('f', commonItem("fans/steel"))
                        .unlockedBy("has_ingredient", has(ItemTags.WOOL)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.SPACE_LEGGINGS.get())
                        .pattern("wrw").pattern("w w").pattern("w w")
                        .define('w', ItemTags.WOOL)
                        .define('r', commonItem("rods/iron"))
                        .unlockedBy("has_ingredient", has(ItemTags.WOOL)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.SPACE_BOOTS.get())
                        .pattern(" r ").pattern("w w").pattern("p p")
                        .define('w', ItemTags.WOOL)
                        .define('p', commonItem("plates/iron"))
                        .define('r', commonItem("rods/iron"))
                        .unlockedBy("has_ingredient", has(ItemTags.WOOL)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.ADVANCED_BATTERY.get())
                        .pattern("bpb").pattern("bpb")
                        .define('b', ItemRegister.BASIC_BATTERY.get())
                        .define('p', commonItem("plates/copper"))
                        .unlockedBy("has_ingredient", has(ItemRegister.BASIC_BATTERY.get())).save(output);
            }

            private void machineCrafting(RecipeOutput output) {
                equipmentCrafting(output);
                var ironRod = commonItem("rods/iron");
                var ironPlate = commonItem("plates/iron");
                var steelPlate = commonItem("plates/steel");
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.HOVERCRAFT.get())
                        .pattern("bib").pattern("csc").pattern("e e")
                        .define('b', ItemRegister.ADVANCED_BATTERY.get()).define('i', commonItem("user_interfaces"))
                        .define('c', commonItem("gems/dilithium")).define('s', BlockRegister.STRUCTURE_TOWER.get())
                        .define('e', BlockRegister.ROCKET_MOTOR.get())
                        .unlockedBy("has_motor", has(BlockRegister.ROCKET_MOTOR.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.JETPACK.get())
                        .pattern("cpc").pattern("lsl").pattern("f f")
                        .define('c', Ingredient.of(ItemRegister.LOW_PRESSURE_TANK.get(), ItemRegister.PRESSURE_TANK.get(),
                                ItemRegister.HIGH_PRESSURE_TANK.get(), ItemRegister.SUPER_HIGH_PRESSURE_TANK.get()))
                        .define('p', steelPlate).define('l', Items.LEVER).define('s', Items.STRING).define('f', Items.FIRE_CHARGE)
                        .unlockedBy("has_steel_plate", has(steelPlate)).save(whenPresent(output, steelPlate));
                var steelRod = commonItem("rods/steel");
                var steelGear = commonItem("gears/steel");
                var redstone = commonItem("dusts/redstone");
                var structure = BlockRegister.STRUCTURE_BLOCK.get();
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SUIT_WORKSTATION.get())
                        .pattern("c").pattern("b")
                        .define('c', Items.CRAFTING_TABLE).define('b', structure)
                        .unlockedBy("has_structure_block", has(structure)).save(output);
                var screen = commonItem("user_interfaces");
                var control = ItemRegister.CONTROL_IO_CIRCUIT.get();
                var io = ItemRegister.ITEM_IO_CIRCUIT.get();
                var liquid = ItemRegister.LIQUID_IO_CIRCUIT.get();

                var concrete = Ingredient.of(Items.WHITE_CONCRETE, Items.ORANGE_CONCRETE, Items.MAGENTA_CONCRETE,
                        Items.LIGHT_BLUE_CONCRETE, Items.YELLOW_CONCRETE, Items.LIME_CONCRETE, Items.PINK_CONCRETE,
                        Items.GRAY_CONCRETE, Items.LIGHT_GRAY_CONCRETE, Items.CYAN_CONCRETE, Items.PURPLE_CONCRETE,
                        Items.BLUE_CONCRETE, Items.BROWN_CONCRETE, Items.GREEN_CONCRETE, Items.RED_CONCRETE, Items.BLACK_CONCRETE);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.LAUNCHPAD.get())
                        .requires(concrete).requires(commonItem("dyes/black")).requires(commonItem("dyes/yellow"))
                        .unlockedBy("has_black_dye", has(commonItem("dyes/black"))).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.LANDING_PAD.get())
                        .requires(concrete).requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .unlockedBy("has_tracking_circuit", has(ItemRegister.TRACKING_CIRCUIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.STRUCTURE_TOWER.get(), 8)
                        .pattern("xxx").pattern(" x ").pattern("xxx").define('x', steelRod)
                        .unlockedBy("has_steel_rod", has(steelRod)).save(whenPresent(output, steelRod));
                var titaniumPlate = commonItem("plates/titanium");
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.GUIDANCE_COMPUTER.get())
                        .pattern("ctc").pattern("rbr").pattern("crc")
                        .define('c', ItemRegister.TRACKING_CIRCUIT.get()).define('t', titaniumPlate)
                        .define('r', redstone).define('b', structure)
                        .unlockedBy("has_structure_block", has(structure)).save(whenPresent(output, titaniumPlate));
                var basicChip = ItemRegister.BASIC_CIRCUIT.get();
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.SATELLITE_CHIP.get())
                        .requires(basicChip).unlockedBy("has_basic_circuit", has(basicChip)).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.PLANET_CHIP.get())
                        .requires(basicChip, 2).requires(ItemRegister.SATELLITE_CHIP.get())
                        .unlockedBy("has_basic_circuit", has(basicChip)).save(output);
                var titaniumRod = commonItem("rods/titanium");
                var titaniumGear = commonItem("gears/titanium");
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.OPTICAL_SENSOR.get())
                        .pattern("ppp").pattern(" g ").pattern(" l ")
                        .define('p', commonItem("glass_panes")).define('g', commonItem("dusts/glowstone"))
                        .define('l', commonItem("plates/gold"))
                        .unlockedBy("has_gold_plate", has(commonItem("plates/gold"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.COMPOSITION_SENSOR.get())
                        .pattern("owo").pattern("rpr")
                        .define('o', ItemRegister.OPTICAL_SENSOR.get()).define('w', ItemRegister.TRACKING_CIRCUIT.get())
                        .define('p', ItemRegister.BASIC_CIRCUIT.get()).define('r', ItemRegister.WAFER.get())
                        .unlockedBy("has_sensor", has(ItemRegister.OPTICAL_SENSOR.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.MASS_DETECTOR.get())
                        .pattern("owo").pattern("rpr")
                        .define('o', ItemRegister.OPTICAL_SENSOR.get()).define('w', commonItem("gems/dilithium"))
                        .define('p', ItemRegister.BASIC_CIRCUIT.get()).define('r', ItemRegister.WAFER.get())
                        .unlockedBy("has_sensor", has(ItemRegister.OPTICAL_SENSOR.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.ORE_MAPPER.get())
                        .pattern(" r ").pattern("sss").pattern("cwc")
                        .define('r', commonItem("rods/copper")).define('s', commonItem("sheets/iron"))
                        .define('c', ItemRegister.TRACKING_CIRCUIT.get()).define('w', ItemRegister.ORE_SCANNER_TOOL.get())
                        .unlockedBy("has_scanner", has(ItemRegister.ORE_SCANNER_TOOL.get()))
                        .save(whenPresent(output, commonItem("rods/copper")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.OXYGEN_CHARGER.get())
                        .pattern("fif").pattern("tbt").pattern("pcp")
                        .define('f', commonItem("fans/steel")).define('i', commonItem("user_interfaces"))
                        .define('t', BlockRegister.FUEL_TANK.get()).define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('p', commonItem("plates/steel")).define('c', Items.HEAVY_WEIGHTED_PRESSURE_PLATE)
                        .unlockedBy("has_tank", has(BlockRegister.FUEL_TANK.get()))
                        .save(whenPresent(output, commonItem("plates/steel")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.DATA_BUS.get())
                        .pattern("m").pattern("c")
                        .define('m', BlockRegister.STRUCTURE_BLOCK.get()).define('c', ItemRegister.DATA_UNIT.get())
                        .unlockedBy("has_unit", has(ItemRegister.DATA_UNIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.WIRELESS.get(), 4)
                        .pattern("ggg").pattern(" d ").pattern("ggg")
                        .define('d', ItemRegister.DATA_UNIT.get()).define('g', Tags.Items.GLASS_PANES_COLORLESS)
                        .unlockedBy("has_unit", has(ItemRegister.DATA_UNIT.get()))
                        .save(whenPresent(output, Tags.Items.GLASS_PANES_COLORLESS));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SATELLITE_TERMINAL.get())
                        .pattern("oso").pattern("cbc").pattern("rpr")
                        .define('o', ItemRegister.OPTICAL_SENSOR.get()).define('s', commonItem("user_interfaces"))
                        .define('c', commonItem("rods/copper")).define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('r', Items.REPEATER).define('p', commonItem("batteries/basic"))
                        .unlockedBy("has_sensor", has(ItemRegister.OPTICAL_SENSOR.get()))
                        .save(whenPresent(output, commonItem("rods/copper")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.HOLOGRAM.get())
                        .pattern("cpc").pattern("lbl").pattern("coc")
                        .define('c', ItemRegister.TRACKING_CIRCUIT.get()).define('p', Items.STONE_BUTTON)
                        .define('l', Items.LEVER).define('b', BlockRegister.GUIDANCE_COMPUTER.get())
                        .define('o', ItemRegister.COMPOSITION_SENSOR.get())
                        .unlockedBy("has_computer", has(BlockRegister.GUIDANCE_COMPUTER.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.ORE_SCANNER_TOOL.get())
                        .pattern("ial").pattern("bgb")
                        .define('i', ItemRegister.ADVANCED_CIRCUIT.get()).define('a', ItemRegister.ADVANCED_CIRCUIT.get())
                        .define('l', Items.LEVER).define('b', commonItem("batteries/basic"))
                        .define('g', commonItem("user_interfaces"))
                        .unlockedBy("has_circuit", has(ItemRegister.ADVANCED_CIRCUIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get())
                        .pattern("gdg").pattern("dad").pattern("rdr")
                        .define('g', commonItem("gears/titanium_aluminide"))
                        .define('r', commonItem("rods/titanium_aluminide"))
                        .define('d', ItemRegister.DILITHIUM_DUST.get())
                        .define('a', BlockRegister.ROCKET_BUILDER.get())
                        .unlockedBy("has_rocket_builder", has(BlockRegister.ROCKET_BUILDER.get()))
                        .save(whenPresent(whenPresent(output, commonItem("gears/titanium_aluminide")),
                                commonItem("rods/titanium_aluminide")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ROCKET_BUILDER.get())
                        .pattern("sgs").pattern("cbc").pattern("tdt")
                        .define('s', titaniumRod).define('g', screen).define('c', control)
                        .define('b', structure).define('t', titaniumGear).define('d', concrete)
                        .unlockedBy("has_structure_block", has(structure))
                        .save(whenPresent(whenPresent(output, titaniumRod), titaniumGear));

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.USER_INTERFACE.get())
                        .pattern("lrl").pattern("fgf")
                        .define('l', commonItem("dyes/lime")).define('r', redstone)
                        .define('f', commonItem("dusts/glowstone")).define('g', Items.GLASS_PANE)
                        .unlockedBy("has_glass_pane", has(Items.GLASS_PANE)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, structure, 16)
                        .pattern("xpx").pattern("p p").pattern("xpx")
                        .define('x', ironRod).define('p', ironPlate)
                        .unlockedBy("has_iron_plate", has(ironPlate)).save(output);

                // These workbench recipes make the first assembler possible.
                circuit(output, control, commonItem("dusts/copper"));
                circuit(output, io, commonItem("dusts/gold"));
                circuit(output, liquid, commonItem("gems/lapis"));

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.MOTOR.get())
                        .pattern(" cp").pattern("rrp").pattern(" cp")
                        .define('c', BlockRegister.COPPER_COIL.get()).define('p', steelPlate).define('r', steelRod)
                        .unlockedBy("has_steel_rod", has(steelRod)).save(whenPresent(output, steelRod));
                ports(output, Items.CHEST, BlockRegister.ITEM_INPUT_PORT.get(), BlockRegister.ITEM_OUTPUT_PORT.get());
                ports(output, Items.BUCKET, BlockRegister.FLUID_INPUT_PORT.get(), BlockRegister.FLUID_OUTPUT_PORT.get());
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ITEM_INPUT_PORT.get())
                        .requires(BlockRegister.ITEM_OUTPUT_PORT.get())
                        .unlockedBy("has_output_port", has(BlockRegister.ITEM_OUTPUT_PORT.get()))
                        .save(output, ResourceLocation.fromNamespaceAndPath(Constants.MODID, "item_input_port_from_output"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ITEM_OUTPUT_PORT.get())
                        .requires(BlockRegister.ITEM_INPUT_PORT.get())
                        .unlockedBy("has_input_port", has(BlockRegister.ITEM_INPUT_PORT.get()))
                        .save(output, ResourceLocation.fromNamespaceAndPath(Constants.MODID, "item_output_port_from_input"));

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.BASIC_BATTERY.get(), 4)
                        .pattern(" c ").pattern("prp").pattern("prp")
                        .define('c', ironRod).define('p', commonItem("plates/tin")).define('r', redstone)
                        .unlockedBy("has_iron_rod", has(ironRod)).save(output);
                var battery = commonItem("batteries/basic");
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ENERGY_INPUT_PORT.get())
                        .pattern(" x ").pattern("xsx").pattern(" x ")
                        .define('x', battery).define('s', structure)
                        .unlockedBy("has_battery", has(battery)).save(whenPresent(output, battery));

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.STEEL_FAN.get())
                        .pattern("p p").pattern(" r ").pattern("p p")
                        .define('p', steelPlate).define('r', steelRod)
                        .unlockedBy("has_steel_plate", has(steelPlate)).save(whenPresent(output, steelRod));
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, BlockRegister.ADVANCED_STRUCTURE_BLOCK.get(), 16)
                        .pattern("rpr").pattern("p p").pattern("rpr")
                        .define('p', commonItem("plates/titanium")).define('r', commonItem("rods/titanium"))
                        .unlockedBy("has_titanium_plate", has(commonItem("plates/titanium"))).save(whenPresent(output, commonItem("rods/titanium")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SATELLITE_BUILDER.get())
                        .pattern("dht").pattern("cbc").pattern("mas")
                        .define('d', ItemRegister.DATA_UNIT.get()).define('h', Items.HOPPER).define('t', titaniumPlate)
                        .define('c', basicChip).define('b', structure)
                        .define('m', Ingredient.of(BlockRegister.MOTOR.get(), BlockRegister.ADVANCED_MOTOR.get(),
                                BlockRegister.ENHANCED_MOTOR.get(), BlockRegister.ELITE_MOTOR.get()))
                        .define('a', Items.ANVIL).define('s', BlockRegister.SAW_BLADE.get())
                        .unlockedBy("has_structure_block", has(structure)).save(whenPresent(output, titaniumPlate));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.PLANET_ANALYSER.get())
                        .pattern("tst").pattern("pbp").pattern("cpc")
                        .define('t', ItemRegister.TRACKING_CIRCUIT.get()).define('s', screen)
                        .define('p', commonItem("plates/tin")).define('b', structure)
                        .define('c', ItemRegister.PLANET_CHIP.get())
                        .unlockedBy("has_structure_block", has(structure)).save(whenPresent(output, commonItem("plates/tin")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.OBSERVATORY.get())
                        .pattern("gug").pattern(" b ").pattern("rrr")
                        .define('g', Tags.Items.GLASS_PANES_COLORLESS).define('u', screen)
                        .define('b', structure).define('r', ironRod)
                        .unlockedBy("has_structure_block", has(structure)).save(whenPresent(output, ironRod));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ADVANCED_MOTOR.get())
                        .pattern(" cp").pattern("rrp").pattern(" cp")
                        .define('c', BlockRegister.GOLD_COIL.get()).define('p', commonItem("plates/steel"))
                        .define('r', commonItem("rods/steel"))
                        .unlockedBy("has_coil", has(BlockRegister.GOLD_COIL.get()))
                        .save(whenPresent(whenPresent(output, commonItem("plates/steel")), commonItem("rods/steel")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ENHANCED_MOTOR.get())
                        .pattern(" cp").pattern("rrp").pattern(" cp")
                        .define('c', BlockRegister.ALUMINUM_COIL.get()).define('p', commonItem("plates/titanium"))
                        .define('r', commonItem("rods/titanium"))
                        .unlockedBy("has_coil", has(BlockRegister.ALUMINUM_COIL.get()))
                        .save(whenPresent(whenPresent(output, commonItem("plates/titanium")), commonItem("rods/titanium")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ELITE_MOTOR.get())
                        .pattern(" cp").pattern("rrp").pattern(" cp")
                        .define('c', BlockRegister.TITANIUM_COIL.get()).define('p', commonItem("plates/iridium"))
                        .define('r', commonItem("rods/iridium"))
                        .unlockedBy("has_coil", has(BlockRegister.TITANIUM_COIL.get()))
                        .save(whenPresent(whenPresent(output, commonItem("plates/iridium")), commonItem("rods/iridium")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.BEACON.get())
                        .pattern(" c ").pattern("dbt").pattern("scs")
                        .define('d', control)
                        .define('t', ItemRegister.TRACKING_CIRCUIT.get())
                        .define('b', structure)
                        .define('c', BlockRegister.COPPER_COIL.get())
                        .define('s', commonItem("sheets/iron"))
                        .unlockedBy("has_iron_sheet", has(commonItem("sheets/iron"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.WARP_CORE.get())
                        .pattern("gcg").pattern("pbp").pattern("gcg")
                        .define('c', ItemRegister.ADVANCED_CIRCUIT.get())
                        .define('b', BlockRegister.COPPER_COIL.get())
                        .define('p', steelPlate)
                        .define('g', titaniumPlate)
                        .unlockedBy("has_titanium_plate", has(titaniumPlate)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.BIOME_SCANNER.get())
                        .pattern("plp").pattern("bsb").pattern("ppp")
                        .define('l', ItemRegister.BIOME_CHANGER_SATELLITE.get())
                        .define('s', structure)
                        .define('p', commonItem("plates/tin"))
                        .define('b', battery)
                        .unlockedBy("has_battery", has(battery)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.TERRAFORMER.get())
                        .pattern("gdg").pattern("lac").pattern("gbg")
                        .define('c', control)
                        .define('l', liquid)
                        .define('d', commonItem("gems/dilithium"))
                        .define('g', commonItem("gears/titanium_aluminide"))
                        .define('b', battery)
                        .define('a', BlockRegister.ADVANCED_STRUCTURE_BLOCK.get())
                        .unlockedBy("has_advanced_structure_block", has(BlockRegister.ADVANCED_STRUCTURE_BLOCK.get())).save(whenPresent(output, commonItem("gears/titanium_aluminide")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.MICROWAVE_RECEIVER.get())
                        .pattern("ggg").pattern("tbc").pattern("aoa")
                        .define('g', commonItem("plates/gold"))
                        .define('t', ItemRegister.TRACKING_CIRCUIT.get())
                        .define('c', control)
                        .define('b', structure)
                        .define('a', ItemRegister.ADVANCED_CIRCUIT.get())
                        .define('o', ItemRegister.OPTICAL_SENSOR.get())
                        .unlockedBy("has_optical_sensor", has(ItemRegister.OPTICAL_SENSOR.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.GRAVITY_MACHINE.get())
                        .pattern("sds").pattern("sws")
                        .define('d', ItemRegister.MASS_DETECTOR.get())
                        .define('w', BlockRegister.WARP_CORE.get())
                        .define('s', commonItem("sheets/titanium"))
                        .unlockedBy("has_titanium_sheet", has(commonItem("sheets/titanium"))).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, BlockRegister.SOLAR_PANEL.get())
                        .pattern("rrr").pattern("gbg").pattern("ppp")
                        .define('r', redstone).define('g', commonItem("dusts/glowstone"))
                        .define('p', commonItem("plates/gold")).define('b', structure)
                        .unlockedBy("has_structure", has(structure)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SOLAR_ARRAY.get())
                        .pattern("rur").pattern("gbg").pattern("rrr")
                        .define('r', ironRod).define('u', screen).define('g', commonItem("glass_panes"))
                        .define('b', structure).unlockedBy("has_interface", has(screen)).save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ALTITUDE_CONTROLLER.get())
                        .requires(BlockRegister.STRUCTURE_BLOCK.get())
                        .requires(ItemRegister.BASIC_CIRCUIT.get())
                        .requires(commonItem("user_interfaces"))
                        .unlockedBy("has_ingredient", has(BlockRegister.STRUCTURE_BLOCK.get()))
                        .save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.GRAVITY_CONTROLLER.get())
                        .requires(BlockRegister.STRUCTURE_BLOCK.get())
                        .requires(Items.PISTON)
                        .requires(Items.REDSTONE_BLOCK)
                        .unlockedBy("has_ingredient", has(BlockRegister.STRUCTURE_BLOCK.get()))
                        .save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ORIENTATION_CONTROLLER.get())
                        .requires(BlockRegister.STRUCTURE_BLOCK.get())
                        .requires(Items.COMPASS)
                        .requires(commonItem("user_interfaces"))
                        .unlockedBy("has_ingredient", has(BlockRegister.STRUCTURE_BLOCK.get()))
                        .save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.WARP_MONITOR.get())
                        .pattern("pip").pattern("obo").pattern("pcp")
                        .define('c', ItemRegister.ADVANCED_CIRCUIT.get())
                        .define('i', commonItem("user_interfaces"))
                        .define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('p', commonItem("plates/steel"))
                        .define('o', ItemRegister.CONTROL_IO_CIRCUIT.get())
                        .unlockedBy("has_ingredient", has(ItemRegister.ADVANCED_CIRCUIT.get()))
                        .save(whenPresent(output, commonItem("plates/steel")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.STATION_BUILDER.get())
                        .pattern("udg").pattern("dsd").pattern("ada")
                        .define('a', ItemRegister.ADVANCED_CIRCUIT.get())
                        .define('u', commonItem("user_interfaces"))
                        .define('s', BlockRegister.ROCKET_BUILDER.get())
                        .define('d', ItemRegister.DILITHIUM_DUST.get())
                        .define('g', commonItem("gears/titanium"))
                        .unlockedBy("has_ingredient", has(ItemRegister.ADVANCED_CIRCUIT.get()))
                        .save(whenPresent(output, commonItem("gears/titanium")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SATELLITE_BAY.get())
                        .pattern(" x ").pattern("xmx").pattern(" x ")
                        .define('x', commonItem("rods/titanium"))
                        .define('m', BlockRegister.STRUCTURE_BLOCK.get())
                        .unlockedBy("has_ingredient", has(commonItem("rods/titanium")))
                        .save(whenPresent(output, commonItem("rods/titanium")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.FUELING_STATION.get())
                        .pattern("bgb").pattern("lbf").pattern("ppp")
                        .define('g', commonItem("user_interfaces"))
                        .define('l', ItemRegister.LIQUID_IO_CIRCUIT.get())
                        .define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('f', commonItem("fans/steel"))
                        .define('p', commonItem("plates/tin"))
                        .unlockedBy("has_ingredient", has(commonItem("user_interfaces")))
                        .save(whenPresent(whenPresent(output, commonItem("fans/steel")), commonItem("plates/tin")));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.MONITORING_STATION.get())
                        .pattern("coc").pattern("cbc").pattern("cpc")
                        .define('o', ItemRegister.OPTICAL_SENSOR.get())
                        .define('b', BlockRegister.STRUCTURE_BLOCK.get())
                        .define('c', commonItem("rods/copper"))
                        .define('p', commonItem("batteries/basic"))
                        .unlockedBy("has_ingredient", has(ItemRegister.OPTICAL_SENSOR.get()))
                        .save(whenPresent(output, commonItem("rods/copper")));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_LOADER.get())
                        .requires(BlockRegister.ITEM_INPUT_PORT.get())
                        .requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.ITEM_INPUT_PORT.get()))
                        .save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_UNLOADER.get())
                        .requires(BlockRegister.ITEM_OUTPUT_PORT.get())
                        .requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.ITEM_OUTPUT_PORT.get()))
                        .save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_FLUID_LOADER.get())
                        .requires(BlockRegister.FLUID_INPUT_PORT.get())
                        .requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.FLUID_INPUT_PORT.get()))
                        .save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_FLUID_UNLOADER.get())
                        .requires(BlockRegister.FLUID_OUTPUT_PORT.get())
                        .requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.FLUID_OUTPUT_PORT.get()))
                        .save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.GUIDANCE_HATCH.get())
                        .pattern(" z ").pattern("xmx").pattern(" z ")
                        .define('x', commonItem("rods/copper"))
                        .define('z', ItemRegister.CONTROL_IO_CIRCUIT.get())
                        .define('m', BlockRegister.STRUCTURE_BLOCK.get())
                        .unlockedBy("has_ingredient", has(commonItem("rods/copper")))
                        .save(whenPresent(output, commonItem("rods/copper")));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_LOADER.get())
                        .requires(BlockRegister.ROCKET_UNLOADER.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.ROCKET_UNLOADER.get()))
                        .save(output, ResourceLocation.parse("advancedrocketry:rocketloader2"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_UNLOADER.get())
                        .requires(BlockRegister.ROCKET_LOADER.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.ROCKET_LOADER.get()))
                        .save(output, ResourceLocation.parse("advancedrocketry:rocketunloader2"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_FLUID_LOADER.get())
                        .requires(BlockRegister.ROCKET_FLUID_UNLOADER.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.ROCKET_FLUID_UNLOADER.get()))
                        .save(output, ResourceLocation.parse("advancedrocketry:rocketfluidloader2"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.ROCKET_FLUID_UNLOADER.get())
                        .requires(BlockRegister.ROCKET_FLUID_LOADER.get())
                        .unlockedBy("has_ingredient", has(BlockRegister.ROCKET_FLUID_LOADER.get()))
                        .save(output, ResourceLocation.parse("advancedrocketry:rocketfluidunloader2"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ItemRegister.STATION_CHIP.get())
                        .requires(ItemRegister.BASIC_CIRCUIT.get())
                        .requires(ItemRegister.LINKER.get())
                        .unlockedBy("has_ingredient", has(ItemRegister.BASIC_CIRCUIT.get()))
                        .save(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.DOCKING_PORT.get())
                        .requires(commonItem("batteries/basic"))
                        .requires(ItemRegister.TRACKING_CIRCUIT.get())
                        .requires(BlockRegister.SATELLITE_BAY.get())
                        .unlockedBy("has_ingredient", has(commonItem("batteries/basic")))
                        .save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.PROJECTOR.get())
                        .pattern("oro").pattern("rpr")
                        .define('o', ItemRegister.OPTICAL_SENSOR.get()).define('r', commonItem("dusts/redstone"))
                        .define('p', commonItem("plates/iron"))
                        .unlockedBy("has_optical_sensor", has(ItemRegister.OPTICAL_SENSOR.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.LINKER.get())
                        .pattern("x").pattern("y").pattern("z")
                        .define('x', commonItem("dusts/redstone"))
                        .define('y', commonItem("ingots/gold"))
                        .define('z', commonItem("ingots/iron"))
                        .unlockedBy("has_ingredient", has(commonItem("dusts/redstone")))
                        .save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SPACE_ELEVATOR.get())
                        .pattern(" d ").pattern("aba").pattern("ccc")
                        .define('d', control).define('a', ItemRegister.ADVANCED_CIRCUIT.get())
                        .define('b', structure).define('c', BlockRegister.ALUMINUM_COIL.get())
                        .unlockedBy("has_coil", has(BlockRegister.ALUMINUM_COIL.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.SPACE_LASER.get())
                        .pattern("ata").pattern("bec").pattern("gpg")
                        .define('a', ItemRegister.ADVANCED_CIRCUIT.get()).define('t', ItemRegister.TRACKING_CIRCUIT.get())
                        .define('b', battery).define('e', commonItem("gems/emerald")).define('c', control)
                        .define('g', titaniumGear).define('p', structure)
                        .unlockedBy("has_tracking_circuit", has(ItemRegister.TRACKING_CIRCUIT.get()))
                        .save(whenPresent(whenPresent(output, titaniumGear), battery));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.RAILGUN.get())
                        .pattern(" t ").pattern("abc").pattern("ded")
                        .define('t', ItemRegister.TRACKING_CIRCUIT.get()).define('a', control)
                        .define('b', structure).define('c', io).define('d', commonItem("fans/steel"))
                        .define('e', BlockRegister.COPPER_COIL.get())
                        .unlockedBy("has_tracking_circuit", has(ItemRegister.TRACKING_CIRCUIT.get())).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.CENTRIFUGE.get())
                        .pattern("rsr").pattern("abc").pattern("pgp")
                        .define('r', ironRod).define('s', screen).define('a', liquid)
                        .define('b', structure).define('c', control).define('p', steelPlate)
                        .define('g', commonItem("fans/steel")).unlockedBy("has_interface", has(screen)).save(output);

                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.CHEMICAL_REACTOR.get())
                        .pattern("psp").pattern("abc").pattern("rdr")
                        .define('p', commonItem("plates/gold")).define('s', screen).define('a', io)
                        .define('b', structure).define('c', control).define('r', ItemRegister.BASIC_CIRCUIT.get())
                        .define('d', liquid).unlockedBy("has_interface", has(screen)).save(output);

                var withGear = whenPresent(output, steelGear);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.LATHE.get())
                        .pattern("rsr").pattern("abc").pattern("pgp")
                        .define('r', ironRod).define('s', screen).define('a', io).define('b', structure)
                        .define('c', control).define('g', steelGear).define('p', steelPlate)
                        .unlockedBy("has_interface", has(screen)).save(withGear);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.CUTTING_MACHINE.get())
                        .pattern("aba").pattern("cde").pattern("opo")
                        .define('a', steelGear).define('b', screen).define('c', io).define('d', structure)
                        .define('e', control).define('o', Items.OBSIDIAN).define('p', steelPlate)
                        .unlockedBy("has_interface", has(screen)).save(withGear);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.CRYSTALLIZER.get())
                        .pattern("ada").pattern("ecf").pattern("bgb")
                        .define('a', Items.QUARTZ).define('d', screen).define('e', io).define('c', structure)
                        .define('f', control).define('b', Items.REPEATER).define('g', steelPlate)
                        .unlockedBy("has_interface", has(screen)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ELECTROLYSER.get())
                        .pattern("psp").pattern("abc").pattern("ded")
                        .define('p', steelPlate).define('s', screen).define('a', liquid).define('b', structure)
                        .define('c', control).define('d', ItemRegister.BASIC_CIRCUIT.get()).define('e', Items.REDSTONE_TORCH)
                        .unlockedBy("has_interface", has(screen)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.ROLLING_MACHINE.get())
                        .pattern("psp").pattern("abc").pattern("iti")
                        .define('p', steelGear).define('s', screen).define('a', io).define('b', structure)
                        .define('c', control).define('i', Items.IRON_BLOCK).define('t', liquid)
                        .unlockedBy("has_interface", has(screen)).save(withGear);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.PRECISION_LASER_ETCHER.get())
                        .pattern("psp").pattern("abc").pattern("rrr")
                        .define('p', commonItem("plates/gold")).define('s', screen).define('a', io)
                        .define('b', structure).define('c', control).define('r', ItemRegister.ADVANCED_CIRCUIT.get())
                        .unlockedBy("has_interface", has(screen)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, BlockRegister.PRECISION_ASSEMBLER.get())
                        .pattern("abc").pattern("def").pattern("ghi")
                        .define('a', Items.REPEATER).define('b', screen).define('c', Items.DIAMOND)
                        .define('d', io).define('e', structure).define('f', control)
                        .define('g', Items.FURNACE).define('h', steelGear).define('i', Items.DROPPER)
                        .unlockedBy("has_interface", has(screen)).save(withGear);
            }

            private void circuit(RecipeOutput output, Item result, TagKey<Item> material) {
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result)
                        .pattern("rvr").pattern("dwd").pattern("dpd")
                        .define('r', commonItem("dusts/redstone")).define('v', commonItem("gems/quartz"))
                        .define('d', material).define('w', ItemTags.WOODEN_SLABS).define('p', commonItem("plates/iron"))
                        .unlockedBy("has_material", has(material)).save(whenPresent(output, material));
            }

            private void ports(RecipeOutput output, Item ingredient, Block input, Block result) {
                var structure = BlockRegister.STRUCTURE_BLOCK.get();
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, input)
                        .pattern("x").pattern("s").define('x', ingredient).define('s', structure)
                        .unlockedBy("has_structure", has(structure)).save(output);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result)
                        .pattern("s").pattern("x").define('x', ingredient).define('s', structure)
                        .unlockedBy("has_structure", has(structure)).save(output);
            }

            @Override
            protected void buildRecipes(RecipeOutput output, HolderLookup.Provider registries) {
                PlatePressRecipe.PlatePressRecipeProvider.buildRecipes(output, registries);
                machineCrafting(output);
                materialRecipes(output);
                passplease.advancedRocketry.recipe.PrecisionAssemblerRecipe.generate(output);
                passplease.advancedRocketry.recipe.ChemicalReactorRecipe.generate(output);
                passplease.advancedRocketry.recipe.CentrifugeRecipe.generate(output);
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.FLUID_INPUT_PORT.get())
                        .requires(BlockRegister.FLUID_OUTPUT_PORT.get())
                        .unlockedBy("has_output_port", has(BlockRegister.FLUID_OUTPUT_PORT.get()))
                        .save(output, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "fluid_input_port_from_output"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, BlockRegister.FLUID_OUTPUT_PORT.get())
                        .requires(BlockRegister.FLUID_INPUT_PORT.get())
                        .unlockedBy("has_input_port", has(BlockRegister.FLUID_INPUT_PORT.get()))
                        .save(output, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "fluid_output_port_from_input"));
                for (Block coil : BlockRegister.coils()) {
                    String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(coil).getPath();
                    String metal = id.substring(0, id.length() - "_coil".length());
                    var ingots = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ingots/" + metal));
                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, coil)
                            .pattern("iii").pattern("i i").pattern("iii").define('i', ingots)
                            .unlockedBy("has_ingot", has(ingots))
                            .save(output.withConditions(new net.neoforged.neoforge.common.conditions.NotCondition(
                                    new net.neoforged.neoforge.common.conditions.TagEmptyCondition(ingots))));
                }
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, BlockRegister.STEEL_BLOCK.get())
                        .pattern("iii").pattern("iii").pattern("iii").define('i', SteelBlocks.INGOTS)
                        .unlockedBy("has_steel", has(SteelBlocks.INGOTS))
                        .save(whenPresent(output, SteelBlocks.INGOTS));
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ItemRegister.LENS.get())
                        .pattern(" g ").pattern("g g")
                        .define('g', net.neoforged.neoforge.common.Tags.Items.GLASS_PANES_COLORLESS)
                        .unlockedBy("has_glass_pane", has(Items.GLASS_PANE)).save(output);
                var ironRod = passplease.advancedRocketry.item.ItemRegister.IRON_ROD.get();
                output.accept(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "lathe/iron_rod"),
                        new passplease.advancedRocketry.recipe.LatheRecipe(Ingredient.of(Items.IRON_INGOT),
                                new net.minecraft.world.item.ItemStack(ironRod, 2), 300, 20), null);
                ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ironRod, 4)
                        .pattern("i  ").pattern(" i ").pattern("  i")
                        .define('i', Items.IRON_INGOT)
                        .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
                        .save(output, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "iron_rod"));
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, BlockRegister.SOLAR_ARRAY_PANEL.get(), 8)
                        .pattern("ppp").pattern("psp").pattern("ppp")
                        .define('p', BlockRegister.SOLAR_PANEL.get()).define('s', BlockRegister.STRUCTURE_TOWER.get())
                        .unlockedBy("has_solar_panel", has(BlockRegister.SOLAR_PANEL.get()))
                        .save(output, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "solararraypanel"));
                ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, BlockRegister.BLAST_BRICK.get(), 16)
                        .requires(Items.MAGMA_CREAM).requires(Items.BRICKS)
                        .unlockedBy("has_magma_cream", has(Items.MAGMA_CREAM))
                        .save(output, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "blastbrick"));
                ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, BlockRegister.QUARTZ_CRUCIBLE.get())
                        .pattern(" a ").pattern("aba").pattern(" a ")
                        .define('a', Items.QUARTZ).define('b', Items.CAULDRON)
                        .unlockedBy("has_quartz", has(Items.QUARTZ))
                        .save(output, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "quartz_crucible"));
                var plank = BlockRegister.LIGHTWOOD_PLANKS.get();
                var material = Ingredient.of(plank);
                planksFromLogs(output, plank, BlockRegister.LIGHTWOOD_LOG_ITEMS, 4);
                woodFromLogs(output, BlockRegister.LIGHTWOOD_WOOD.get(), BlockRegister.LIGHTWOOD_LOG.get());
                woodFromLogs(output, BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get(), BlockRegister.STRIPPED_LIGHTWOOD_LOG.get());
                stairBuilder(BlockRegister.LIGHTWOOD_STAIRS.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                slab(output, RecipeCategory.BUILDING_BLOCKS, BlockRegister.LIGHTWOOD_SLAB.get(), plank);
                fenceBuilder(BlockRegister.LIGHTWOOD_FENCE.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                fenceGateBuilder(BlockRegister.LIGHTWOOD_FENCE_GATE.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                doorBuilder(BlockRegister.LIGHTWOOD_DOOR.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                trapdoorBuilder(BlockRegister.LIGHTWOOD_TRAPDOOR.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                buttonBuilder(BlockRegister.LIGHTWOOD_BUTTON.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                pressurePlate(output, BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get(), plank);
                signBuilder(BlockRegister.LIGHTWOOD_SIGN_ITEM.get(), material).unlockedBy("has_planks", has(plank)).save(output);
                hangingSign(output, BlockRegister.LIGHTWOOD_HANGING_SIGN_ITEM.get(), BlockRegister.STRIPPED_LIGHTWOOD_LOG.get());
            }
        });
        event.getGenerator().addProvider(event.includeClient(), new BlockStateProvider(
                event.getGenerator().getPackOutput(), Constants.MODID, event.getExistingFileHelper()) {
            @Override
            protected void registerStatesAndModels() {
                var sawBladeModel = models().withExistingParent("sawblade", mcLoc("block/block"))
                        .texture("particle", modLoc("models/cuttingmachine2"));
                sawBladeModel.customLoader(ObjModelBuilder::begin)
                        .modelLocation(modLoc("models/block/models/sawblade.obj"))
                        .flipV(true).end();
                horizontalBlock(BlockRegister.SAW_BLADE.get(), sawBladeModel);
                itemModels().withExistingParent("holoprojector", mcLoc("item/generated"))
                        .texture("layer0", modLoc("items/holoprojector"));
                itemModels().withExistingParent("sawblade", mcLoc("item/generated"))
                        .texture("layer0", modLoc("items/sawbladeassembly"));
                var pressSide = modLoc("blocks/platepresser_side");
                var pressBack = modLoc("blocks/platepresser_top");
                var pressPlatform = modLoc("blocks/platepresser_bottom");
                var pressNormal = models().withExistingParent("platepresser_normal", mcLoc("block/template_piston"))
                        .texture("bottom", pressBack).texture("side", pressSide).texture("platform", pressPlatform);
                var pressExtended = models().withExistingParent("platepresser_extended_normal", mcLoc("block/piston_extended"))
                        .texture("bottom", pressBack).texture("side", pressSide)
                        .texture("inside", modLoc("blocks/platepresser_internal"));
                directionalBlock(BlockRegister.PLATE_PRESS.get(), state ->
                        state.getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED)
                                ? pressExtended : pressNormal);
                simpleBlockItem(BlockRegister.PLATE_PRESS.get(),
                        models().cubeBottomTop("platepresser_inventory_normal", pressSide, pressBack, pressPlatform));
                var electricMushroomTexture = modLoc("blocks/mushroom_electric");
                simpleBlock(BlockRegister.ELECTRIC_MUSHROOM.get(),
                        models().cross("electricmushroom", electricMushroomTexture).renderType("cutout"));
                itemModels().withExistingParent("electricmushroom", mcLoc("item/generated"))
                        .texture("layer0", electricMushroomTexture);
                // 保留旧座椅几何，修正原版羊毛及本模组贴图路径。
                simpleBlockWithItem(BlockRegister.SEAT.get(),
                        models().withExistingParent("seat", modLoc("block/seat_base")).renderType("cutout"));
                simpleBlockWithItem(BlockRegister.FLUID_TANK.get(),
                        models().withExistingParent("liquidtank", modLoc("block/liquidtank_base")).renderType("cutout"));
                var rocketFireVisible = models().withExistingParent("rocketfire_visible", modLoc("block/fire"))
                        .texture("fire0", mcLoc("block/fire_0")).texture("fire1", mcLoc("block/fire_1"))
                        .texture("particle", mcLoc("block/fire_0")).renderType("cutout");
                var rocketFireEmpty = models().withExistingParent("rocketfire_empty", modLoc("block/ar_empty"))
                        .texture("particle", mcLoc("block/fire_0"));
                getVariantBuilder(BlockRegister.ROCKET_FIRE.get()).forAllStates(state -> {
                    int age = state.getValue(passplease.advancedRocketry.block.BlockRocketFire.AGE);
                    boolean visible = age == 1 || age == 4 || age == 7 || age == 9 || age == 11 || age == 15;
                    return ConfiguredModel.builder().modelFile(visible ? rocketFireVisible : rocketFireEmpty).build();
                });
                var vacuumLaserModel = models().cubeBottomTop("vacuumlaser", modLoc("blocks/forcefieldprojector_off"),
                        modLoc("blocks/hololamp"), modLoc("blocks/vacuumlaserfront"))
                        .texture("particle", modLoc("blocks/machinegeneric"));
                directionalBlock(BlockRegister.VACUUM_LASER.get(), vacuumLaserModel);
                simpleBlockItem(BlockRegister.VACUUM_LASER.get(), vacuumLaserModel);
                itemModels().withExistingParent("iron_rod", mcLoc("item/generated"))
                        .texture("layer0", mcLoc("item/stick"));
                var guidanceModel = models().orientable("guidancecomputer", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/guidancecomputer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.GUIDANCE_COMPUTER.get(), guidanceModel);
                simpleBlockItem(BlockRegister.GUIDANCE_COMPUTER.get(), guidanceModel);
                var altitudecontrollerModel = models().orientable("altitudecontroller", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineorientationcontrol"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ALTITUDE_CONTROLLER.get(), altitudecontrollerModel);
                simpleBlockItem(BlockRegister.ALTITUDE_CONTROLLER.get(), altitudecontrollerModel);
                var gravitycontrollerModel = models().orientable("gravitycontroller", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineorientationcontrol"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.GRAVITY_CONTROLLER.get(), gravitycontrollerModel);
                simpleBlockItem(BlockRegister.GRAVITY_CONTROLLER.get(), gravitycontrollerModel);
                var orientationcontrollerModel = models().orientable("orientationcontroller", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineorientationcontrol"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ORIENTATION_CONTROLLER.get(), orientationcontrollerModel);
                simpleBlockItem(BlockRegister.ORIENTATION_CONTROLLER.get(), orientationcontrollerModel);
                var warpmonitorModel = models().orientable("warpmonitor", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/starshipcontrolpanel"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.WARP_MONITOR.get(), warpmonitorModel);
                simpleBlockItem(BlockRegister.WARP_MONITOR.get(), warpmonitorModel);
                var stationbuilderModel = models().orientable("stationbuilder", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorfront"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.STATION_BUILDER.get(), stationbuilderModel);
                simpleBlockItem(BlockRegister.STATION_BUILDER.get(), stationbuilderModel);
                var satellitebayModel = models().orientable("satellitebay", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/satellitebay"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.SATELLITE_BAY.get(), satellitebayModel);
                simpleBlockItem(BlockRegister.SATELLITE_BAY.get(), satellitebayModel);
                var fuelingstationModel = models().orientable("fuelingstation", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/fuelingmachine"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.FUELING_STATION.get(), fuelingstationModel);
                simpleBlockItem(BlockRegister.FUELING_STATION.get(), fuelingstationModel);
                var monitoringstationModel = models().orientable("monitoringstation", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorrocket"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.MONITORING_STATION.get(), monitoringstationModel);
                simpleBlockItem(BlockRegister.MONITORING_STATION.get(), monitoringstationModel);
                var rocketloaderModel = models().orientable("rocketloader", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/inputhatch"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ROCKET_LOADER.get(), rocketloaderModel);
                simpleBlockItem(BlockRegister.ROCKET_LOADER.get(), rocketloaderModel);
                var rocketunloaderModel = models().orientable("rocketunloader", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/outputhatch"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ROCKET_UNLOADER.get(), rocketunloaderModel);
                simpleBlockItem(BlockRegister.ROCKET_UNLOADER.get(), rocketunloaderModel);
                var rocketfluidloaderModel = models().orientable("rocketfluidloader", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/fluidinput"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ROCKET_FLUID_LOADER.get(), rocketfluidloaderModel);
                simpleBlockItem(BlockRegister.ROCKET_FLUID_LOADER.get(), rocketfluidloaderModel);
                var rocketfluidunloaderModel = models().orientable("rocketfluidunloader", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/fluidoutput"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ROCKET_FLUID_UNLOADER.get(), rocketfluidunloaderModel);
                simpleBlockItem(BlockRegister.ROCKET_FLUID_UNLOADER.get(), rocketfluidunloaderModel);
                var guidancecomputeraccesshatchModel = models().orientable("guidancecomputeraccesshatch", modLoc("blocks/guidancecomputeraccesshatch"),
                        modLoc("blocks/guidancecomputeraccesshatch"), modLoc("blocks/guidancecomputeraccesshatch"));
                horizontalBlock(BlockRegister.GUIDANCE_HATCH.get(), guidancecomputeraccesshatchModel);
                simpleBlockItem(BlockRegister.GUIDANCE_HATCH.get(), guidancecomputeraccesshatchModel);
                var charger = models().slab("oxygencharger", modLoc("blocks/panelside"),
                        modLoc("blocks/machinegeneric"), modLoc("blocks/gaschargertop"));
                simpleBlock(BlockRegister.OXYGEN_CHARGER.get(), charger);
                simpleBlockItem(BlockRegister.OXYGEN_CHARGER.get(), charger);
                var dataBus = models().cubeAll("databus", modLoc("blocks/datahatch"));
                simpleBlock(BlockRegister.DATA_BUS.get(), dataBus);
                simpleBlockItem(BlockRegister.DATA_BUS.get(), dataBus);
                var radio = models().withExistingParent("wirelesstransciever", mcLoc("block/block"))
                        .texture("particle", modLoc("blocks/wirelesstransciever_front"))
                        .texture("front", modLoc("blocks/wirelesstransciever_front"))
                        .texture("back", modLoc("blocks/wirelesstransciever_rear"))
                        .element().from(4, 4, 12).to(12, 12, 16)
                        .allFaces((side, face) -> face.texture(side == net.minecraft.core.Direction.SOUTH ? "#back" : "#front")
                                .uvs(0, 0, 16, 16)).end();
                horizontalBlock(BlockRegister.WIRELESS.get(), radio);
                simpleBlockItem(BlockRegister.WIRELESS.get(), radio);
                var satellitecontrolcenterModel = models().orientable("satellitecontrolcenter", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorsatellite"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.SATELLITE_TERMINAL.get(), satellitecontrolcenterModel);
                simpleBlockItem(BlockRegister.SATELLITE_TERMINAL.get(), satellitecontrolcenterModel);
                var planetselectorModel = models().orientable("planetselector", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/guidancecomputer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.PLANET_SELECTOR.get(), planetselectorModel);
                simpleBlockItem(BlockRegister.PLANET_SELECTOR.get(), planetselectorModel);
                var hologramModel = models().slab("planetholoselector", modLoc("blocks/panelside"),
                        modLoc("blocks/machinegeneric"), modLoc("blocks/hololamp"));
                simpleBlock(BlockRegister.HOLOGRAM.get(), hologramModel);
                simpleBlockItem(BlockRegister.HOLOGRAM.get(), hologramModel);
                var hangarModel = models().orientable("deployablerocketbuilder", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorfront"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get(), hangarModel);
                simpleBlockItem(BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get(), hangarModel);
                var rocketBuilderModel = models().orientable("rocketbuilder", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorfront"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ROCKET_BUILDER.get(), rocketBuilderModel);
                simpleBlockItem(BlockRegister.ROCKET_BUILDER.get(), rocketBuilderModel);
                var latheModel = models().orientable("lathe", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/controlpanel"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.LATHE.get(), latheModel);
                simpleBlockItem(BlockRegister.LATHE.get(), latheModel);
                var cutterModel = models().orientable("cuttingmachine", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/cuttingmachine"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.CUTTING_MACHINE.get(), cutterModel);
                simpleBlockItem(BlockRegister.CUTTING_MACHINE.get(), cutterModel);
                var crystallizerModel = models().orientable("crystallizer", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/crystallizer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.CRYSTALLIZER.get(), crystallizerModel);
                simpleBlockItem(BlockRegister.CRYSTALLIZER.get(), crystallizerModel);
                var etcherModel = models().orientable("precisionlaseretcher", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineprecisionlaseretcher"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.PRECISION_LASER_ETCHER.get(), etcherModel);
                simpleBlockItem(BlockRegister.PRECISION_LASER_ETCHER.get(), etcherModel);
                var assemblerModel = models().orientable("precisionassemblingmachine", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/precisionassemblerfront"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.PRECISION_ASSEMBLER.get(), assemblerModel);
                simpleBlockItem(BlockRegister.PRECISION_ASSEMBLER.get(), assemblerModel);
                var chemicalModel = models().orientable("chemicalreactor", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/crystallizer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.CHEMICAL_REACTOR.get(), chemicalModel);
                simpleBlockItem(BlockRegister.CHEMICAL_REACTOR.get(), chemicalModel);
                var elevatorModel = models().orientable("spaceelevatorcontroller", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/controlpanel"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.SPACE_ELEVATOR.get(), elevatorModel);
                simpleBlockItem(BlockRegister.SPACE_ELEVATOR.get(), elevatorModel);
                var laserModel = models().orientableWithBottom("spacelaser", modLoc("blocks/monitorside"),
                        modLoc("blocks/laserfront"), modLoc("blocks/laserbottom"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.SPACE_LASER.get(), laserModel);
                simpleBlockItem(BlockRegister.SPACE_LASER.get(), laserModel);
                var railgunModel = models().orientable("railgun", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/railgun"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.RAILGUN.get(), railgunModel);
                simpleBlockItem(BlockRegister.RAILGUN.get(), railgunModel);
                var satellitebuilderModel = models().orientable("satellitebuilder", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/satelliteassembler"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.SATELLITE_BUILDER.get(), satellitebuilderModel);
                simpleBlockItem(BlockRegister.SATELLITE_BUILDER.get(), satellitebuilderModel);
                var planetanalyserModel = models().orientable("planetanalyser", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorplanet"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.PLANET_ANALYSER.get(), planetanalyserModel);
                simpleBlockItem(BlockRegister.PLANET_ANALYSER.get(), planetanalyserModel);
                var observatoryModel = models().orientable("observatory", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorfrontmid"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.OBSERVATORY.get(), observatoryModel);
                simpleBlockItem(BlockRegister.OBSERVATORY.get(), observatoryModel);
                var beaconModel = models().orientable("beacon", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/beacon"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.BEACON.get(), beaconModel);
                simpleBlockItem(BlockRegister.BEACON.get(), beaconModel);
                var warpcoreModel = models().orientable("warpcore", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/warpcore"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.WARP_CORE.get(), warpcoreModel);
                simpleBlockItem(BlockRegister.WARP_CORE.get(), warpcoreModel);
                var biomescannerModel = models().orientable("biomescanner", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/guidancecomputer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.BIOME_SCANNER.get(), biomescannerModel);
                simpleBlockItem(BlockRegister.BIOME_SCANNER.get(), biomescannerModel);
                var terraformerModel = models().orientable("terraformer", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineelectrolyzer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.TERRAFORMER.get(), terraformerModel);
                simpleBlockItem(BlockRegister.TERRAFORMER.get(), terraformerModel);
                var gravityModel = models().cubeBottomTop("gravitymachine", modLoc("blocks/forcefieldprojector_off"),
                        modLoc("blocks/forcefieldprojector_off"), modLoc("blocks/warpcore"));
                horizontalBlock(BlockRegister.GRAVITY_MACHINE.get(), gravityModel);
                simpleBlockItem(BlockRegister.GRAVITY_MACHINE.get(), gravityModel);
                var solararrayModel = models().orientable("solararray", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorfrontmid"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.SOLAR_ARRAY.get(), solararrayModel);
                simpleBlockItem(BlockRegister.SOLAR_ARRAY.get(), solararrayModel);
                var microwaverecieverModel = models().orientable("microwavereciever", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machinegeneric"), modLoc("blocks/solar"));
                horizontalBlock(BlockRegister.MICROWAVE_RECEIVER.get(), microwaverecieverModel);
                simpleBlockItem(BlockRegister.MICROWAVE_RECEIVER.get(), microwaverecieverModel);
                var blackholegeneratorModel = models().orientable("blackholegenerator", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/monitorfrontmid"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.BLACK_HOLE_GENERATOR.get(), blackholegeneratorModel);
                simpleBlockItem(BlockRegister.BLACK_HOLE_GENERATOR.get(), blackholegeneratorModel);
                var centrifugeModel = models().orientable("centrifuge", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineelectrolyzer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.CENTRIFUGE.get(), centrifugeModel);
                simpleBlockItem(BlockRegister.CENTRIFUGE.get(), centrifugeModel);
                simpleBlockWithItem(BlockRegister.ADVANCED_STRUCTURE_BLOCK.get(),
                        models().cubeAll("advanced_structure_block", modLoc("blocks/advstructureblock")));
                var arcFurnaceModel = models().orientable("arcfurnace", modLoc("blocks/blastbrick"),
                        modLoc("blocks/blastbrickfront"), modLoc("blocks/blastbrick"));
                horizontalBlock(BlockRegister.ELECTRIC_ARC_FURNACE.get(), arcFurnaceModel);
                simpleBlockItem(BlockRegister.ELECTRIC_ARC_FURNACE.get(), arcFurnaceModel);
                var rollingModel = models().orientable("rollingmachine", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/controlpanel"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ROLLING_MACHINE.get(), rollingModel);
                simpleBlockItem(BlockRegister.ROLLING_MACHINE.get(), rollingModel);
                BlockRegister.MATERIAL_BLOCKS.forEach((id, holder) -> {
                    if (id.endsWith("_ore")) simpleBlockWithItem(holder.get(), models().cubeAll(id, modLoc("blocks/" + id)));
                    else simpleBlockWithItem(holder.get(), models().withExistingParent(id, modLoc("block/steel_storage")));
                });
                simpleBlockWithItem(BlockRegister.STEEL_BLOCK.get(),
                        models().withExistingParent("steel_block", modLoc("block/steel_storage")));
                var electrolyserModel = models().orientable("electrolyser", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machineelectrolyzer"), modLoc("blocks/machinegeneric"));
                horizontalBlock(BlockRegister.ELECTROLYSER.get(), electrolyserModel);
                simpleBlockItem(BlockRegister.ELECTROLYSER.get(), electrolyserModel);
                for (Block coil : BlockRegister.coils()) {
                    String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(coil).getPath();
                    simpleBlockWithItem(coil, models().withExistingParent(id, modLoc("block/coil")));
                }
                for (Block part : BlockRegister.machineBlocks()) {
                    if (part != BlockRegister.LATHE.get() && part != BlockRegister.CUTTING_MACHINE.get() && part != BlockRegister.CRYSTALLIZER.get()
                            && part != BlockRegister.ELECTROLYSER.get() && part != BlockRegister.ROLLING_MACHINE.get()
                            && part != BlockRegister.PRECISION_LASER_ETCHER.get()
                            && part != BlockRegister.PRECISION_ASSEMBLER.get()
                            && part != BlockRegister.CHEMICAL_REACTOR.get()
                            && part != BlockRegister.SPACE_ELEVATOR.get()
                            && part != BlockRegister.SPACE_LASER.get()
                            && part != BlockRegister.RAILGUN.get()
                            && part != BlockRegister.SATELLITE_BUILDER.get()
                            && part != BlockRegister.OBSERVATORY.get() && part != BlockRegister.PLANET_ANALYSER.get()
                            && part != BlockRegister.BEACON.get()
                            && part != BlockRegister.WARP_CORE.get()
                            && part != BlockRegister.BIOME_SCANNER.get()
                            && part != BlockRegister.TERRAFORMER.get()
                            && part != BlockRegister.GRAVITY_MACHINE.get() && part != BlockRegister.SOLAR_ARRAY.get() && part != BlockRegister.MICROWAVE_RECEIVER.get()
                            && part != BlockRegister.BLACK_HOLE_GENERATOR.get()
                            && part != BlockRegister.CENTRIFUGE.get() && part != BlockRegister.ADVANCED_STRUCTURE_BLOCK.get()
                            && part != BlockRegister.ELECTRIC_ARC_FURNACE.get()
                            && part != BlockRegister.STEEL_BLOCK.get()) {
                        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(part).getPath();
                        simpleBlockWithItem(part, models().cubeAll(id, modLoc("blocks/machinegeneric")));
                    }
                }
                var pumpModel = models().cubeBottomTop("blockpump", modLoc("blocks/pumpside"),
                        modLoc("blocks/pumpbottom"), modLoc("blocks/machinegeneric"));
                simpleBlockWithItem(BlockRegister.PUMP.get(), pumpModel);
                var solarGeneratorModel = models().cubeBottomTop("solargenerator", modLoc("blocks/panelside"),
                        modLoc("blocks/machinegeneric"), modLoc("blocks/solar"));
                simpleBlockWithItem(BlockRegister.SOLAR_GENERATOR.get(), solarGeneratorModel);
                texturedCube(BlockRegister.PIPE_SEAL.get(), "seal", null);
                var fieldModel = models().cubeAll("forcefield", modLoc("blocks/forcefield")).renderType("translucent");
                simpleBlock(BlockRegister.FORCE_FIELD.get(), fieldModel);
                var projectorModel = models().cubeBottomTop("forcefieldprojector", modLoc("blocks/forcefieldprojector"),
                        modLoc("blocks/machinegeneric"), modLoc("blocks/forcefieldprojectorfront"));
                // 默认模型前面朝北；进度、红石不影响模型，不生成数百份相同模型。
                for (var direction : net.minecraft.core.Direction.values()) {
                    getVariantBuilder(BlockRegister.FORCE_FIELD_PROJECTOR.get()).partialState()
                            .with(passplease.advancedRocketry.block.BlockForceFieldProjector.FACING, direction)
                            .modelForState().modelFile(projectorModel)
                            .rotationX(direction == net.minecraft.core.Direction.DOWN ? 180 : direction.getAxis().isHorizontal() ? 90 : 0)
                            .rotationY(direction.getAxis().isVertical() ? 0 : ((int) direction.toYRot() + 180) % 360)
                            .addModel();
                }
                simpleBlockItem(BlockRegister.FORCE_FIELD_PROJECTOR.get(), projectorModel);
                // 世界模型固定喷口向下；火箭内朝向由 IRocketEngine 的客户端渲染入口处理。
                var motors = BlockRegister.rocketMotors();
                String[] motorTextures = {"combustion", "advcombustion", "nuclearengine",
                        "bipropellantcombustion", "advbipropellantcombustion"};
                for (int i = 0; i < motors.size(); i++) {
                    var motor = motors.get(i);
                    if (motor == BlockRegister.CREATIVE_ROCKET_MOTOR.get()) {
                        simpleBlockWithItem(motor, models().getExistingFile(modLoc("block/rocketmotor")));
                        continue;
                    }
                    String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(motor).getPath();
                    var motorModel = models().withExistingParent(name, mcLoc("block/block"))
                            .texture("particle", modLoc("models/" + motorTextures[i]));
                    motorModel.customLoader(ObjModelBuilder::begin)
                            .modelLocation(modLoc("models/block/models/" + name + ".obj"))
                            .flipV(true).end();
                    simpleBlockWithItem(motor, motorModel);
                }
                // 旧核核心没有朝向属性；上下共用 machinegeneric，四个侧面共用 machinenuclear。
                simpleBlockWithItem(BlockRegister.NUCLEAR_CORE.get(),
                        models().orientable("nuclearcore", modLoc("blocks/machinenuclear"),
                                modLoc("blocks/machinenuclear"), modLoc("blocks/machinegeneric")));
                for (var tankState : BlockFuelTankBase.TankStates.values()) {
                    String part = tankState.getSerializedName();
                    var tankModel = models().withExistingParent("fueltank_" + part, mcLoc("block/block"))
                            .texture("particle", modLoc("models/tank"));
                    tankModel.customLoader(ObjModelBuilder::begin)
                            .modelLocation(modLoc("models/block/models/" + part + "tank.obj"))
                            .flipV(true).end();
                    for (var tank : BlockRegister.fuelTanks()) {
                        getVariantBuilder(tank).partialState()
                                .with(BlockFuelTankBase.TANKSTATES, tankState)
                                .modelForState().modelFile(tankModel).addModel();
                    }
                }
                for (var tank : BlockRegister.fuelTanks()) {
                    simpleBlockItem(tank, models().getExistingFile(modLoc("block/fueltank_middle")));
                }
                var drillModel = models().orientable("drill", modLoc("blocks/machinewarning"),
                        modLoc("blocks/machinewarning"), modLoc("blocks/laserbottom"));
                directionalBlock(BlockRegister.DRILL.get(), drillModel);
                simpleBlockItem(BlockRegister.DRILL.get(), drillModel);
                texturedCube(BlockRegister.INTAKE.get(), "intake", null);
                // 六种 type 共用同一个透明模型，颜色由客户端 tintIndex=0 的处理器提供。
                var crystalModel = models().withExistingParent("crystal", mcLoc("block/block"))
                        .texture("all", modLoc("blocks/crystal"))
                        .texture("particle", "#all")
                        .renderType("translucent");
                var crystalCube = crystalModel.element().from(0, 0, 0).to(16, 16, 16);
                for (var direction : net.minecraft.core.Direction.values()) {
                    crystalCube.face(direction).texture("#all").tintindex(0).cullface(direction).end();
                }
                crystalCube.end();
                getVariantBuilder(BlockRegister.CRYSTAL.get()).forAllStates(state ->
                        ConfiguredModel.builder().modelFile(crystalModel).build());
                simpleBlockItem(BlockRegister.CRYSTAL.get(), crystalModel);
                // 下标等于连接掩码，沿用旧版的 16 种贴图顺序。
                String[] padTextures = {"", "nredge", "ntedge", "trcorner", "nledge", "xcross",
                        "tlcorner", "bottomedge", "nbedge", "brcorner", "ycross", "leftedge",
                        "blcorner", "topedge", "rightedge", "noedge"};
                // 底面沿用旧模型的南北翻转映射；ycross 的侧面也沿用旧贴图。
                int[] bottomMasks = {0, 1, 8, 9, 4, 5, 12, 13, 2, 3, 10, 11, 6, 7, 14, 15};
                getVariantBuilder(BlockRegister.LAUNCHPAD.get()).forAllStates(state -> {
                    int mask = state.getValue(BlockLinkedHorizontalTexture.CONNECTIONS);
                    String suffix = mask == 0 ? "all" : padTextures[mask];
                    var model = models().cubeBottomTop("launchpad_" + suffix,
                            modLoc("blocks/rocketpad_" + (mask == 10 ? "ycross" : "xcross")),
                            modLoc("blocks/rocketpad_" + padTextures[bottomMasks[mask]]),
                            modLoc("blocks/rocketpad_" + padTextures[mask]));
                    return ConfiguredModel.builder().modelFile(model).build();
                });
                simpleBlockItem(BlockRegister.LAUNCHPAD.get(),
                        models().getExistingFile(modLoc("block/launchpad_all")));
                // 沿用旧资源中的贴图映射，模型与状态文件统一由此生成。
                texturedCube(BlockRegister.CONCRETE.get(), "rocketpad_noedge", null);
                texturedCube(BlockRegister.LANDING_FLOAT.get(), "landingfloat", null);
                texturedCube(BlockRegister.LANDING_PAD.get(), "rocketpad_", null);
                var dockingModel = models().orientable("stationmarker", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/satellitebay"), modLoc("blocks/machinegeneric"));
                directionalBlock(BlockRegister.DOCKING_PORT.get(), dockingModel);
                simpleBlockItem(BlockRegister.DOCKING_PORT.get(), dockingModel);
                var panel = modLoc("blocks/panelsideworkstation");
                var workstation = models().orientableWithBottom("suitworkstation", panel, panel,
                        modLoc("blocks/machinegeneric"), modLoc("blocks/suitworkstation"));
                horizontalBlock(BlockRegister.SUIT_WORKSTATION.get(), workstation);
                simpleBlockItem(BlockRegister.SUIT_WORKSTATION.get(), workstation);
                var scrubberModel = models().orientable("oxygenscrubber", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machinescrubber"), modLoc("blocks/machinegeneric"));
                var scrubberActiveModel = models().orientable("oxygenscrubber_active", modLoc("blocks/machinegeneric"),
                        modLoc("blocks/machinescrubber_active"), modLoc("blocks/machinegeneric"));
                getVariantBuilder(BlockRegister.CO2_SCRUBBER.get()).forAllStates(state -> ConfiguredModel.builder()
                        .modelFile(state.getValue(passplease.advancedRocketry.block.BlockCO2Scrubber.STATE) ? scrubberActiveModel : scrubberModel)
                        .rotationY(((int) state.getValue(passplease.advancedRocketry.block.BlockCO2Scrubber.FACING).toYRot() + 180) % 360)
                        .build());
                simpleBlockItem(BlockRegister.CO2_SCRUBBER.get(), scrubberModel);
                texturedCube(BlockRegister.OXYGEN_VENT.get(), "machinevent", null);
                var detector = models().cubeAll("oxygendetection", modLoc("blocks/atmospheredetector"));
                var detectorActive = models().cubeAll("oxygendetection_active", modLoc("blocks/atmospheredetector_active"));
                getVariantBuilder(BlockRegister.ATMOSPHERE_DETECTOR.get()).forAllStatesExcept(state ->
                        ConfiguredModel.builder().modelFile(state.getValue(passplease.advancedRocketry.block.BlockRedstoneEmitter.POWERED)
                                ? detectorActive : detector).build(), passplease.advancedRocketry.block.BlockRedstoneEmitter.TARGET);
                simpleBlockItem(BlockRegister.ATMOSPHERE_DETECTOR.get(), detector);
                itemModels().withExistingParent("carbonscrubbercartridge", mcLoc("item/generated"))
                        .texture("layer0", modLoc("items/carbonscrubbercartrige"));
                texturedCube(BlockRegister.CIRCLE_LIGHT.get(), "stationlight", null);
                texturedCube(BlockRegister.VITRIFIED_SAND.get(), "vitrifiedsand", null);
                texturedCube(BlockRegister.GEODE.get(), "geode", null);
                texturedCube(BlockRegister.STRUCTURE_TOWER.get(), "structuretower", "cutout");
                texturedCube(BlockRegister.BLAST_BRICK.get(), "blastbrick", null);
                // 保留旧双层面板及支架模型；模型本身声明 minecraft:cutout。
                simpleBlockWithItem(BlockRegister.SOLAR_ARRAY_PANEL.get(),
                        models().getExistingFile(modLoc("block/solararraypanel")));
                texturedCube(BlockRegister.REGOLITH.get(), "moon_turf", null);
                texturedCube(BlockRegister.DARK_REGOLITH.get(), "moon_turf_dark", null);
                texturedCube(BlockRegister.HOT_REGOLITH.get(), "hotdry_turf", null);
                texturedCube(BlockRegister.LENS.get(), "lens1", "translucent");
                var plank = modLoc("blocks/lightwood_planks");
                simpleBlockWithItem(BlockRegister.LIGHTWOOD_PLANKS.get(), models().cubeAll("planks", plank));
                texturedCube(BlockRegister.LIGHTWOOD_LEAVES.get(), "leaves_alien", "cutout_mipped");
                axisBlock(BlockRegister.LIGHTWOOD_LOG.get(), modLoc("blocks/log_blue"), modLoc("blocks/log_blue_top"));
                simpleBlockItem(BlockRegister.LIGHTWOOD_LOG.get(), models().getExistingFile(modLoc("block/alienwood")));
                var sapling = models().cross("aliensapling", modLoc("blocks/sapling_bluetree")).renderType("cutout");
                simpleBlock(BlockRegister.LIGHTWOOD_SAPLING.get(), sapling);
                itemModels().withExistingParent("aliensapling", mcLoc("item/generated"))
                        .texture("layer0", modLoc("blocks/sapling_bluetree"));
                // 旧 libvulpes 底面贴图已在本模组资源中提供，改为本地命名空间。
                simpleBlockWithItem(BlockRegister.SOLAR_PANEL.get(),
                        models().cubeBottomTop("solarpanel", modLoc("blocks/panelside"),
                                modLoc("blocks/machinegeneric"), modLoc("blocks/solar")));
                simpleBlock(BlockRegister.QUARTZ_CRUCIBLE.get(),
                        models().withExistingParent("quartzcrucible", mcLoc("block/cauldron"))
                                .ao(false)
                                .texture("particle", modLoc("blocks/qcrucible_side"))
                                .texture("top", modLoc("blocks/qcrucible_top"))
                                .texture("bottom", modLoc("blocks/qcrucible_bottom"))
                                .texture("side", modLoc("blocks/qcrucible_side"))
                                .texture("inside", modLoc("blocks/qcrucible_inner")));
                itemModels().withExistingParent("quartzcrucible", mcLoc("item/generated"))
                        .texture("layer0", modLoc("items/qcrucible"));
                axisBlock(BlockRegister.CHARCOAL_LOG.get(), modLoc("blocks/log_charcoal"), modLoc("blocks/log_charcoal_top"));
                simpleBlockItem(BlockRegister.CHARCOAL_LOG.get(), models().getExistingFile(modLoc("block/charcoallog")));
                var thermiteTexture = modLoc("blocks/thermitetorch");
                simpleBlock(BlockRegister.THERMITE_TORCH.get(),
                        models().torch("thermitetorch", thermiteTexture).renderType("cutout"));
                // 原版墙面火把模型朝东；对应 east=0、south=90、west=180、north=270。
                horizontalBlock(BlockRegister.WALL_THERMITE_TORCH.get(),
                        models().torchWall("wall_thermite_torch", thermiteTexture).renderType("cutout"), 90);
                // 熄灭照明采用手写分部件模型，放在 main/resources。
                // 上述状态映射覆盖 LIT 的两个取值，继续复用铝热火把外观。
                itemModels().withExistingParent("torch", mcLoc("item/generated"))
                        .texture("layer0", thermiteTexture);
                var stripped = modLoc("blocks/stripped_lightwood_log");
                var bark = modLoc("blocks/log_blue");
                axisBlock(BlockRegister.LIGHTWOOD_WOOD.get(), bark, bark);
                axisBlock(BlockRegister.STRIPPED_LIGHTWOOD_LOG.get(), stripped, modLoc("blocks/stripped_lightwood_log_top"));
                axisBlock(BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get(), stripped, stripped);
                stairsBlock(BlockRegister.LIGHTWOOD_STAIRS.get(), plank);
                slabBlock(BlockRegister.LIGHTWOOD_SLAB.get(), modLoc("block/planks"), plank);
                fenceBlock(BlockRegister.LIGHTWOOD_FENCE.get(), plank);
                fenceGateBlock(BlockRegister.LIGHTWOOD_FENCE_GATE.get(), plank);
                doorBlockWithRenderType(BlockRegister.AIRLOCK_DOOR.get(), modLoc("blocks/smallairlockdoor_lower"),
                        modLoc("blocks/smallairlockdoor_upper"), "cutout");
                itemModels().withExistingParent("smallairlockdoor", mcLoc("item/generated"))
                        .texture("layer0", modLoc("items/smallairlock"));
                doorBlockWithRenderType(BlockRegister.LIGHTWOOD_DOOR.get(), modLoc("blocks/lightwood_door_bottom"),
                        modLoc("blocks/lightwood_door_top"), "cutout");
                trapdoorBlockWithRenderType(BlockRegister.LIGHTWOOD_TRAPDOOR.get(), modLoc("blocks/lightwood_trapdoor"), true, "cutout");
                buttonBlock(BlockRegister.LIGHTWOOD_BUTTON.get(), plank);
                pressurePlateBlock(BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get(), plank);
                signBlock(BlockRegister.LIGHTWOOD_SIGN.get(), BlockRegister.LIGHTWOOD_WALL_SIGN.get(), plank);
                hangingSignBlock(BlockRegister.LIGHTWOOD_HANGING_SIGN.get(), BlockRegister.LIGHTWOOD_WALL_HANGING_SIGN.get(), plank);

                for (Block block : List.of(BlockRegister.LIGHTWOOD_WOOD.get(), BlockRegister.STRIPPED_LIGHTWOOD_LOG.get(),
                        BlockRegister.STRIPPED_LIGHTWOOD_WOOD.get(), BlockRegister.LIGHTWOOD_STAIRS.get(),
                        BlockRegister.LIGHTWOOD_SLAB.get(), BlockRegister.LIGHTWOOD_FENCE_GATE.get(), BlockRegister.LIGHTWOOD_PRESSURE_PLATE.get())) {
                    String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
                    simpleBlockItem(block, models().getExistingFile(modLoc("block/" + name)));
                }
                simpleBlockItem(BlockRegister.LIGHTWOOD_FENCE.get(), models().fenceInventory("lightwood_fence_inventory", plank));
                simpleBlockItem(BlockRegister.LIGHTWOOD_BUTTON.get(), models().buttonInventory("lightwood_button_inventory", plank));
                simpleBlockItem(BlockRegister.LIGHTWOOD_TRAPDOOR.get(), models().getExistingFile(modLoc("block/lightwood_trapdoor_bottom")));
                for (String name : List.of("lightwood_door", "lightwood_sign", "lightwood_hanging_sign"))
                    itemModels().withExistingParent(name, "item/generated").texture("layer0", modLoc("items/" + name));
            }

            private void texturedCube(Block block, String texture, String renderType) {
                String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
                var model = models().cubeAll(name, modLoc("blocks/" + texture));
                if (renderType != null) model.renderType(renderType);
                simpleBlockWithItem(block, model);
            }
        });
    }

    private static RegistrySetBuilder createRegistries() {
        // 生物群系、维度类型和维度定义统一由同一个 provider 生成。
        RegistrySetBuilder builder = new RegistrySetBuilder();
        AtmosphereRegister.registerToData(builder);
        BiomeRegister.registerToData(builder);
        builder.add(Registries.CONFIGURED_FEATURE, context -> context.register(WorldGenAlienTree.CONFIGURED,
                new ConfiguredFeature<>(WorldGenAlienTree.ALIEN_TREE.get(), NoneFeatureConfiguration.INSTANCE)));
        DimensionManager.registerToData(builder);
        return builder;
    }
}
