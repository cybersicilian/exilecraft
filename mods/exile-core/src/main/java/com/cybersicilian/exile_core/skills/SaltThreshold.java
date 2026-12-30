package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.storage.Carried;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Stop a crossing of the marked doorway itself, including a sprint between two server samples. */
final class SaltThreshold {
    private SaltThreshold() {}
    private record Step(ResourceKey<Level> world, Vec3 point) {}
    private static final Map<ServerPlayer,Step> previous = new WeakHashMap<>();

    static void init() {
        ServerPerkTicks.add(e -> walk((ServerPlayer)e.getEntity()));
    }

    static boolean door(BlockState s) {
        return s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock;
    }

    private static BlockPos base(BlockPos pos,BlockState state) {
        return state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER
                ? pos.below() : pos;
    }

    private static BlockPos stored(PerkAction c) {
        var low=base(c.b,c.s);
        return c.s.getBlock() instanceof DoorBlock && FieldMarks.markedAt(c.l,low.above(),"salt") ? low.above() : low;
    }

    static boolean own(PerkAction c) {
        var mark=FieldMarks.get(c.l).sites.get(stored(c).asLong());
        return mark!=null && "salt".equals(mark.getString("kind")) && mark.hasUUID("owner")
                && Characters.is(c.p,mark.getUUID("owner"));
    }

    static boolean use(PerkAction c) {
        var at=stored(c);
        if (!c.h.isEmpty()) return !FieldMarks.markedAt(c.l,at,"salt") && FieldMarks.place(c,"salt",1,24000);
        if (!own(c)) return false;
        var data=FieldMarks.get(c.l);
        data.sites.remove(at.asLong());
        data.setDirty();
        Cue.done(c.l,at);
        return true;
    }

    static void show(ServerLevel l,BlockPos at,BlockState state) {
        if (!door(state) || !l.hasNearbyAlivePlayer(at.getX()+.5,at.getY(),at.getZ()+.5,12)) return;
        var low=base(at,state);
        boolean x=state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()==Direction.Axis.X;
        l.sendParticles(ParticleTypes.END_ROD,low.getX()+.5,low.getY()+.08,low.getZ()+.5,3,x?.02:.26,.01,x?.26:.02,0);
    }

    static boolean crosses(Vec3 from,Vec3 to,BlockPos low,boolean x) {
        double a=(x?from.x:from.z)-(x?low.getX():low.getZ())-.5;
        double b=(x?to.x:to.z)-(x?low.getX():low.getZ())-.5;
        if (a==0 || a==b || a*b>0) return false;
        var hit=from.lerp(to,a/(a-b));
        double across=(x?hit.z:hit.x)-(x?low.getZ():low.getX());
        return across>=0 && across<1 && hit.y>=low.getY()-.25 && hit.y<low.getY()+2;
    }

    private static void walk(ServerPlayer p) {
        var l=p.serverLevel();
        var to=p.position();
        var last=previous.put(p,new Step(l.dimension(),to));
        if (last==null || last.world()!=l.dimension() || !p.isAlive() || p.isSpectator()) return;
        var from=last.point();
        if (from.x==to.x && from.z==to.z || from.distanceToSqr(to)>64) return;
        var data=FieldMarks.get(l);
        if (data.sites.isEmpty()) return;
        var first=BlockPos.containing(from);
        var end=BlockPos.containing(to);
        for (var pos:BlockPos.betweenClosed(Math.min(first.getX(),end.getX()), Math.min(first.getY(),end.getY())-2,
                Math.min(first.getZ(),end.getZ()), Math.max(first.getX(),end.getX()), Math.max(first.getY(),end.getY())+2,
                Math.max(first.getZ(),end.getZ()))) {
            var mark=data.sites.get(pos.asLong());
            if (mark==null || !"salt".equals(mark.getString("kind")) || l.getGameTime()>=mark.getLong("end")
                    || !l.hasChunkAt(pos)) continue;
            var state=l.getBlockState(pos);
            if (!door(state) || !PerkAction.name(state).equals(mark.getString("block"))) continue;
            boolean x=state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()==Direction.Axis.X;
            if (!crosses(from,to,base(pos,state),x)) continue;
            if (!CurseSight.cursed(p.containerMenu.getCarried()) && Carried.pack(p).stream().noneMatch(CurseSight::cursed)) return;
            if (!l.noCollision(p,p.getBoundingBox().move(from.subtract(to)))) return;
            if (p.isPassenger()) p.stopRiding();
            p.connection.teleport(from.x,from.y,from.z,p.getYRot(),p.getXRot());
            p.setDeltaMovement(0,p.getDeltaMovement().y,0);
            previous.put(p,last);
            Cue.mark(p,pos.immutable());
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Salt line · Leave cursed gear behind"),true);
            return;
        }
    }
}
