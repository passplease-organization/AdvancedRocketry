package passplease.advancedRocketry.satellite.orbit;

import java.util.function.LongSupplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import passplease.advancedRocketry.api.dimension.ISmallCelestialBody;
import passplease.advancedRocketry.item.BaseDataItem;
import passplease.advancedRocketry.item.BaseDataItem.Research;

/** 四类传感器共用采集逻辑。科研类型由注册工厂锁定。 */
public class ResearchSatellite extends PoweredSatellite {
    private final Research research;
    private int points;
    private final LongSupplier gameTime;

    public ResearchSatellite(ResourceLocation type, long id, Research research, LongSupplier gameTime) {
        super(type, id);
        this.research = research;
        this.gameTime = gameTime;
    }

    public Research getResearch() { return research; }
    public int getPoints() { return points; }

    private boolean collecting() {
        return getPowerPerTick() >= 10 && points < getDataCapacity();
    }

    @Override
    protected int consumption() {
        return collecting() ? Math.min(160, getPowerPerTick()) : 5;
    }

    /** 低于 10 FE/t 时停采。使用组装完成后的实际发电量。 */
    public int getCollectionTime() {
        if (getPowerPerTick() < 10) return 0;
        return (int) (200 / Math.sqrt(0.1 * (Math.min(160, getPowerPerTick()) - 5)));
    }

    @Override
    public void tick(ISmallCelestialBody planet) {
        super.tick(planet);
        if (collecting() && gameTime.getAsLong() % getCollectionTime() == 0) {
            points++;
            planet.update();
        }
    }

    /** 终端可按可接收容量先模拟，再提取。 */
    public int extract(ISmallCelestialBody planet, int requested, boolean simulate) {
        requireOwner(planet);
        int accepted = Math.clamp(requested, 0, points);
        if (!simulate && accepted > 0) {
            points -= accepted;
            planet.update();
        }
        return accepted;
    }

    public int transferTo(ISmallCelestialBody planet, ItemStack stack) {
        requireOwner(planet);
        if (stack.isEmpty() || !(stack.getItem() instanceof BaseDataItem item)) return 0;
        return extract(planet, item.addData(stack, points, research), false);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        var tag = super.serializeNBT(registries);
        tag.putInt("points", points);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
        super.deserializeNBT(registries, tag);
        points = Math.clamp(tag.getInt("points"), 0, getDataCapacity());
    }
}
