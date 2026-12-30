package passplease.advancedRocketry.tile.station;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import passplease.advancedRocketry.GUI.ChartMenu;
import passplease.advancedRocketry.api.dimension.IOrbitable;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.rocket.StarChart;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.stations.SpaceStation;
import passplease.advancedRocketry.tile.Facility;

// TODO 后续接入机械动力（Create）的蓝图系统，具体交互与数据格式待定。
public final class TileHolographicPlanetSelector extends BlockEntity implements Facility {
    private final ItemStackHandler empty = new ItemStackHandler(0);
    private ResourceLocation focus, selected;
    private int size = 2, mode;
    private boolean enabled = true, initialized;

    public TileHolographicPlanetSelector(BlockPos pos, BlockState state) {
        super(BlockRegister.HOLOGRAM_ENTITY.get(), pos, state);
    }
    public double radius() { return .8 + size / 10d; }
    public boolean selected(IOrbitable body) { return body.getId().equals(selected); }
    public List<StarChart.Node> nodes() { return enabled ? StarChart.nodes(level, worldPosition, focus) : List.of(); }
    public Vec3 local(StarChart.Node node) {
        return new Vec3(.5 + radius()*node.x(), 1.15, .5 + radius()*node.z());
    }
    public double iconRadius(StarChart.Node node) {
        return Math.min(.65, .1 + radius() * .045) * (node.body().getId().equals(focus) ? 1.3 : 1);
    }
    @Override public ItemStackHandler items() { return empty; }

    private void changed() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    @Override public void tick(ServerLevel world) {
        boolean first = !initialized;
        if (first) {
            initialized = true;
            focus = DimensionManager.get(world).getEffectiveBody(world.dimension(), worldPosition)
                    .map(IOrbitable::getSystemStar).map(IOrbitable::getId).orElse(null);
        }
        boolean active = mode == 0 || world.hasNeighborSignal(worldPosition) == (mode == 1);
        if (first || active != enabled) { enabled = active; changed(); }
    }

    public record Hit(ResourceLocation id, double distance) {}
    public Hit hit(Player player) {
        if (!enabled || player.level() != level) return null;
        var eye = player.getEyePosition();
        var look = player.getLookAngle();
        double reach = player.blockInteractionRange();
        var end = eye.add(look.scale(reach));
        var obstacle = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double limit = eye.distanceTo(obstacle.getLocation());
        Hit nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (var node : nodes()) {
            var relative = local(node).add(Vec3.atLowerCornerOf(worldPosition)).subtract(eye);
            double along = relative.dot(look);
            if (along < 0 || along > limit) continue;
            double distance = relative.subtract(look.scale(along)).length();
            if (distance <= iconRadius(node) + .05 && distance < best) {
                best = distance;
                nearest = new Hit(node.body().getId(), along);
            }
        }
        return nearest;
    }

    public void interact(ServerPlayer player, ResourceLocation id) {
        var hit = hit(player);
        if (hit != null && hit.id.equals(id))
            DimensionManager.get(level).getOrbitable(id).ifPresent(body -> select(body, false));
    }

    public boolean select(IOrbitable body, boolean open) {
        if (!(level instanceof ServerLevel) || !StarChart.visible(level, worldPosition, body)) return false;
        var station = SpaceStation.at(level, worldPosition).orElse(null);
        if (station != null && !station.isWarping() && station.getOrbitingBody() != body)
            station.setDestination(body);
        if (open || selected(body)) focus = body.getId();
        selected = body.getId();
        initialized = true;
        changed();
        return true;
    }

    @Override public boolean press(ServerPlayer player, int id) {
        switch (id) {
            case 0 -> size = Math.max(0, size - 2);
            case 1 -> size = Math.min(100, size + 2);
            case 2 -> mode = (mode + 1) % 3;
            case 3, 4 -> {
                var parent = id == 4 || focus == null ? null : StarChart.visibleParent(level, worldPosition, DimensionManager.get(level).getOrbitable(focus).orElse(null));
                focus = parent == null ? null : parent.getId();
                selected = null;
            }
            case 5 -> { return ChartMenu.open(player, this); }
            default -> { return false; }
        }
        changed();
        return true;
    }
    @Override public Component status() {
        var label = selected == null ? "—" : DimensionManager.get(level).getOrbitable(selected).map(IOrbitable::getName).orElse("—");
        return Facility.text("projection", Math.round(radius()*10)/10d, Facility.text("rs." + mode), label);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putInt("size", size);
        tag.putInt("mode", mode);
        tag.putBoolean("active", enabled);
        tag.putBoolean("initialized", initialized);
        if (focus != null) tag.putString("focus", focus.toString());
        if (selected != null) tag.putString("selected", selected.toString());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        size = Math.clamp(tag.getInt("size"), 0, 100);
        mode = Math.clamp(tag.getInt("mode"), 0, 2);
        initialized = tag.getBoolean("initialized");
        enabled = tag.getBoolean("active");
        focus = tag.contains("focus") ? ResourceLocation.tryParse(tag.getString("focus")) : null;
        selected = tag.contains("selected") ? ResourceLocation.tryParse(tag.getString("selected")) : null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
