package passplease.advancedRocketry.satellite.orbit;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.energy.EnergyStorage;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.api.satellite.ISatellite;

/** 内置卫星共用的零件参数和电池。工厂分配编号，组装时配置零件，读档时从 NBT 恢复。 */
public abstract class PoweredSatellite implements ISatellite {
    private final ResourceLocation type;
    private final long id;
    private int generation;
    private int dataCapacity;
    private EnergyStorage battery = new EnergyStorage(0);
    private boolean configured;
    private java.util.UUID operator;

    public final void launchedBy(java.util.UUID player) {
        if (operator != null) throw new IllegalStateException("Already deployed");
        operator = player;
    }

    public final boolean belongsTo(java.util.UUID player) {
        return operator != null && operator.equals(player);
    }

    protected PoweredSatellite(ResourceLocation type, long id) {
        this.type = type;
        this.id = id;
    }

    public final void configure(int generation, int capacity, int dataCapacity) {
        if (configured) throw new IllegalStateException("Satellite already configured");
        if (generation < 0 || capacity < 0 || dataCapacity < 0)
            throw new IllegalArgumentException("Negative satellite component value");
        this.generation = generation;
        this.dataCapacity = dataCapacity;
        battery = new EnergyStorage(capacity);
        configured = true;
    }

    @Override public ResourceLocation getType() { return type; }
    @Override public long getId() { return id; }
    public int getPowerPerTick() { return generation; }
    public int getDataCapacity() { return dataCapacity; }
    public int getEnergyStored() { return battery.getEnergyStored(); }
    public int getEnergyCapacity() { return battery.getMaxEnergyStored(); }

    protected final boolean consume(int amount) {
        if (amount < 0 || getEnergyStored() < amount) return false;
        battery.extractEnergy(amount, false);
        return true;
    }

    protected final void requireOwner(ISmallCelestialBody planet) {
        if (planet.getSatellite(id) != this) throw new IllegalArgumentException("Satellite outside orbit");
    }

    /** 先支付定位通信和工作功耗，剩余发电量进入电池。 */
    protected int consumption() { return 1; }

    @Override
    public void tick(ISmallCelestialBody planet) {
        int before = getEnergyStored();
        int net = generation - consumption();
        if (net > 0) battery.receiveEnergy(net, false);
        else battery.extractEnergy(-net, false);
        if (before != getEnergyStored()) planet.update();
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        if (operator != null) tag.putUUID("operator", operator);
        if (configured) {
            tag.putInt("generation", generation);
            tag.putInt("capacity", getEnergyCapacity());
            tag.putInt("energy", getEnergyStored());
            tag.putInt("dataCapacity", dataCapacity);
        }
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
        operator = tag.hasUUID("operator") ? tag.getUUID("operator") : null;
        configured = false;
        configure(Math.max(0, tag.getInt("generation")), Math.max(0, tag.getInt("capacity")),
                Math.max(0, tag.getInt("dataCapacity")));
        configured = tag.contains("generation");
        battery.receiveEnergy(Math.max(0, tag.getInt("energy")), false);
    }
}
