package passplease.advancedRocketry.gametest;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import passplease.advancedRocketry.item.ItemRegister;

/** Shared fixtures for suit, jetpack and laser gun tests. */
final class EquipmentGameTestSupport {
    private EquipmentGameTestSupport() {}

    static ServerPlayer survivalPlayer(GameTestHelper helper) {
        ServerPlayer player = GameTestSupport.serverPlayer(helper, GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        return player;
    }

    static void teleport(GameTestHelper helper, ServerPlayer player, BlockPos relative, double x, double y, double z) {
        BlockPos abs = helper.absolutePos(relative);
        player.setPos(abs.getX() + x, abs.getY() + y, abs.getZ() + z);
    }

    static ItemStack tankWithFluid(Item tank, Fluid fluid, int amount) {
        ItemStack stack = new ItemStack(tank);
        IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) throw new IllegalStateException("missing item fluid capability for " + stack);
        int filled = handler.fill(new FluidStack(fluid, amount), FluidAction.EXECUTE);
        if (filled != amount) throw new IllegalStateException("expected to fill " + amount + ", got " + filled);
        return stack;
    }

    static FluidStack tankFluid(ItemStack stack) {
        IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        return handler == null ? FluidStack.EMPTY : handler.getFluidInTank(0).copy();
    }

    static int fluidAmount(ItemStack stack, Fluid fluid) {
        FluidStack content = tankFluid(stack);
        return content.is(fluid) ? content.getAmount() : 0;
    }

    static ItemStack reload(GameTestHelper helper, ItemStack stack) {
        Tag saved = stack.save(helper.getLevel().registryAccess());
        return ItemStack.parse(helper.getLevel().registryAccess(), saved).orElseThrow();
    }

    static void tickJetpack(GameTestHelper helper, ServerPlayer player, ItemStack chest) {
        ItemRegister.SPACE_CHESTPLATE.get().inventoryTick(chest, helper.getLevel(), player, 0, false);
    }

    static void tickUse(ServerPlayer player) {
        ItemStack useItem = player.getUseItem();
        if (useItem.isEmpty()) return;
        try {
            Method update = LivingEntity.class.getDeclaredMethod("updateUsingItem", ItemStack.class);
            update.setAccessible(true);
            update.invoke(player, useItem);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not advance item use", e);
        }
    }
}
