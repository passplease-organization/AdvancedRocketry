package passplease.advancedRocketry.tile;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.FacilityMenu;
import passplease.advancedRocketry.block.BlockFacility;

public interface Facility extends MenuProvider {
    enum Kind {
        ALTITUDE(0), GRAVITY(0), ORIENTATION(0), WARP(9), TERMINAL(2), GAS_PAD(2), DATA_BUS(2), WIRELESS(0), CHART(0), HOLO(0), BUILDER(4), GAS_BUILDER(0), BAY(1),
        FUEL(2,10), MONITOR(0,300000), LOAD(4,32), UNLOAD(4,32),
        FILL(0,32), DRAIN(0,32), GUIDANCE(1,64);
        public final int slots, range;
        Kind(int slots) { this(slots, 0); }
        Kind(int slots, int range) { this.slots = slots; this.range = range; }
        public boolean outputPair() { return this == FUEL || this == DATA_BUS || this == GAS_PAD; }
        public boolean liquid() { return this == FUEL || this == FILL || this == DRAIN; }
        public boolean transfer() { return this == LOAD || this == UNLOAD || this == FILL || this == DRAIN; }
    }
    default BlockEntity entity() { return (BlockEntity) this; }
    default Kind kind() { return ((BlockFacility) entity().getBlockState().getBlock()).kind; }
    ItemStackHandler items();
    default void tick(ServerLevel level) {}
    default int signal(net.minecraft.core.Direction side) { return 0; }
    default int comparator() { return 0; }
    default boolean press(ServerPlayer player, int button) { return false; }
    Component status();
    static Component text(String key, Object... args) { return Component.translatable("facility.ar." + key, args); }
    @Override default Component getDisplayName() { return entity().getBlockState().getBlock().getName(); }
    @Override default FacilityMenu createMenu(int id, Inventory inventory, Player player) {
        return new FacilityMenu(id, inventory, this, kind());
    }
}
