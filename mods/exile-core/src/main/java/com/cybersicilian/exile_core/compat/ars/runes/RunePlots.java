package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneAccess;
import com.cybersicilian.exile.rules.spellcraft.RuneRipeness.Stage;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The horizontal face and the actual Ars resolver own the area. Only target selection happens here. */
final class RunePlots {
    private RunePlots(){}
    record Target(BlockPos at,Vec3 eye,int index){}
    /** Allow downward casts from a clear edge of a raised socket. Retain the five-block focus limit. */
    static Vec3 launch(ServerLevel w,BlockPos at,BlockPos target){
        if(!w.hasChunkAt(target))return null;
        Vec3 center=at.getCenter();
        int x=Integer.compare(target.getX(),at.getX()),z=Integer.compare(target.getZ(),at.getZ());
        var aim=target.getCenter();
        Vec3 top=center.add(0,.56,0);
        for(Vec3 origin:List.of(top,top.add(.505*x,0,0),top.add(0,0,.505*z))){
            if(origin.distanceToSqr(aim)>25 || !w.hasChunkAt(BlockPos.containing(origin)))continue;
            var edge=w.clip(new ClipContext(top,origin,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()));
            if(edge.getType()!=HitResult.Type.MISS)continue;
            var hit=w.clip(new ClipContext(origin,aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()));
            if(hit.getType()==HitResult.Type.MISS || hit.getBlockPos().equals(target))return origin;
        }
        return null;
    }
    /** A crop event can be stale. Missing chunks are unknown, never proof of a new crop. */
    static Stage stage(ServerLevel w,RuneSites.Site plot){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var at=plot.pos().offset(x,0,z);
            if(!w.hasChunkAt(at))return Stage.UNLOADED;
            var state=w.getBlockState(at);
            if(!plot.same(state) || !(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state))
                return Stage.GROWING;
        }
        return Stage.RIPE;
    }
    static Target select(ServerLevel w,RuneEntity source,ServerPlayer owner,BlockPos requested){
        var list=source.sites.of(RuneSites.Type.PLOT);
        int index=RuneAccess.next(list.size(),source.sites.cursor,i->{
            if(source.onRipening() && !source.harvest.eligible(i))return false;
            var bed=list.get(i);
            if(requested!=null && !bed.pos().equals(requested))return false;
            if(launch(w,source.getBlockPos(),bed.pos())==null)return false;
            return RuneAccess.plotReady(bed.id(),(x,z)->{
                var at=bed.pos().offset(x,0,z);
                if(!RuneSites.usable(w,owner,at) || !w.getBlockState(at.above()).isAir())return null;
                var state=w.getBlockState(at);
                if(!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state))return null;
                return RuneSites.key(state);
            });
        });
        if(index<0)return null;
        var site=list.get(index);
        return new Target(site.pos(),launch(w,source.getBlockPos(),site.pos()),index);
    }
}
