package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Inspect real trigger blocks. Never generate chunks to answer a survey. */
final class TrapSurvey {
    private TrapSurvey() {}
    private static final Map<ServerPlayer,Map<StructureStart,Integer>> INSIDE=new WeakHashMap<>();

    static boolean trap(BlockState state) {
        return state.is(NicheActs.TRAPS) || state.is(BlockTags.PRESSURE_PLATES)
                || state.is(Blocks.TRIPWIRE) || state.is(Blocks.TRIPWIRE_HOOK)
                || state.is(Blocks.DISPENSER) || state.is(Blocks.TNT) || state.is(Blocks.SCULK_SENSOR)
                || state.is(Blocks.CALIBRATED_SCULK_SENSOR) || state.is(KnackPerks.BINDINGS);
    }

    /** A poke is one short press. The block's own scheduled tick releases or sustains it. */
    static boolean poke(ServerPlayer p, BlockPos at) {
        ServerLevel level=p.serverLevel();
        if (!PerkAction.allowed(p,at) || Locks.keepsOut(level,at,p)) return false;
        var state=level.getBlockState(at);
        if (!trap(state)) return false;
        if (state.getBlock() instanceof BasePressurePlateBlock) {
            if (FieldMarks.markedAt(level,at,"wedge")) return false;
            BlockState on;
            if (state.hasProperty(BlockStateProperties.POWERED))
                on=state.setValue(BlockStateProperties.POWERED,true);
            else if (state.hasProperty(BlockStateProperties.POWER))
                on=state.setValue(BlockStateProperties.POWER,Math.max(1,state.getValue(BlockStateProperties.POWER)));
            else return false;
            if (on==state || !level.setBlockAndUpdate(at,on)) return false;
            level.updateNeighborsAt(at.below(),state.getBlock());
            level.scheduleTick(at,state.getBlock(),20);
        } else if (state.is(Blocks.TRIPWIRE) || state.is(Blocks.TRIPWIRE_HOOK)) {
            if (state.is(Blocks.TRIPWIRE_HOOK)) {
                at=at.relative(state.getValue(TripWireHookBlock.FACING));
                if (!PerkAction.allowed(p,at) || Locks.keepsOut(level,at,p)) return false;
                state=level.getBlockState(at);
            }
            if (!state.is(Blocks.TRIPWIRE) || state.getValue(TripWireBlock.DISARMED)
                    || state.getValue(TripWireBlock.POWERED) || !state.getValue(TripWireBlock.ATTACHED)) return false;
            var pressed=state.setValue(TripWireBlock.POWERED,true);
            if (!level.setBlock(at,pressed,Block.UPDATE_CLIENTS)) return false;
            level.scheduleTick(at,state.getBlock(),10);
            // Notify each connected axis once, including at crossings.
            for (var dir:new Direction[]{Direction.SOUTH,Direction.WEST}) {
                for (int i=1;i<42;i++) {
                    BlockPos end=at.relative(dir,i);
                    if (!level.hasChunkAt(end)) break;
                    var hook=level.getBlockState(end);
                    if (hook.is(Blocks.TRIPWIRE)) continue;
                    if (hook.is(Blocks.TRIPWIRE_HOOK) && hook.getValue(TripWireHookBlock.FACING)==dir.getOpposite())
                        TripWireHookBlock.calculateState(level,end,hook,false,true,i,pressed);
                    break;
                }
            }
        } else if (state.getBlock() instanceof DispenserBlock) {
            level.scheduleTick(at,state.getBlock(),4);
        } else if (state.is(Blocks.TNT)) {
            if (!level.removeBlock(at,false)) return false;
            state.onCaughtFire(level,at,Direction.UP,p);
        } else if (!(state.getBlock() instanceof SculkSensorBlock)) return false;
        level.gameEvent(p,GameEvent.BLOCK_ACTIVATE,at);
        return true;
    }

    static int dust(ServerPlayer p) {
        var level=p.serverLevel();
        var at=p.blockPosition();
        var room=RoomScan.scan(new LoadedBlockGrid(level),new Pos(at.getX(),at.getY(),at.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
        int count=0;
        for (var cell:room.interior()) {
            var pos=new BlockPos(cell.x(),cell.y(),cell.z());
            if (level.hasChunkAt(pos) && trap(level.getBlockState(pos))) {
                Cue.mark(p,pos);
                count++;
            }
        }
        return count;
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount%10!=2 || p.isSpectator() || !p.isAlive()) return;
        if (ExileSkills.has(p,OddJobsWaveTenPerks.STEPPING_STONES) && NicheActs.real(p)) floor(p);
        if (ExileSkills.has(p,OddJobsWaveTenPerks.DUNGEON_SENSE) && NicheActs.real(p)) enter(p);
        else INSIDE.remove(p);
    }

    private static void floor(ServerPlayer p) {
        var level=p.serverLevel();
        var center=p.blockPosition();
        boolean dangerous=false;
        for (var at:BlockPos.betweenClosed(center.offset(-4,-1,-4),center.offset(4,1,4))) {
            if (level.hasChunkAt(at) && trap(level.getBlockState(at))) {
                dangerous=true;
                break;
            }
        }
        if (!dangerous) return;
        boolean marked=false;
        for (var at:BlockPos.betweenClosed(center.offset(-3,0,-3),center.offset(3,0,3))) {
            if (!level.hasChunkAt(at) || !safe(level,at)) continue;
            marked=true;
            level.sendParticles(p,ParticleTypes.HAPPY_VILLAGER,false,at.getX()+.5,at.getY()+.08,at.getZ()+.5,1,0,0,0,0);
        }
        if (marked && !p.getPersistentData().getBoolean("exile_saw_safe_step")) {
            ExileXp.awardFirst(p,Skill.named("trapfinding"),4.0,"stepping_stones");
            p.getPersistentData().putBoolean("exile_saw_safe_step",true);
        }
    }

    static boolean safe(ServerLevel level,BlockPos at) {
        var base=level.getBlockState(at.below());
        return base.isFaceSturdy(level,at.below(),Direction.UP) && !trap(base) && !base.is(Blocks.MAGMA_BLOCK)
                && !base.is(BlockTags.CAMPFIRES) && !base.is(Blocks.POINTED_DRIPSTONE)
                && level.isEmptyBlock(at) && level.isEmptyBlock(at.above());
    }

    private static void enter(ServerPlayer p) {
        var level=p.serverLevel();
        var pos=p.blockPosition();
        var current=new java.util.HashMap<StructureStart,Integer>();
        var previous=INSIDE.getOrDefault(p,Map.of());
        for (var entry:level.structureManager().getAllStructuresAt(pos).entrySet()) {
            for (long ref:entry.getValue()) {
                var chunk=level.getChunkSource().getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
                if (chunk==null) continue;
                var start=chunk.getStartForStructure(entry.getKey());
                if (start==null || !start.isValid() || !start.getBoundingBox().isInside(pos)) continue;
                Integer missing=previous.get(start);
                if (missing==null || missing>0 && p.tickCount%40==2 && missing!=unloaded(level,start))
                    missing=count(p,start);
                current.put(start,missing);
            }
        }
        if (current.isEmpty()) INSIDE.remove(p);
        else INSIDE.put(p,current);
    }

    private static int unloaded(ServerLevel level, StructureStart start) {
        var box=start.getBoundingBox();
        int n=0;
        for (int x=box.minX()>>4;x<=box.maxX()>>4;x++)
            for (int z=box.minZ()>>4;z<=box.maxZ()>>4;z++)
                if (level.getChunkSource().getChunkNow(x,z)==null) n++;
        return n;
    }

    private static int count(ServerPlayer p, StructureStart start) {
        var level=p.serverLevel();
        var bounds=start.getBoundingBox();
        var found=new HashSet<BlockPos>();
        int missing=0;
        for (int x=bounds.minX()>>4;x<=bounds.maxX()>>4;x++) {
            for (int z=bounds.minZ()>>4;z<=bounds.maxZ()>>4;z++) {
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if (chunk==null) {
                    missing++;
                    continue;
                }
                chunk.findBlocks(TrapSurvey::trap,(q,state) -> {
                    if (!bounds.isInside(q)) return;
                    for (var piece:start.getPieces()) if (piece.getBoundingBox().isInside(q)) {
                        found.add(q.immutable());
                        break;
                    }
                });
            }
        }
        if (!found.isEmpty()) ExileXp.awardFirst(p,Skill.named("trapfinding"),6.0,"dungeon_sense");
        p.displayClientMessage(Component.literal((missing==0 ? "Trap blocks · " : "Trap blocks in loaded rooms · ")+found.size()),true);
        return missing;
    }
}
