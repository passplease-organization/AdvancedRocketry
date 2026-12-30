package passplease.advancedRocketry.gametest;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.BlockSmallPlatePress;
import passplease.advancedRocketry.dimension.PlanetGeneration;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.material.Materials;

/** 锡矿、铝矿和铱矿：矿源解析、采掘等级、烧炼与压粉。 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class OreMaterialGameTests {
    private static final BlockPos POS = new BlockPos(8, 2, 8);
    private static final BlockPos PRESS = new BlockPos(5, 4, 5);
    private static final BlockPos INPUT = new BlockPos(5, 3, 5);
    private static final BlockPos BASE = new BlockPos(5, 2, 5);

    // ------------------------------------------------------------ tin

    @GameTest(template = "lab")
    public static void tinOreSourceResolvesPreferredOre(GameTestHelper helper) {
        assertOreSourceResolvesPreferredOre(helper, "tin");
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void tinOreMinedWithStonePickDropsOne(GameTestHelper helper) {
        assertMinedWithPick(helper, "tin", Items.STONE_PICKAXE, true);
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void tinOreLowTierToolDropsNothing(GameTestHelper helper) {
        assertMinedWithPick(helper, "tin", Items.WOODEN_PICKAXE, false);
    }

    @GameTest(template = "lab")
    public static void tinOreSmeltsToOneTinIngot(GameTestHelper helper) {
        assertOreSmeltsToOneIngot(helper, "tin");
    }

    @GameTest(template = "lab")
    public static void tinOrePressedIntoTwoTinDust(GameTestHelper helper) {
        assertOrePressedIntoTwoDust(helper, "tin");
    }

    // ------------------------------------------------------------ aluminum

    @GameTest(template = "lab")
    public static void aluminumOreSourceResolvesPreferredOre(GameTestHelper helper) {
        assertOreSourceResolvesPreferredOre(helper, "aluminum");
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void aluminumOreMinedWithStonePickDropsOne(GameTestHelper helper) {
        assertMinedWithPick(helper, "aluminum", Items.STONE_PICKAXE, true);
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void aluminumOreLowTierToolDropsNothing(GameTestHelper helper) {
        assertMinedWithPick(helper, "aluminum", Items.WOODEN_PICKAXE, false);
    }

    @GameTest(template = "lab")
    public static void aluminumOreSmeltsToOneAluminumIngot(GameTestHelper helper) {
        assertOreSmeltsToOneIngot(helper, "aluminum");
    }

    @GameTest(template = "lab")
    public static void aluminumOrePressedIntoTwoAluminumDust(GameTestHelper helper) {
        assertOrePressedIntoTwoDust(helper, "aluminum");
    }

    // ------------------------------------------------------------ iridium

    @GameTest(template = "lab")
    public static void iridiumOreSourceResolvesPreferredOre(GameTestHelper helper) {
        assertOreSourceResolvesPreferredOre(helper, "iridium");
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void iridiumOreMinedWithIronPickDropsOne(GameTestHelper helper) {
        assertMinedWithPick(helper, "iridium", Items.IRON_PICKAXE, true);
    }

    @GameTest(template = "lab", timeoutTicks = 40)
    public static void iridiumOreLowTierToolDropsNothing(GameTestHelper helper) {
        assertMinedWithPick(helper, "iridium", Items.STONE_PICKAXE, false);
    }

    @GameTest(template = "lab")
    public static void iridiumOreSmeltsToOneIridiumIngot(GameTestHelper helper) {
        assertOreSmeltsToOneIngot(helper, "iridium");
    }

    @GameTest(template = "lab")
    public static void iridiumOrePressedIntoTwoIridiumDust(GameTestHelper helper) {
        assertOrePressedIntoTwoDust(helper, "iridium");
    }

    // ------------------------------------------------------------ ore source resolution

    private static void assertOreSourceResolvesPreferredOre(GameTestHelper helper, String metal) {
        Block ore = oreBlock(metal);
        ARConfiguration config = configureOnlyOre(helper, metal);
        helper.assertTrue(oreGenerationEnabled(config), "generateOres must be true for the ore switch to take effect");
        helper.assertTrue(effectiveGeneration(config, metal),
                "expected only " + metal + " ore generation to be enabled, got tin=" + config.generateTin
                        + " aluminum=" + config.generateAluminum + " iridium=" + config.generateIridium
                        + " copper=" + config.generateCopper + " rutile=" + config.generateRutile
                        + " dilithium=" + config.generateDilithium);

        ResourceLocation tagId = ResourceLocation.fromNamespaceAndPath("c", "ores/" + metal);
        TagKey<Block> blockTag = TagKey.create(Registries.BLOCK, tagId);
        TagKey<Item> itemTag = TagKey.create(Registries.ITEM, tagId);
        helper.assertTrue(ore.defaultBlockState().is(blockTag),
                tagId + " block tag should contain " + BuiltInRegistries.BLOCK.getKey(ore));
        helper.assertTrue(new ItemStack(ore.asItem()).is(itemTag),
                tagId + " item tag should contain " + BuiltInRegistries.ITEM.getKey(ore.asItem()));

        List<?> veins = resolveDefaultPlanetOreTable(defaultPlanetGeneration());
        helper.assertTrue(veins.size() == 1,
                "expected exactly one default planet ore vein for " + metal + ", got " + veins.size());
        if (veins.isEmpty()) throw new AssertionError("no vein resolved for " + metal);
        OreConfiguration resolved = veinConfig(veins.getFirst());
        helper.assertTrue(resolved.size == 4, "expected clump size 4, got " + resolved.size);
        helper.assertTrue(veinAttempts(veins.getFirst()) == 3,
                "expected per-chunk attempts 3, got " + veinAttempts(veins.getFirst()));
        helper.assertTrue(resolved.targetStates.size() == 2,
                "expected stone and deepslate targets in one vein, got " + resolved.targetStates);
        checkTarget(helper, resolved, tagId, Materials.Ground.STONE, Blocks.STONE, ore);
        checkTarget(helper, resolved, tagId, Materials.Ground.DEEPSLATE, Blocks.DEEPSLATE, oreBlock("deepslate_" + metal));
        helper.succeed();
    }

    private static void checkTarget(GameTestHelper helper, OreConfiguration vein, ResourceLocation tag,
                                    Materials.Ground ground, Block host, Block local) {
        var matching = vein.targetStates.stream().filter(t ->
                t.target.test(host.defaultBlockState(), RandomSource.create(0))).toList();
        helper.assertTrue(matching.size() == 1, "expected exactly one target for " + host);
        Block chosen = matching.getFirst().state.getBlock();
        helper.assertTrue(Materials.ground(chosen) == ground, "wrong ground for " + chosen);
        var candidates = Materials.ores(tag, ground);
        helper.assertTrue(candidates.stream().anyMatch(h -> h.value() == local), "missing fallback " + local);
        helper.assertTrue(chosen == candidates.getFirst().value(), "unexpected ore for " + tag + " on " + host);
        boolean external = candidates.stream().anyMatch(h ->
                !Constants.MODID.equals(BuiltInRegistries.BLOCK.getKey(h.value()).getNamespace()));
        helper.assertTrue(external ? !Constants.MODID.equals(BuiltInRegistries.BLOCK.getKey(chosen).getNamespace())
                        : chosen == local, "expected external ore first, otherwise " + local);
        helper.assertTrue(Materials.replacement(local.asItem()) == chosen.asItem(),
                "drop and vein should agree for " + local + ", vein=" + chosen
                        + ", drop=" + Materials.replacement(local.asItem()));
    }

    private static boolean oreGenerationEnabled(ARConfiguration config) {
        return readBoolean(declaredField(ARConfiguration.class, "generateOres"), config);
    }

    private static boolean effectiveGeneration(ARConfiguration config, String metal) {
        boolean ores = oreGenerationEnabled(config);
        boolean tin = config.generateTin && ores;
        boolean aluminum = config.generateAluminum && ores;
        boolean iridium = config.generateIridium && ores;
        boolean copper = config.generateCopper && ores;
        boolean rutile = config.generateRutile && ores;
        boolean dilithium = config.generateDilithium && ores;
        return switch (metal) {
            case "tin" -> tin && !aluminum && !iridium && !copper && !rutile && !dilithium;
            case "aluminum" -> aluminum && !tin && !iridium && !copper && !rutile && !dilithium;
            case "iridium" -> iridium && !tin && !aluminum && !copper && !rutile && !dilithium;
            default -> false;
        };
    }

    private static ARConfiguration configureOnlyOre(GameTestHelper helper, String metal) {
        ARConfiguration config = ARConfiguration.getCurrentConfig();
        Field generateOres = declaredField(ARConfiguration.class, "generateOres");
        boolean oldOres = readBoolean(generateOres, config);
        boolean oldCopper = config.generateCopper;
        boolean oldTin = config.generateTin;
        boolean oldAluminum = config.generateAluminum;
        boolean oldIridium = config.generateIridium;
        boolean oldRutile = config.generateRutile;
        boolean oldDilithium = config.generateDilithium;
        int oldTinSize = config.tinClumpSize;
        int oldTinPerChunk = config.tinPerChunk;
        int oldAluminumSize = config.aluminumClumpSize;
        int oldAluminumPerChunk = config.aluminumPerChunk;
        int oldIridiumSize = config.IridiumClumpSize;
        int oldIridiumPerChunk = config.IridiumPerChunk;

        GameTestSupport.onFinish(helper, () -> {
            writeBoolean(generateOres, config, oldOres);
            config.generateCopper = oldCopper;
            config.generateTin = oldTin;
            config.generateAluminum = oldAluminum;
            config.generateIridium = oldIridium;
            config.generateRutile = oldRutile;
            config.generateDilithium = oldDilithium;
            config.tinClumpSize = oldTinSize;
            config.tinPerChunk = oldTinPerChunk;
            config.aluminumClumpSize = oldAluminumSize;
            config.aluminumPerChunk = oldAluminumPerChunk;
            config.IridiumClumpSize = oldIridiumSize;
            config.IridiumPerChunk = oldIridiumPerChunk;
        });

        writeBoolean(generateOres, config, true);
        config.generateCopper = false;
        config.generateRutile = false;
        config.generateDilithium = false;
        config.generateTin = "tin".equals(metal);
        config.generateAluminum = "aluminum".equals(metal);
        config.generateIridium = "iridium".equals(metal);
        config.tinClumpSize = 4;
        config.tinPerChunk = 3;
        config.aluminumClumpSize = 4;
        config.aluminumPerChunk = 3;
        config.IridiumClumpSize = 4;
        config.IridiumPerChunk = 3;
        return config;
    }

    private static PlanetGeneration defaultPlanetGeneration() {
        return new PlanetGeneration(0L, 63, ResourceLocation.withDefaultNamespace("water"),
                ResourceLocation.withDefaultNamespace("stone"), false, false, false, false,
                1f, 1f, 1f, Map.of(), 100, false, false, false);
    }

    private static List<?> resolveDefaultPlanetOreTable(PlanetGeneration generation) {
        try {
            Class<?> planetOres = Class.forName("passplease.advancedRocketry.dimension.PlanetOres");
            Class<?> table = Class.forName("passplease.advancedRocketry.dimension.PlanetOres$Table");
            Method resolve = planetOres.getDeclaredMethod("resolve", boolean.class, PlanetGeneration.class, table);
            resolve.setAccessible(true);
            return (List<?>) resolve.invoke(null, false, generation, null);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new AssertionError("cannot resolve default planet ore table", cause);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("cannot resolve default planet ore table", e);
        }
    }

    private static OreConfiguration veinConfig(Object vein) {
        return (OreConfiguration) invokeAccessor(vein, "config");
    }

    private static int veinAttempts(Object vein) {
        return (Integer) invokeAccessor(vein, "attempts");
    }

    private static Object invokeAccessor(Object target, String name) {
        try {
            Method method = target.getClass().getDeclaredMethod(name);
            method.setAccessible(true);
            return method.invoke(target);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new AssertionError("cannot read ore vein " + name, cause);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("cannot read ore vein " + name, e);
        }
    }

    private static Field declaredField(Class<?> type, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new AssertionError("missing field " + type.getName() + "." + name, e);
        }
    }

    private static boolean readBoolean(Field field, Object target) {
        try {
            return field.getBoolean(target);
        } catch (IllegalAccessException e) {
            throw new AssertionError("cannot read " + field.getName(), e);
        }
    }

    private static void writeBoolean(Field field, Object target, boolean value) {
        try {
            field.setBoolean(target, value);
        } catch (IllegalAccessException e) {
            throw new AssertionError("cannot set " + field.getName(), e);
        }
    }

    // ------------------------------------------------------------ mining

    private static void assertMinedWithPick(GameTestHelper helper, String metal, Item tool, boolean expectDrop) {
        Block ore = oreBlock(metal);
        TagKey<Block> requiredTag = TagKey.create(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath("minecraft",
                        "iridium".equals(metal) ? "needs_iron_tool" : "needs_stone_tool"));
        helper.assertTrue(ore.defaultBlockState().requiresCorrectToolForDrops(),
                "ore block should require the correct tool for drops");
        helper.assertTrue(ore.defaultBlockState().is(requiredTag),
                "expected " + BuiltInRegistries.BLOCK.getKey(ore) + " in " + requiredTag.location());
        ItemStack toolStack = new ItemStack(tool);
        boolean correct = toolStack.isCorrectToolForDrops(ore.defaultBlockState());
        helper.assertTrue(correct == expectDrop,
                "expected " + tool + " correct tool=" + expectDrop + " for "
                        + BuiltInRegistries.BLOCK.getKey(ore) + ", got " + correct);
        if (expectDrop) {
            var registered = BlockRegister.MATERIAL_BLOCKS.get(metal + "_ore");
            helper.assertTrue(registered != null && registered.get() == ore,
                    "BlockRegister.MATERIAL_BLOCKS should contain " + metal + "_ore");
            helper.assertTrue(BuiltInRegistries.BLOCK.getKey(ore)
                            .equals(ResourceLocation.fromNamespaceAndPath(Constants.MODID, metal + "_ore")),
                    "unexpected ore block id " + BuiltInRegistries.BLOCK.getKey(ore));
        }
        breakOre(helper, ore, tool, expectDrop);
    }

    private static void breakOre(GameTestHelper helper, Block ore, Item tool, boolean expectDrop) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(POS);
        helper.setBlock(POS, ore.defaultBlockState());
        ServerPlayer player = GameTestSupport.localPlayer(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        var dropsRule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean previousRule = dropsRule.get();
        dropsRule.set(true, null);
        Runnable cleanup = () -> {
            dropsRule.set(previousRule, null);
            discardDrops(level, abs);
        };
        GameTestSupport.onFinish(helper, cleanup);
        player.gameMode.destroyBlock(abs);
        helper.assertTrue(level.getBlockState(abs).isAir(), "ore block should be removed");
        helper.runAfterDelay(1, () -> {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(4));
            if (expectDrop) {
                helper.assertTrue(drops.size() == 1,
                        "expected exactly one ore drop, got " + drops);
                if (!drops.isEmpty()) {
                    ItemStack stack = drops.getFirst().getItem();
                    Item expected = Materials.replacement(ore.asItem());
                    helper.assertTrue(stack.is(expected),
                            "expected drop " + expected + ", got " + stack);
                    helper.assertTrue(stack.getCount() == 1,
                            "expected one ore item, got " + stack.getCount());
                }
            } else {
                helper.assertTrue(drops.isEmpty(),
                        "low tier tool must not drop ore, got " + drops);
            }
            cleanup.run();
            helper.succeed();
        });
    }

    // ------------------------------------------------------------ smelting

    private static void assertOreSmeltsToOneIngot(GameTestHelper helper, String metal) {
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(POS);
        Block ore = oreBlock(metal);
        Item ingot = Materials.replacement(materialItem(metal, "ingot"));
        helper.setBlock(POS, Blocks.FURNACE.defaultBlockState());
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(abs);
        helper.assertTrue(furnace != null, "furnace block entity should exist");
        furnace.setItem(0, new ItemStack(ore));
        furnace.setItem(1, new ItemStack(Items.COAL));
        Runnable cleanup = () -> {
            discardDrops(level, abs);
            level.setBlock(abs, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        };
        GameTestSupport.onFinish(helper, cleanup);
        BlockState state = level.getBlockState(abs);
        for (int tick = 0; tick < 200; tick++) {
            AbstractFurnaceBlockEntity.serverTick(level, abs, state, furnace);
        }
        helper.assertTrue(furnace.getItem(0).isEmpty(),
                "ore input should be empty after 200 cooking ticks, got " + furnace.getItem(0));
        ItemStack output = furnace.getItem(2);
        helper.assertTrue(output.is(ingot),
                "expected smelted output " + ingot + ", got " + output);
        helper.assertTrue(output.getCount() == 1,
                "expected one smelted ingot, got " + output.getCount());
        cleanup.run();
        helper.succeed();
    }

    // ------------------------------------------------------------ plate press

    private static void assertOrePressedIntoTwoDust(GameTestHelper helper, String metal) {
        ServerLevel level = helper.getLevel();
        Block ore = oreBlock(metal);
        Item dust = Materials.replacement(materialItem(metal, "dust"));
        BlockPos pressAbs = helper.absolutePos(PRESS);

        helper.setBlock(BASE, Blocks.OBSIDIAN.defaultBlockState());
        helper.setBlock(INPUT, ore.defaultBlockState());
        helper.setBlock(PRESS, BlockRegister.PLATE_PRESS.get().defaultBlockState()
                .setValue(BlockSmallPlatePress.FACING, Direction.DOWN)
                .setValue(BlockSmallPlatePress.EXTENDED, false));
        helper.setBlock(PRESS.east(), Blocks.REDSTONE_BLOCK);
        helper.setBlock(PRESS.above(), Blocks.REDSTONE_BLOCK);

        Runnable cleanup = () -> cleanupPress(helper, pressAbs);
        GameTestSupport.onFinish(helper, cleanup);
        helper.runAfterDelay(5, () -> {
            helper.assertBlockNotPresent(ore, INPUT);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pressAbs).inflate(4));
            int total = drops.stream().mapToInt(entity -> entity.getItem().getCount()).sum();
            helper.assertTrue(total == 2,
                    "expected exactly 2 dust items, got " + drops);
            for (ItemEntity drop : drops) {
                helper.assertTrue(drop.getItem().is(dust),
                        "unexpected extra drop " + drop.getItem());
            }
            cleanup.run();
            helper.succeed();
        });
    }

    private static void cleanupPress(GameTestHelper helper, BlockPos pressAbs) {
        ServerLevel level = helper.getLevel();
        level.setBlock(helper.absolutePos(PRESS.east()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(helper.absolutePos(PRESS.above()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pressAbs, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(helper.absolutePos(INPUT), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(helper.absolutePos(BASE), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        discardDrops(level, pressAbs);
    }

    // ------------------------------------------------------------ registries and cleanup

    private static Block oreBlock(String metal) {
        var registered = BlockRegister.MATERIAL_BLOCKS.get(metal + "_ore");
        if (registered == null) throw new AssertionError("BlockRegister.MATERIAL_BLOCKS missing " + metal + "_ore");
        Block block = registered.get();
        if (block == Blocks.AIR) throw new AssertionError(metal + "_ore is not registered");
        return block;
    }

    private static Item materialItem(String metal, String form) {
        return ItemRegister.MATERIAL_ITEMS.stream()
                .filter(material -> material.metal().equals(metal) && material.form().equals(form))
                .findFirst()
                .map(material -> material.item().get())
                .orElseThrow(() -> new AssertionError("ItemRegister.MATERIAL_ITEMS missing " + metal + "_" + form));
    }

    private static void discardDrops(ServerLevel level, BlockPos center) {
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(4))) {
            entity.discard();
        }
    }
}
