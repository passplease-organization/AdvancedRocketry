package passplease.advancedRocketry.armor;

import java.util.List;
import passplease.advancedRocketry.client.VentEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import passplease.advancedRocketry.api.ARConfiguration;
import passplease.advancedRocketry.client.JetpackClient;
import passplease.advancedRocketry.network.JetpackInput;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import passplease.advancedRocketry.api.FluidsRegister;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.atmosphere.AtmosphereType;
import passplease.advancedRocketry.item.ItemRegister;

public class ItemSpaceChest extends ItemSpaceArmor {
    private static final int OXYGEN_SLOTS = 2;

    public ItemSpaceChest(Properties properties) {
        super(properties, Type.CHESTPLATE, ItemRegister.SUIT_CHEST);
    }

    @Override
    public boolean canBeExternallyModified(ItemStack armor, int slot) {
        return slot >= OXYGEN_SLOTS && super.canBeExternallyModified(armor, slot);
    }

    @Override
    public boolean isItemValidForSlot(ItemStack component, int slot) {
        return super.isItemValidForSlot(component, slot)
                && (slot >= OXYGEN_SLOTS || oxygenTank(component, slot) != null);
    }

    // 专用槽接受空罐。通用槽只有已装氧气的罐参与供氧，避免向空燃料罐充氧。
    private static IFluidHandlerItem oxygenTank(ItemStack component, int slot) {
        if (component.isEmpty() || !component.is(ItemRegister.SUIT_CHEST)) return null;
        var tank = component.getCapability(Capabilities.FluidHandler.ITEM);
        if (tank == null || tank.getTanks() == 0) return null;
        FluidStack fluid = tank.getFluidInTank(0);
        if (fluid.isEmpty()) return slot < OXYGEN_SLOTS ? tank : null;
        return fluid.is(FluidsRegister.fluidOxygen) ? tank : null;
    }

    public int getAirRemaining(ItemStack stack) {
        return airAmount(stack, false);
    }

    public int getMaxAir(ItemStack stack) {
        return airAmount(stack, true);
    }

    private int airAmount(ItemStack stack, boolean capacity) {
        long total = 0;
        for (int i = 0; i < getNumSlots(stack); i++) {
            var tank = oxygenTank(getComponentInSlot(stack, i), i);
            if (tank != null) total += capacity ? tank.getTankCapacity(0) : tank.getFluidInTank(0).getAmount();
        }
        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    public int increment(ItemStack stack, int amount, FluidAction action) {
        return transfer(stack, amount, true, action);
    }

    public int decrementAir(ItemStack stack, int amount, FluidAction action) {
        return transfer(stack, amount, false, action);
    }

    private int transfer(ItemStack stack, int amount, boolean fill, FluidAction action) {
        if (!stack.is(this) || amount <= 0) return 0;
        var items = loadComponents(stack);
        int remaining = amount;
        for (int i = 0; i < getNumSlots(stack) && remaining > 0; i++) {
            var tank = oxygenTank(items.get(i), i);
            if (tank == null) continue;
            int moved;
            if (fill) {
                moved = tank.fill(new FluidStack(FluidsRegister.fluidOxygen, remaining), action);
            } else {
                var oxygen = tank.getFluidInTank(0);
                if (oxygen.isEmpty()) continue;
                moved = tank.drain(oxygen.copyWithAmount(remaining), action).getAmount();
            }
            if (action.execute() && moved > 0) items.set(i, tank.getContainer());
            remaining -= moved;
        }
        if (action.execute() && remaining < amount) saveComponents(stack, items);
        return amount - remaining;
    }

    @Override
    public boolean protects(IAtmosphere.IAtmosphereHolder atmosphere, ItemStack stack, boolean commitProtection) {
        if (!super.protects(atmosphere, stack, commitProtection)) return false;
        if (((AtmosphereType.Holder) atmosphere).allowsCombustion()) return true;
        return decrementAir(stack, 1, commitProtection ? FluidAction.EXECUTE : FluidAction.SIMULATE) == 1;
    }

    /** 调节台槽号从 0 开始。修改副本后连同其他组件按原槽位写回。 */
    public boolean setJetpackEnabled(ItemStack chest, int slot, boolean enabled) {
        if (!chest.is(this) || !getComponentInSlot(chest, slot).is(ItemRegister.JETPACK.get())) return false;
        var items = loadComponents(chest);
        ItemRegister.JETPACK.get().setEnabledState(items.get(slot), enabled);
        saveComponents(chest, items);
        return true;
    }

    public boolean changeJetpackMode(Player player, int slot) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        var pack = ItemRegister.JETPACK.get();
        if (!chest.is(this) || !getComponentInSlot(chest, slot).is(pack)) return false;
        var items = loadComponents(chest);
        ItemStack component = items.get(slot);
        boolean hover = !pack.isHovering(component) && allowsHover(player);
        pack.setHovering(component, hover);
        if (hover) pack.setHeight(component, player.getY() + player.getBbHeight());
        saveComponents(chest, items);
        return true;
    }

    private static boolean allowsHover(Player player) {
        var helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        var item = ItemRegister.SPACE_HELMET.get();
        return helmet.is(item) && item.getComponents(helmet).stream().anyMatch(s -> s.is(ItemRegister.HOVER_UPGRADE.get()));
    }

    private static int speedUpgrades(Player player) {
        var legs = player.getItemBySlot(EquipmentSlot.LEGS);
        var item = ItemRegister.SPACE_LEGGINGS.get();
        if (!legs.is(item) || player.isFallFlying()) return 0;
        return (int) item.getComponents(legs).stream().filter(s -> s.is(ItemRegister.FLIGHT_SPEED_UPGRADE.get())).count();
    }

    public int fillHydrogen(ItemStack chest, FluidStack supply) {
        if (!chest.is(this) || !supply.is(FluidsRegister.fluidHydrogen)) return 0;
        var items = loadComponents(chest);
        for (int slot = OXYGEN_SLOTS; slot < getNumSlots(chest); slot++) {
            var tank = items.get(slot).getCapability(Capabilities.FluidHandler.ITEM);
            if (tank == null) continue;
            int moved = tank.fill(supply, FluidAction.EXECUTE);
            if (moved <= 0) continue;
            items.set(slot, tank.getContainer());
            saveComponents(chest, items);
            return moved;
        }
        return 0;
    }

    // 每次推进只从一个通用槽扣除 1 mB。客户端只模拟，服务端写回能力返回的容器。
    private boolean consumeHydrogen(ItemStack chest, List<ItemStack> items, FluidAction action) {
        for (int i = OXYGEN_SLOTS; i < getNumSlots(chest); i++) {
            var tank = items.get(i).getCapability(Capabilities.FluidHandler.ITEM);
            if (tank == null) continue;
            var fuel = tank.getFluidInTank(0);
            if (fuel.isEmpty() || !fuel.is(FluidsRegister.fluidHydrogen)) continue;
            if (tank.drain(fuel.copyWithAmount(1), action).getAmount() != 1) continue;
            if (action.execute()) items.set(i, tank.getContainer());
            return true;
        }
        return false;
    }

    @Override
    public void inventoryTick(ItemStack chest, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof Player player) || player.getItemBySlot(EquipmentSlot.CHEST) != chest
                || player.isPassenger() || player.isCreative() || player.isSpectator() || !player.isAlive()) return;
        if (level.isClientSide && !player.isLocalPlayer()) return;
        var pack = ItemRegister.JETPACK.get();
        var items = loadComponents(chest);
        boolean dirty = false;
        for (int i = OXYGEN_SLOTS; i < getNumSlots(chest); i++) {
            var component = items.get(i);
            if (!component.is(pack) || !pack.isEnabled(component)) continue;
            boolean jumping = level.isClientSide ? JetpackClient.isJumping() : JetpackInput.isJumping(player);
            boolean accelerate = jumping;
            boolean hover = pack.isHovering(component);
            if (hover && !allowsHover(player)) {
                pack.setHovering(component, false);
                dirty = true;
                hover = false;
            }
            double vertical = player.getKnownMovement().y;
            if (hover) {
                double height = pack.getHeight(component, Double.NaN);
                boolean descending = player.isShiftKeyDown() && !player.onGround();
                if (jumping || descending || Double.isNaN(height)) {
                    height = descending && !jumping ? player.getY() : player.getY() + player.getBbHeight();
                    pack.setHeight(component, height);
                    dirty = true;
                }
                if (!jumping) accelerate = descending ? vertical < -0.6 : player.getY() < height;
            }
            if (!accelerate || !consumeHydrogen(chest, items, level.isClientSide ? FluidAction.SIMULATE : FluidAction.EXECUTE)) continue;
            dirty = true;
            var velocity = player.getDeltaMovement();
            double speed = 1 + speedUpgrades(player) * 0.02;
            double upward = velocity.y + ARConfiguration.getCurrentConfig().jetPackThrust * 0.1;
            if (hover && !jumping && Math.abs(upward) < 0.1) upward *= 0.01;
            player.setDeltaMovement(velocity.x * speed, upward, velocity.z * speed);
            if (vertical > -1) player.resetFallDistance();
            // 本地预测每刻显示，旁观者只接收服务端实际耗氢时的喷焰。
            if (level.isClientSide || player.tickCount % 2 == 0) {
                double dy = velocity.y - (hover ? 0.1 : 0.3);
                for (int angle : new int[]{55, 125}) {
                    double yaw = Math.toRadians(player.getYRot() - angle);
                    double x = player.getX() + Math.cos(yaw) * .4;
                    double z = player.getZ() + Math.sin(yaw) * .4;
                    if (level instanceof net.minecraft.server.level.ServerLevel server) {
                        for (var observer : server.players()) {
                            if (observer != player && observer.distanceToSqr(player) < 32 * 32 && !player.isInvisibleTo(observer))
                                server.sendParticles(observer, VentEffects.SMALL_FLAME.get(), false, x, player.getY() + .75,
                                        z, 0, 0, dy, 0, 1);
                        }
                    } else level.addParticle(VentEffects.SMALL_FLAME.get(), x, player.getY() + .75, z, 0, dy, 0);
                }
            }
        }
        if (dirty && !level.isClientSide) saveComponents(chest, items);
    }
}
