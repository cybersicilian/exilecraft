package decor;
import com.simibubi.create.content.equipment.clipboard.ClipboardEntry;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import java.util.function.Supplier;

final class Plates extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock,SimpleWaterloggedBlock,IWrenchable {
    static final BooleanProperty DOUBLE=BlockStateProperties.EXTENDED,WET=BlockStateProperties.WATERLOGGED;
    static final Supplier<Plates> PLATE=Bridge.register("text_plate",Plates::new);
    static final Supplier<BlockEntityType<Label>> LABEL=Bridge.types.register("text_plate",()->
        BlockEntityType.Builder.of(Label::new,PLATE.get()).build(null));
    static void register(){}
    Plates(){super(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion());}
    public com.mojang.serialization.MapCodec<? extends Plates> codec(){return com.mojang.serialization.MapCodec.unit(this);}
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,FACING,DOUBLE,WET);}
    public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new Label(p,s);}
    public BlockState getStateForPlacement(BlockPlaceContext c){
        var s=super.getStateForPlacement(c);
        return s==null?null:s.setValue(WET,c.getLevel().getFluidState(c.getClickedPos()).is(FluidTags.WATER));
    }
    public FluidState getFluidState(BlockState s){return s.getValue(WET)?Fluids.WATER.getSource(false):super.getFluidState(s);}
    protected BlockState updateShape(BlockState s,Direction d,BlockState o,LevelAccessor l,BlockPos p,BlockPos q){
        if(s.getValue(WET))l.scheduleTick(p,Fluids.WATER,Fluids.WATER.getTickDelay(l));
        return super.updateShape(s,d,o,l,p,q);
    }
    protected VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){
        return switch(getConnectedDirection(s)){
            case UP -> box(0,0,0,16,2,16);
            case DOWN -> box(0,14,0,16,16,16);
            case NORTH -> box(0,0,14,16,16,16);
            case SOUTH -> box(0,0,0,16,16,2);
            case EAST -> box(0,0,0,2,16,16);
            case WEST -> box(14,0,0,16,16,16);
        };
    }
    static Direction outward(BlockState s){return getConnectedDirection(s);}
    public InteractionResult onWrenched(BlockState s,UseOnContext c){
        var p=c.getClickedPos();var l=c.getLevel();
        if(l.getBlockEntity(p) instanceof Label label && s.getValue(DOUBLE) && label.text.codePointCount(0,label.text.length())>1)
            return InteractionResult.FAIL;
        if(!l.isClientSide)l.setBlockAndUpdate(p,s.cycle(DOUBLE));
        return InteractionResult.SUCCESS;
    }
    static boolean same(BlockState a,BlockState b){
        return a.is(b.getBlock()) && a.getValue(FACE)==b.getValue(FACE) && a.getValue(FACING)==b.getValue(FACING);
    }
    protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos p,Player user,InteractionHand hand,BlockHitResult hit){
        if(!user.mayBuild() || !l.mayInteract(user,p) || !(l.getBlockEntity(p) instanceof Label label))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        String key=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if(stack.getItem() instanceof DyeItem dye){
            if(!l.isClientSide){
                String color=dye.getDyeColor().getName();
                if(label.ink.equals(color))label.base=color;else label.ink=color;
                label.publish();
            }
        }else if(stack.is(Items.GLOW_INK_SAC)||stack.is(Items.INK_SAC)){
            if(!l.isClientSide){label.glow=stack.is(Items.GLOW_INK_SAC);label.publish();}
        }else if(stack.getTags().anyMatch(t->t.location().getPath().startsWith("ingots/")||t.location().getPath().startsWith("plates/"))){
            if(!l.isClientSide){label.base=key.substring(key.indexOf(':')+1).replace("_ingot","").replace("_sheet","");label.publish();}
        }else{
            String text=stack.has(DataComponents.CUSTOM_NAME)?stack.getHoverName().getString():"";
            if(key.equals("create:clipboard")){
                var lines=ClipboardEntry.getLastViewedEntries(stack);
                if(!lines.isEmpty())text=lines.getFirst().text.getString();
            }
            if(text.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if(!l.isClientSide)writeRow(l,p,user,s,text);
        }
        return ItemInteractionResult.SUCCESS;
    }
    static void writeRow(Level l,BlockPos p,Player user,BlockState s,String text){
        Direction d=s.getValue(FACE)==AttachFace.WALL?s.getValue(FACING).getClockWise():s.getValue(FACING).getCounterClockWise();
        var start=p;
        for(int n=1;n<128;n++){
            var q=start.relative(d.getOpposite());
            if(!l.hasChunkAt(q)||!same(s,l.getBlockState(q))||!l.mayInteract(user,q))break;
            start=q;
        }
        for(int n=0;n<128 && !text.isEmpty();n++,start=start.relative(d)){
            if(!l.hasChunkAt(start)||!l.mayInteract(user,start)||!same(s,l.getBlockState(start))
                ||!(l.getBlockEntity(start) instanceof Label label))break;
            label.text=Workshop.prefix(text,label.getBlockState().getValue(DOUBLE)?2:1);
            text=text.substring(label.text.length());label.publish();
        }
    }
    static class Label extends BlockEntity {
        String text="",ink="white",base="iron";boolean glow;
        Label(BlockPos p,BlockState s){super(LABEL.get(),p,s);}
        void publish(){setChanged();level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}
        protected void saveAdditional(CompoundTag tag,HolderLookup.Provider provider){
            super.saveAdditional(tag,provider);
            tag.putString("Text",text);tag.putString("DyedText",ink);tag.putString("Base",base);tag.putBoolean("Glowing",glow);
        }
        protected void loadAdditional(CompoundTag tag,HolderLookup.Provider provider){
            super.loadAdditional(tag,provider);
            text=Workshop.prefix(tag.getString("Text"),2);ink=tag.getString("DyedText");
            base=tag.getString("Base");glow=tag.getBoolean("Glowing");
        }
        public CompoundTag getUpdateTag(HolderLookup.Provider p){return saveCustomOnly(p);}
        public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    }
}
