package trial;
import com.cybersicilian.exile_core.compat.TreeWork;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import java.util.function.BiPredicate;
import static trial.Mechanics.*;
import static trial.Catalog.FIRE;

/** Server-only reactions to existing fire, including Wildfires. No ignition source or chunk scans. */
@Mod("burnt")
public final class Char {
    static final DeferredRegister.Blocks blocks=DeferredRegister.createBlocks("burnt");
    static final DeferredRegister.Items items=DeferredRegister.createItems("burnt");
    static final Map<String,java.util.function.Supplier<Scorch>> forms=new HashMap<>();
    static final IntegerProperty WIDTH=IntegerProperty.create("radius",1,8);
    // Must supply a protected-area policy for any future non-disposable integration.
    public static BiPredicate<ServerLevel,BlockPos> protectedArea=(level,pos)->
        !Boolean.getBoolean("exilecraft.trial.isolatedUnclaimedWorld");
    public Char(IEventBus bus) {
        for(String kind:List.of("log","planks","leaves","grass","branch")){
            add("smoldering_"+kind,kind,Phase.SMOLDER);
            add("burnt_"+kind,kind,Phase.CHAR);
        }
        add("recovering_grass","grass",Phase.RECOVER);
        Scorched.register();Embers.register();
        items.registerSimpleItem("baked_apple",new net.minecraft.world.item.Item.Properties().food(
            new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationModifier(.4f).build()));
        Barrel.types.register(bus);bus.addListener(Barrel::ports);
        items.registerSimpleBlockItem(blocks.register("smoke_detector",Smoke::new));
        blocks.register(bus);items.register(bus);
        NeoForge.EVENT_BUS.addListener(Char::fire);
        NeoForge.EVENT_BUS.addListener(RootRecovery::tick);
    }
    static void add(String key,String kind,Phase phase) {
        var b=blocks.register(key,()->kind.equals("branch")?new Branch(phase):kind.equals("log")?new Forest.Trunk(phase):new Scorch(kind,phase));
        forms.put(key,b);
        if(phase==Phase.RECOVER || phase==Phase.CHAR && !kind.equals("branch"))items.registerSimpleBlockItem(b);
    }
    static BlockState state(String name,int radius){
        BlockState s=forms.get(name).get().defaultBlockState();
        return s.hasProperty(WIDTH)?s.setValue(WIDTH,radius):s;
    }
    static void fire(BlockEvent.NeighborNotifyEvent event) {
        if(!(event.getLevel() instanceof ServerLevel level) || !event.getState().is(Blocks.FIRE)
            || !level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) return;
        BlockPos p=event.getPos();
        var near=level.getNearestPlayer(p.getX()+.5,p.getY()+.5,p.getZ()+.5,FIRE.distance(),true);
        if(near==null) return;
        for(Direction side:event.getNotifiedSides()){
            var target=p.relative(side);
            if(!level.hasChunkAt(target) || !FIRE.allowed(level.dimension().location().toString(),
                protectedArea.test(level,target),Math.sqrt(near.distanceToSqr(target.getCenter())),false,
                level.isRainingAt(target.above())))continue;
            var s=level.getBlockState(target);
            if(s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.getBlock() instanceof Scorch)continue;
            int r=TreeWork.radius(s);
            if(!Scorched.key(s).isEmpty()){
                if(level.random.nextInt(100)<20)Scorched.convert(level,target,s);
                continue;
            }

            String kind=r>0?"branch":s.is(BlockTags.LOGS)?"log":s.is(BlockTags.PLANKS)?"planks":
                s.is(BlockTags.LEAVES)?"leaves":s.is(Blocks.GRASS_BLOCK)?"grass":null;
            if(kind==null || level.random.nextInt(100)>=(kind.equals("grass")?35:20))continue;
            // The existing BurntCharMixin observes the first transition for town menders.
            if(r>0 && RootRecovery.begin(level,target,s,r))continue;
            if(Forest.thin(level,target,s,r,side))continue;
            var next=state("smoldering_"+kind,Math.max(r,1));
            if(kind.equals("log") && s.hasProperty(Forest.Trunk.AXIS))next=next.setValue(Forest.Trunk.AXIS,s.getValue(Forest.Trunk.AXIS));
            level.setBlockAndUpdate(target,next);
        }
    }
    static class Scorch extends Block {
        final String kind;
        final Phase phase;
        private static Properties properties(String k){
            var p=Properties.of().strength(k.equals("grass")?.6f:1.5f).noOcclusion();
            return k.equals("branch")?p.dynamicShape():p;
        }
        Scorch(String k,Phase p){
            super(properties(k));
            kind=k;phase=p;
        }
        protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moving) {
            if(!l.isClientSide && (phase!=Phase.CHAR || kind.equals("grass")))
                l.scheduleTick(p,this,phase==Phase.SMOLDER?60:1200);
        }
        protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource rand) {
            if(protectedArea.test(l,p) || !l.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)){
                l.scheduleTick(p,this,200);return;
            }
            boolean ground=kind.equals("grass");
            int r=s.hasProperty(WIDTH)?s.getValue(WIDTH):8;
            if(phase==Phase.SMOLDER)l.sendParticles(ParticleTypes.SMOKE,p.getX()+.5,p.getY()+1,p.getZ()+.5,3,.1,.2,.1,.02);
            var after=next(phase,ground,l.isRainingAt(p.above()),rand.nextInt(100),FIRE.collapse());
            if(after==Phase.COLLAPSE || kind.equals("leaves")){
                l.removeBlock(p,false);
                if(kind.equals("branch"))RootRecovery.collapsed(l,p);
            }
            else if(after==Phase.CHAR){
                var next=state("burnt_"+kind,r);
                if(kind.equals("log"))next=next.setValue(Forest.Trunk.AXIS,s.getValue(Forest.Trunk.AXIS));
                l.setBlockAndUpdate(p,next);
            }
            else if(after==Phase.RECOVER)l.setBlockAndUpdate(p,state("recovering_grass",8));
            else if(after==Phase.GREEN){
                boolean open=l.isEmptyBlock(p.above());
                l.setBlockAndUpdate(p,(open?Blocks.GRASS_BLOCK:Blocks.DIRT).defaultBlockState());
                if(open)Forest.replant(l,p.above(),rand);
            }
        }
    }
    static final class Branch extends Scorch {
        Branch(Phase p){super("branch",p);}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(WIDTH);}
        protected VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){
            return Forest.shape(s,g,p);
        }
    }
}
