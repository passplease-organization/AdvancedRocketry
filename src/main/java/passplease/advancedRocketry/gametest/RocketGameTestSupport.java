package passplease.advancedRocketry.gametest;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.block.FluidsRegister;
import passplease.advancedRocketry.entity.RocketEntity;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.rocket.FlightPlan;
import passplease.advancedRocketry.tile.RocketComputer;
import passplease.advancedRocketry.tile.TileFluidTank;
import passplease.advancedRocketry.tile.multiblock.TileRocketBuilder;

/** Launch-pad, rocket and hangar fixtures used by station-facility and unmanned-mission tests. */
final class RocketGameTestSupport {
    static final ResourceLocationFixed ASTEROID_FIXED = new ResourceLocationFixed("fixed");
    static final ResourceLocationFixed ASTEROID_QUICK = new ResourceLocationFixed("quick");
    private static final AtomicInteger NEXT_STATION = new AtomicInteger(400);

    private RocketGameTestSupport() {}

    record ResourceLocationFixed(String path) {
        net.minecraft.resources.ResourceLocation id() {
            return DimensionGameTestSupport.testId(path);
        }
    }

    static int nextStationId() {
        return NEXT_STATION.getAndIncrement();
    }

    static ServerPlayer playerNear(net.minecraft.gametest.framework.GameTestHelper helper, ServerLevel level, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        player.getAbilities().mayBuild = true;
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        return player;
    }

    static void load(ServerLevel level, BlockPos pos) {
        level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, true);
    }

    // Compact fixtures depend on the 8-block tower for their scan duration.
    static BlockPos placePad(ServerLevel level, BlockPos builder, Block builderBlock) {
        return placePad(level, builder, builderBlock, 8);
    }

    static void placeFlightPad(ServerLevel level, BlockPos builder) {
        // The tower starts at floor level, one block below the 12-block rocket.
        placePad(level, builder, BlockRegister.ROCKET_BUILDER.get(), 13);
    }

    private static BlockPos placePad(ServerLevel level, BlockPos builder, Block builderBlock, int towerHeight) {
        load(level, builder);
        level.setBlock(builder, builderBlock.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), Block.UPDATE_ALL);
        BlockPos floorOrigin = builder.below().north();
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < 5; z++) {
                level.setBlock(floorOrigin.offset(x, 0, -z), BlockRegister.LAUNCHPAD.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        BlockPos tower = floorOrigin.offset(0, 0, -5);
        for (int y = 0; y < towerHeight; y++) {
            level.setBlock(tower.above(y), BlockRegister.STRUCTURE_TOWER.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        TileRocketBuilder tile = (TileRocketBuilder) level.getBlockEntity(builder);
        if (tile == null || tile.refresh(level) != MultiBlockController.Validation.VALID) {
            throw new IllegalStateException("launch pad failed to assemble at " + builder);
        }
        return floorOrigin.above();
    }

    static BlockPos rocketBase(BlockPos builder) {
        return builder.below().north().above();
    }

    static void placeFlightRocket(ServerLevel level, BlockPos builder, ItemStack chip) {
        BlockPos base = rocketBase(builder);
        level.setBlock(base, BlockRegister.ADVANCED_ROCKET_MOTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 1; i <= 10; i++) {
            level.setBlock(base.above(i), BlockRegister.FUEL_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos computer = base.above(11);
        level.setBlock(computer, BlockRegister.GUIDANCE_COMPUTER.get().defaultBlockState(), Block.UPDATE_ALL);
        if (chip != null && !chip.isEmpty()) {
            RocketComputer tile = (RocketComputer) level.getBlockEntity(computer);
            tile.chip.setStackInSlot(0, chip);
        }
    }

    static void placeCargoChest(ServerLevel level, BlockPos builder, ItemStack stack) {
        BlockPos chest = rocketBase(builder).east();
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (!stack.isEmpty() && level.getBlockEntity(chest) instanceof ChestBlockEntity inventory) {
            inventory.setItem(0, stack);
        }
    }

    static void placeCargoTank(ServerLevel level, BlockPos builder, FluidStack fluid) {
        BlockPos tankPos = rocketBase(builder).west();
        level.setBlock(tankPos, BlockRegister.FLUID_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!fluid.isEmpty() && level.getBlockEntity(tankPos) instanceof TileFluidTank tank) {
            tank.fill(fluid, FluidAction.EXECUTE);
        }
    }

    static void placeBay(ServerLevel level, BlockPos builder, ItemStack payload) {
        BlockPos bay = rocketBase(builder).east(2);
        level.setBlock(bay, BlockRegister.SATELLITE_BAY.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!payload.isEmpty()) {
            var tile = level.getBlockEntity(bay);
            ((passplease.advancedRocketry.tile.Facility) tile).items().setStackInSlot(0, payload);
        }
    }

    static RocketEntity assemble(ServerLevel level, BlockPos builder, ServerPlayer player) {
        TileRocketBuilder tile = (TileRocketBuilder) level.getBlockEntity(builder);
        return RocketEntity.assemble(player, tile).orElseThrow(
                () -> new IllegalStateException("rocket failed to assemble at " + builder));
    }

    static void fillFuel(RocketEntity rocket) {
        var fuel = rocket.propulsion();
        for (int i = 0; i < fuel.getTanks(); i++) {
            int space = fuel.getTankCapacity(i) - fuel.getFluidInTank(i).getAmount();
            if (space > 0) fuel.fill(new FluidStack(FluidsRegister.fluidRocketFuel, space), FluidAction.EXECUTE);
        }
    }

    static ItemStack planetChip(net.minecraft.resources.ResourceLocation planet) {
        ItemStack chip = new ItemStack(ItemRegister.PLANET_CHIP.get());
        CompoundTag tag = new FlightPlan(planet, 0, 0, 0).save();
        CustomData.update(DataComponents.CUSTOM_DATA, chip, data -> data.put(FlightPlan.KEY, tag));
        return chip;
    }

    static ItemStack asteroidChip(net.minecraft.resources.ResourceLocation type, long seed, int research, boolean full) {
        var item = ItemRegister.ASTEROID_CHIP.get();
        ItemStack stack = new ItemStack(item);
        item.setUUID(stack, seed);
        item.setType(stack, type.toString());
        item.setMaxData(stack, research);
        if (full) {
            item.setData(stack, Research.DISTANCE, research);
            item.setData(stack, Research.COMPOSITION, research);
            item.setData(stack, Research.MASS, research);
        }
        return stack;
    }

    static void placeHangar(ServerLevel level, BlockPos controller, Direction facing, int height, int depth, int side) {
        load(level, controller);
        level.setBlock(controller, BlockRegister.DEPLOYABLE_ROCKET_BUILDER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing), Block.UPDATE_ALL);
        Block tower = BlockRegister.STRUCTURE_TOWER.get();
        for (int y = 1; y <= height; y++) {
            level.setBlock(controller.above(y), tower.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos top = controller.above(height);
        Direction back = facing.getOpposite();
        for (int z = 1; z <= depth; z++) {
            level.setBlock(top.relative(back, z), tower.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int x = 1; x <= side; x++) {
            level.setBlock(controller.relative(facing.getCounterClockWise(), x), tower.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(controller.relative(facing.getClockWise(), x), tower.defaultBlockState(), Block.UPDATE_ALL);
        }
        TileRocketBuilder tile = (TileRocketBuilder) level.getBlockEntity(controller);
        if (tile == null || tile.refresh(level) != MultiBlockController.Validation.VALID) {
            throw new IllegalStateException("hangar failed to assemble at " + controller + " facing " + facing);
        }
    }

    static void placeGasCraft(ServerLevel level, BlockPos controller, Direction facing, boolean intake, FluidStack cargo) {
        Direction back = facing.getOpposite();
        BlockPos origin = controller.relative(back).above();
        level.setBlock(origin, BlockRegister.ADVANCED_ROCKET_MOTOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(origin.above(), BlockRegister.FUEL_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(origin.above(2), BlockRegister.FUEL_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (intake) level.setBlock(origin.relative(facing.getCounterClockWise()), BlockRegister.INTAKE.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockPos tankPos = origin.relative(facing.getClockWise());
        level.setBlock(tankPos, BlockRegister.FLUID_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!cargo.isEmpty() && level.getBlockEntity(tankPos) instanceof TileFluidTank tank) {
            tank.fill(cargo, FluidAction.EXECUTE);
        }
    }

    static List<RocketEntity> rockets(ServerLevel level, BlockPos builder) {
        // Keep the original 5x5 build area even when a test dismantles the pad.
        BlockPos base = rocketBase(builder);
        var bounds = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(
                base.offset(-2, 0, -4), base.offset(2, 11, 0));
        return level.getEntitiesOfClass(RocketEntity.class, bounds);
    }

    static void discardRockets(ServerLevel level, BlockPos around) {
        for (RocketEntity rocket : rockets(level, around)) rocket.discard();
    }
}
