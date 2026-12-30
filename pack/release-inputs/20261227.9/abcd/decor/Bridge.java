package decor;
import com.simibubi.create.content.kinetics.flywheel.*;
import com.simibubi.create.content.logistics.vault.*;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;
import java.util.*;
import java.util.function.Supplier;

/** Private registry bridge. Names intentionally overlap original mods. Never load with the originals. */
@Mod("dndecor")
public class Bridge {
    static final DeferredRegister.Blocks blocks=DeferredRegister.createBlocks("dndecor");
    static final DeferredRegister.Items items=DeferredRegister.createItems("dndecor");
    static final DeferredRegister<BlockEntityType<?>> types=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,"dndecor");
    static final List<Supplier<Fan>> fans=new ArrayList<>();
    static final Supplier<BlockEntityType<FlywheelBlockEntity>> FAN=types.register("flywheel",()->
        BlockEntityType.Builder.of(Bridge::fan,fans.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    static FlywheelBlockEntity fan(BlockPos pos,BlockState state){return new FlywheelBlockEntity(FAN.get(),pos,state);}
    static class Fan extends FlywheelBlock {
        Fan(){super(Properties.ofFullCopy(Blocks.IRON_BLOCK));}
        public BlockEntityType<? extends FlywheelBlockEntity> getBlockEntityType(){return FAN.get();}
    }
    static final List<Supplier<Vault>> vaults=new ArrayList<>();
    static final Supplier<BlockEntityType<ItemVaultBlockEntity>> VAULT=types.register("dyed_container",()->
        BlockEntityType.Builder.of(Bridge::vault,vaults.stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    static ItemVaultBlockEntity vault(BlockPos pos,BlockState state){return new ItemVaultBlockEntity(VAULT.get(),pos,state);}
    static <T extends Block> Supplier<T> register(String name,Supplier<T> type){
        var b=blocks.register(name,type);items.registerSimpleBlockItem(b);return b;
    }
    public Bridge(IEventBus bus){
        Boilers.register();Plates.register();
        for(String id:Ids.FURNITURE){
            if(id.endsWith("container"))vaults.add(register(id,Vault::new));
            else if(id.endsWith("_lamp"))register(id,Lamp::new);
            else register(id,Front::new);
        }
        for(String id:Ids.FANS)fans.add(register(id,Fan::new));
        for(boolean breaker:new boolean[]{false,true}){
            String key=breaker?"breaker_switch":"stepped_lever";
            var block=register(key,()->new Step(breaker));
            switches.put(breaker,types.register(key,()->BlockEntityType.Builder.of(Switch::new,block.get()).build(null)));
        }
        blocks.register(bus);items.register(bus);types.register(bus);
        bus.addListener(Bridge::ports);
    }
    static void ports(RegisterCapabilitiesEvent e){
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK,VAULT.get(),(part,face)->inventory(part));
    }
    // The stock provider is registered against Create's type, not this type.
    static IItemHandler inventory(ItemVaultBlockEntity part){
        var head=part.getControllerBE();var level=part.getLevel();
        if(head==null || level==null)return null;
        int width=head.getWidth(),length=head.getHeight();
        if(width<1 || width>head.getMaxWidth() || length<1 || length>ItemVaultBlockEntity.getMaxLength(width))return null;
        var axis=head.getMainConnectionAxis();var origin=head.getBlockPos();
        var group=new ArrayList<IItemHandlerModifiable>();
        for(int along=0;along<length;along++)for(int y=0;y<width;y++)for(int across=0;across<width;across++){
            var p=axis==Direction.Axis.X?origin.offset(along,y,across):origin.offset(across,y,along);
            if(!level.hasChunkAt(p)||!(level.getBlockEntity(p) instanceof ItemVaultBlockEntity cell) ||
                cell.getType()!=VAULT.get() || !cell.getBlockState().is(head.getBlockState().getBlock())
                || cell.getControllerBE()!=head)return null;
            group.add(cell.getInventoryOfBlock());
        }
        return new CombinedInvWrapper(group.toArray(IItemHandlerModifiable[]::new));
    }
    static class Vault extends ItemVaultBlock {
        Vault(){super(Properties.ofFullCopy(Blocks.IRON_BLOCK));}
        public BlockEntityType<? extends ItemVaultBlockEntity> getBlockEntityType(){return VAULT.get();}
    }
    static class Lamp extends Block implements IWrenchable {
        static final BooleanProperty LIT=BlockStateProperties.LIT,POWER=BlockStateProperties.POWERED;
        Lamp(){
            super(Properties.ofFullCopy(Blocks.COPPER_BULB).lightLevel(s->s.getValue(LIT)?15:0));
            registerDefaultState(defaultBlockState().setValue(LIT,false).setValue(POWER,false));
        }
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LIT,POWER);}
        BlockState adjust(BlockState s,boolean power){
            return s.setValue(LIT,Control.light(s.getValue(LIT),s.getValue(POWER),power)).setValue(POWER,power);
        }
        public BlockState getStateForPlacement(BlockPlaceContext ctx){
            return adjust(defaultBlockState(),ctx.getLevel().hasNeighborSignal(ctx.getClickedPos()));
        }
        protected void neighborChanged(BlockState s,Level l,BlockPos p,Block other,BlockPos o,boolean moving){
            if(!l.isClientSide && l.hasNeighborSignal(p)!=s.getValue(POWER))
                l.setBlockAndUpdate(p,adjust(s,!s.getValue(POWER)));
        }
    }
    static final class Front extends Lamp {
        static final DirectionProperty FACE=BlockStateProperties.FACING;
        static final BooleanProperty TURN=BooleanProperty.create("rotated"),ADD=BooleanProperty.create("additive");
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){
            super.createBlockStateDefinition(b);b.add(FACE,TURN,ADD);
        }
        public BlockState getStateForPlacement(BlockPlaceContext c){return super.getStateForPlacement(c).setValue(FACE,c.getClickedFace());}
        public InteractionResult onWrenched(BlockState s,UseOnContext c){
            if(!c.getLevel().isClientSide)c.getLevel().setBlockAndUpdate(c.getClickedPos(),
                s.cycle(c.getClickedFace().getAxis()==s.getValue(FACE).getAxis()?TURN:ADD));
            return InteractionResult.SUCCESS;
        }
    }
    static final Map<Boolean,Supplier<BlockEntityType<Switch>>> switches=new HashMap<>();
    static final class Switch extends BlockEntity {
        LeverData record;
        Switch(BlockPos p,BlockState s){
            super(switches.get(((Step)s.getBlock()).breaker).get(),p,s);
            record=new LeverData(((Step)s.getBlock()).breaker,0,0);
        }
        protected void saveAdditional(net.minecraft.nbt.CompoundTag n,HolderLookup.Provider p){
            super.saveAdditional(n,p);record.write(n);
        }
        protected void loadAdditional(net.minecraft.nbt.CompoundTag n,HolderLookup.Provider p){
            super.loadAdditional(n,p);record=LeverData.read(record.breaker(),n);
        }
        void step(Level l,BlockPos pos,BlockState state){
            if(state.getValue(Step.POWER)!=record.power())
                l.setBlock(pos,state.setValue(Step.POWER,record.power()),Block.UPDATE_CLIENTS);
            if(record.delay()==0)return;
            record=record.tick();setChanged();
            if(record.delay()==0)((Step)state.getBlock()).notify(l,pos,state);
        }
    }
    static final class Step extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock {
        public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Switch(p,s);}
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> type){
            return l.isClientSide||type!=switches.get(breaker).get()?null:(w,p,b,be)->((Switch)be).step(w,p,b);
        }
        static final IntegerProperty POWER=BlockStateProperties.POWER;
        final boolean breaker;
        Step(boolean breaker){super(Properties.ofFullCopy(Blocks.LEVER));this.breaker=breaker;}
        public com.mojang.serialization.MapCodec<? extends Step> codec(){return com.mojang.serialization.MapCodec.unit(this);}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,FACING,POWER);}
        protected boolean isSignalSource(BlockState s){return true;}
        protected int getSignal(BlockState s,BlockGetter g,BlockPos p,Direction d){return s.getValue(POWER);}
        protected int getDirectSignal(BlockState s,BlockGetter g,BlockPos p,Direction d){
            return d==getConnectedDirection(s)?s.getValue(POWER):0;
        }
        void notify(Level l,BlockPos p,BlockState s){
            l.updateNeighborsAt(p,this);
            l.updateNeighborsAt(p.relative(getConnectedDirection(s).getOpposite()),this);
        }
        protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moved){
            if(!next.is(this)&&!l.isClientSide&&s.getValue(POWER)>0)notify(l,p,s);
            super.onRemove(s,l,p,next,moved);
        }
        protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(!p.mayBuild()||!l.mayInteract(p,pos))return InteractionResult.FAIL;
            if(!l.isClientSide&&l.getBlockEntity(pos) instanceof Switch be){
                be.record=be.record.adjust(p.isShiftKeyDown());be.setChanged();
                l.setBlock(pos,s.setValue(POWER,be.record.power()),Block.UPDATE_CLIENTS);
                p.displayClientMessage(net.minecraft.network.chat.Component.literal(Integer.toString(be.record.power())),true);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
