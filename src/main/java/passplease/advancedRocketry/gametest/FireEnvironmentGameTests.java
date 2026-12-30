package passplease.advancedRocketry.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.atmosphere.Combustion;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;

/**
 * Server-side tests for vanilla combustion, environmental ignition, lightning and daylight rules.
 *
 * <p>These cases rely on the production mixins and data tags being loaded at runtime; the static
 * compilation check cannot verify mixin application. Fire spread boundaries (controllable adjacent
 * atmosphere cells plus deterministic spread success) and explosion ignition (fixed ignition
 * randomness fixture) are intentionally omitted.
 */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class FireEnvironmentGameTests {
    private static final BlockPos STONE_TARGET = new BlockPos(5, 2, 5);

    private static BlockHitResult topHit(BlockPos absolute) {
        return new BlockHitResult(new Vec3(absolute.getX() + 0.5, absolute.getY() + 1.0,
                absolute.getZ() + 0.5), Direction.UP, absolute, true);
    }

    private static void useOnTop(GameTestHelper helper, BlockPos relative, Player player) {
        BlockPos abs = helper.absolutePos(relative);
        helper.useBlock(relative, player, topHit(abs));
    }

    private static boolean hasFireNear(ServerLevel level, BlockPos center, int radius) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius),
                center.offset(radius, radius, radius))) {
            if (level.getBlockState(pos).is(Blocks.FIRE)) return true;
        }
        return false;
    }

    @GameTest(batch = "netherrackFireExtinguishesInVacuum", template = "lab", timeoutTicks = 80)
    public static void netherrackFireExtinguishesInVacuum(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        AtmosphereCommitGameTests.buildShell(helper);
        BlockPos netherrackRel = new BlockPos(7, 2, 9);
        BlockPos fireRel = new BlockPos(7, 3, 9);
        helper.setBlock(netherrackRel, Blocks.NETHERRACK);
        AtmosphereCommitGameTests.placeVent(helper, AtmosphereCommitGameTests.ROOM_VENT,
                Direction.EAST, AtmosphereCommitGameTests.ROOM_POWER);
        var vent = (passplease.advancedRocketry.tile.atmosphere.TileOxygenVent)
                helper.getBlockEntity(AtmosphereCommitGameTests.ROOM_VENT);
        vent.whenChunkLoaded();
        BlockPos fireAbs = helper.absolutePos(fireRel);
        helper.assertTrue(Combustion.canBurn(level, fireAbs),
                "pressurized room should allow placing fire before revoking oxygen");
        helper.setBlock(fireRel, Blocks.FIRE);
        helper.assertTrue(helper.getBlockState(fireRel).is(Blocks.FIRE),
                "fire should be placed on netherrack while oxygen is supplied");
        AtmosphereHandler.onBlockChanged(level, fireAbs);
        AtmosphereHandler.removeAtmosphere(vent);
        AtmosphereCommitGameTests.handlerTick(helper);
        helper.assertFalse(Combustion.canBurn(level, fireAbs), "room must be in vacuum after oxygen removal");
        BlockState fireState = level.getBlockState(fireAbs);
        if (fireState.is(Blocks.FIRE)) {
            fireState.tick(level, fireAbs, level.random);
        }
        helper.assertTrue(level.getBlockState(fireAbs).isAir(),
                "fire must extinguish on its next tick in vacuum, got " + level.getBlockState(fireAbs));
        helper.assertTrue(helper.getBlockState(netherrackRel).is(Blocks.NETHERRACK),
                "netherrack fire source must remain netherrack in vacuum");
        helper.succeed();
    }

    @GameTest(batch = "manualIgnitionBlockedInVacuumButWorksInOxygen", template = "lab", timeoutTicks = 80)
    public static void manualIgnitionBlockedInVacuumButWorksInOxygen(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        helper.setBlock(STONE_TARGET, Blocks.STONE);
        helper.setBlock(STONE_TARGET.above(), Blocks.AIR);
        BlockPos targetAbs = helper.absolutePos(STONE_TARGET);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
        flint.setDamageValue(10);
        player.setItemInHand(InteractionHand.MAIN_HAND, flint);
        useOnTop(helper, STONE_TARGET, player);
        helper.assertFalse(helper.getBlockState(STONE_TARGET.above()).is(Blocks.FIRE),
                "flint and steel must not place fire on stone in vacuum");
        helper.assertFalse(hasFireNear(level, targetAbs, 1), "vacuum ignition must not create nearby fire");
        helper.assertTrue(helper.getBlockState(STONE_TARGET).is(Blocks.STONE),
                "target stone should remain in place");
        helper.assertFalse(helper.getBlockState(STONE_TARGET.above()).is(Blocks.MAGMA_BLOCK),
                "vacuum ignition must not create magma block");
        ItemStack flintAfter = player.getItemInHand(InteractionHand.MAIN_HAND);
        helper.assertTrue(flintAfter.is(Items.FLINT_AND_STEEL) && flintAfter.getCount() == 1
                        && flintAfter.getDamageValue() == 10,
                "blocked flint and steel use must not consume durability, got " + flintAfter);

        ItemStack charge = new ItemStack(Items.FIRE_CHARGE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, charge);
        useOnTop(helper, STONE_TARGET, player);
        helper.assertFalse(helper.getBlockState(STONE_TARGET.above()).is(Blocks.FIRE),
                "fire charge must not place fire on stone in vacuum");
        ItemStack chargeAfter = player.getItemInHand(InteractionHand.MAIN_HAND);
        helper.assertTrue(chargeAfter.is(Items.FIRE_CHARGE) && chargeAfter.getCount() == 3,
                "blocked fire charge use must not shrink the stack, got " + chargeAfter);

        AtmosphereCommitGameTests.buildShell(helper);
        BlockPos oxygenStoneRel = new BlockPos(7, 2, 9);
        helper.setBlock(oxygenStoneRel, Blocks.STONE);
        helper.setBlock(oxygenStoneRel.above(), Blocks.AIR);
        BlockPos oxygenTargetRel = new BlockPos(9, 2, 9);
        helper.setBlock(oxygenTargetRel, Blocks.STONE);
        helper.setBlock(oxygenTargetRel.above(), Blocks.AIR);
        AtmosphereCommitGameTests.placeVent(helper, AtmosphereCommitGameTests.ROOM_VENT,
                Direction.EAST, AtmosphereCommitGameTests.ROOM_POWER);
        ((passplease.advancedRocketry.tile.atmosphere.TileOxygenVent)
                helper.getBlockEntity(AtmosphereCommitGameTests.ROOM_VENT)).whenChunkLoaded();
        helper.assertTrue(Combustion.canBurn(level, helper.absolutePos(oxygenStoneRel.above())),
                "pressurized room should allow combustion");

        ItemStack oxygenFlint = new ItemStack(Items.FLINT_AND_STEEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, oxygenFlint);
        useOnTop(helper, oxygenStoneRel, player);
        helper.assertTrue(helper.getBlockState(oxygenStoneRel.above()).is(Blocks.FIRE),
                "flint and steel should ignite stone top in oxygen, got "
                        + helper.getBlockState(oxygenStoneRel.above()));

        ItemStack oxygenCharge = new ItemStack(Items.FIRE_CHARGE, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, oxygenCharge);
        useOnTop(helper, oxygenTargetRel, player);
        helper.assertTrue(helper.getBlockState(oxygenTargetRel.above()).is(Blocks.FIRE),
                "fire charge should ignite stone top in oxygen, got "
                        + helper.getBlockState(oxygenTargetRel.above()));
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getCount() == 2,
                "successful oxygen fire charge use should consume one item");
        helper.succeed();
    }

    @GameTest(batch = "dispenserFlintAndSteelDoesNotIgniteVacuum", template = "lab", timeoutTicks = 60)
    public static void dispenserFlintAndSteelDoesNotIgniteVacuum(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        BlockPos dispenserRel = new BlockPos(5, 2, 5);
        BlockPos frontRel = dispenserRel.east();
        helper.setBlock(frontRel.below(), Blocks.STONE);
        helper.setBlock(frontRel, Blocks.AIR);
        helper.setBlock(dispenserRel, Blocks.DISPENSER.defaultBlockState()
                .setValue(DispenserBlock.FACING, Direction.EAST));
        DispenserBlockEntity dispenser = (DispenserBlockEntity) helper.getBlockEntity(dispenserRel);
        dispenser.setItem(0, new ItemStack(Items.FLINT_AND_STEEL));
        helper.setBlock(dispenserRel.west(), Blocks.REDSTONE_BLOCK);
        helper.assertTrue(helper.getBlockState(dispenserRel).getValue(DispenserBlock.TRIGGERED),
                "powered dispenser should become triggered");
        BlockPos dispenserAbs = helper.absolutePos(dispenserRel);
        helper.assertTrue(level.getBlockTicks().hasScheduledTick(dispenserAbs, Blocks.DISPENSER),
                "powered dispenser should schedule its dispense tick");
        helper.runAfterDelay(8, () -> {
            helper.assertFalse(helper.getBlockState(frontRel).is(Blocks.FIRE),
                    "dispenser flint and steel must not place fire in vacuum");
            helper.assertFalse(hasFireNear(level, helper.absolutePos(frontRel), 2),
                    "dispenser must not create nearby fire in vacuum");
            helper.assertFalse(level.getBlockTicks().hasScheduledTick(dispenserAbs, Blocks.DISPENSER),
                    "dispenser tick should have executed");
            ItemStack remaining = dispenser.getItem(0);
            helper.assertTrue(remaining.is(Items.FLINT_AND_STEEL) && remaining.getCount() == 1
                            && remaining.getDamageValue() == 0,
                    "blocked dispense must leave flint and steel unchanged, got " + remaining);
            helper.succeed();
        });
    }

    @GameTest(batch = "fireChargeImpactDoesNotIgniteVacuum", template = "lab", timeoutTicks = 60)
    public static void fireChargeImpactDoesNotIgniteVacuum(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        BlockPos stoneRel = new BlockPos(7, 2, 7);
        helper.setBlock(stoneRel, Blocks.STONE);
        GameTestSupport.fill(helper, 5, 3, 5, 9, 6, 9, Blocks.AIR);
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        SmallFireball fireball = new SmallFireball(level, stoneAbs.getX() + 0.5,
                stoneAbs.getY() + 1.5, stoneAbs.getZ() + 0.5, new Vec3(0.0, -0.5, 0.0));
        GameTestSupport.onFinish(helper, () -> {
            if (!fireball.isRemoved()) fireball.discard();
        });
        helper.assertTrue(level.addFreshEntity(fireball), "small fireball should join the test level");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(level.getEntitiesOfClass(SmallFireball.class,
                            new AABB(stoneAbs).inflate(8.0)).isEmpty(),
                    "small fireball should have hit the stone and been discarded");
            helper.assertFalse(helper.getBlockState(stoneRel.above()).is(Blocks.FIRE),
                    "fire charge impact must not place fire on stone in vacuum");
            helper.assertFalse(hasFireNear(level, stoneAbs, 2),
                    "fire charge impact must not create nearby fire in vacuum");
            helper.assertTrue(helper.getBlockState(stoneRel).is(Blocks.STONE),
                    "target stone must remain stone");
            helper.succeed();
        });
    }

    @GameTest(batch = "lightningJoinRequiresDensityAboveThreshold", template = "lab")
    public static void lightningJoinRequiresDensityAboveThreshold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Planet planet = DimensionManager.get(level.getServer()).getPlanet(level.dimension())
                .orElseThrow(() -> new AssertionError("test level is not bound to a planet: "
                        + level.dimension().location()));
        int originalDensity = planet.getAtmosphereDensity();
        GameTestSupport.onFinish(helper, () -> planet.setAtmosphereDensityDirect(originalDensity));
        BlockPos pos = helper.absolutePos(STONE_TARGET);

        planet.setAtmosphereDensityDirect(75);
        helper.assertFalse(Combustion.allowsLightning(level),
                "density 75 should not allow lightning on " + planet.getId());
        LightningBolt blocked = EntityType.LIGHTNING_BOLT.create(level);
        helper.assertTrue(blocked != null, "could not create lightning bolt");
        blocked.setPos(pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
        helper.assertFalse(level.addFreshEntity(blocked),
                "lightning bolt join should be cancelled at density 75");
        blocked.discard();

        planet.setAtmosphereDensityDirect(76);
        helper.assertTrue(Combustion.allowsLightning(level),
                "density 76 should allow lightning on " + planet.getId());
        LightningBolt allowed = EntityType.LIGHTNING_BOLT.create(level);
        helper.assertTrue(allowed != null, "could not create lightning bolt");
        allowed.setPos(pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
        helper.assertTrue(level.addFreshEntity(allowed),
                "lightning bolt join should be allowed at density 76");
        allowed.discard();
        helper.succeed();
    }

    @GameTest(batch = "realLightningHeatsStoneOnOxygenFreePlanet", template = "empty", timeoutTicks = 200)
    public static void realLightningHeatsStoneOnOxygenFreePlanet(GameTestHelper helper) {
        ResourceKey<Level> marsKey = ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath(Constants.MODID, "mars"));
        ServerLevel mars = PlanetWorldGameTestSupport.level(helper, marsKey);
        Planet planet = DimensionManager.get(mars.getServer()).getPlanet(marsKey)
                .orElseThrow(() -> new AssertionError("mars dimension is not bound to a planet"));
        helper.assertFalse(planet.hasOxygen, "mars fixture must be oxygen-free");
        int originalDensity = planet.getAtmosphereDensity();
        GameTestSupport.onFinish(helper, () -> planet.setAtmosphereDensityDirect(originalDensity));
        planet.setAtmosphereDensityDirect(100);
        var future = PlanetWorldGameTestSupport.load(mars, 0, 0, ChunkStatus.FULL);
        helper.succeedWhen(() -> {
            helper.assertTrue(future.isDone(), "mars chunk still loading");
            BlockPos stone = new BlockPos(8, 100, 8);
            BlockPos air = stone.above();
            mars.setBlockAndUpdate(stone, Blocks.COBBLESTONE.defaultBlockState());
            mars.setBlockAndUpdate(air, Blocks.AIR.defaultBlockState());
            helper.assertTrue(Combustion.allowsLightning(mars), "dense mars should allow lightning");
            helper.assertFalse(Combustion.canBurn(mars, air),
                    "oxygen-free mars must suppress combustion");
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(mars);
            helper.assertTrue(bolt != null, "could not create lightning bolt");
            bolt.setPos(stone.getX() + 0.5, stone.getY() + 1.0, stone.getZ() + 0.5);
            GameTestSupport.onFinish(helper, () -> {
                if (!bolt.isRemoved()) bolt.discard();
            });
            helper.assertTrue(mars.addFreshEntity(bolt), "real lightning should join mars");
            bolt.tick();
            helper.assertTrue(mars.getBlockState(stone).is(Blocks.MAGMA_BLOCK),
                    "real lightning should turn the struck magma-tag stone into magma block, got "
                            + mars.getBlockState(stone));
            helper.assertFalse(hasFireNear(mars, stone, 2),
                    "oxygen-free mars lightning must not leave fire");
            bolt.discard();
        });
    }

    static void prepareAir(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        AtmosphereHandler.setDefaultAtmosphere(helper.getLevel(), AtmosphereType.AIR);
    }

    @GameTest(batch = "portalForms", template = "lab", timeoutTicks = 120)
    public static void portalFormsOnlyInOverworld(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        ServerLevel nether = DimensionGameTestSupport.requiredLevel(helper, Level.NETHER);
        BlockPos origin = helper.absolutePos(new BlockPos(4, 2, 4));
        prepareAir(helper);
        BlockPos netherOrigin = origin.atY(90);
        BlockPos netherBottom = netherOrigin.offset(1, 0, 0);
        BlockPos netherFirePos = netherBottom.above();
        int chunkX = origin.getX() >> 4;
        int chunkZ = origin.getZ() >> 4;
        var netherFuture = PlanetWorldGameTestSupport.load(nether, chunkX, chunkZ, ChunkStatus.FULL);
        GameTestSupport.onFinish(helper, () -> {
            clearPortalArea(overworld, origin);
            clearPortalArea(nether, netherOrigin);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(netherFuture.isDone(), "nether chunk still loading");
            clearPortalArea(overworld, origin);
            clearPortalArea(nether, netherOrigin);
            buildPortalFrame(overworld, origin);
            buildPortalFrame(nether, netherOrigin);
            BlockPos frameBottom = origin.offset(1, 0, 0);
            BlockPos firePos = origin.offset(1, 1, 0);
            helper.assertTrue(Combustion.canBurn(overworld, firePos),
                    "overworld fixture must allow combustion");
            helper.assertTrue(Combustion.canBurn(nether, netherFirePos),
                    "nether fixture must allow combustion");
            ItemStack flint = new ItemStack(Items.FLINT_AND_STEEL);
            BlockHitResult hit = new BlockHitResult(new Vec3(frameBottom.getX() + 0.5,
                    frameBottom.getY() + 1.0, frameBottom.getZ() + 0.5), Direction.UP, frameBottom, true);
            flint.useOn(new UseOnContext(overworld, null, InteractionHand.MAIN_HAND, flint, hit));
            helper.assertTrue(overworld.getBlockState(origin.offset(1, 1, 0)).is(Blocks.NETHER_PORTAL),
                    "overworld frame should form a portal, got "
                            + overworld.getBlockState(origin.offset(1, 1, 0)));
            helper.assertTrue(overworld.getBlockState(origin.offset(2, 3, 0)).is(Blocks.NETHER_PORTAL),
                    "overworld portal should fill the frame interior");
            ItemStack netherFlint = new ItemStack(Items.FLINT_AND_STEEL);
            BlockHitResult netherHit = new BlockHitResult(Vec3.atBottomCenterOf(netherFirePos),
                    Direction.UP, netherBottom, true);
            netherFlint.useOn(new UseOnContext(nether, null, InteractionHand.MAIN_HAND, netherFlint, netherHit));
            helper.assertTrue(nether.getBlockState(netherFirePos).is(Blocks.FIRE),
                    "nether frame should accept fire while skipping portal formation, got "
                            + nether.getBlockState(netherFirePos));
            for (int x = 1; x <= 2; x++) for (int y = 1; y <= 3; y++) {
                helper.assertFalse(nether.getBlockState(netherOrigin.offset(x, y, 0)).is(Blocks.NETHER_PORTAL),
                        "nether frame must not form a portal at " + netherOrigin.offset(x, y, 0));
            }
        });
    }

    private static void clearPortalArea(ServerLevel level, BlockPos origin) {
        for (int x = -1; x <= 4; x++) for (int y = -1; y <= 5; y++) for (int z = -1; z <= 1; z++) {
            BlockPos pos = origin.offset(x, y, z);
            if (level.hasChunkAt(pos)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static void buildPortalFrame(ServerLevel level, BlockPos origin) {
        for (int x = 0; x <= 3; x++) {
            level.setBlockAndUpdate(origin.offset(x, 0, 0), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(x, 4, 0), Blocks.OBSIDIAN.defaultBlockState());
        }
        for (int y = 1; y <= 3; y++) {
            level.setBlockAndUpdate(origin.offset(0, y, 0), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(3, y, 0), Blocks.OBSIDIAN.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(1, y, 0), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(origin.offset(2, y, 0), Blocks.AIR.defaultBlockState());
        }
    }

    @GameTest(batch = "burningEntitiesClearFireInVacuum", template = "lab", timeoutTicks = 60)
    public static void burningEntitiesClearFireInVacuum(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(STONE_TARGET);
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.AIR);

        Pig pig = EntityType.PIG.create(level);
        Arrow arrow = EntityType.ARROW.create(level);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(pig != null && arrow != null, "could not create test entities");
        pig.setPos(base.getX() + 0.5, base.getY() + 0.5, base.getZ() + 0.5);
        arrow.setPos(base.getX() + 1.5, base.getY() + 0.5, base.getZ() + 0.5);
        player.setPos(base.getX() + 2.5, base.getY() + 0.5, base.getZ() + 0.5);
        ItemEntity item = new ItemEntity(level, base.getX() + 3.5, base.getY() + 0.5,
                base.getZ() + 0.5, new ItemStack(Items.STONE));
        try {
            pig.setRemainingFireTicks(100);
            arrow.setRemainingFireTicks(100);
            player.setRemainingFireTicks(100);
            item.setRemainingFireTicks(100);
            helper.assertTrue(pig.getRemainingFireTicks() > 0 && arrow.getRemainingFireTicks() > 0
                            && player.getRemainingFireTicks() > 0 && item.getRemainingFireTicks() > 0,
                    "oxygen teammate atmosphere should allow entities to start burning");

            AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.VACUUM);
            pig.baseTick();
            arrow.baseTick();
            player.baseTick();
            item.baseTick();
            helper.assertTrue(pig.getRemainingFireTicks() <= 0 && !pig.isOnFire(),
                    "burning pig should clear fire in vacuum, ticks=" + pig.getRemainingFireTicks());
            helper.assertTrue(arrow.getRemainingFireTicks() <= 0 && !arrow.isOnFire(),
                    "burning arrow should clear fire in vacuum, ticks=" + arrow.getRemainingFireTicks());
            helper.assertTrue(player.getRemainingFireTicks() <= 0 && !player.isOnFire(),
                    "burning player should clear fire in vacuum, ticks=" + player.getRemainingFireTicks());
            helper.assertTrue(item.getRemainingFireTicks() <= 0 && !item.isOnFire(),
                    "burning item should clear fire in vacuum, ticks=" + item.getRemainingFireTicks());
        } finally {
            pig.discard();
            arrow.discard();
            item.discard();
        }
        helper.succeed();
    }

    @GameTest(batch = "daylightDamagesMobsWithoutOxygenWithoutFire", template = "lab", skyAccess = true, timeoutTicks = 80)
    public static void daylightDamagesMobsWithoutOxygenWithoutFire(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        AtmosphereHandler.setDefaultAtmosphere(level, AtmosphereType.NOO2);
        GameTestSupport.fill(helper, 0, 1, 0, 15, 1, 15, Blocks.STONE);
        GameTestSupport.fill(helper, 0, 2, 0, 15, 9, 15, Blocks.AIR);
        long previousTime = level.getDayTime();
        GameTestSupport.onFinish(helper, () -> {
            level.setDayTime(previousTime);
            level.updateSkyBrightness();
        });
        level.setDayTime(6000L);
        level.updateSkyBrightness();
        helper.assertTrue(level.isDay(), "daylight fixture requires daytime");

        Zombie zombie = EntityType.ZOMBIE.create(level);
        AbstractSkeleton skeleton = EntityType.SKELETON.create(level);
        helper.assertTrue(zombie != null && skeleton != null, "could not create hostile test mobs");
        positionMob(helper, zombie, new BlockPos(5, 2, 5));
        positionMob(helper, skeleton, new BlockPos(8, 2, 5));
        helper.assertTrue(level.canSeeSky(BlockPos.containing(zombie.getX(), zombie.getEyeY(), zombie.getZ())),
                "zombie fixture requires sky access");
        helper.assertTrue(level.canSeeSky(BlockPos.containing(skeleton.getX(), skeleton.getEyeY(), skeleton.getZ())),
                "skeleton fixture requires sky access");

        int zombieSteps = damageWithinSteps(zombie);
        int skeletonSteps = damageWithinSteps(skeleton);
        helper.assertTrue(zombieSteps > 0 && zombie.getHealth() < zombie.getMaxHealth(),
                "sunlight should damage helmetless zombie without oxygen, steps=" + zombieSteps
                        + " health=" + zombie.getHealth());
        helper.assertTrue(skeletonSteps > 0 && skeleton.getHealth() < skeleton.getMaxHealth(),
                "sunlight should damage helmetless skeleton without oxygen, steps=" + skeletonSteps
                        + " health=" + skeleton.getHealth());
        zombie.baseTick();
        skeleton.baseTick();
        helper.assertFalse(zombie.isOnFire() || zombie.getRemainingFireTicks() > 0,
                "daylight damage must not leave zombie burning, ticks=" + zombie.getRemainingFireTicks());
        helper.assertFalse(skeleton.isOnFire() || skeleton.getRemainingFireTicks() > 0,
                "daylight damage must not leave skeleton burning, ticks=" + skeleton.getRemainingFireTicks());

        Zombie helmetedZombie = EntityType.ZOMBIE.create(level);
        AbstractSkeleton helmetedSkeleton = EntityType.SKELETON.create(level);
        helper.assertTrue(helmetedZombie != null && helmetedSkeleton != null,
                "could not create helmeted control mobs");
        positionMob(helper, helmetedZombie, new BlockPos(5, 2, 9));
        positionMob(helper, helmetedSkeleton, new BlockPos(8, 2, 9));
        helmetedZombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        helmetedSkeleton.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        int controlSteps = Math.max(200, Math.max(zombieSteps, skeletonSteps));
        for (int i = 0; i < controlSteps; i++) {
            helmetedZombie.aiStep();
            helmetedSkeleton.aiStep();
        }
        helper.assertTrue(helmetedZombie.getHealth() == helmetedZombie.getMaxHealth(),
                "helmeted zombie must not take daylight damage, health=" + helmetedZombie.getHealth());
        helper.assertTrue(helmetedSkeleton.getHealth() == helmetedSkeleton.getMaxHealth(),
                "helmeted skeleton must not take daylight damage, health=" + helmetedSkeleton.getHealth());
        helper.assertFalse(helmetedZombie.isOnFire() || helmetedZombie.getRemainingFireTicks() > 0,
                "helmeted zombie must not burn");
        helper.assertFalse(helmetedSkeleton.isOnFire() || helmetedSkeleton.getRemainingFireTicks() > 0,
                "helmeted skeleton must not burn");
        zombie.discard();
        skeleton.discard();
        helmetedZombie.discard();
        helmetedSkeleton.discard();
        helper.succeed();
    }

    private static void positionMob(GameTestHelper helper, net.minecraft.world.entity.Mob mob, BlockPos relative) {
        BlockPos abs = helper.absolutePos(relative);
        mob.setPos(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
    }

    private static int damageWithinSteps(net.minecraft.world.entity.Mob mob) {
        float start = mob.getHealth();
        for (int i = 1; i <= 2000; i++) {
            mob.aiStep();
            if (mob.getHealth() < start) return i;
        }
        return 0;
    }

    @GameTest(batch = "fireAspectDamagesWithoutSustainedFireInVacuum", template = "lab")
    public static void fireAspectDamagesWithoutSustainedFireInVacuum(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(STONE_TARGET);
        Pig pig = EntityType.PIG.create(level);
        helper.assertTrue(pig != null, "could not create pig target");
        pig.setPos(base.getX() + 0.5, base.getY() + 0.5, base.getZ() + 0.5);
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        Holder<Enchantment> fireAspect = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(Enchantments.FIRE_ASPECT)
                .orElseThrow(() -> new IllegalStateException("missing fire aspect enchantment"));
        sword.enchant(fireAspect, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.setPos(base.getX() + 1.5, base.getY() + 0.5, base.getZ() + 0.5);

        helper.assertFalse(Combustion.canBurn(level, pig.blockPosition()),
                "pig fixture must be in vacuum");
        player.attack(pig);
        helper.assertTrue(pig.getHealth() < pig.getMaxHealth(),
                "fire aspect attack should deal melee damage, health=" + pig.getHealth());
        helper.assertTrue(pig.getRemainingFireTicks() <= 0 && !pig.isOnFire(),
                "fire aspect must not ignite target in vacuum, ticks=" + pig.getRemainingFireTicks());
        pig.baseTick();
        helper.assertTrue(pig.getRemainingFireTicks() <= 0 && !pig.isOnFire(),
                "next entity tick must keep target unburned, ticks=" + pig.getRemainingFireTicks());
        pig.discard();
        helper.succeed();
    }

    @GameTest(batch = "lavaRandomIgnition", template = "lab", timeoutTicks = 60)
    public static void lavaRandomIgnitionHeatsStoneWithoutFireInVacuum(GameTestHelper helper) {
        AtmosphereCommitGameTests.prepareAtmosphere(helper);
        ServerLevel level = helper.getLevel();
        BlockPos stoneRel = new BlockPos(5, 2, 5);
        BlockPos lavaRel = new BlockPos(6, 2, 6);
        BlockPos airRel = stoneRel.above();
        helper.setBlock(stoneRel, Blocks.STONE);
        helper.setBlock(airRel, Blocks.AIR);
        helper.setBlock(lavaRel, Blocks.LAVA);
        BlockPos stoneAbs = helper.absolutePos(stoneRel);
        BlockPos lavaAbs = helper.absolutePos(lavaRel);
        helper.assertFalse(Combustion.canBurn(level, helper.absolutePos(airRel)),
                "lava fixture must be in vacuum");
        BlockState lavaState = level.getBlockState(lavaAbs);
        helper.assertTrue(lavaState.getFluidState().isSource(), "fixture lava must be a source");
        BlockPos fireAbs = helper.absolutePos(airRel);
        var fireTick = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK);
        boolean previous = fireTick.get();
        try {
            fireTick.set(true, null);
            lavaState.getFluidState().randomTick(level, lavaAbs, new ZeroRandom());
        } finally {
            fireTick.set(previous, null);
        }
        helper.assertTrue(level.getBlockState(stoneAbs).is(Blocks.MAGMA_BLOCK),
                "lava random ignition should heat the tagged stone, got " + level.getBlockState(stoneAbs));
        helper.assertTrue(level.getBlockState(fireAbs).isAir(),
                "lava ignition event must not leave fire in vacuum, got " + level.getBlockState(fireAbs));
        helper.assertTrue(level.getBlockState(lavaAbs).is(Blocks.LAVA)
                        && level.getBlockState(lavaAbs).getFluidState().isSource(),
                "lava source must remain unchanged");
        helper.assertFalse(hasFireNear(level, stoneAbs, 2), "lava ignition must not create fire nearby");
        helper.succeed();
    }

    private static final class ZeroRandom extends LegacyRandomSource {
        ZeroRandom() {
            super(0L);
        }

        @Override
        public int nextInt(int bound) {
            return 0;
        }
    }
}
