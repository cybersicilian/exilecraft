package decor;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;

/** A recase of a consolidated Create machine changes only the finish. No controller replacement. */
final class Finish {
    static final String KEY="exile_trial_casing";
    static final Set<String> BASE=Set.of(Ids.BASE);
    static boolean accepts(BlockEntity be){
        if(be==null||be.isRemoved())return false;
        var id=BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        return id.getNamespace().equals("create")&&BASE.contains(id.getPath());
    }
    static List<BlockEntity> group(Level l,BlockEntity be,Player p){
        if(!accepts(be)||!l.mayInteract(p,be.getBlockPos()))return List.of();
        if(!(be instanceof FluidTankBlockEntity part))return List.of(be);
        var head=part.getControllerBE();
        if(head==null||head.getWidth()<1||head.getWidth()>head.getMaxWidth()||
            head.getHeight()<1||head.getHeight()>head.getMaxHeight())return List.of();
        var cells=new ArrayList<BlockEntity>();
        for(int y=0;y<head.getHeight();y++)for(int x=0;x<head.getWidth();x++)for(int z=0;z<head.getWidth();z++){
            var pos=head.getBlockPos().offset(x,y,z);
            if(!l.hasChunkAt(pos)||!l.mayInteract(p,pos)||!(l.getBlockEntity(pos) instanceof FluidTankBlockEntity cell)
                ||cell.getControllerBE()!=head||!accepts(cell))return List.of();
            cells.add(cell);
        }
        return cells.contains(part)?cells:List.of();
    }
    static InteractionResult apply(Level l,BlockEntity be,Player p,ItemStack input,String finish){
        var all=group(l,be,p);
        if(all.isEmpty())return InteractionResult.PASS;
        var changed=all.stream().filter(e->!finish.equals(e.getPersistentData().getString(KEY))).toList();
        if(changed.isEmpty()||finish.isEmpty()||p.isShiftKeyDown()){
            String current=be.getPersistentData().getString(KEY);
            if(!l.isClientSide)p.displayClientMessage(Component.literal(current.isEmpty()?"Create":current),true);
            return InteractionResult.SUCCESS;
        }
        if(!Workshop.canCoat(all.size(),changed.size(),input.getCount(),p.isCreative()))return InteractionResult.FAIL;
        if(!l.isClientSide){
            for(var target:changed){
                target.getPersistentData().putString(KEY,finish);
                target.setChanged();
                var state=target.getBlockState();
                l.sendBlockUpdated(target.getBlockPos(),state,state,2);
            }
            if(!p.isCreative())input.shrink(changed.size());
            p.displayClientMessage(Component.literal(finish+" × "+changed.size()),true);
        }
        return InteractionResult.SUCCESS;
    }
}
