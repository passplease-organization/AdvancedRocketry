package passplease.advancedRocketry.tile.atmosphere;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.armor.AirtightSeal;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.tile.Facility;
import passplease.advancedRocketry.tile.TwoSlotFacility;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

public final class TileGasChargePad extends TwoSlotFacility {
    public final FluidTank tank = new FluidTank(16000, TileGasChargePad::gas) {
        @Override protected void onContentsChanged() { setChanged(); }
    };
    public TileGasChargePad(BlockPos pos, BlockState state) {
        super(BlockRegister.OXYGEN_CHARGER_ENTITY.get(), pos, state);
    }
    static boolean gas(FluidStack fluid) {
        return !fluid.isEmpty() && (fluid.is(FluidsRegister.fluidOxygen) || fluid.is(FluidsRegister.fluidHydrogen));
    }
    @Override protected boolean accepts(ItemStack stack) {
        var handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) return false;
        for (int i = 0; i < handler.getTanks(); i++) if (gas(handler.getFluidInTank(i))) return true;
        return false;
    }

    static int charge(ItemStack chest, FluidStack supply) {
        if (chest.isEmpty() || !gas(supply)) return 0;
        var suit = ItemRegister.SPACE_CHESTPLATE.get();
        if (supply.is(FluidsRegister.fluidHydrogen))
            return chest.is(suit) ? suit.fillHydrogen(chest, supply.copyWithAmount(Math.min(100, supply.getAmount()))) : 0;
        if (chest.is(suit)) return suit.increment(chest, supply.getAmount(), EXECUTE);
        var sealed = AirtightSeal.tank(chest);
        return sealed == null ? 0 : sealed.fill(supply.copy(), EXECUTE);
    }

    @Override public void tick(ServerLevel world) {
        var input = slots.getStackInSlot(0);
        if (!input.isEmpty() && slots.getStackInSlot(1).isEmpty() && tank.getSpace() > 0) {
            var result = FluidUtil.tryEmptyContainer(input.copyWithCount(1), tank, tank.getSpace(), null, true);
            if (result.isSuccess()) {
                slots.extractItem(0, 1, false);
                slots.setStackInSlot(1, result.getResult());
            }
        }
        if (tank.isEmpty()) return;
        var area = new AABB(worldPosition).expandTowards(0, 1, 0);
        for (var player : world.getEntitiesOfClass(Player.class, area, p -> p.isAlive() && !p.isSpectator())) {
            int moved = charge(player.getItemBySlot(EquipmentSlot.CHEST), tank.getFluid());
            if (moved > 0) {
                tank.drain(moved, EXECUTE);
                player.getInventory().setChanged();
                break;
            }
        }
    }

    @Override public Component status() {
        return Facility.text("gas_pad", tank.isEmpty() ? "—" : tank.getFluid().getHoverName(), tank.getFluidAmount());
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("gas", tank.writeToNBT(lookup, new CompoundTag()));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        tank.readFromNBT(lookup, tag.getCompound("gas"));
        if (!gas(tank.getFluid())) tank.setFluid(FluidStack.EMPTY);
    }
}
