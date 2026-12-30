package passplease.advancedRocketry.item;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

public final class ItemBeaconFinder extends Item {
    public ItemBeaconFinder(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** 相对玩家头部的水平角度，正值在屏幕右侧。 */
    public static double bearing(Vec3 player, float yaw, BlockPos beacon) {
        double dx = beacon.getX() + .5 - player.x;
        double dz = beacon.getZ() + .5 - player.z;
        if (dx == 0 && dz == 0) return 0;
        return Mth.wrapDegrees(Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
    }
}
