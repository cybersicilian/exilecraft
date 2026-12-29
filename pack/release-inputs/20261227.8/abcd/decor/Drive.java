package decor;
import com.simibubi.create.content.kinetics.base.*;
import com.simibubi.create.content.kinetics.gearbox.GearboxBlockEntity;
import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.ItemStack;
import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.AllBlocks;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;
import java.util.*;
import java.util.function.Supplier;

@Mod("createcasing")
public class Drive {
    static final DeferredRegister<BlockEntityType<?>> types=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"createcasing");
    static final List<Supplier<Auto>> autos=new ArrayList<>();
    static final List<Supplier<Box>> boxes=new ArrayList<>();
    static final Supplier<BlockEntityType<Axle>> AUTO=types.register("automatic_clutch",()->
        BlockEntityType.Builder.of(Axle::new,autos.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    static final Supplier<BlockEntityType<GearboxBlockEntity>> BOX=types.register("configurable_gearbox",()->
        BlockEntityType.Builder.of(Drive::box,boxes.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    static GearboxBlockEntity box(BlockPos p,BlockState s){return new GearboxBlockEntity(BOX.get(),p,s);}
    public Drive(IEventBus bus){
        var blocks=DeferredRegister.createBlocks("createcasing");
        var items=DeferredRegister.createItems("createcasing");
        for(String id:Ids.MACHINES){
            if(id.endsWith("clutch")){
                var a=blocks.register(id,Auto::new);autos.add(a);items.registerSimpleBlockItem(a);
            }else{
                var b=blocks.register(id,Box::new);boxes.add(b);items.registerSimpleBlockItem(b);
            }
        }
        for(String name:List.of("refined_radiance_sheet","shadow_steel_sheet","weathered_iron_sheet"))items.registerSimpleItem(name);
        items.registerSimpleBlockItem(blocks.register("zinc_casing",()->new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK))));
        Recaser.register(items,bus);
        blocks.register(bus);items.register(bus);types.register(bus);
    }
    static class Box extends KineticBlock implements IBE<GearboxBlockEntity>, TransformableBlock {
        static final Map<Direction,BooleanProperty> FACES=PipeBlock.PROPERTY_BY_DIRECTION;
        Box(){super(Properties.ofFullCopy(Blocks.IRON_BLOCK));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            for(Direction d:Direction.values())b.add(FACES.get(d));
        }
        public Direction.Axis getRotationAxis(BlockState s){return Direction.Axis.Y;}
        public boolean hasShaftTowards(LevelReader r,BlockPos p,BlockState s,Direction d){return s.getValue(FACES.get(d));}
        static final boolean PAID=!"false".equals(System.getProperty("exilecraft.trial.configurableGearboxRequiresShaft"));
        static final boolean BOTH=Boolean.getBoolean("exilecraft.trial.configurableGearboxChangeTwoFaces");
        protected List<ItemStack> getDrops(BlockState s,net.minecraft.world.level.storage.loot.LootParams.Builder params){
            var drops=new ArrayList<>(super.getDrops(s,params));
            int count=Workshop.returned(readMask(s),BOTH,PAID);
            if(count>0)drops.add(AllBlocks.SHAFT.asStack(count));
            return drops;
        }
        static int readMask(BlockState s){
            int mask=0;
            for(Direction d:Direction.values())if(s.getValue(FACES.get(d)))mask|=1<<d.ordinal();
            return mask;
        }
        static BlockState writeMask(BlockState s,int mask){
            for(Direction d:Direction.values())s=s.setValue(FACES.get(d),(mask&(1<<d.ordinal()))!=0);
            return s;
        }
        public BlockState transform(BlockState s,StructureTransform t){
            return transform(s,d->t.rotateFacing(t.mirrorFacing(d)));
        }
        private BlockState transform(BlockState s,java.util.function.UnaryOperator<Direction> fn){
            int[] mapping=new int[6];
            for(Direction d:Direction.values())mapping[d.ordinal()]=fn.apply(d).ordinal();
            return writeMask(s,Workshop.turn(readMask(s),mapping));
        }
        public BlockState rotate(BlockState s,Rotation r){return transform(s,r::rotate);}
        public BlockState mirror(BlockState s,Mirror m){return transform(s,m::mirror);}
        private boolean edit(BlockState s,Level l,BlockPos p,Direction d,Player player,ItemStack shaft){
            if(player==null||!player.mayBuild()||!l.mayInteract(player,p))return false;
            var change=Workshop.shaft(readMask(s),d.ordinal(),BOTH,PAID,!shaft.isEmpty(),player.isCreative());
            if(change.mask()==readMask(s))return false;
            if(l.isClientSide)return true;
            var next=writeMask(s,change.mask());
            KineticBlockEntity.switchToBlockState(l,p,next);
            if(l.getBlockState(p)!=next)return false;
            if(change.payment()>0)shaft.shrink(1);
            if(change.payment()<0)player.getInventory().placeItemBackInInventory(AllBlocks.SHAFT.asStack());
            return true;
        }
        protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos p,Player player,InteractionHand h,BlockHitResult hit){
            Direction d=player.isCrouching()?hit.getDirection().getOpposite():hit.getDirection();
            return stack.is(AllBlocks.SHAFT.asItem()) && edit(s,l,p,d,player,stack)
                ?ItemInteractionResult.SUCCESS:ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        public InteractionResult onWrenched(BlockState s,UseOnContext c){return wrench(s,c,c.getClickedFace());}
        public InteractionResult onSneakWrenched(BlockState s,UseOnContext c){return wrench(s,c,c.getClickedFace().getOpposite());}
        private InteractionResult wrench(BlockState s,UseOnContext c,Direction d){
            if(!s.getValue(FACES.get(d)) && PAID)return super.onSneakWrenched(s,c);
            return edit(s,c.getLevel(),c.getClickedPos(),d,c.getPlayer(),ItemStack.EMPTY)?InteractionResult.SUCCESS:InteractionResult.FAIL;
        }
        @Override protected boolean areStatesKineticallyEquivalent(BlockState a,BlockState b){
            return a.is(this) && b.is(this) && readMask(a)==readMask(b) && super.areStatesKineticallyEquivalent(a,b);
        }
        public Class<GearboxBlockEntity> getBlockEntityClass(){return GearboxBlockEntity.class;}
        public BlockEntityType<? extends GearboxBlockEntity> getBlockEntityType(){return BOX.get();}
    }
    static final BooleanProperty ACTIVE=BooleanProperty.create("active");
    static class Auto extends AbstractEncasedShaftBlock implements IBE<Axle> {
        Auto(){super(Properties.ofFullCopy(Blocks.IRON_BLOCK));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);b.add(ACTIVE);
        }
        public Class<Axle> getBlockEntityClass(){return Axle.class;}
        public BlockEntityType<? extends Axle> getBlockEntityType(){return AUTO.get();}
        public boolean hasAnalogOutputSignal(BlockState state){return true;}
        public int getAnalogOutputSignal(BlockState s,Level l,BlockPos p){return l.getBlockEntity(p) instanceof Axle a?a.signal:0;}
        protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player user,BlockHitResult h){
            if(!user.mayBuild())return InteractionResult.PASS;
            if(!l.isClientSide && l.getBlockEntity(p) instanceof Axle a)a.edit(user,h.getDirection());
            return InteractionResult.SUCCESS;
        }
    }
    static class Axle extends SplitShaftBlockEntity {
        static final List<String> modes=List.of("used_stress","remaining_stress","max_stress","speed");
        static final List<String> comparisons=List.of("less","equals","greater");
        Control rule=new Control(0,2,1024);
        boolean locked;
        int signal;
        Axle(BlockPos p,BlockState s){super(AUTO.get(),p,s);}
        void edit(Player user,Direction d){
            int m=rule.mode(),op=rule.comparison(),v=rule.threshold();
            if(d.getAxis()==Direction.Axis.Y){
                if(user.isShiftKeyDown())op=(op+1)%3;else m=(m+1)%4;
            }else v=Math.clamp((long)v+(user.isShiftKeyDown()?-1:1)*(d.getAxis()==Direction.Axis.X?64:1),1,Integer.MAX_VALUE);
            rule=new Control(m,op,v);setChanged();sendData();
            user.displayClientMessage(Component.literal(modes.get(m)+" "+comparisons.get(op)+" "+v),true);
        }
        public float getRotationSpeedModifier(Direction face){return !hasSource()||getSourceFacing()==face||!locked?1:0;}
        public void tick(){
            super.tick();if(level==null||level.isClientSide)return;
            var next=rule.evaluate(stress,capacity,speed);
            if(locked!=next.active()||getBlockState().getValue(ACTIVE)!=next.active()){
                detachKinetics();locked=next.active();
                level.setBlock(worldPosition,getBlockState().setValue(ACTIVE,locked),2);
                attachKinetics();setChanged();
            }
            if(next.signal()!=signal){signal=next.signal();level.updateNeighbourForOutputSignal(worldPosition,getBlockState().getBlock());}
        }
        protected void write(CompoundTag n,HolderLookup.Provider p,boolean packet){
            super.write(n,p,packet);n.putInt("configuredValue",rule.threshold());n.putBoolean("active",locked);
            n.putString("mode",modes.get(rule.mode()));n.putString("operation",comparisons.get(rule.comparison()));
        }
        protected void read(CompoundTag n,HolderLookup.Provider p,boolean packet){
            super.read(n,p,packet);locked=n.getBoolean("active");
            if(n.contains("configuredValue"))rule=new Control(modes.indexOf(n.getString("mode")),
                comparisons.indexOf(n.getString("operation")),n.getInt("configuredValue"));
        }
    }
}
