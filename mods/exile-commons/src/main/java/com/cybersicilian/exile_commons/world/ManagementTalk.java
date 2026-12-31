package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Workforce;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.TalkOffers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** A speech to the workers within earshot, or a reference from your employee for a day's work away from home. */
public final class ManagementTalk {
    private static final String PEP_RALLY = "middle_management.pep_rally";
    private static final String TAKEOVER = "middle_management.hostile_takeover";
    private static final String LAST = "exile_worker_rally_day";
    private static final String KEY = "exile_commons.management.";
    private static final TalkOffers<Long> RALLIES = new TalkOffers<>("rally", 600);
    private static final TalkOffers<Quote> QUOTES = new TalkOffers<>("recruit", 600);
    private record Quote(UUID home, UUID away, UUID hand, long price) {}

    private ManagementTalk() {}

    static boolean handles(String id) { return RALLIES.handles(id) || QUOTES.handles(id); }

    static void options(ServerPlayer player, TownspersonEntity speaker, List<Talk.Option> out) {
        boolean pep = ExileSkills.has(player, PEP_RALLY);
        boolean hire = ExileSkills.has(player, TAKEOVER);
        if ((!pep && !hire) || !player.isAlive() || player.isSpectator()) return;
        var level = player.serverLevel();
        var desk = TownTopics.speaker(level, speaker).orElse(null);
        if (desk == null || !worker(speaker, desk)) return;
        if (pep && rally(player, false) > 0) {
            out.add(RALLIES.issue(player, speaker, Payroll.today(level), Component.translatable(KEY + "speech"), List.of()));
        }
        if (!hire || !officer(player, speaker, desk)) return;
        // Look up existing bodies by id. Never load a remote chunk or discover a person the player hasn't met.
        int count = 0;
        for (var town : SettlementData.get(player.getServer()).towns()) {
            if (!outside(player, desk, town)) continue;
            for (var person : town.settlement.people) {
                var quote = quote(player, desk, town, person);
                if (quote == null) continue;
                var hand = level.getEntity(quote.hand);
                var label = Component.translatable(KEY + "hire", hand.getDisplayName(), town.settlement.name,
                        Purse.format(quote.price));
                out.add(QUOTES.issue(player, speaker, quote, label, List.of()));
                if (++count == 3) return;
            }
        }
    }

    private static boolean worker(TownspersonEntity body, TownTopics.Speaker who) {
        var person = who.person();
        return body.isAlive() && !body.isSleeping() && !body.isMigrating() && !body.isBound()
                && !body.isBaby() && !person.isChild(who.town().settlement.day)
                && (person.employed() || person.profession != null || person.isSpecialist()
                || HiredHands.serving(body.getServer(), person.id));
    }

    public static boolean encourage(ServerPlayer player,TownspersonEntity body,boolean apply) {
        if (player.level()!=body.level() || body.getTarget()!=null) return false;
        var who=TownTopics.speaker(player.serverLevel(),body).orElse(null);
        if (who==null || !worker(body,who)) return false;
        if (apply) {
            var needs=who.person().needs;
            needs.work=Math.min(100,needs.work+10);
            SettlementData.get(player.getServer()).setDirty();
        }
        return true;
    }

    static int rally(ServerPlayer player, boolean apply) {
        var level = player.serverLevel();
        long day = Payroll.today(level);
        int heard = 0;
        for (var body : level.getEntitiesOfClass(TownspersonEntity.class, player.getBoundingBox().inflate(16))) {
            if (player.distanceToSqr(body) > 256 || !player.hasLineOfSight(body)) continue;
            var who = TownTopics.speaker(level, body).orElse(null);
            var mark = body.getPersistentData();
            if (who == null || !worker(body, who)
                    || !WorkerMood.rally(who.person().needs, day, mark.contains(LAST) ? mark.getLong(LAST) : Long.MIN_VALUE, apply))
                continue;
            if (!apply) return 1;
            mark.putLong(LAST, day);
            body.getLookControl().setLookAt(player);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, body.getX(), body.getEyeY() + .3, body.getZ(), 3, .2, .1, .2, 0);
            heard++;
        }
        if (heard > 0) {
            SettlementData.get(player.getServer()).setDirty();
            Cue.done(level, player.blockPosition());
            ExileXp.awardFirst(player, Skill.named("middle_management"), 4, "pep_rally:" + day);
        }
        return heard;
    }

    private static boolean officer(ServerPlayer player, TownspersonEntity body, TownTopics.Speaker who) {
        var level = player.serverLevel();
        var job = who.person().employment;
        return job != null && job.employer.equals(Characters.id(player)) && who.town().member(player)
                && CountingHouse.local()
                && job.dimension.equals(level.dimension().location().toString())
                && SettlementData.get(player.getServer()).townAt(level, body.blockPosition()).orElse(null) == who.town();
    }

    private static boolean outside(ServerPlayer p, TownTopics.Speaker desk, SettlementData.Town town) {
        return town != desk.town() && !town.member(p) && town.dimension.equals(p.level().dimension().location().toString());
    }

    /** Recheck on acceptance. The home town may have assigned or paid the worker since we asked. */
    static boolean free(Settlement town, Townsperson person, long day) {
        return person.profession != null && !Workforce.committed(town, person)
                && Workforce.held(town, person).isEmpty() && !town.workedToday(person.id)
                && person.stationPaidThrough < day && TownWants.wage(town, person) == 0;
    }

    private static Quote quote(ServerPlayer p, TownTopics.Speaker desk, SettlementData.Town town, Townsperson person) {
        var level = p.serverLevel();
        if (!person.relationships.containsKey(Characters.id(p))
                || Purse.free(p) || !free(town.settlement, person, Payroll.today(level))
                || town.finance.paidShift(person.id, p.getServer().overworld().getDayTime() / 24000L)
                || !(level.getEntity(person.id) instanceof TownspersonEntity hand)
                || !worker(hand, new TownTopics.Speaker(town, person)) || hand.isGuard() || hand.occupied()
                || !hand.isAlive() || hand.isNoAi() || hand.getTarget() != null || hand.isPassenger() || hand.isVehicle()
                || hand.busyMoving() || hand.refusesTalk(level, p) || Payroll.contract(level, hand).isPresent()
                || hand.talkTown(level).orElse(null) != town || TownTopics.held(p, hand).isPresent()) return null;
        var terms = Payroll.dayWage(p, hand).orElse(null);
        if (terms == null || terms.guard() || terms.wage() <= 0 || terms.playerPays() != terms.wage()
                || person.purse > Long.MAX_VALUE - terms.wage()) return null;
        return new Quote(desk.town().settlement.id, town.settlement.id, person.id, terms.wage());
    }

    static Component answer(ServerPlayer p, TownspersonEntity speaker, String id) {
        var stale = Component.translatable(KEY + "expired");
        var level = p.serverLevel();
        var desk = TownTopics.speaker(level, speaker).orElse(null);
        if (desk == null || !worker(speaker, desk)) return stale;
        if (RALLIES.handles(id)) {
            if (!ExileSkills.has(p, PEP_RALLY)
                    || RALLIES.take(p, speaker, id).filter(day -> day == Payroll.today(level)).isEmpty()) return stale;
            int rallied = rally(p, true);
            return rallied == 0 ? stale : Component.translatable(KEY + "heard", rallied);
        }
        var q = QUOTES.take(p, speaker, id).orElse(null);
        if (q == null || !ExileSkills.has(p, TAKEOVER) || !officer(p, speaker, desk)) return stale;
        var away = SettlementData.get(p.getServer()).town(q.away).orElse(null);
        if (away == null || !outside(p, desk, away)) return stale;
        var person = away.settlement.person(q.hand).orElse(null);
        if (person == null || !q.equals(quote(p, desk, away, person))
                || !(level.getEntity(q.hand) instanceof TownspersonEntity hand)) return stale;
        // A paid day away, never a change of citizenship, raid, extension or transfer of someone else's contract.
        var refusal = Payroll.hireForDay(p, hand);
        if (refusal.isPresent()) return Component.translatable("exile_commons.hire." + refusal.get());
        ExileXp.awardFirst(p, Skill.named("middle_management"), 7, "hostile_takeover");
        return Component.translatable(KEY + "agreed", hand.getDisplayName(), away.settlement.name);
    }
}
