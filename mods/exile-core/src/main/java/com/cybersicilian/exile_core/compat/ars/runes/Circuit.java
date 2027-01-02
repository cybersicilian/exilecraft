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
    private static final int PERIOD=240;
    private static final class Budget {int left=96; final Set<UUID> drops=new LinkedHashSet<>();}
    private record Frame(BlockPos caller, long version, Frame parent, int depth,
                         Syllabary desk, int epoch, BlockPos exit, Set<BlockPos> path) {}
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
    private boolean high,clock,enabled=true,stored,sleeping;
    private final Gather gather=new Gather();
    private int count;
    Circuit(RuneEntity node){this.node=node;pos=node.getBlockPos();}
    Mark mark(){return node.parchment.isEmpty()?BLANK:node.parchment.getItem() instanceof
        com.hollingsworth.arsnouveau.common.items.SpellParchment?BOLT:Mark.installed(node.parchment);}
    void reset(){
        checkedAt=Long.MIN_VALUE;gather.clear();version++;queue.clear();waiting=null;count=0;sleeping=clock=stored=high=false;enabled=true;next=0;fade=1;
    }
    void save(CompoundTag t){
        gather.save(t);t.putBoolean("Asleep",sleeping);
        t.putBoolean("Input",high);t.putInt("Count",count);t.putBoolean("Disabled",!enabled);
        t.putBoolean("Stored",stored);t.putBoolean("Timer",clock);t.putLong("Scan",next);
    }
    void load(CompoundTag t){
        reset();gather.load(t);sleeping=t.getBoolean("Asleep");high=t.getBoolean("Input");count=Math.max(0,t.getInt("Count"));enabled=!t.getBoolean("Disabled");
        stored=t.getBoolean("Stored");clock=t.getBoolean("Timer");next=t.getLong("Scan");
    }
    void bind(){checkedAt=Long.MIN_VALUE;high=node.getLevel().hasNeighborSignal(pos);}
    String use(ServerPlayer p,ItemStack stack){
        if(stack.is(Items.COMPASS)){
            node.face=p.getDirection();version++;waiting=null;queue.clear();
            if (mark()==SYLLABLE) node.syncDrawing();
        }
        if(stack.is(Items.CLOCK) && mark()!=RETURN && mark()!=JOIN && mark()!=GATHER && mark()!=FEED){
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
    static boolean memory(Mark mark){return mark==STORE || mark==SWITCH || mark==COUNT;}
    static int ports(Mark mark,Direction d){
        return switch(mark){
            case FORK,BRANCH -> bit(d.getClockWise())|bit(d.getCounterClockWise());
            case CALL -> bit(d)|bit(d.getClockWise());
            case BLANK,RETURN,GATHER -> 0;
            default -> bit(d);
        };
    }
    static int bit(Direction d){return 1<<d.get2DDataValue();}
    private long checkedAt = Long.MIN_VALUE;
    private boolean ready;

    boolean bindingReady(ServerLevel world) {
        if (checkedAt == Long.MIN_VALUE || world.getGameTime() - checkedAt >= 10) {
            var desk = Syllabary.source(world, node);
            ready = desk != null && desk.route(world, true).problem() == null;
            checkedAt = world.getGameTime();
        }
        return ready;
    }

    private boolean validFrames(ServerLevel world, Frame frame) {
        for (Frame f = frame; f != null; f = f.parent) {
            if (f.desk == null) continue;
            var caller = at(world, f.caller);
            if (caller == null || caller.version != f.version || !caller.node.live()
                || f.desk.isRemoved() || !f.desk.running() || f.epoch != f.desk.epoch()
                || Syllabary.source(world, caller.node) != f.desk) return false;
        }
        return true;
    }

    private void invoke(ServerLevel world, Signal signal, long now) {
        var desk = Syllabary.source(world, node);
        if (desk == null) return;
        var route = desk.route(world, true);
        if (route.problem() != null) return;
        int depth = signal.frame == null ? 1 : signal.frame.depth + 1;
        var frame = new Frame(pos, version, signal.frame, depth, desk, desk.epoch(),
            route.exit().getBlockPos(), signal.path);
        var inner = new Signal(signal.run, Set.of(), signal.entity, signal.block, frame);
        route.entry().circuit.add(new Event(now + node.floor().delay(-1), null, inner, 0, false));
        glow(world);
    }

    private void sync(ServerLevel l){
        int links=0,ports=ports(mark(),node.face);
        for(Direction d:Direction.Plane.HORIZONTAL)
            if((ports&bit(d))!=0&&at(l,pos.relative(d))!=null)links|=bit(d);
        if(mark()==READ){
            Direction side=node.face.getCounterClockWise();
            Circuit memory=at(l,pos.relative(side));
            if(memory!=null&&memory(memory.mark()))links|=bit(side);
        }
        var s=node.getBlockState();
        var actual=s.setValue(RuneBlock.MARK,mark().ordinal()).setValue(RuneBlock.LINKS,links);
        if(s!=actual)l.setBlock(pos,actual,Block.UPDATE_CLIENTS);
    }
    private void add(Event e){
        int side=e.from==null?-1:e.from.get2DDataValue();
        // The inlet may have restored power earlier in this tick. Sleeping records the last
        // redstone sample, not the current supply. A paid link can arrive before our own tick.
        if(node.live() && queue.size()<node.floor().queue(side) && e.signal.run.left>0)queue.add(e);
    }
    private void send(ServerLevel l,Direction d,Signal s){
        Circuit other=at(l,pos.relative(d));
        if(other==null || s.path.contains(other.pos))return;
        long due=l.getGameTime()+node.floor().delay(d.get2DDataValue());
        // A direct plot collection is a receipt for the paid crop. Keep the link delay,
        // but never rely on an in-memory signal surviving a save to identify the drops.
        if(mark()==BOLT && node.canSurvey() && other.mark()==GATHER && other.gather.size()==0
                && s.run.left>0 && !s.run.drops.isEmpty() && other.node.live() && other.node.clearSite()){
            s.run.left--;
            other.gather.accept(other.node,s.run.drops,due);
            return;
        }
        other.add(new Event(due,d.getOpposite(),s,0,false));
    }
    boolean closed(ServerLevel level){return RuneGround.closed(node);}
    /** A dedicated Gather follows the demand of its inbound plot banks. A shared input
     * keeps the regular behavior. Pending drop tickets outlive the wake that created them. */
    boolean waitForPlots(ServerLevel world,boolean previouslyPaired){
        if(mark()!=GATHER || gather.size()!=0 || !queue.isEmpty())return false;
        boolean paired=false;
        for(Direction side:Direction.Plane.HORIZONTAL){
            if(!world.hasChunkAt(pos.relative(side))){paired|=previouslyPaired;continue;}
            var incoming=at(world,pos.relative(side));
            if(incoming==null || (ports(incoming.mark(),incoming.node.face)&bit(side.getOpposite()))==0)continue;
            if(!incoming.node.surveyedInput() || incoming.node.harvest.pending())return false;
            paired=true;
        }
        return paired;
    }
    boolean collectionReady(ServerLevel level){
        if(!level.hasChunkAt(pos.relative(node.face)))return false;
        var other=at(level,pos.relative(node.face));
        return other==null || other.mark()!=GATHER || other.node.live() && other.node.clearSite()
                && other.gather.ready(level,other.node);
    }
    void launched(ServerLevel l,Set<UUID> drops){
        var signal=Signal.start().enter(pos);
        signal.run.drops.addAll(drops);
        glow(l);send(l,node.face,signal);
    }
    private Vec3 origin(){return pos.getCenter().add(0,1.25,0);}
    private Signal seek(ServerLevel l,LogicCard card,Signal s){
        if(card.check().ofGround()){
            BlockPos best=null;double distance=Double.MAX_VALUE;
            double reach=node.floor().range(4);
            int radius=(int)Math.ceil(reach);
            for(BlockPos b:BlockPos.betweenClosed(pos.offset(-radius,-1,-radius),pos.offset(radius,2,radius))){
                double ds=b.distSqr(pos);
                if(ds<distance && ds<=reach*reach && l.hasChunkAt(b) && RuneCheck.passes(card,l,b)){
                    best=b.immutable();distance=ds;
                }
            }
            return best==null?null:s.focus(null,best);
        }
        ServerPlayer p=l.getPlayerByUUID(node.owner) instanceof ServerPlayer player?player:null;
        if(p==null)return null;
        Vec3 o=origin();
        double reach=node.floor().range(10);
        return l.getEntitiesOfClass(LivingEntity.class,AABB.ofSize(o,reach*2,reach*2,reach*2),
            e->e.isAlive()&&!e.isSpectator()&&e!=p&&e.distanceToSqr(o)<=reach*reach&&RuneCheck.passes(card,p,e)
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
        node.flash(true);fade=l.getGameTime()+8;
        l.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+1.06,pos.getZ()+.5,2,.14,.03,.14,.008);
    }
    void tick(ServerLevel l,long now){
        if(Math.floorMod(now+pos.asLong(),5)==0)sync(l);
        if(fade!=0 && now>=fade){node.flash(false);fade=0;}
        if(node.owner==null)return;
        boolean feed=mark()==FEED && node.feeder.poll(l,now);
        if(!node.live()){
            // Also discard signals received after a refill if power or support was
            // lost again before our next tick. An old link must never replay on recovery.
            if(!sleeping || !queue.isEmpty() || waiting!=null){
                sleeping=true;
                queue.clear();
                waiting=null;
                version++;
                // Preserve the eight-tick flare of a successful cast that spent the last unit.
                node.setChanged();
            }
            return;
        }
        if(sleeping){
            sleeping=false;
            high=l.hasNeighborSignal(pos);
            if(clock && next<=now)next=now+PERIOD;
            node.setChanged();
        }
        if(mark()==GATHER && gather.due(now) && node.clearSite() && gather.deliver(l,node,now))glow(l);
        if(waiting!=null&&waiting.due+48<now)waiting=null;
        Mark m=mark();
        if(feed)add(new Event(now,null,Signal.start(),0,false));
        if(m!=FEED && m!=BOLT && m!=GATHER && m!=RETURN && m!=JOIN && m!=BLANK){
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
            if(node.live() && e.due==now && e.signal.run.left-->0 && node.clearSite())process(l,e,now);
        }
    }
    private void process(ServerLevel l,Event e,long now){
        Signal s=e.signal;
        Direction d=node.face;
        var card=node.parchment.get(DeckItems.LOGIC.get());
        if(!validFrames(l, s.frame) || s.path.contains(pos)&&!e.returning)return;
        if(!e.returning)s=s.enter(pos);
        Mark m=mark();

        switch(m){
            case BLANK -> {return;}
            case SYLLABLE -> {
                if (!e.returning) {
                    invoke(l, s, now);
                    return;
                }
            }
            case FORK -> {send(l,d.getCounterClockWise(),s);d=d.getClockWise();}
            case JOIN -> {
                if(e.from!=d.getClockWise()&&e.from!=d.getCounterClockWise())return;
                if(waiting==null || waiting.signal.run!=s.run || waiting.from==e.from){
                    waiting=e;return;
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
            case MATCH -> {if(!node.sites.exact(l,node.operator()))return;}
            case FEED -> {if(e.from!=null || !RuneTending.run(l,node))return;}
            case PLACE,NURSERY -> {
                if(!RuneTending.run(l,node))return;
                node.works.worked(l,s.path);
            }
            case SWITCH -> {if(!enabled)return;}
            case STORE -> {stored=l.hasNeighborSignal(pos);node.setChanged();}
            case READ -> {
                Circuit memory=at(l,pos.relative(d.getCounterClockWise()));
                if(memory==null||!memory.node.live()||!(switch(memory.mark()){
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
                    s=new Signal(s.run,s.path,s.entity,s.block,new Frame(pos,version,s.frame,depth,null,0,null,null));
                    d=d.getClockWise();
                }
            }
            case RETURN -> {
                Frame f=s.frame;if(f==null || f.desk!=null)return;
                Circuit caller=at(l,f.caller);
                if(caller==null||caller.mark()!=CALL||caller.version!=f.version)return;
                caller.add(new Event(now+node.floor().delay(-1),null,new Signal(s.run,s.path,s.entity,s.block,f.parent),0,true));
                glow(l);return;
            }
            case BOLT -> {
                if(!node.receive(l,now,s.entity,s.block,s.run.drops))return;
                if(node.works.harvested)node.works.worked(l,s.path);
            }
            case GATHER -> {
                gather.accept(node,s.run.drops,now);
                if(gather.deliver(l,node,now))glow(l);
                return;
            }
            case RELAY -> {}
        }
        if (s.frame != null && pos.equals(s.frame.exit)) {
            Frame f = s.frame;
            Circuit caller = at(l, f.caller);
            if (caller == null || caller.version != f.version) return;
            var output = new Signal(s.run, f.path, s.entity, s.block, f.parent);
            caller.add(new Event(now + node.floor().delay(-1), null, output, 0, true));
            glow(l);
            return;
        }
        glow(l);send(l,d,s);
    }
}
