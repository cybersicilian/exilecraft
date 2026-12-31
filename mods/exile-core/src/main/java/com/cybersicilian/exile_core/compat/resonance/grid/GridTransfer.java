package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.spellcraft.ResonanceGrid;
import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.Kind;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Exact, whole mB. A backup is pulled directly, never pre-drained by a pump. */
final class GridTransfer implements ResonanceGrid.Face {
    private final IFluidHandler handler;
    private final BlockEntity block;
    private FluidStack request=FluidStack.EMPTY;
    private GridTransfer(IFluidHandler handler,BlockEntity block){this.handler=handler;this.block=block;}

    private static final class CreateTank {
        static BlockEntity owner(BlockEntity be){
            return be instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank? tank.getControllerBE():be;
        }
    }
    static GridTransfer[] faces(ServerLevel level,BlockPos pos,ResonanceGrid routing){
        var result=new GridTransfer[ResonanceGrid.PORTS];
        var connected=new IdentityHashMap<Object,GridTransfer>();
        for(Direction dir:Direction.values()){
            int i=dir.get3DDataValue();
            if(routing.role(i)==ResonanceGrid.Role.OFF)continue;
            BlockPos adjacent=pos.relative(dir);
            // Pause across chunk seams. A partly unloaded source isn't evidence of an exhausted source.
            if(!level.hasChunkAt(adjacent))return null;
            var be=level.getBlockEntity(adjacent);
            if(be instanceof GridEntity g && g.kind==Kind.DISTRIBUTOR)continue;
            if(ModList.get().isLoaded("create") && be!=null){
                be=CreateTank.owner(be);
                if(be==null)continue;
            }
            var handler=level.getCapability(Capabilities.FluidHandler.BLOCK,adjacent,dir.getOpposite());
            if(handler==null)continue;
            // Never count or loop the same controller around an L-shaped tank or duplicate wrapper.
            if(connected.containsKey(handler) || be!=null && connected.containsKey(be))continue;
            var port=new GridTransfer(handler,be);
            connected.put(handler,port);
            if(be!=null)connected.put(be,port);
            result[i]=port;
        }
        return result;
    }
    @Override public int available(int max){
        request=LiquidResonance.stack(max);
        if(request.isEmpty())return 0;
        int got=probe(max);
        if(got>0)return got;
        for(int i=0;i<handler.getTanks();i++){
            var f=handler.getFluidInTank(i);
            if(!LiquidResonance.is(f) || !f.getComponentsPatch().isEmpty())continue;
            request=f.copyWithAmount(max);
            got=probe(max);
            if(got>0)return got;
        }
        return 0;
    }
    private int probe(int max){
        var response=handler.drain(request,SIMULATE);
        return FluidStack.isSameFluidSameComponents(request,response)?Math.min(max,response.getAmount()):0;
    }
    @Override public int take(int amount){
        if(request.isEmpty() || amount<=0 || block!=null && block.isRemoved())return 0;
        var pulled=handler.drain(request.copyWithAmount(amount),EXECUTE);
        if(pulled.isEmpty())return 0;
        if(!FluidStack.isSameFluidSameComponents(request,pulled))
            throw new IllegalStateException("Provider returned a different fluid than requested");
        if(block!=null)block.setChanged();
        return pulled.getAmount();
    }
    @Override public int stored(){
        long total=0;
        for(int i=0;i<handler.getTanks();i++){
            var fluid=handler.getFluidInTank(i);
            if(LiquidResonance.is(fluid))total+=fluid.getAmount();
        }
        return Math.clamp(total,0,Integer.MAX_VALUE);
    }
    @Override public int room(int max){return handler.fill(LiquidResonance.stack(max),SIMULATE);}
    @Override public int put(int amount){
        if(block!=null && block.isRemoved())return 0;
        int delivered=handler.fill(LiquidResonance.stack(amount),EXECUTE);
        if(delivered>0 && block!=null)block.setChanged();
        return delivered;
    }
}
