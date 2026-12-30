package passplease.advancedRocketry.tile.multiblock;

import passplease.advancedRocketry.tile.ResearchPort;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.multiblock.MultiblockDefinitions.Layout;
import passplease.advancedRocketry.api.Constants;
import passplease.advancedRocketry.multiblock.PartTier;
import passplease.advancedRocketry.util.AsteroidDefinition;
import static passplease.advancedRocketry.item.ItemRegister.*;

public final class TileObservatory extends ResearchMachine implements ResearchPort {
    public static final int CAPACITY = 2000, PERIOD = 1000;
    private static final ResourceLocation MOTOR = ResourceLocation.fromNamespaceAndPath(Constants.MODID, "motor");
    private final int[] data = new int[3];
    private int range;
    private int opening;
    @Override public void clientTick() {
        opening = Math.clamp(opening + (isActive() ? 1 : -1), 0, 100);
    }
    public float opening(float partial) {
        return Math.clamp((opening + (isActive() ? partial : -partial)) / 100f, 0f, 1f);
    }
    private long seed = -1;

    public TileObservatory(BlockPos pos, BlockState state) {
        super(BlockRegister.OBSERVATORY_ENTITY.get(), pos, state, 2);
    }

    @Override protected boolean accepts(int slot, ItemStack stack) {
        return slot == 0 ? stack.is(ASTEROID_CHIP.get()) && ASTEROID_CHIP.get().getUUID(stack) == null
                : stack.is(DATA_UNIT.get());
    }

    @Override public void onAssembled(ServerLevel level, Layout layout) {
        super.onAssembled(level, layout);
        range = 10;
        for (var member : layout.members()) {
            var state = level.getBlockState(member.pos());
            if (state.is(BlockRegister.LENS.get())) range += 5;
            if (member.option().role().filter(MOTOR::equals).isPresent())
                range += switch (PartTier.of(state)) {
                    case BASIC -> 25;
                    case ADVANCED -> 50;
                    case ENHANCED -> 100;
                    case ELITE -> 175;
                };
        }
    }

    @Override public int take(passplease.advancedRocketry.item.BaseDataItem.Research type, int limit) {
        int i = TYPES.indexOf(type);
        if (i < 0 || limit <= 0 || data[i] == 0 || !constructed()) return 0;
        int moved = Math.min(limit, data[i]);
        data[i] -= moved;
        setChanged();
        return moved;
    }

    public int points(int channel) { return data[channel]; }
    public int range() { return range; }
    public long seed() { return seed; }

    private boolean open(ServerLevel level) {
        return isEnabled() && (level.dimension().equals(DimensionManager.SPACE_STATION)
                || !level.isDay() && !level.isRaining() && level.canSeeSky(worldPosition.above()));
    }

    @Override protected boolean runMachine(ServerLevel level) {
        if (!open(level)) return false;
        if (data[0] < CAPACITY || data[1] < CAPACITY || data[2] < CAPACITY) {
            if (++progress >= PERIOD) {
                progress = 0;
                for (int i = 0; i < data.length; i++) data[i] = Math.min(CAPACITY, data[i] + 100);
            }
            setChanged();
        }
        return true;
    }

    /** A filled unit supplies the scope. Empty units collect observations. */
    public boolean transfer(int channel) {
        if (channel < 0 || channel >= data.length) return false;
        var unit = items.getStackInSlot(1);
        if (!unit.is(DATA_UNIT.get())) return false;
        var type = TYPES.get(channel);
        var storage = DATA_UNIT.get();
        int moved = storage.getAmount(unit, type) > 0 && data[channel] < CAPACITY
                ? storage.removeData(unit, CAPACITY - data[channel], type)
                : -storage.addData(unit, data[channel], type);
        if (moved == 0) return false;
        data[channel] += moved;
        setChanged();
        return true;
    }

    public boolean refresh() {
        if (!(level instanceof ServerLevel server) || data[0] < 100) return false;
        data[0] -= 100;
        seed = server.getGameTime() / 100;
        setChanged();
        return true;
    }

    public boolean write(long expectedSeed, int index, ResourceLocation expectedType) {
        if (!(level instanceof ServerLevel server) || !open(server) || seed != expectedSeed
                || !accepts(0, items.getStackInSlot(0)) || !items.getStackInSlot(output).isEmpty()) return false;
        var results = AsteroidDefinition.search(server, seed, range);
        if (index < 0 || index >= results.size() || !results.get(index).equals(expectedType) || !pay(500)) return false;
        var chip = items.extractItem(0, 1, false);
        var item = ASTEROID_CHIP.get();
        item.setUUID(chip, seed);
        item.setType(chip, expectedType.toString());
        item.setMaxData(chip, 1000);
        data[1] = Math.max(0, data[1] - 1000);
        data[2] = Math.max(0, data[2] - 1000);
        items.setStackInSlot(output, chip);
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putIntArray("points", data);
        tag.putLong("seed", seed);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        var points = tag.getIntArray("points");
        if (points.length == 3) for (int i = 0; i < 3; i++) data[i] = Math.clamp(points[i], 0, CAPACITY);
        seed = tag.contains("seed") ? tag.getLong("seed") : -1;
    }
}
