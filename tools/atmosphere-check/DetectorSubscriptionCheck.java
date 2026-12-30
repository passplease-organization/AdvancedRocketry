package passplease.advancedRocketry.atmosphere;

import java.util.*;
import com.mojang.authlib.GameProfile;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.RegistryOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import passplease.advancedRocketry.api.atmosphere.*;
import passplease.advancedRocketry.block.BlockRedstoneEmitter;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.GUI.AtmosphereDetectorMenu;
import passplease.advancedRocketry.GUI.GUIRegister;

/** 真实 Handler / Detector Block / Menu / AtmosphereType；只替代世界及其他未迁移注册器。 */
public class DetectorSubscriptionCheck {
    static sun.misc.Unsafe unsafe;
    static int checks;
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);checks++;}
    static class World extends ServerLevel {
        Map<BlockPos,BlockState> states;
        WorldBorder border;
        boolean loaded=true;
        int writes;
        int reads;
        World(){super(null,null,null,null,null,null,null,false,0,List.of(),false,null);}
        @Override public String toString(){return "detector-check-world";}
        @Override public boolean hasChunkAt(BlockPos pos){return loaded;}
        @Override public long getGameTime(){return 0;}
        @Override public BlockState getBlockState(BlockPos pos){reads++;return states.getOrDefault(pos,Blocks.AIR.defaultBlockState());}
        @Override public boolean setBlock(BlockPos pos,BlockState state,int flags){states.put(pos.immutable(),state);writes++;return true;}
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public WorldBorder getWorldBorder(){return border;}
    }
    static class SealProbe extends Block implements ISealableBlock {
        int calls;
        AtmospherePosition received;
        SealProbe() {
            super(Block.Properties.of());
            registerDefaultState(defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED, false));
        }
        @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder) {
            builder.add(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED);
        }
        @Override public boolean isBlockSealed(AtmospherePosition position) {
            calls++; received=position;
            return position.level().getBlockState(position.pos()).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED);
        }
    }
    static class Chunk extends net.minecraft.world.level.chunk.LevelChunk {
        World world;
        net.minecraft.world.level.chunk.LevelChunkSection[] sections;
        net.minecraft.world.ticks.LevelChunkTicks<Block> ticks;
        Chunk(){super(null,new net.minecraft.world.level.ChunkPos(0,0));}
        @Override public Level getLevel(){return world;}
        @Override public net.minecraft.world.ticks.TickContainerAccess<Block> getBlockTicks(){return ticks;}
        @Override public net.minecraft.world.level.ChunkPos getPos(){return new net.minecraft.world.level.ChunkPos(0,0);}
        @Override public net.minecraft.world.level.chunk.LevelChunkSection[] getSections(){return sections;}
        @Override public int getSectionYFromSectionIndex(int index){return index;}
    }
    static class Source extends BlockEntity {
        Source(){super(null,BlockPos.ZERO,null);}
        @Override public boolean isValidBlockState(BlockState state){return true;}
    }
    static class Spreader implements IAtmosphereSpreader {
        Source source;
        ArrayList<AtmospherePosition> cells=new ArrayList<>();
        IAtmosphere.IAtmosphereHolder holder=AtmosphereType.AIR;
        IAtmosphereDetector.Entry discover;
        Spreader(World world,AtmospherePosition air){source=new Source();source.setLevel(world);cells.add(air);}
        public boolean workingOnAeronautics(){return false;}
        public void whenChunkLoaded(){}
        public void whenChunkUnloaded(){}
        public BlockEntity getSource(){return source;}
        public int getMaxAtmospherePositions(){return 100;}
        public IAtmosphere.IAtmosphereHolder getAtmosphere(){return holder;}
        public ArrayList<AtmospherePosition> createAtmosphere(){
            if(discover!=null)AtmosphereTraversal.observeDetector(discover.position(),(Block)discover.detector());
            return new ArrayList<>(cells);
        }
        public ArrayList<AtmospherePosition> updateAtmosphere(ArrayList<AtmospherePosition> old){return createAtmosphere();}
    }
    record Change(AtmospherePosition position,long previous,long target){}
    static class Recorder implements IAtmosphereDetector {
        List<Change> changes=new ArrayList<>();
        public void atmosphereChange(AtmospherePosition p,IAtmosphere.IAtmosphereHolder old,IAtmosphere.IAtmosphereHolder target){
            changes.add(new Change(p,code(old),code(target)));
            // 回调发生时整批新状态已经可查询。
            check(code(AtmosphereHandler.getEffectiveAtmosphere(p).orElse(null))==code(target),"callback observes final committed atmosphere");
        }
    }
    static class Viewer extends Player {
        World world;
        double distance;
        Viewer(){super(null,BlockPos.ZERO,0,new GameProfile(UUID.randomUUID(),"detector-check"));}
        @Override public Level level(){return world;}
        @Override public double distanceToSqr(double x,double y,double z){return distance;}
        @Override public boolean isSpectator(){return false;}
        @Override public boolean isCreative(){return false;}
    }
    static long code(IAtmosphere.IAtmosphereHolder h){return h==null?0:h.toLong();}
    static <T>T allocate(Class<T> type)throws Exception{return type.cast(unsafe.allocateInstance(type));}
    static IAtmosphereDetector.Entry entry(AtmospherePosition p,IAtmosphereDetector listener){return new IAtmosphereDetector.Entry(p,listener);}
    static void reset(){AtmosphereHandler.clearAll();}
    public static void main(String[] args)throws Exception{
        var field=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");field.setAccessible(true);unsafe=(sun.misc.Unsafe)field.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        World world=allocate(World.class);world.states=new HashMap<>();world.border=new WorldBorder();world.loaded=true;
        var storedMaps=Arrays.stream(AtmosphereHandler.class.getDeclaredFields())
                .filter(f->java.lang.reflect.Modifier.isStatic(f.getModifiers())&&Map.class.isAssignableFrom(f.getType())).count();
        check(storedMaps==3,"only region records, defaults and player synchronization retain Maps");
        var detachedField=AtmosphereHandler.class.getDeclaredField("unboundDetectors");detachedField.setAccessible(true);
        AtmosphereRegister.supported.add(world);

        AtmosphereType.INSTANCE.rememberID((byte)1);AtmosphereHandler.registeredAtmospheres.add(AtmosphereType.INSTANCE);
        check(AtmosphereHandler.isLevelSupported(world),"supported level is computed from atmosphere definitions");
        AtmosphereRegister.supported.remove(world);
        check(!AtmosphereHandler.isLevelSupported(world),"support changes are visible without invalidating a level cache");
        AtmosphereRegister.supported.add(world);
        var blockRegistry=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;blockRegistry.unfreeze();
        var detector=Registry.register(blockRegistry,ResourceLocation.fromNamespaceAndPath("advancedrocketry","oxygendetection"),new BlockRedstoneEmitter(Block.Properties.of()));
        var sealProbe=Registry.register(blockRegistry,ResourceLocation.parse("advancedrocketry:seal_probe"),new SealProbe());
        blockRegistry.freeze();BlockRegister.ATMOSPHERE_DETECTOR=()->detector;
        var rules = new SealRules(); SealRules.bind(world, rules);

        var sealPos=new BlockPos(2,2,2);
        world.states.put(sealPos,sealProbe.defaultBlockState());
        check(!SealableBlockHandler.isBlockSealed(world,sealPos),"interface overrides full collision default");
        check(sealProbe.received.level()==world && sealProbe.received.pos().equals(sealPos),"interface receives queried world and position");
        world.states.put(sealPos,sealProbe.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED,true));
        check(SealableBlockHandler.isBlockSealed(new AtmospherePosition(world,sealPos)),"interface reads current block state through both entry points");
        int calls=sealProbe.calls;
        rules.set(BuiltInRegistries.BLOCK.getKey(sealProbe), SealRules.Rule.DENY);
        check(!SealableBlockHandler.isBlockSealed(world,sealPos) && sealProbe.calls==calls,"explicit deny overrides interface");
        rules.set(BuiltInRegistries.BLOCK.getKey(sealProbe), SealRules.Rule.ALLOW);
        world.states.put(sealPos,sealProbe.defaultBlockState());
        check(SealableBlockHandler.isBlockSealed(world,sealPos) && sealProbe.calls==calls,"explicit allow overrides interface");
        world.loaded=false;
        check(!SealableBlockHandler.isBlockSealed(world,sealPos) && sealProbe.calls==calls,"unloaded position never invokes interface");
        world.loaded=true;
        check(!SealableBlockHandler.isBlockSealed(world,new BlockPos(2,400,2)) && sealProbe.calls==calls,"out of height never invokes interface");
        world.states.put(sealPos,Blocks.STONE.defaultBlockState());
        check(SealableBlockHandler.isBlockSealed(world,sealPos),"ordinary full block keeps fallback");
        world.states.remove(sealPos);
        check(!SealableBlockHandler.isBlockSealed(world,sealPos),"ordinary air keeps fallback");
        GUIRegister.ATMOSPHERE_DETECTOR=()->new MenuType<AtmosphereDetectorMenu>((id,inventory)->new AtmosphereDetectorMenu(id,inventory,BlockPos.ZERO),FeatureFlags.DEFAULT_FLAGS);
        var air=new AtmospherePosition(world,BlockPos.ZERO);var wall=new AtmospherePosition(world,BlockPos.ZERO.east());
        Recorder recorder=new Recorder();var watch=entry(wall,recorder);Spreader source=new Spreader(world,air);
        AtmosphereHandler.createAtmosphere(source,List.of(watch,watch));
        check(recorder.changes.size()==1&&recorder.changes.getFirst().previous()==0&&recorder.changes.getFirst().target()==code(AtmosphereType.AIR),"create sends one deduplicated null -> air notification");
        check(AtmosphereHandler.getAtmosphere(wall).orElseThrow().toLong()==code(AtmosphereType.AIR),"solid detector endpoint can query atmosphere at own position");
        check(AtmosphereHandler.getAtmosphereSize(source)==1,"endpoint does not become traversable volume");
        check(AtmosphereHandler.getSpreaders(wall).contains(source),"endpoint exposes its atmosphere spreader ownership");
        AtmosphereHandler.updateAtmosphere(source,List.of(watch));
        check(recorder.changes.size()==1,"unchanged update has no notification");
        AtmosphereHandler.INSTANCE.atmosphereChange(wall,AtmosphereType.AIR,AtmosphereType.AIR);
        check(recorder.changes.size()==2,"Handler implements detector interface and forwards to group");
        recorder.changes.removeLast();
        source.holder=AtmosphereType.VACUUM;AtmosphereHandler.updateAtmosphere(source,List.of(watch));
        check(recorder.changes.size()==2&&recorder.changes.getLast().previous()==code(AtmosphereType.AIR)&&recorder.changes.getLast().target()==code(AtmosphereType.VACUUM),"update sends direct old -> new without intermediate null");
        Spreader second=new Spreader(world,air);second.holder=AtmosphereType.VACUUM;AtmosphereHandler.createAtmosphere(second,List.of(watch));
        check(recorder.changes.size()==2,"same-atmosphere shared owner does not notify twice");
        AtmosphereHandler.removeAtmosphere(source);check(recorder.changes.size()==2,"removing one shared source retains environment");
        AtmosphereHandler.removeAtmosphere(second);check(recorder.changes.size()==3&&recorder.changes.getLast().target()==0,"last source removal notifies removed listener");
        reset();recorder.changes.clear();source.holder=AtmosphereType.AIR;
        AtmosphereHandler.createAtmosphere(source,List.of(watch));
        var otherWall=new AtmospherePosition(world,new BlockPos(2,0,0));
        AtmosphereHandler.updateAtmosphere(source,List.of(entry(otherWall,recorder)));
        check(recorder.changes.stream().anyMatch(c->c.position().equals(wall)&&c.target()==0),"removed subscription endpoint is cleared");
        check(recorder.changes.stream().anyMatch(c->c.position().equals(otherWall)&&c.previous()==0&&c.target()==code(AtmosphereType.AIR)),"new subscription endpoint initialized");
        check(AtmosphereHandler.getAtmosphere(wall).isEmpty(),"removed endpoint no longer owns special atmosphere");
        int count=recorder.changes.size();second.holder=AtmosphereType.VACUUM;
        try{AtmosphereHandler.createAtmosphere(second,List.of(entry(otherWall,recorder)));throw new AssertionError("expected conflict");}catch(IllegalStateException expected){}
        check(recorder.changes.size()==count&&AtmosphereHandler.getAtmosphere(otherWall).orElseThrow().toLong()==code(AtmosphereType.AIR),"conflict rejected before state or notifications mutate");
        reset();recorder.changes.clear();
        AtmosphereHandler.createAtmosphere(source,List.of(watch));
        source.cells.clear();source.cells.add(new AtmospherePosition(world,new BlockPos(8,0,0)));
        AtmosphereHandler.updateAtmosphere(source,List.of(entry(otherWall,recorder)));
        check(AtmosphereHandler.getAtmosphere(air).isEmpty()&&AtmosphereHandler.getAtmosphere(source.cells.getFirst()).isPresent(),"moving area removes old coverage after replacement");
        reset();recorder.changes.clear();
        source.cells.clear();source.cells.add(air);source.discover=entry(wall,detector);world.states.put(wall.pos(),detector.defaultBlockState());
        var observation=AtmosphereTraversal.discoverDetectors(()->SealableBlockHandler.isBlockSealed(wall));
        check(observation.result()&&observation.detectors().contains(source.discover),"actual seal check discovers interface while detector remains sealed");
        AtmosphereHandler.createAtmosphere(source);
        check(AtmosphereHandler.getAtmosphere(wall).isPresent(),"default create overload automatically attaches discovered detector");
        check(((Set<?>)detachedField.get(null)).isEmpty(),"bound detector is not duplicated in standalone subscriptions");
        check(world.getBlockState(wall.pos()).getValue(BlockRedstoneEmitter.POWERED),"callback updates detector appearance");
        source.discover=null;AtmosphereHandler.updateAtmosphere(source);
        check(AtmosphereHandler.getAtmosphere(wall).isPresent(),"cached search retains existing detector subscription");
        Chunk chunk=allocate(Chunk.class);chunk.world=world;chunk.ticks=new net.minecraft.world.ticks.LevelChunkTicks<>();
        var palette=new net.minecraft.world.level.chunk.PalettedContainer<BlockState>(Block.BLOCK_STATE_REGISTRY,Blocks.AIR.defaultBlockState(),net.minecraft.world.level.chunk.PalettedContainer.Strategy.SECTION_STATES);
        palette.set(1,0,0,detector.defaultBlockState());
        chunk.sections=new net.minecraft.world.level.chunk.LevelChunkSection[]{new net.minecraft.world.level.chunk.LevelChunkSection(palette,null)};
        int chunkReads=world.reads;
        check(AtmosphereHandler.detectorsInChunk(chunk).equals(List.of(entry(wall,detector)))&&world.reads==chunkReads,"chunk palette discovers non-BE detector without reading/loading level chunks");
        AtmosphereHandler.onChunkUnload(new net.neoforged.neoforge.event.level.ChunkEvent.Unload(chunk));
        check(AtmosphereHandler.getAtmosphere(wall).isEmpty()&&AtmosphereHandler.getAtmosphere(air).isPresent(),"detector chunk unload removes endpoint subscriptions without deleting source volume");
        world.loaded=false;int beforeLoadReads=world.reads;
        AtmosphereHandler.onChunkLoad(new net.neoforged.neoforge.event.level.ChunkEvent.Load(chunk,false));
        check(world.reads==beforeLoadReads&&AtmosphereHandler.getAtmosphere(wall).isEmpty(),"chunk load discovers via method without Level reads or stored loading entries");
        check(chunk.ticks.count()==1,"native block scheduler owns one initialization tick");
        AtmosphereHandler.onChunkLoad(new net.neoforged.neoforge.event.level.ChunkEvent.Load(chunk,false));
        check(chunk.ticks.count()==1,"native scheduler deduplicates repeated load initialization");
        world.loaded=true;
        var initialization=chunk.ticks.poll();
        check(initialization.type()==detector&&initialization.pos().equals(wall.pos()),"initialization targets the actual detector block");
        world.getBlockState(wall.pos()).tick(world,wall.pos(),net.minecraft.util.RandomSource.create());
        check(AtmosphereHandler.getAtmosphere(wall).isPresent(),"scheduled initialization reattaches to existing region");
        check(chunk.ticks.count()==0,"initialization does not reschedule or poll detector");
        check(!(detector instanceof EntityBlock),"detector has no block entity");
        for(Direction direction:Direction.values()){
            check(world.getBlockState(wall.pos()).getSignal(world,wall.pos(),direction)==15,"matching signal on "+direction);
            check(world.getBlockState(wall.pos()).getDirectSignal(world,wall.pos(),direction)==15,"matching direct signal on "+direction);
        }
        world.states.put(wall.pos(),detector.defaultBlockState());
        check(world.getBlockState(wall.pos()).getSignal(world,wall.pos(),Direction.NORTH)==15,"redstone query reads atmosphere rather than cached powered flag");
        source.holder=AtmosphereType.VACUUM;AtmosphereHandler.updateAtmosphere(source);
        check(world.getBlockState(wall.pos()).getSignal(world,wall.pos(),Direction.NORTH)==0,"nonmatching atmosphere outputs zero");
        detector.setTarget(world,wall.pos(),2);
        check(world.getBlockState(wall.pos()).getValue(BlockRedstoneEmitter.TARGET)==2&&world.getBlockState(wall.pos()).getValue(BlockRedstoneEmitter.POWERED),"target selection persists in blockstate and updates output");
        var ops=RegistryOps.create(JsonOps.INSTANCE,RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        JsonElement saved=BlockState.CODEC.encodeStart(ops,world.getBlockState(wall.pos())).getOrThrow();
        check(BlockState.CODEC.parse(ops,saved).getOrThrow().getValue(BlockRedstoneEmitter.TARGET)==2,"blockstate codec roundtrip preserves selection without BE NBT");
        Viewer viewer=allocate(Viewer.class);viewer.world=world;viewer.distance=4;
        var inventory=new Inventory(viewer);var menu=new AtmosphereDetectorMenu(1,inventory,wall.pos());
        check(menu.slots.isEmpty(),"GUI has no machine or player inventory slots");
        check(menu.getTarget()==2&&menu.clickMenuButton(viewer,1)&&menu.getTarget()==1,"native menu button selects target and synchronizes state");
        check(!menu.clickMenuButton(viewer,-1)&&!menu.clickMenuButton(viewer,13),"invalid mode IDs rejected");
        viewer.distance=65;check(!menu.clickMenuButton(viewer,0),"distant menu action rejected");viewer.distance=4;
        world.states.put(wall.pos(),Blocks.STONE.defaultBlockState());check(!menu.stillValid(viewer)&&!menu.clickMenuButton(viewer,0),"replaced block invalidates menu");
        reset();world.states.put(wall.pos(),detector.defaultBlockState());
        AtmosphereHandler.registerDetector(entry(wall,detector));
        check(((Set<?>)detachedField.get(null)).size()==1,"only genuinely unbound detector needs standalone registration");
        check(world.getBlockState(wall.pos()).getSignal(world,wall.pos(),Direction.NORTH)==0,"unknown environment does not silently become air");
        AtmosphereHandler.setDefaultAtmosphere(world,AtmosphereType.AIR);
        check(world.getBlockState(wall.pos()).getValue(BlockRedstoneEmitter.POWERED),"default environment change notifies standalone detector");
        AtmosphereHandler.setDefaultAtmosphere(world,AtmosphereType.VACUUM);
        check(!world.getBlockState(wall.pos()).getValue(BlockRedstoneEmitter.POWERED),"default nonmatch resets powered appearance");
        AtmosphereHandler.unregisterDetector(entry(wall,detector));int writes=world.writes;
        AtmosphereHandler.setDefaultAtmosphere(world,AtmosphereType.AIR);check(world.writes==writes,"unregistered detector no longer receives default changes");
        reset();recorder.changes.clear();source.holder=AtmosphereType.AIR;source.cells.clear();source.cells.add(air);
        AtmosphereHandler.createAtmosphere(source,List.of(watch));
        world.states.put(air.pos(),Blocks.STONE.defaultBlockState());
        AtmosphereHandler.onBlockChanged(world,air.pos());
        check(AtmosphereHandler.hasSpreader(source)&&AtmosphereHandler.getAtmosphereSize(source)==0&&AtmosphereHandler.getAtmosphere(air).isEmpty(),"invalid region retains one record but stops affecting queries");
        check(AtmosphereHandler.takeDirty(source)&&!AtmosphereHandler.takeDirty(source),"dirty state is stored and consumed on the same region record");
        source.holder=AtmosphereType.VACUUM;world.states.put(air.pos(),Blocks.AIR.defaultBlockState());
        AtmosphereHandler.updateAtmosphere(source,List.of(watch));
        check(AtmosphereHandler.getAtmosphere(air).orElseThrow().toLong()==code(AtmosphereType.VACUUM)&&!AtmosphereHandler.takeDirty(source),"update reactivates retained positions without a pending map");
        AtmosphereHandler.clearLevel(world);check(recorder.changes.getLast().target()==0&&AtmosphereHandler.getAtmosphere(wall).isEmpty(),"world unload clears endpoints and notifies removal");
        reset();recorder.changes.clear();AtmosphereHandler.createAtmosphere(source,List.of(watch));
        world.loaded=false;int reads=world.reads;AtmosphereHandler.clearAll();check(recorder.changes.getLast().target()==0&&world.reads==reads,"clearing unloaded detectors does not read or load world blocks");
        System.out.println("PASS: detector subscriptions / redstone / no-BE menu: "+checks+" assertions");
    }
}
