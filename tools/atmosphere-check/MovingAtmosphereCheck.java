package passplease.advancedRocketry.atmosphere;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.companion.math.*;
import dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import passplease.advancedRocketry.api.atmosphere.*;

public class MovingAtmosphereCheck {
    static sun.misc.Unsafe unsafe;
    static class TestLevel extends ServerLevel implements SubLevelContainerHolder {
        Container container;
        long time;
        TestLevel(){super(null,null,null,null,null,null,null,false,0L,List.of(),false,null);}
        @Override public SubLevelContainer sable$getPlotContainer(){return container;}
        @Override public long getGameTime(){return time;}
        @Override public boolean hasChunkAt(BlockPos pos){return true;}
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public net.minecraft.world.level.border.WorldBorder getWorldBorder(){return new net.minecraft.world.level.border.WorldBorder();}
        @Override public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos pos){return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();}
    }
    static class Container extends SubLevelContainer {
        List<Frame> frames;
        TestLevel world;
        Container(){super(null,0,0,0,0);}
        @Override protected SubLevel createSubLevel(int x,int z,Pose3d pose,UUID id){throw new UnsupportedOperationException();}
        @Override public List<SubLevel> getAllSubLevels(){return new ArrayList<>(frames);}
        @Override public SubLevel getSubLevel(UUID id){return frames.stream().filter(f->f.id.equals(id)).findFirst().orElse(null);}
        @Override public LevelPlot getPlot(int x,int z){return frames.stream().filter(f->(f.base>>4)==x && z==0).map(f->f.plot).findFirst().orElse(null);}
        @Override public Level getLevel(){return world;}
    }
    static class Frame extends SubLevel {
        Plot plot;
        TestLevel world;
        Pose3d pose;
        int base;
        UUID id;
        Frame(){super(null,0,0,new Pose3d());}
        @Override protected LevelPlot createPlot(SubLevelContainer c,int x,int z,int size){return null;}
        @Override public LevelPlot getPlot(){return plot;}
        @Override public Level getLevel(){return world;}
        @Override public Pose3d logicalPose(){return pose;}
        @Override public boolean isRemoved(){return false;}
        @Override public UUID getUniqueId(){return id;}
    }
    static class Plot extends LevelPlot {
        Frame frame;
        BoundingBox3i bounds;
        List<BlockEntitySubLevelActor> actors;
        Plot(){super(null,0,0,0,null);}
        @Override public net.minecraft.world.level.lighting.LevelLightEngine getLightEngine(){return null;}
        @Override protected void onRemoveChunkHolder(net.minecraft.world.level.chunk.LevelChunk chunk){}
        @Override public BoundingBox3ic getBoundingBox(){return bounds;}
        @Override public Iterable<BlockEntitySubLevelActor> getBlockEntityActors(){return actors;}
        @Override public SubLevel getSubLevel(){return frame;}
    }
    static class Bearing extends SwivelBearingBlockEntity {
        UUID child;
        Bearing(){super(null,BlockPos.ZERO,null);}
        @Override public UUID getSubLevelID(){return child;}
    }
    static class Source extends BlockEntity {
        Source(BlockPos pos){super(null,pos,null);}
        @Override public boolean isValidBlockState(BlockState s){return true;}
    }
    static class Air implements IAtmosphere {
        Level level;
        final IAtmosphereHolder holder=new IAtmosphereHolder(this){};
        Air(Level l){level=l;}
        public long getAtmosphere(IAtmosphereHolder h){return 1;}
        public IAtmosphereHolder fromLong(long d){return holder;}
        public void rememberID(byte id){}
        public IAtmosphereHolder getDefaultHolder(){return holder;}
        public List<Level> getLevels(){return List.of(level);}
        public List<EntityDamage> affectEntity(net.minecraft.world.entity.LivingEntity e,IAtmosphereHolder h){return List.of();}
    }
    static class Spreader implements IAtmosphereSpreader {
        Source source;
        Air air;
        SableAtmosphereAdapter adapter;
        Set<BlockPos> passable=new HashSet<>();
        int reads;
        int parentReads;
        Spreader(TestLevel world,Frame frame,Air air,SableAtmosphereAdapter adapter){
            source=new Source(new BlockPos(frame.base+1,2,2));source.setLevel(world);
            this.air=air;this.adapter=adapter;
        }
        public boolean workingOnAeronautics(){return adapter.isOnStructure(this);}
        public void whenChunkLoaded(){}
        public void whenChunkUnloaded(){}
        public BlockEntity getSource(){return source;}
        public IAtmosphere.IAtmosphereHolder getAtmosphere(){return air.holder;}
        public int getMaxAtmospherePositions(){return 10000;}
        public AtmospherePosition getAtmosphereStart(){return new AtmospherePosition(source.getLevel(),source.getBlockPos().east());}
        public boolean isAtmosphereSealed(AtmospherePosition p){reads++;if(p.pos().getX()>=1024 && p.pos().getX()<1040)parentReads++;return !passable.contains(p.pos());}
        @Override public AtmosphereTraversal.Space getOrdinaryWorldSpace(AtmospherePosition start){
            // 测试世界只暴露 fixture 中指定的可通气格；不依赖未构造的服务端 chunkSource。
            return new AtmosphereTraversal.Space(){
                public Collection<AtmospherePosition> starts(){return passable.contains(start.pos())?List.of(start):List.of();}
                public Collection<AtmospherePosition> neighbors(AtmospherePosition p){
                    var result=new ArrayList<AtmospherePosition>();for(Direction d:Direction.values()){
                        var next=new AtmospherePosition(p.level(),p.pos().relative(d));
                        if(passable.contains(next.pos()))result.add(next);
                    }return result;
                }
                public boolean isOpenBoundary(AtmospherePosition p){return false;}
                public int maxPositions(){return 10000;}
            };
        }
    }
    static <T>T allocate(Class<T> cls)throws Exception{return cls.cast(unsafe.allocateInstance(cls));}
    static Frame frame(TestLevel level,int base,int size,double global)throws Exception{
        Frame f=allocate(Frame.class);f.world=level;f.base=base;f.id=UUID.randomUUID();f.pose=new Pose3d();
        f.pose.position().set(global-base,0,0);
        Plot p=allocate(Plot.class);p.frame=f;p.bounds=new BoundingBox3i(base,0,0,base+size-1,size-1,size-1);p.actors=new ArrayList<>();f.plot=p;
        level.container.frames.add(f);return f;
    }
    static void parent(Frame p,Frame c)throws Exception{Bearing b=allocate(Bearing.class);b.child=c.id;p.plot.actors.add(b);}
    static void air(Spreader s,Frame frame,boolean closed){
        var b=frame.plot.bounds;int offset=closed?1:0;
        for(int x=b.minX+offset;x<=b.maxX-offset;x++)for(int y=offset;y<=b.maxY-offset;y++)for(int z=offset;z<=b.maxZ-offset;z++)s.passable.add(new BlockPos(x,y,z));
    }
    static class Vec3Rotation {
        static void rotateChild(Frame frame,double angle){
            var center=new net.minecraft.world.phys.Vec3(frame.base+2.5,2.5,2.5);
            var before=frame.pose.transformPosition(center);
            frame.pose.orientation().rotateY(angle);
            var after=frame.pose.transformPosition(center);
            frame.pose.position().add(before.x-after.x,before.y-after.y,before.z-after.z);
        }
    }
    static void check(boolean value,String name){if(!value)throw new AssertionError(name);System.out.println("PASS: "+name);}
    static boolean contains(Spreader s,Frame f,int x,int y,int z){return s.hasOwnAtmosphere(new AtmospherePosition(f.world,new BlockPos(f.base+x,y,z)));}
    public static void main(String[] args)throws Exception{
        var u=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");u.setAccessible(true);unsafe=(sun.misc.Unsafe)u.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var mods=net.neoforged.fml.ModList.class.getDeclaredField("indexedMods");mods.setAccessible(true);
        Map<String,Object> indexed=new HashMap<>();indexed.put("aeronautics",null);mods.set(net.neoforged.fml.ModList.get(),indexed);
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        TestLevel level=allocate(TestLevel.class);Container container=allocate(Container.class);container.world=level;container.frames=new ArrayList<>();level.container=container;
        SableAtmosphereAdapter adapter=new SableAtmosphereAdapter();AtmosphereTraversal.setAeronauticsAdapter(adapter);
        Frame parent=frame(level,1024,11,0),child=frame(level,2048,5,2),sibling=frame(level,3072,5,5),outer=frame(level,4096,19,-2);
        child.pose.position().add(0,2,2);sibling.pose.position().add(0,2,2);
        parent(parent,child);parent(parent,sibling);parent(outer,parent);
        Frame bridge=frame(level,6144,11,7),overlap=frame(level,7168,5,8);
        overlap.pose.position().add(0,3,3);parent(parent,bridge);parent(parent,overlap);
        Air air=new Air(level);AtmosphereHandler.registeredAtmospheres.add(air);
        Spreader s=new Spreader(level,child,air,adapter);air(s,parent,true);air(s,child,false);air(s,sibling,true);air(s,outer,true);air(s,bridge,true);air(s,overlap,false);
        check(s.workingOnAeronautics(),"source block entity detects physical structure");
        var vent=allocate(passplease.advancedRocketry.tile.atmosphere.TileOxygenVent.class);
        var positionField=BlockEntity.class.getDeclaredField("worldPosition");
        long offset=unsafe.objectFieldOffset(positionField);
        unsafe.putObject(vent,offset,s.source.getBlockPos());vent.setLevel(level);
        check(vent.workingOnAeronautics(),"actual vent implementation reports physical source");
        unsafe.putObject(vent,offset,new BlockPos(100,2,2));
        check(!vent.workingOnAeronautics(),"actual vent implementation reports ordinary world source");
        Source ordinary=new Source(new BlockPos(100,2,2));ordinary.setLevel(level);Source saved=s.source;s.source=ordinary;
        check(!s.workingOnAeronautics(),"ordinary world source reports false");s.source=saved;
        AtmosphereHandler.createAtmosphere(s);
        check(contains(s,parent,2,2,2)&&!contains(s,outer,2,2,2),"open current structure selects smallest sealed mechanical parent");
        check(contains(s,child,0,2,2),"parent overlap closes child ports without independent child enclosure");
        check(contains(s,sibling,1,2,2),"intersecting sibling sealed compartment is filled");
        check(contains(s,overlap,2,2,2),"child admission retries when a sibling supplies missing overlap support");
        check(!s.shouldUpdateAtmosphereForMovement(),"stationary group does not request a search");
        for(Frame f:container.frames)f.pose.position().add(10,4,-3);level.time++;
        check(!s.shouldUpdateAtmosphereForMovement(),"whole assembly translation retains local regions");
        var rotate=new org.joml.Quaterniond().rotationY(0.3);
        for(Frame f:container.frames){f.pose.position().set(rotate.transform(new org.joml.Vector3d(f.pose.position())));f.pose.orientation().premul(rotate);}level.time++;
        check(!s.shouldUpdateAtmosphereForMovement(),"whole assembly rotation retains local regions");
        child.pose.position().add(0.25,0,0);level.time++;
        check(s.shouldUpdateAtmosphereForMovement(),"source child relative movement is detected");
        s.reads=0;s.parentReads=0;AtmosphereHandler.updateAtmosphere(s);
        check(contains(s,parent,2,2,2)&&s.parentReads<729,"owned first block reuses parent and child without full parent search; parent reads="+s.parentReads);
        sibling.pose.position().add(30,0,0);level.time++;
        check(s.shouldUpdateAtmosphereForMovement(),"relative movement of a child without outlet is detected");
        AtmosphereHandler.updateAtmosphere(s);
        check(!contains(s,sibling,1,2,2)&&contains(s,parent,2,2,2),"departing sibling removed while parent remains charged");
        sibling.pose.position().add(-36,0,0);air(s,sibling,false);level.time++;
        AtmosphereHandler.onBlockChanged(level,new BlockPos(sibling.base,2,2));
        AtmosphereHandler.updateAtmosphere(s);
        check(!contains(s,sibling,1,2,2)&&contains(s,parent,2,2,2),"leaking exterior child is excluded while parent remains charged");
        Vec3Rotation.rotateChild(child,0.08);level.time++;
        check(s.shouldUpdateAtmosphereForMovement(),"relative child rotation is detected");
        AtmosphereHandler.updateAtmosphere(s);
        check(contains(s,parent,2,2,2),"parent remains charged after child rotation revalidation");
        child.pose.position().add(7,0,0);level.time++;
        AtmosphereHandler.updateAtmosphere(s);
        check(contains(s,outer,2,2,2),"outlet leaving smaller parent moves to containing sealed ancestor");
        Spreader other=new Spreader(level,child,air,adapter);other.passable=s.passable;
        check(!other.hasOwnAtmosphere(new AtmospherePosition(level,new BlockPos(outer.base+2,2,2))),"same gas owned by another spreader cannot be reused");
        s.passable.removeIf(pos -> pos.getX()>=child.base && pos.getX()<=child.base+4
                && (pos.getX()==child.base || pos.getX()==child.base+4 || pos.getY()==0 || pos.getY()==4 || pos.getZ()==0 || pos.getZ()==4));
        AtmosphereHandler.onBlockChanged(level,new BlockPos(child.base,2,2));
        AtmosphereHandler.updateAtmosphere(s);
        check(contains(s,child,2,2,2)&&!contains(s,parent,2,2,2)&&!contains(s,outer,2,2,2),"block update rechecks previously open source and selects newly sealed current structure");
        AtmosphereHandler.removeAtmosphere(s);s.forgetAtmosphereTracking();
        check(!s.shouldUpdateAtmosphereForMovement(),"unload removes movement tracking");
        // 普通世界回退：没有任何密封机械祖先。
        container.frames.clear();adapter.clearAll();level.time++;
        Frame moving=frame(level,5120,5,0);Spreader world=new Spreader(level,moving,air,adapter);air(world,moving,false);
        for(int x=0;x<6;x++)world.passable.add(new BlockPos(x,2,2));
        AtmosphereHandler.createAtmosphere(world);
        check(world.hasOwnAtmosphere(new AtmospherePosition(level,new BlockPos(2,2,2))),"open structure falls back to actual world outlet coordinates");
        moving.pose.position().add(1,0,0);level.time++;
        check(world.shouldUpdateAtmosphereForMovement(),"world release detects source translation");
        var before=AtmosphereHandler.getAtmosphereSize(world);AtmosphereHandler.updateAtmosphere(world);
        check(world.hasOwnAtmosphere(new AtmospherePosition(level,new BlockPos(3,2,2)))&&AtmosphereHandler.getAtmosphereSize(world)>=before,"first world block still owned keeps original room");
        moving.pose.position().add(20,0,0);world.passable.add(new BlockPos(23,2,2));world.passable.add(new BlockPos(24,2,2));level.time++;
        AtmosphereHandler.updateAtmosphere(world);
        check(!world.hasOwnAtmosphere(new AtmospherePosition(level,new BlockPos(2,2,2)))&&world.hasOwnAtmosphere(new AtmospherePosition(level,new BlockPos(23,2,2))),"leaving old world room replaces coverage and removes old positions");
        AtmosphereHandler.clearAll();
    }
}
