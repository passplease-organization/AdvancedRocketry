package passplease.advancedRocketry.GUI;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.recipe.PrecisionLaserEtcherRecipe;
import passplease.advancedRocketry.tile.multiblock.machine.ProcessingMachine;

public class LatheMenu extends AbstractContainerMenu {
    private static final int INPUT = 0;
    public enum Kind { LATHE, CUTTER, CRYSTALLIZER, ELECTROLYSER, ROLLING_MACHINE, PRECISION_LASER_ETCHER, PRECISION_ASSEMBLER, ELECTRIC_ARC_FURNACE, CHEMICAL_REACTOR, CENTRIFUGE }
    private final int output;
    private final int playerStart;
    private final int hotbarStart;
    private final int playerEnd;
    private static final int TANKS = 1 + passplease.advancedRocketry.multiblock.MachineFluids.MAX_OUTPUTS;
    private static final int DATA_COUNT = 6 + 2 * TANKS;
    static final int TOGGLE_BUTTON = 0;

    private final ContainerData data;
    private final Predicate<Player> validity;
    private final ProcessingMachine controller;

    public LatheMenu(int id, Inventory inventory) {
        this(id, inventory, Kind.LATHE);
    }

    public LatheMenu(int id, Inventory inventory, Kind kind) {
        this(id, inventory, kind, new ItemStackHandler(switch (kind) {
            case PRECISION_LASER_ETCHER -> 5;
            case PRECISION_ASSEMBLER -> 6;
            case CENTRIFUGE -> 4;
            case CHEMICAL_REACTOR -> 6;
            case ELECTRIC_ARC_FURNACE -> 3;
            case ELECTROLYSER -> 0;
            case CRYSTALLIZER -> 3;
            default -> 2;
        }), new SimpleContainerData(DATA_COUNT), player -> true, null);
    }

    public LatheMenu(int id, Inventory inventory, ProcessingMachine tile) {
        this(id, inventory, tile.menuKind(), tile.getMenuInventory(), new ContainerData() {
            @Override public int get(int index) {
                // The menu packet carries signed shorts. Store FE in two unsigned 15-bit parts.
                return switch (index) {
                    case 0 -> tile.getEnergyHandler().getEnergyStored() & 0x7fff;
                    case 1 -> tile.getEnergyHandler().getEnergyStored() >>> 15;
                    case 2 -> tile.getProgress();
                    case 3 -> tile.isEnabled() ? 1 : 0;
                    case 4 -> tile.environmentStatus();
                    case DATA_COUNT - 1 -> (int)Math.clamp(Math.round(100 / tile.timeMultiplier()), 1L, 32767L);
                    default -> {
                        if (index < 5 || index >= DATA_COUNT) throw new IndexOutOfBoundsException(index);
                        int tank = (index - 5) % TANKS;
                        var fluids = tile.getFluidHandler();
                        if (fluids == null || tank >= fluids.getTanks()) yield 0;
                        var stack = fluids.getFluidInTank(tank);
                        yield index < 5 + TANKS ? stack.getAmount()
                                : net.minecraft.core.registries.BuiltInRegistries.FLUID.getId(stack.getFluid());
                    }
                };
            }

            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA_COUNT; }
        }, tile::stillValid, tile);
    }

    private LatheMenu(int id, Inventory inventory, Kind kind, IItemHandler items, ContainerData data,
                      Predicate<Player> validity, ProcessingMachine controller) {
        super(switch (kind) {
            case ELECTRIC_ARC_FURNACE -> GUIRegister.ELECTRIC_ARC_FURNACE.get();
            case CENTRIFUGE -> GUIRegister.CENTRIFUGE.get();
            case CHEMICAL_REACTOR -> GUIRegister.CHEMICAL_REACTOR.get();
            case PRECISION_ASSEMBLER -> GUIRegister.PRECISION_ASSEMBLER.get();
            case PRECISION_LASER_ETCHER -> GUIRegister.PRECISION_LASER_ETCHER.get();
            case CUTTER -> GUIRegister.CUTTING_MACHINE.get();
            case ROLLING_MACHINE -> GUIRegister.ROLLING_MACHINE.get();
            case ELECTROLYSER -> GUIRegister.ELECTROLYSER.get();
            case CRYSTALLIZER -> GUIRegister.CRYSTALLIZER.get();
            case LATHE -> GUIRegister.LATHE.get();
        }, id);
        boolean reactor = kind == Kind.CHEMICAL_REACTOR;
        output = kind == Kind.CENTRIFUGE ? 0 : reactor ? 4 : items.getSlots() - 1;
        playerStart = items.getSlots();
        hotbarStart = playerStart + 27;
        playerEnd = hotbarStart + 9;
        this.data = data;
        this.validity = validity;
        this.controller = controller;
        boolean etcher = kind == Kind.PRECISION_LASER_ETCHER;
        boolean assembler = kind == Kind.PRECISION_ASSEMBLER;
        int inventoryOffset = kind == Kind.CENTRIFUGE || reactor || etcher || assembler || kind == Kind.ELECTRIC_ARC_FURNACE ? 5 : 0;
        for (int i = 0; i < items.getSlots(); i++) {
            boolean result = i >= output;
            boolean lens = etcher && i == PrecisionLaserEtcherRecipe.LENS_SLOT;
            int x = switch (kind) {
                case CENTRIFUGE -> 44 + (i % 2) * 19;
                case CHEMICAL_REACTOR -> result ? 119 : 37 + i % 2 * 20;
                case ELECTRIC_ARC_FURNACE -> result ? 137 : 45;
                case PRECISION_ASSEMBLER -> result ? 137 : 29 + i / 3 * 19;
                case PRECISION_LASER_ETCHER -> result ? 104 : lens ? 55 : 35 + i * 20;
                default -> result ? 116 : 56 - i * 20;
            };
            int y = switch (kind) {
                case CENTRIFUGE -> 23 + (i / 2) * 21;
                case CHEMICAL_REACTOR -> result ? 25 + (i - output) * 23 : 25 + (i / 2) * 23;
                case ELECTRIC_ARC_FURNACE -> result ? 33 : 22 + i * 22;
                case PRECISION_ASSEMBLER -> result ? 42 : 20 + (i % 3) * 20;
                case PRECISION_LASER_ETCHER -> result ? 53 : lens ? 17 : 40;
                default -> 35;
            };
            addSlot(new SlotItemHandler(items, i, x, y) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return !result && (!etcher || stack.is(ItemRegister.ETCHER_LENSES) == lens)
                            && super.mayPlace(stack);
                }
                @Override public int getMaxStackSize() { return lens ? 1 : super.getMaxStackSize(); }
                @Override public int getMaxStackSize(ItemStack stack) { return lens ? 1 : super.getMaxStackSize(stack); }
                @Override public void setChanged() {
                    super.setChanged();
                    if (controller != null) controller.setChanged();
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 84 + inventoryOffset + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 142 + inventoryOffset));
        }
        addDataSlots(data);
    }

    public int inputSlots() { return Math.max(output, 0); }
    public int machineSlots() { return playerStart; }
    public boolean inputTankOnly() { return getType() == GUIRegister.ROLLING_MACHINE.get(); }
    public boolean fluidOnly() { return output < 0; }
    public boolean hasTanks() { return getType() == GUIRegister.CRYSTALLIZER.get(); }
    public double speed() { return data.get(DATA_COUNT - 1) / 100.0; }
    public int status() { return data.get(4); }
    public net.minecraft.world.level.material.Fluid tankFluid(int tank) {
        return net.minecraft.core.registries.BuiltInRegistries.FLUID.byId(data.get(5 + TANKS + tank) & 0xffff);
    }
    public int fluidAmount(int tank) { return data.get(5 + tank); }
    public int getEnergy() { return data.get(0) | data.get(1) << 15; }
    public int getProgress() { return data.get(2); }
    public boolean isEnabled() { return data.get(3) != 0; }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != TOGGLE_BUTTON || controller == null || !stillValid(player)) return false;
        controller.toggleEnabled();
        return true;
    }

    @Override public boolean stillValid(Player player) { return validity.test(player); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem().copy();
        ItemStack original = stack.copy();
        if (index < playerStart) {
            moveItemStackTo(stack, playerStart, playerEnd, true);
        } else if (output <= 0 || !moveItemStackTo(stack, INPUT, output, false)) {
            if (index < hotbarStart) {
                moveItemStackTo(stack, hotbarStart, playerEnd, false);
            } else {
                moveItemStackTo(stack, playerStart, hotbarStart, false);
            }
        }

        if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
        slot.onTake(player, stack);
        return original;
    }
}
