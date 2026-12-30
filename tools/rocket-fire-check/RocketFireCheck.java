package passplease.advancedRocketry.block;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** 真实火焰/原版点火回调；世界读写、调度和实体接触记录使用 fixture。 */
public class RocketFireCheck {
    static sun.misc.Unsafe unsafe;
    static int checks;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);checks++;}
    static class ZeroRandom extends LegacyRandomSource {
        ZeroRandom(){super(0);}
        @Override public int nextInt(int bound){return 0;}
    }
    static class World extends ServerLevel {
        Map<BlockPos,BlockState> states;
        List<Entity> spawned;
        Predicate<BlockPos> loaded;
        WorldBorder border;
        GameRules rules;
        boolean rain;
        int schedules,lastDelay,writes;
        World(){super(null,null,null,null,null,null,null,false,0,List.of(),false,null);}
        @Override public boolean hasChunkAt(BlockPos pos){return loaded.test(pos);}
        @Override public BlockState getBlockState(BlockPos pos){
            if(isOutsideBuildHeight(pos)||!hasChunkAt(pos)||!border.isWithinBounds(pos))throw new AssertionError("unsafe read "+pos);
            return states.getOrDefault(pos,Blocks.AIR.defaultBlockState());
        }
        @Override public boolean setBlock(BlockPos pos,BlockState state,int flags){states.put(pos.immutable(),state);writes++;return true;}
        @Override public boolean removeBlock(BlockPos pos,boolean moving){return setBlock(pos,Blocks.AIR.defaultBlockState(),3);}
        @Override public void scheduleTick(BlockPos pos,Block block,int delay){schedules++;lastDelay=delay;}
        @Override public int getMinBuildHeight(){return -64;}
        @Override public int getHeight(){return 384;}
        @Override public WorldBorder getWorldBorder(){return border;}
        @Override public GameRules getGameRules(){return rules;}
        @Override public Difficulty getDifficulty(){return Difficulty.NORMAL;}
        @Override public boolean isRaining(){return rain;}
        @Override public boolean isRainingAt(BlockPos pos){return rain;}
        @Override public boolean addFreshEntity(Entity entity){spawned.add(entity);return true;}
        @Override public void playSound(Player player,double x,double y,double z,SoundEvent event,SoundSource source,float volume,float pitch){}
        @Override public void gameEvent(Holder<GameEvent> event,Vec3 pos,GameEvent.Context context){}
    }
    static class Flammable extends Block {
        int caught;
        Flammable(){super(Properties.of());}
        @Override public int getFlammability(BlockState state,BlockGetter level,BlockPos pos,Direction face){return 100;}
        @Override public void onCaughtFire(BlockState state,Level level,BlockPos pos,Direction face,LivingEntity igniter){caught++;}
    }
    static class Contact extends ArmorStand {
        int lavaCalls;
        Contact(Level level){super(level,0,0,0);}
        @Override public void lavaHurt(){lavaCalls++;}
    }
    static World world()throws Exception{
        var world=(World)unsafe.allocateInstance(World.class);world.states=new HashMap<>();world.spawned=new ArrayList<>();world.loaded=pos->true;world.border=new WorldBorder();world.rules=new GameRules();
        var randomField=Level.class.getDeclaredField("random");unsafe.putObject(world,unsafe.objectFieldOffset(randomField),RandomSource.create(0));return world;
    }
    static BlockPos center=new BlockPos(0,10,0);
    static void place(World world,BlockRocketFire fire,int age){world.states.put(center,fire.defaultBlockState().setValue(BlockRocketFire.AGE,age));world.states.put(center.below(),Blocks.STONE.defaultBlockState());}
    public static void main(String[] args)throws Exception{
        var f=sun.misc.Unsafe.class.getDeclaredField("theUnsafe");f.setAccessible(true);unsafe=(sun.misc.Unsafe)f.get(null);
        net.neoforged.fml.loading.LoadingModList.of(List.of(),List.of(),List.of(),List.of(),Map.of());
        net.neoforged.fml.ModList.of(List.of(),List.of());
        var loaded=net.neoforged.fml.ModList.class.getDeclaredMethod("setLoadedMods",List.class);loaded.setAccessible(true);loaded.invoke(net.neoforged.fml.ModList.get(),List.of());
        net.minecraft.SharedConstants.tryDetectVersion();net.minecraft.server.Bootstrap.bootStrap();
        // 原版实体构造需要 NeoForge 空流体类型；在 fixture 中补齐该标准注册。
        var fluidKey=net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.FLUID_TYPES;
        var fluidTypes=new MappedRegistry<net.neoforged.neoforge.fluids.FluidType>(fluidKey,com.mojang.serialization.Lifecycle.stable());
        Registry.register(fluidTypes,ResourceLocation.withDefaultNamespace("empty"),new net.neoforged.neoforge.fluids.FluidType(net.neoforged.neoforge.fluids.FluidType.Properties.create()));
        fluidTypes.freeze();
        var root=(MappedRegistry<Registry<?>>)BuiltInRegistries.REGISTRY;root.unfreeze();Registry.register(root,fluidKey.location(),fluidTypes);root.freeze();
        var registry=(MappedRegistry<Block>)BuiltInRegistries.BLOCK;registry.unfreeze();
        var fire=Registry.register(registry,ResourceLocation.parse("advancedrocketry:rocketfire"),new BlockRocketFire(Block.Properties.of().noCollission().noOcclusion().randomTicks()));
        var flammable=Registry.register(registry,ResourceLocation.parse("example:flammable"),new Flammable());registry.freeze();
        var random=new ZeroRandom();World world=world();place(world,fire,0);
        check(fire.defaultBlockState().getFluidState().isEmpty(),"lava damage block is not actual fluid");
        check(fire.defaultBlockState().getCollisionShape(world,center).isEmpty(),"empty collision");
        check(fire.getShape(fire.defaultBlockState(),world,center,CollisionContext.empty()).isEmpty(),"empty selection shape");
        check(!(fire instanceof EntityBlock)&&fire.asItem()==net.minecraft.world.item.Items.AIR,"technical block without entity or item");
        fire.onPlace(fire.defaultBlockState(),world,center,Blocks.AIR.defaultBlockState(),false);check(world.schedules==1&&world.lastDelay>=1,"placement schedules update");
        fire.tick(world.getBlockState(center),world,center,random);check(world.getBlockState(center).getValue(BlockRocketFire.AGE)==1,"age advances");
        check(world.states.entrySet().stream().anyMatch(e->!e.getKey().equals(center)&&e.getValue().is(Blocks.FIRE)),"active fire spreads ordinary fire");
        world=world();place(world,fire,0);world.rules.getRule(GameRules.RULE_DOFIRETICK).set(false,null);world.states.put(center.east(),flammable.defaultBlockState());world.states.put(center.west(),Blocks.TNT.defaultBlockState());
        fire.tick(world.getBlockState(center),world,center,random);
        check(world.getBlockState(center).getValue(BlockRocketFire.AGE)==1,"doFireTick false still ages");
        check(world.writes==1&&flammable.caught==0&&world.spawned.isEmpty()&&world.getBlockState(center.west()).is(Blocks.TNT),"gamerule blocks spread, destruction and TNT ignition");
        world.states.put(center,fire.defaultBlockState().setValue(BlockRocketFire.AGE,15));fire.tick(world.getBlockState(center),world,center,random);check(world.getBlockState(center).is(Blocks.FIRE),"old fire becomes ordinary fire even with spread disabled");
        int writes=world.writes;fire.tick(fire.defaultBlockState(),world,center,random);check(world.writes==writes,"stale scheduled tick does not replace other block");
        world=world();place(world,fire,0);world.states.put(center.east(),flammable.defaultBlockState());int caught=flammable.caught;
        fire.tick(world.getBlockState(center),world,center,random);check(flammable.caught==caught+1,"standard flammable callback invoked");
        world=world();place(world,fire,0);world.states.put(center.east(),Blocks.TNT.defaultBlockState());fire.tick(world.getBlockState(center),world,center,random);
        check(world.spawned.stream().anyMatch(e->e instanceof PrimedTnt),"real TNT callback primes TNT");
        world=world();place(world,fire,0);world.rain=true;fire.tick(world.getBlockState(center),world,center,random);
        check(world.writes==1,"rain suppresses air ignition");
        world=world();place(world,fire,0);world.loaded=pos->pos.getX()<1;fire.tick(world.getBlockState(center),world,center,random);
        check(world.getBlockState(center).getValue(BlockRocketFire.AGE)==1,"unloaded neighbor never loaded and does not freeze source lifetime");
        BlockPos oldCenter=center;center=new BlockPos(0,-64,0);world=world();world.states.put(center,fire.defaultBlockState());fire.tick(world.getBlockState(center),world,center,random);
        check(world.getBlockState(center).getValue(BlockRocketFire.AGE)==1,"world bottom safe");center=oldCenter;
        world=world();world.border.setCenter(0,0);world.border.setSize(8);center=new BlockPos(3,10,0);place(world,fire,0);fire.tick(world.getBlockState(center),world,center,random);
        check(world.getBlockState(center).getValue(BlockRocketFire.AGE)==1,"world border safe");center=oldCenter;
        world=world();place(world,fire,0);world.rules.getRule(GameRules.RULE_DOFIRETICK).set(false,null);
        var contact=(Contact)unsafe.allocateInstance(Contact.class);fire.entityInside(fire.defaultBlockState(),world,center,contact);check(contact.lavaCalls==1,"contact delegates to vanilla lavaHurt despite spread gamerule");
        world=world();place(world,fire,0);world.rules.getRule(GameRules.RULE_DOFIRETICK).set(false,null);
        for(int i=0;i<16;i++)fire.randomTick(world.getBlockState(center),world,center,random);
        check(world.getBlockState(center).is(Blocks.FIRE),"random tick lifecycle reaches ordinary fire");
        check(BlockRocketFire.AGE.getPossibleValues().size()==16,"all legacy ages supported");
        System.out.println("PASS: rocket fire lifecycle / spread / TNT / lava contact: "+checks+" assertions");
    }
}
