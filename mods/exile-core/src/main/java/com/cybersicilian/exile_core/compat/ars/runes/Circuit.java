package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile_core.spellcraft.deck.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Block;

import static com.cybersicilian.exile_core.compat.ars.runes.Mark.*;

/** Bounded server-thread signal frame. No chunk tickets or saved continuations. */
final class Circuit {
    private final RuneEntity node;
    private final BlockPos pos;
    private static final int STEP=8, PERIOD=240;
    private static final class Budget {int left=96; final Set<UUID> drops=new LinkedHashSet<>();}
    private record Frame(BlockPos caller,long version,Frame parent,int depth){}
    private record Signal(Budget run,Set<BlockPos> path,UUID entity,BlockPos block,Frame frame) {
        static Signal start(){return new Signal(new Budget(),Set.of(),null,null,null);}
        Signal focus(UUID e,BlockPos b){return new Signal(run,path,e,b,frame);}
        Signal enter(BlockPos at){
            var seen=new HashSet<>(path);
            seen.add(at);
            return new Signal(run,Set.copyOf(seen),entity,block,frame);
        }
    }
    private record Event(long due,Direction from,Signal signal,int remaining,boolean returning){}
    private final List<Event> queue=new ArrayList<>();
    private Event waiting;
    private long version,fade,next;
    private boolean high,clock,enabled=true,stored;
    private final Gather gather=new Gather();
    private int count;
    Circuit(RuneEntity node){this.node=node;pos=node.getBlockPos();}
    Mark mark(){return node.parchment.isEmpty()?BLANK:node.parchment.getItem() instanceof
        com.hollingsworth.arsnouveau.common.items.SpellParchment?BOLT:Mark.installed(node.parchment);}
    void reset(){
        gather.clear();version++;queue.clear();waiting=null;count=0;clock=stored=high=false;enabled=true;next=0;fade=1;
    }
    void save(CompoundTag t){
        gather.save(t);
        t.putBoolean("Input",high);t.putInt("Count",count);t.putBoolean("Disabled",!enabled);
        t.putBoolean("Stored",stored);t.putBoolean("Timer",clock);t.putLong("Scan",next);
    }
    void load(CompoundTag t){
        reset();gather.load(t);high=t.getBoolean("Input");count=Math.max(0,t.getInt("Count"));enabled=!t.getBoolean("Disabled");
        stored=t.getBoolean("Stored");clock=t.getBoolean("Timer");next=t.getLong("Scan");
    }
    void bind(){high=node.getLevel().hasNeighborSignal(pos);}
    String use(ServerPlayer p,ItemStack stack){
        if(stack.is(Items.COMPASS)){
            node.face=p.getDirection();version++;waiting=null;queue.clear();
        }
        if(stack.is(Items.CLOCK) && mark()!=RETURN && mark()!=JOIN && mark()!=GATHER){
            clock=!clock;next=p.serverLevel().getGameTime()+PERIOD;
        }
        if(stack.is(Items.REDSTONE_TORCH)){
            if(mark()==SWITCH)enabled=!enabled;
            if(mark()==COUNT)count=0;
        }
        node.setChanged();
        return summary();
    }
    String summary(){
        var card=node.parchment.get(DeckItems.LOGIC.get());
        if(mark()==GATHER)return "Gather · "+node.face+" · "+gather.size()+" pending";
        return mark()+" · "+node.face+(card==null?"":" · "+card.check()+(card.inverted()?" inverted":"")+" ×"+card.count())
            +(clock?" · 12 s":"")+(mark()==COUNT?" · "+count:mark()==SWITCH?" · "+enabled:mark()==STORE?" · "+stored:"");
    }
    private Circuit at(ServerLevel l,BlockPos b){
        if(!l.hasChunkAt(b)||!(l.getBlockEntity(b) instanceof RuneEntity other)
            ||node.owner==null||!node.owner.equals(other.owner)||other.parchment.isEmpty())return null;
        return other.circuit;
    }
    private int ports(){
        Direction d=node.face;
        return switch(mark()){
            case FORK,BRANCH -> bit(d.getClockWise())|bit(d.getCounterClockWise());
            case CALL -> bit(d)|bit(d.getClockWise());
            case BLANK,RETURN,GATHER -> 0;
            default -> bit(d);
        };
    }
    static int bit(Direction d){return 1<<d.get2DDataValue();}
    private void sync(ServerLevel l){
        int links=0,ports=ports();
        for(Direction d:Direction.Plane.HORIZONTAL)
            if((ports&bit(d))!=0&&at(l,pos.relative(d))!=null)links|=bit(d);
        if(mark()==READ){
            Direction side=node.face.getCounterClockWise();
            Circuit memory=at(l,pos.relative(side));
            if(memory!=null&&memory.mark()==STORE)links|=bit(side);
        }
        var s=node.getBlockState();
        var actual=s.setValue(RuneBlock.MARK,mark().ordinal()).setValue(RuneBlock.LINKS,links);
        if(s!=actual)l.setBlock(pos,actual,Block.UPDATE_CLIENTS);
    }
    private void add(Event e){
        if(queue.size()<8 && e.signal.run.left>0)queue.add(e);
    }
    private void send(ServerLevel l,Direction d,Signal s){
        Circuit other=at(l,pos.relative(d));
        if(other!=null&&!s.path.contains(other.pos))
            other.add(new Event(l.getGameTime()+STEP,d.getOpposite(),s,0,false));
    }
    void launched(ServerLevel l){send(l,node.face,Signal.start().enter(pos));}
    private Vec3 origin(){return pos.getCenter().add(0,1.25,0);}
    private Signal seek(ServerLevel l,LogicCard card,Signal s){
        if(card.check().ofGround()){
            BlockPos best=null;double distance=Double.MAX_VALUE;
            for(BlockPos b:BlockPos.betweenClosed(pos.offset(-4,-1,-4),pos.offset(4,2,4))){
                double ds=b.distSqr(pos);
                if(ds<distance && ds<=16 && l.hasChunkAt(b) && RuneCheck.passes(card,l,b)){
                    best=b.immutable();distance=ds;
                }
            }
            return best==null?null:s.focus(null,best);
        }
        ServerPlayer p=l.getPlayerByUUID(node.owner) instanceof ServerPlayer player?player:null;
        if(p==null)return null;
        Vec3 o=origin();
        return l.getEntitiesOfClass(LivingEntity.class,AABB.ofSize(o,20,20,20),
            e->e.isAlive()&&!e.isSpectator()&&e!=p&&e.distanceToSqr(o)<=100&&RuneCheck.passes(card,p,e)
            &&node.clear(l,o,e.getEyePosition())).stream()
            .min(Comparator.<LivingEntity>comparingDouble(e->e.distanceToSqr(o)).thenComparing(e->e.getUUID()))
            .map(e->s.focus(e.getUUID(),null)).orElse(null);
    }
    private boolean passes(ServerLevel l,LogicCard c,Signal s){
        if(c.check().ofGround()){
            BlockPos b=s.block==null?pos.relative(node.face):s.block;
            return l.hasChunkAt(b)&&RuneCheck.passes(c,l,b);
        }
        return s.entity!=null && l.getEntity(s.entity) instanceof LivingEntity e && e.isAlive()
            && l.getPlayerByUUID(node.owner) instanceof ServerPlayer p && RuneCheck.passes(c,p,e);
    }
    private void glow(ServerLevel l){
        node.flash(true);fade=l.getGameTime()+14;
        l.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+1.06,pos.getZ()+.5,4,.11,.03,.11,.008);
    }
    void tick(ServerLevel l,long now){
        if(Math.floorMod(now+pos.asLong(),5)==0)sync(l);
        if(fade!=0 && now>=fade){node.flash(false);fade=0;}
        if(node.owner==null)return;
        if(gather.size()>0 && now%20==0 && gather.deliver(l,node,now))glow(l);
        if(waiting!=null&&waiting.due+48<now)waiting=null;
        Mark m=mark();
        if(m!=BOLT && m!=GATHER && m!=RETURN && m!=JOIN && m!=BLANK){
            boolean on=l.hasNeighborSignal(pos);
            boolean timer=clock&&now>=next;
            if(timer){next=now+PERIOD;node.setChanged();}
            if(timer || (on&&!high))add(new Event(now,null,Signal.start(),0,false));
            if(on!=high){high=on;node.setChanged();}
        }
        for(int i=0;i<queue.size();){
            Event e=queue.get(i);
            if(e.due>now){i++;continue;}
            queue.remove(i);
            if(e.due==now&&e.signal.run.left-->0)process(l,e,now);
        }
    }
    private void process(ServerLevel l,Event e,long now){
        Signal s=e.signal;
        Direction d=node.face;
        var card=node.parchment.get(DeckItems.LOGIC.get());
        if(s.path.contains(pos)&&!e.returning)return;
        if(!e.returning)s=s.enter(pos);
        Mark m=mark();

        switch(m){
            case BLANK -> {return;}
            case FORK -> {send(l,d.getCounterClockWise(),s);d=d.getClockWise();}
            case JOIN -> {
                if(e.from!=d.getClockWise()&&e.from!=d.getCounterClockWise())return;
                if(waiting==null || waiting.signal.run!=s.run || waiting.from==e.from){
                    waiting=e;glow(l);return;
                }
                Signal a=waiting.signal;waiting=null;
                if(a.frame!=s.frame)return;
                var path=new HashSet<>(a.path);path.addAll(s.path);
                s=new Signal(s.run,Set.copyOf(path),s.entity!=null?s.entity:a.entity,s.block!=null?s.block:a.block,s.frame);
            }
            case BRANCH -> d=passes(l,card,s)?d.getClockWise():d.getCounterClockWise();
            case SEEK -> {s=seek(l,card,s);if(s==null)return;}
            case REPEAT -> {
                if(!passes(l,card,s))return;
                int n=e.remaining==0?card.count():e.remaining;
                if(n>1)add(new Event(now+76,e.from,e.signal,n-1,false));
            }
            case COUNT -> {if(count<Integer.MAX_VALUE)count++;node.setChanged();}
            case SWITCH -> {if(!enabled)return;}
            case STORE -> {stored=l.hasNeighborSignal(pos);node.setChanged();}
            case READ -> {
                Circuit memory=at(l,pos.relative(d.getCounterClockWise()));
                if(memory==null||!(switch(memory.mark()){
                    case STORE -> memory.stored;
                    case SWITCH -> memory.enabled;
                    case COUNT -> memory.count>0;
                    default -> false;
                }))return;
            }
            case CALL -> {
                if(!e.returning){
                    int depth=s.frame==null?1:s.frame.depth+1;
                    if(depth>4)return;
                    s=new Signal(s.run,s.path,s.entity,s.block,new Frame(pos,version,s.frame,depth));
                    d=d.getClockWise();
                }
            }
            case RETURN -> {
                Frame f=s.frame;if(f==null)return;
                Circuit caller=at(l,f.caller);
                if(caller==null||caller.mark()!=CALL||caller.version!=f.version)return;
                caller.add(new Event(now+STEP,null,new Signal(s.run,s.path,s.entity,s.block,f.parent),0,true));
                glow(l);return;
            }
            case BOLT -> {if(!Gather.cast(l,node,now,s.entity,s.block,s.run.drops))return;}
            case GATHER -> {
                gather.accept(node,s.run.drops,now);
                if(gather.deliver(l,node,now))glow(l);
                return;
            }
            case RELAY -> {}
        }
        glow(l);send(l,d,s);
    }
}
