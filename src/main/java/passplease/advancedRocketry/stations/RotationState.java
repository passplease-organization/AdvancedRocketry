package passplease.advancedRocketry.stations;

import net.minecraft.nbt.CompoundTag;

/** 单轴旋转。角度用圈、速度用圈/tick，控制器目标用圈/小时。 */
public final class RotationState {
    private double turns;
    private double velocity;
    private long referenceTime;
    private int targetRotationsPerHour;

    public double getRotation(long gameTime, float partialTick) {
        return wrap(turns + velocity * ((double) (gameTime - referenceTime) + partialTick));
    }

    public double getAngularVelocity() { return velocity; }
    public int getTargetRotationsPerHour() { return targetRotationsPerHour; }
    public double getTargetAngularVelocity() { return targetRotationsPerHour / 72000D; }

    private static double wrap(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Invalid rotation");
        return value - Math.floor(value);
    }

    boolean setRotation(double value, long time) {
        double angle = wrap(value);
        if (getRotation(time, 0) == angle) return false;
        turns = angle;
        referenceTime = time;
        return true;
    }

    boolean setAngularVelocity(double value, long time) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Invalid angular velocity");
        if (velocity == value) return false;
        turns = getRotation(time, 0);
        referenceTime = time;
        velocity = value;
        return true;
    }

    boolean setTargetRotationsPerHour(int value) {
        if (targetRotationsPerHour == value) return false;
        targetRotationsPerHour = value;
        return true;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putDouble("turns", turns);
        tag.putDouble("velocity", velocity);
        tag.putLong("referenceTime", referenceTime);
        tag.putInt("target", targetRotationsPerHour);
        return tag;
    }

    void load(CompoundTag tag) {
        turns = wrap(tag.getDouble("turns"));
        velocity = tag.getDouble("velocity");
        if (!Double.isFinite(velocity)) throw new IllegalArgumentException("Invalid saved angular velocity");
        referenceTime = tag.getLong("referenceTime");
        targetRotationsPerHour = tag.getInt("target");
    }
}
