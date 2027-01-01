package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.crime.*;
import com.cybersicilian.exile.rules.matter.TrialWatch;
import com.cybersicilian.exile.rules.matter.Laboratory.Run;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.workshop.WorkshopTableBlockEntity;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;

/** A field observation spans exactly one exposure. No access to a colleague's notebook,
 * instrument internals, judge, specimen register or inventory. */
final class FieldObservation {
    private record Watch(UUID character,WorkshopTableBlockEntity table,long until,TrialWatch trial) {}
    private static final Map<ServerPlayer,Watch> ready=new WeakHashMap<>();
    private final Set<UUID> agreements;
    private final Map<ServerPlayer,Watch> watching=new HashMap<>();

    private static int say(ServerPlayer p,String msg) { p.sendSystemMessage(Component.literal(msg)); return 0; }
    private static boolean equipped(ServerPlayer p) {
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !p.isCreative() && p.mayBuild()
                && p.getMainHandItem().is(Items.SPYGLASS) && p.getOffhandItem().is(Items.PAPER)
                && p.getOffhandItem().getComponentsPatch().isEmpty();
    }
    private static BlockPos target(ServerPlayer p) {
        return p.pick(12,1,false) instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK?h.getBlockPos():null;
    }
    static int watch(ServerPlayer p) {
        expire(p);
        if (ready.remove(p)!=null) return say(p,"Watch cancelled.");
        var pos=target(p);
        if (!p.server.isPvpAllowed() || !equipped(p) || pos==null || !p.serverLevel().isLoaded(pos)
                || !p.serverLevel().mayInteract(p,pos)
                || !(p.serverLevel().getBlockEntity(pos) instanceof WorkshopTableBlockEntity table)
                || !table.getBlockState().is(com.cybersicilian.exile_core.workshop.Workshops.CHEMISTS_BENCH.get()))
            return say(p,"In a PvP world, aim at an accessible Lab Bench with a spyglass and plain paper in your other hand.");
        ready.put(p,new Watch(Characters.id(p),table,p.server.overworld().getGameTime()+1200,new TrialWatch()));
        say(p,"Watch armed for one minute. Look through the glass for the entire trial. One sheet is spent on the attempt. Witnesses can report theft.");
        return 1;
    }
    static void cancel(ServerPlayer p) { ready.remove(p); }
    static void expire(ServerPlayer p) {
        var w=ready.get(p);
        if (w!=null && (w.until<=p.server.overworld().getGameTime() || !Characters.is(p,w.character)
                || w.table.getLevel()!=p.level() || w.table.isRemoved())) ready.remove(p);
    }
    private static boolean watching(ServerPlayer p,Watch w,ServerPlayer author) {
        return p!=author && p.level()==author.level() && equipped(p) && Characters.is(p,w.character)
                && !author.isCreative() && p.isScoping() && p.server.isPvpAllowed() && p.canHarmPlayer(author)
                && !p.isAlliedTo(author) && !Fellows.sameParty(p,author) && !Fellows.housemate(p,Characters.id(author))
                && w.table.getBlockPos().equals(target(p)) && p.serverLevel().mayInteract(p,w.table.getBlockPos());
    }
    FieldObservation(ServerPlayer author,WorkshopTableBlockEntity table) {
        var book=MaterialArchive.get(author.server).register.agreements;
        long now=author.server.overworld().getGameTime();
        agreements=book==null?Set.of():book.active(Characters.id(author),now);
        for (var spy:List.copyOf(ready.keySet())) {
            var w=ready.get(spy);
            if (w==null || w.table!=table || w.until<=now || !watching(spy,w,author)) continue;
            if (book!=null && book.recipients(Characters.id(author),agreements,now).stream()
                    .anyMatch(m->Characters.is(spy,m.id()))) continue;
            ready.remove(spy);
            watching.put(spy,w);
            observe(author,spy,w,true);
        }
    }
    private static boolean observe(ServerPlayer author,ServerPlayer spy,Watch w,boolean sample) {
        if (!watching(spy,w,author)) return w.trial.observe(false,List.of());
        if (sample) return w.trial.observe(true,ExileServices.sight().witnesses(author.serverLevel(),spy,16).stream()
                .filter(entity->!entity.isSpectator()).map(entity->entity.getUUID()).toList());
        return true;
    }
    void check(ServerPlayer author) {
        boolean sample=author.level().getGameTime()%10==0;
        watching.entrySet().removeIf(e->!observe(author,e.getKey(),e.getValue(),sample));
    }
    void finish(ServerPlayer author,Run run,String report) {
        var archive=MaterialArchive.get(author.server);
        var book=archive.register.agreements;
        if (book!=null) for (var person:book.recipients(Characters.id(author),agreements,author.server.overworld().getGameTime())) {
            archive.receive(person.id(),Characters.name(author)+" · "+report);
            var partner=Characters.awake(author.server,person.id());
            if (partner!=null) say(partner,"New research report from "+Characters.name(author)+" in Diary → History.");
        }
        check(author);
        for (var e:watching.entrySet()) {
            var spy=e.getKey();
            var pos=e.getValue().table.getBlockPos();
            if (!observe(author,spy,e.getValue(),true)) continue;
            var outcome=e.getValue().trial.finish(run);
            if (outcome.isEmpty()) continue;
            spy.getOffhandItem().shrink(1);
            var witnesses=outcome.get().witnesses();
            if (outcome.get().caught()) {
                ExileServices.crimes().report(author.serverLevel(),pos,
                        Crime.of(CrimeKind.THEFT,Characters.id(spy),Characters.id(author),0),witnesses);
                say(spy,"Someone saw you taking notes. The attempt was reported.");
                if (witnesses.contains(author.getUUID())) say(author,Characters.name(spy)+" tried to copy your experiment.");
                continue;
            }
            String clue=outcome.get().notes();
            archive.record(spy,clue);
            say(spy,clue);
        }
        watching.clear();
    }
}
