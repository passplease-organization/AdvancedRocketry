package passplease.advancedRocketry.client;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.atmosphere.AtmosphereHandler;
import passplease.advancedRocketry.atmosphere.SableAtmosphereAdapter;
import passplease.advancedRocketry.block.BlockOxygenVent;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

/** 只由客户端 ticker 访问，不在方块实体中保存客户端类型。 */
public final class VentSound extends AbstractTickableSoundInstance {
    private static final Map<TileOxygenVent, VentSound> sounds = new WeakHashMap<>();
    private final WeakReference<TileOxygenVent> source;

    private VentSound(TileOxygenVent vent) {
        super(VentEffects.AIR_HISS.get(), SoundSource.BLOCKS, RandomSource.create());
        source = new WeakReference<>(vent);
        looping = true;
        delay = 0;
        volume = 1F;
        updatePosition(vent);
    }

    public static void tick(TileOxygenVent vent) {
        var previous = sounds.get(vent);
        if (!vent.getBlockState().getValue(BlockOxygenVent.STATE)) {
            if (previous != null) { previous.stop(); sounds.remove(vent); }
            return;
        }
        var manager = Minecraft.getInstance().getSoundManager();
        if (previous == null || previous.isStopped() || !manager.isActive(previous)) {
            var sound = new VentSound(vent);
            sounds.put(vent, sound);
            manager.play(sound);
        }
    }

    @Override public void tick() {
        var vent = source.get();
        if (vent == null || vent.isRemoved() || vent.getLevel() != Minecraft.getInstance().level
                || !vent.getBlockState().getValue(BlockOxygenVent.STATE)) {
            stop();
            return;
        }
        updatePosition(vent);
    }

    private void updatePosition(TileOxygenVent vent) {
        Vec3 position = Vec3.atCenterOf(vent.getBlockPos());
        if (AtmosphereHandler.AeronauticsLoaded)
            position = SableAtmosphereAdapter.toWorldPosition(vent.getLevel(), position);
        x = position.x; y = position.y; z = position.z;
    }
}
