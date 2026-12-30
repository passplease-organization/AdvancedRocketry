package passplease.advancedRocketry.atmosphere;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import passplease.advancedRocketry.api.atmosphere.IAtmosphere;
import passplease.advancedRocketry.api.atmosphere.IAtmosphereSpreader;
import passplease.advancedRocketry.tile.atmosphere.TileOxygenVent;

public class VentRegionCheck {
    static sun.misc.Unsafe unsafe;
    static class TestLevel extends ServerLevel {
        TestLevel() { super(null,null,null,null,null,null,null,false,0L,List.of(),false,null); }
        @Override public boolean hasChunkAt(BlockPos pos) { return true; }
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public net.minecraft.world.level.border.WorldBorder getWorldBorder(){return new net.minecraft.world.level.border.WorldBorder();}
        @Override public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos pos){return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();}
    }
    static class Air implements IAtmosphere {
        Level level;
        final IAtmosphereHolder holder = new IAtmosphereHolder(this) {};
        Air(Level level) { this.level=level; }
        public long getAtmosphere(IAtmosphereHolder h) { return 1L; }
        public IAtmosphereHolder fromLong(long data) { return holder; }
        public void rememberID(byte id) {}
        public IAtmosphereHolder getDefaultHolder() { return holder; }
        public List<Level> getLevels() { return List.of(level); }
        public List<EntityDamage> affectEntity(net.minecraft.world.entity.LivingEntity e,IAtmosphereHolder h) { return List.of(); }
    }
    static class Spreader implements IAtmosphereSpreader {
        BlockEntity source;
        Air air;
        ArrayList<AtmospherePosition> positions;
        boolean wallOpen;
        Spreader(Level level, Air air, AtmospherePosition pos) throws Exception {
            source=(BlockEntity)unsafe.allocateInstance(TileOxygenVent.class);
            source.setLevel(level);
            this.air=air;
            positions=new ArrayList<>(List.of(pos));
        }
        public boolean workingOnAeronautics() { return false; }
        int reloads;
        public void whenChunkLoaded() { reloads++; }
        public void whenChunkUnloaded() {}
        public BlockEntity getSource() { return source; }
        public IAtmosphere.IAtmosphereHolder getAtmosphere() { return air.holder; }
        public int getMaxAtmospherePositions() { return 8; }
        public ArrayList<AtmospherePosition> createAtmosphere() { return new ArrayList<>(positions); }
        public ArrayList<AtmospherePosition> updateAtmosphere(ArrayList<AtmospherePosition> previous) { return createAtmosphere(); }
        public boolean isAtmosphereSealed(AtmospherePosition p) { return !wallOpen; }
    }
    static void check(boolean value, String name) { if(!value) throw new AssertionError(name); }
    public static void main(String[] args) throws Exception {
        var field=sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); field.setAccessible(true); unsafe=(sun.misc.Unsafe)field.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);
        loaded.setAccessible(true); loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        Level level=(Level)unsafe.allocateInstance(TestLevel.class);
        var pos=new AtmospherePosition(level,BlockPos.ZERO);
        Air air=new Air(level);
        AtmosphereHandler.registeredAtmospheres.add(air);
        Spreader a=new Spreader(level,air,pos), b=new Spreader(level,air,pos);
        var rules = new SealRules();
        var glass = net.minecraft.resources.ResourceLocation.parse("minecraft:glass");
        var pane = net.minecraft.resources.ResourceLocation.parse("minecraft:glass_pane");
        rules.track(a);
        rules.track(b);
        check(rules.set(glass, SealRules.Rule.DENY) && rules.isDirty(), "new rule dirties save");
        check(rules.claimRefresh(a, 128) && !rules.claimRefresh(b, 128), "one refresh per server tick");
        check(!rules.set(glass, SealRules.Rule.DENY) && !rules.pending(a), "duplicate skips scheduling");
        check(rules.claimRefresh(b, 129), "next machine on next tick");
        rules.set(pane, SealRules.Rule.ALLOW);
        var saved = rules.save(new net.minecraft.nbt.CompoundTag(), null);
        check(saved.getAllKeys().equals(java.util.Set.of("allowed", "banned")), "no pending state in save");
        var restored = SealRules.load(saved, null);
        check(restored.rule(pane) == SealRules.Rule.ALLOW && restored.rule(glass) == SealRules.Rule.DENY
                && !restored.pending(a) && !restored.isDirty(), "both lists restored without pending state");
        check(rules.claimRefresh(a, 130), "new edit schedules first source again");
        rules.finishPending();
        check(a.reloads == 0 && b.reloads == 1 && !rules.pending(b), "stop finishes remaining machines once");
        rules.set(pane, SealRules.Rule.DENY);
        rules.forget(b);
        rules.finishPending();
        check(a.reloads == 1 && b.reloads == 1, "stop skips unloaded machines");
        rules.set(pane, SealRules.Rule.RESET);
        check(rules.rule(pane) == SealRules.Rule.RESET && restored.rule(pane) == SealRules.Rule.ALLOW,
                "reset clears both overrides without leaking to other save");
        var secondLevel = (Level) unsafe.allocateInstance(TestLevel.class);
        SealRules.bind(level, rules);
        SealRules.bind(secondLevel, rules);
        check(SealRules.get(secondLevel) == SealRules.get(level), "shared save across dimensions");
        SealRules.onUnload(new net.neoforged.neoforge.event.level.LevelEvent.Unload(level));
        check(SealRules.get(level) == null && !rules.pending(a) && SealRules.get(secondLevel) == rules,
                "unloading one dimension drops only its binding and sources");
        SealRules.onUnload(new net.neoforged.neoforge.event.level.LevelEvent.Unload(secondLevel));
        check(SealRules.get(secondLevel) == null, "last level unload detaches rules");
        System.out.println("PASS: seal rule persistence, isolation, throttling, unload and stop");
        AtmosphereHandler.createAtmosphere(a);
        AtmosphereHandler.createAtmosphere(b);
        AtmosphereHandler.removeAtmosphere(a);
        check(AtmosphereHandler.getAtmosphere(pos).isPresent(),"shared region survives one source removal");
        AtmosphereHandler.removeAtmosphere(b);
        check(AtmosphereHandler.getAtmosphere(pos).isEmpty(),"last source removal destroys region");
        check(AtmosphereHandler.getSpreaders(pos).isEmpty(),"reverse subscriptions removed");
        AtmosphereHandler.createAtmosphere(a);
        a.wallOpen=true;
        AtmosphereHandler.onBlockChanged(level,BlockPos.ZERO.relative(Direction.EAST));
        check(AtmosphereHandler.getAtmosphere(pos).isEmpty(),"wall opening invalidates region immediately");
        check(AtmosphereHandler.hasSpreader(a),"snapshot retained pending update");
        AtmosphereHandler.removeAtmosphere(a);
        check(!AtmosphereHandler.hasSpreader(a),"source removal clears pending snapshot");
        check(!AtmosphereHandler.takeDirty(a),"source removal clears dirty notification");
        AtmosphereHandler.removeAtmosphere(a);
        AtmosphereHandler.createAtmosphere(b);
        AtmosphereHandler.clearLevel(level);
        check(!AtmosphereHandler.hasSpreader(b) && AtmosphereHandler.getAtmosphere(pos).isEmpty(),"level unload clears region");
        var space=new AtmosphereTraversal.Space() {
            public Collection<AtmospherePosition> starts(){return List.of(pos);}
            public Collection<AtmospherePosition> neighbors(AtmospherePosition p){return List.of();}
            public boolean isOpenBoundary(AtmospherePosition p){return false;}
            public int maxPositions(){return 8;}
        };
        List<AtmospherePosition> observed=new ArrayList<>();
        var sealed=AtmosphereTraversal.observeSearch(observed::add,()->AtmosphereTraversal.search(space));
        check(sealed.status()==AtmosphereTraversal.Status.SEALED && observed.equals(List.of(pos)),"observer records sealed search");
        AtmosphereTraversal.search(space);
        check(observed.size()==1,"observer cleared after success");
        try { AtmosphereTraversal.observeSearch(observed::add,()->{throw new AtmosphereTraversal.SearchLimitException("test");}); } catch(AtmosphereTraversal.SearchLimitException expected) {}
        AtmosphereTraversal.search(space);
        check(observed.size()==1,"observer cleared after exception");
        AtmosphereHandler.clearAll();
        System.out.println("PASS: overlapping source removal, last-source cleanup, immediate wall invalidation, pending/dirty cleanup, repeated removal, level unload, search observer and exception cleanup");
    }
}
