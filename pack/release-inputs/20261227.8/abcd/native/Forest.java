package trial;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.tree.species.Species;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static trial.Mechanics.*;
import static trial.Catalog.FIRE;

/** Let Dynamic Trees update its own large-branch shells and root data. No synthetic soil replacement. */
final class Forest {
    static boolean thin(ServerLevel world,BlockPos pos,BlockState state,int radius,Direction side){
        if(radius<=8)return false;
        if(state.getBlock() instanceof BranchBlock branch){
            for(var q:BlockPos.betweenClosed(pos.offset(-1,0,-1),pos.offset(1,0,1)))
                if(!world.hasChunkAt(q)||Char.protectedArea.test(world,q))return true;
            branch.setRadius(world,pos,radius-1,side.getOpposite(),3);
        }
        return true;
    }
    static Species local(ServerLevel world,BlockPos pos){
        var below=world.getBlockState(pos.below());
        if(below.getBlock() instanceof SoilBlock root)return root.getSpecies(below,world,pos.below());
        for(var q:BlockPos.betweenClosed(pos.offset(-3,-1,-3),pos.offset(3,2,3))){
            if(!world.hasChunkAt(q))continue;
            var s=world.getBlockState(q);
            if(s.getBlock() instanceof BranchBlock b)return b.getFamily().getCommonSpecies();
        }
        return null;
    }
    static void replant(ServerLevel world,BlockPos pos,RandomSource rand){
        if(RootRecovery.get(world).pending(pos)||rand.nextInt(100)>=FIRE.replant() || !world.isEmptyBlock(pos) || Char.protectedArea.test(world,pos))return;
        var species=local(world,pos);
        if(species!=null){
            if(species.canSaplingGrow(world,pos))species.plantSapling(world,pos,false);
            return;
        }
        var sapling=(world.getBiome(pos).value().getBaseTemperature()<.3f?Blocks.SPRUCE_SAPLING:Blocks.OAK_SAPLING).defaultBlockState();
        if(sapling.canSurvive(world,pos))world.setBlockAndUpdate(pos,sapling);
    }
    static final class Trunk extends Char.Scorch {
        static final EnumProperty<Direction.Axis> AXIS=BlockStateProperties.AXIS;
        Trunk(Phase phase){super("log",phase);registerDefaultState(defaultBlockState().setValue(AXIS,Direction.Axis.Y));}
        protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(AXIS);}
    }
    static VoxelShape shape(BlockState s,BlockGetter g,BlockPos p){
        int r=s.getValue(Char.WIDTH);
        VoxelShape shape=Block.box(8-r,8-r,8-r,8+r,8+r,8+r);
        for(var d:Direction.values()){
            var other=g.getBlockState(p.relative(d));
            if(!(other.getBlock() instanceof BranchBlock || other.hasProperty(Char.WIDTH)
                || other.getBlock() instanceof SoilBlock || other.getBlock() instanceof Trunk))continue;
            int x=8*d.getStepX(),y=8*d.getStepY(),z=8*d.getStepZ();
            shape=Shapes.or(shape,Block.box(Math.min(8+x,8-r),Math.min(8+y,8-r),Math.min(8+z,8-r),
                Math.max(8+x,8+r),Math.max(8+y,8+r),Math.max(8+z,8+r)));
        }
        return shape;
    }
}
