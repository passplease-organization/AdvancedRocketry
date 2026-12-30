package passplease.advancedRocketry.tile.multiblock;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import passplease.advancedRocketry.GUI.RailgunMenu;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.api.multiblock.MultiBlockController;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.multiblock.MultiBlockRegister;
import passplease.advancedRocketry.multiblock.MultiblockChunkLoader;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.multiblock.MultiblockPorts;
import passplease.advancedRocketry.multiblock.RailgunLink;
import passplease.advancedRocketry.tile.multiblock.energy.PoweredController;

public final class TileRailgun extends PoweredController implements RailgunLink, MultiblockChunkLoader.Owner,
        MultiblockPorts.ItemViews {
    public static final int BANK = 9;
    private final ItemStackHandler cargo = new ItemStackHandler(2 * BANK) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private final RangedWrapper input = new RangedWrapper(cargo, 0, BANK);
    private final RangedWrapper output = new RangedWrapper(cargo, BANK, 2 * BANK);
    private GlobalPos target;
    private int minimum = 1;
    private int redstone;
    private long lastShot = -201;
    private ItemStack displayShot = ItemStack.EMPTY;
    public ItemStack displayShot() { return displayShot; }

    public TileRailgun(BlockPos pos, BlockState state) {
        super(BlockRegister.RAILGUN_ENTITY.get(), pos, state);
    }

    @Override public String incompleteMessage() { return "railgun.advancedrocketry.incomplete"; }
    @Override protected boolean hideMember(BlockPos pos) { return true; }
    @Override public List<ResourceLocation> requiredPorts() {
        return List.of(MultiblockPorts.ENERGY_INPUT, MultiblockPorts.ITEM_INPUT, MultiblockPorts.ITEM_OUTPUT);
    }
    @Override public boolean needsChunkTicket() { return assemblyRequested(); }
    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        MultiblockChunkLoader.setForced(level, worldPosition, true);
    }
    @Override public void onDeconstruct(ServerLevel level, BlockPos pos, BlockState state) {
        MultiblockChunkLoader.setForced(level, worldPosition, false);
        super.onDeconstruct(level, pos, state);
    }

    @Override public GlobalPos address() { return GlobalPos.of(getLevel().dimension(), worldPosition); }
    @Override public Optional<GlobalPos> destination() { return Optional.ofNullable(target); }
    @Override public boolean bind(GlobalPos receiver) {
        if (!(level instanceof ServerLevel server) || isRemoved() || !constructed()
                || receiver == null || receiver.equals(address()) || resolve(server, receiver) == null) return false;
        target = GlobalPos.of(receiver.dimension(), receiver.pos().immutable());
        setChanged();
        return true;
    }
    @Override public void unbind() {
        if (level instanceof ServerLevel && target != null) {
            target = null;
            setChanged();
        }
    }

    // Legacy firing rule: only the same-orbit check resolves the launch station.
    private boolean canFire(ServerLevel source, GlobalPos address) {
        var manager = DimensionManager.get(source.getServer());
        return routeAllowed(manager.getPlanet(source.dimension()).orElse(null),
                manager.getEffectiveBody(source.dimension(), worldPosition).orElse(null),
                manager.getEffectiveBody(address.dimension(), address.pos()).orElse(null));
    }

    static boolean routeAllowed(Planet launch, IOrbitable orbit, IOrbitable destination) {
        if (destination == null) return false;
        if (orbit == destination) return true;
        if (launch == null || !(destination instanceof Planet planet)) return false;
        if (!launch.isMoon()) return planet.getParentProperties() == launch;
        return destination == launch.getParentProperties()
                || planet.getParentProperties() == launch.getParentProperties();
    }

    private TileRailgun resolve(ServerLevel source, GlobalPos address) {
        var world = source.getServer().getLevel(address.dimension());
        if (world == null || !world.hasChunkAt(address.pos())) return null;
        if (!(world.getBlockEntity(address.pos()) instanceof TileRailgun receiver)
                || receiver == this || receiver.isRemoved() || !receiver.constructed()) return null;
        return receiver;
    }

    @Override public ItemStackHandler getItemHandler() { return cargo; }
    @Override public IItemHandler itemsForPort(ResourceLocation role) {
        if (MultiblockPorts.ITEM_INPUT.equals(role)) return input;
        if (MultiblockPorts.ITEM_OUTPUT.equals(role)) return output;
        return null;
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return stillValid(player) ? new RailgunMenu(id, inventory, this) : null;
    }
    public int minimum() { return minimum; }
    public int redstone() { return redstone; }
    public boolean configure(int id) {
        if (id == 0) toggleEnabled();
        else if (id == 1) redstone = (redstone + 1) % 3;
        else if (id == 2) unbind();
        else if (id >= 3 && id <= 66) minimum = id - 2;
        else return false;
        setChanged();
        return true;
    }

    public static int cost(GlobalPos from, GlobalPos to) {
        double dx = (double) from.pos().getX() - to.pos().getX();
        double dz = (double) from.pos().getZ() - to.pos().getZ();
        int distance = (int) Math.min(CAPACITY, Math.hypot(dx, dz));
        return from.dimension().equals(to.dimension()) ? Math.min(CAPACITY, distance * 10 + 50000) : distance;
    }

    private int nextSlot() {
        for (int i = BANK - 1; i >= 0; --i)
            if (input.getStackInSlot(i).getCount() >= minimum) return i;
        return -1;
    }

    // Only controller-owned banks participate. No external inventory callbacks between simulation and commit.
    boolean transfer(TileRailgun receiver, int slot, int charge) {
        if (receiver == this || slot < 0 || slot >= BANK || charge < 0) return false;
        var energy = getEnergyHandler();
        if (energy.extractEnergy(charge, true) != charge) return false;
        var stack = input.getStackInSlot(slot);
        if (stack.getCount() < minimum || !ItemHandlerHelper.insertItemStacked(receiver.output, stack.copy(), true).isEmpty())
            return false;
        var remainder = ItemHandlerHelper.insertItemStacked(receiver.output, stack.copy(), false);
        input.setStackInSlot(slot, remainder);
        if (remainder.getCount() == stack.getCount()) return false;
        energy.extractEnergy(charge, false);
        return true;
    }

    @Override protected boolean runMachine(ServerLevel world) {
        if (!isEnabled() || target == null || (redstone != 0 && world.hasNeighborSignal(worldPosition) != (redstone == 1)))
            return false;
        int slot = nextSlot();
        if (slot < 0) return false;
        int charge = cost(address(), target);
        if (getEnergyHandler().getEnergyStored() < charge) return false;
        TileRailgun receiver = resolve(world, target);
        if (receiver == null || !canFire(world, target) || !MultiBlockController.construct(receiver)) return false;
        var item = input.getStackInSlot(slot).getItem();
        if (!transfer(receiver, slot, charge)) return false;
        displayShot = new ItemStack(item);
        lastShot = world.getGameTime();
        world.playSound(null, worldPosition, MultiBlockRegister.RAILGUN_SOUND.get(), SoundSource.BLOCKS, 1, 1);
        syncModel(world);
        return true;
    }

    public long lastShot() { return lastShot; }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putLong("shot", lastShot);
        if (!displayShot.isEmpty()) tag.put("projectile", displayShot.save(registries));
        return tag;
    }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        lastShot = tag.getLong("shot");
        displayShot = ItemStack.parseOptional(registries, tag.getCompound("projectile"));
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("cargo", cargo.serializeNBT(registries));
        if (target != null) tag.put("target", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, target).getOrThrow());
        tag.putInt("minimum", minimum);
        tag.putInt("redstone", redstone);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        var saved = tag.getCompound("cargo").copy();
        saved.putInt("Size", 2 * BANK);
        cargo.deserializeNBT(registries, saved);
        target = tag.contains("target") ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("target")).result().orElse(null) : null;
        minimum = Math.clamp(tag.getInt("minimum"), 1, 64);
        redstone = Math.clamp(tag.getInt("redstone"), 0, 2);
    }
}
