package passplease.advancedRocketry.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.lang.reflect.Field;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import passplease.advancedRocketry.GUI.LatheMenu;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.multiblock.MachineFluids;
import passplease.advancedRocketry.tile.multiblock.machine.ProcessingMachine;

/** Shared setup helpers for multiblock machine GameTests. */
final class MachineGameTestSupport {
    private MachineGameTestSupport() {}

    @FunctionalInterface
    interface WorkTickCallback {
        /** @return true when the test has succeeded and tracking should stop. */
        boolean onWorkTick(GameTestHelper helper, ProcessingMachine machine, int tick, int energy, int consumed);
    }

    static void assemble(GameTestHelper helper, ProcessingMachine machine) {
        helper.assertTrue(MultiBlockController.construct(machine), "machine structure should assemble");
    }

    static void charge(ProcessingMachine machine, int amount) {
        int received = machine.getEnergyHandler().receiveEnergy(amount, false);
        if (received != amount) throw new IllegalStateException("expected to receive " + amount + " FE, got " + received);
    }

    static ServerPlayer playerNear(GameTestHelper helper, BlockPos pos) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper);
        BlockPos abs = helper.absolutePos(pos);
        player.teleportTo(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5);
        return player;
    }

    static LatheMenu openMachineMenu(GameTestHelper helper, BlockPos controller, ServerPlayer player) {
        helper.useBlock(controller, player);
        helper.assertTrue(player.containerMenu instanceof LatheMenu,
                "expected machine menu, got " + player.containerMenu);
        return (LatheMenu) player.containerMenu;
    }

    /** Counts actual energy drops as work ticks and optionally replenishes storage between ticks. */
    static void trackWork(GameTestHelper helper, ProcessingMachine machine, int rechargeBelow,
                          int rechargeAmount, WorkTickCallback callback) {
        int[] previous = {machine.getEnergyHandler().getEnergyStored()};
        int[] workTicks = {0};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) return;
            var storage = machine.getEnergyHandler();
            int energy = storage.getEnergyStored();
            if (energy < previous[0]) {
                int consumed = previous[0] - energy;
                previous[0] = energy;
                int tick = ++workTicks[0];
                if (callback.onWorkTick(helper, machine, tick, energy, consumed)) {
                    done[0] = true;
                    return;
                }
            } else {
                previous[0] = energy;
            }
            if (!done[0] && storage.getEnergyStored() < rechargeBelow) {
                storage.receiveEnergy(rechargeAmount, false);
                previous[0] = storage.getEnergyStored();
            }
        });
    }

    /**
     * Test-only fixture: ProcessingMachine only exposes output tanks through drain, so tests that
     * need a pre-filled output tank set it directly on the machine's internal tank.
     */
    static void setOutputTank(ProcessingMachine machine, int outputIndex, FluidStack stack) {
        try {
            Field fluidsField = ProcessingMachine.class.getDeclaredField("fluids");
            fluidsField.setAccessible(true);
            MachineFluids fluids = (MachineFluids) fluidsField.get(machine);
            Field outputsField = MachineFluids.class.getDeclaredField("outputs");
            outputsField.setAccessible(true);
            FluidTank[] outputs = (FluidTank[]) outputsField.get(fluids);
            outputs[outputIndex].setFluid(stack.copy());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not seed machine output tank", e);
        }
    }

    /** Saves a controller, replaces the block so a fresh block entity is created, then restores its saved data. */
    @SuppressWarnings("unchecked")
    static <T extends BlockEntity> T replaceAndReload(GameTestHelper helper, BlockPos pos, T entity) {
        ServerLevel level = helper.getLevel();
        CompoundTag saved = entity.saveWithFullMetadata(level.registryAccess());
        BlockState state = helper.getBlockState(pos);
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, state);
        T loaded = (T) helper.getBlockEntity(pos);
        loaded.loadWithComponents(saved, level.registryAccess());
        return loaded;
    }

    static void fillInputTank(ProcessingMachine machine, FluidStack stack) {
        int filled = machine.getFluidHandler().fill(stack.copy(), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        if (filled != stack.getAmount()) {
            throw new IllegalStateException("expected to fill " + stack + ", got " + filled);
        }
    }

    static ItemStack rolled(String metal, String form) {
        return passplease.advancedRocketry.item.ItemRegister.ROLLED_METALS.stream()
                .filter(m -> m.metal().equals(metal) && m.form().equals(form))
                .findFirst().map(m -> new ItemStack(m.item().get())).orElse(ItemStack.EMPTY);
    }
}
