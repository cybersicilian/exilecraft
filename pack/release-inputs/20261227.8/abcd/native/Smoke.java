package trial;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.tags.BlockTags;

/** Keep scans local to loaded chunks. Detector only, no secondary ignition. */
final class Smoke extends FaceAttachedHorizontalDirectionalBlock {
    static final BooleanProperty POWER=BlockStateProperties.POWERED;
    Smoke(){super(Properties.ofFullCopy(Blocks.LEVER));}
    public com.mojang.serialization.MapCodec<? extends Smoke> codec(){return com.mojang.serialization.MapCodec.unit(this);}
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACE,FACING,POWER);}
    protected boolean isSignalSource(BlockState s){return true;}
    protected int getSignal(BlockState s,BlockGetter g,BlockPos p,Direction d){return s.getValue(POWER)?15:0;}
    protected int getDirectSignal(BlockState s,BlockGetter g,BlockPos p,Direction d){return getSignal(s,g,p,d);}
    protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean move){
        if(!l.isClientSide)l.scheduleTick(p,this,20);
    }
    protected void tick(BlockState s,ServerLevel l,BlockPos p,RandomSource rand){
        boolean active=false;
        for(var q:BlockPos.betweenClosed(p.offset(-7,-7,-7),p.offset(7,7,7))){
            if(!l.hasChunkAt(q))continue;
            var found=l.getBlockState(q);
            if(found.is(BlockTags.FIRE)||Embers.hot(found)||found.getBlock() instanceof Char.Scorch b && b.phase==Mechanics.Phase.SMOLDER){
                active=true;break;
            }
        }
        if(active!=s.getValue(POWER))l.setBlockAndUpdate(p,s.setValue(POWER,active));
        l.scheduleTick(p,this,20);
    }
}
