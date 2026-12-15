package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile.rules.crime.BountyRules;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidLeader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Wanted posters pay (#1501; Ian, 2026-12-14: "build a wanted-poster board on the reeve's board, paid from the town
 * treasury"). The poster is the board's clear-the-lair card ({@link LairAsks}): a raid leader who got away from a town
 * with a reeve. This is its coin and what Bounty Hunting hangs on it:
 * <ul>
 *   <li><b>The bounty</b> ({@link BountyRules#posted}): more for each time the leader got away, shown on the card.
 *       When the leader dies the town pays whoever ended it out of its treasury, shared equally with their party
 *       near; each hunter's share is raised by their {@code bounty_coin} bonus. A poor town pays what it has.</li>
 *   <li><b>Wanted</b> (20): a hunter who took the poster and comes within {@link BountyRules#WANTED_REACH} blocks of
 *       its leader has the leader itself on the compass bar, not only the camp.</li>
 *   <li><b>Retainer</b> (the Manhunter perk): a town one of whose posters the hunter cleared pays them a week's
 *       retainer from its treasury every {@link BountyRules#RETAINER_DAYS} days, while none of its leaders is at
 *       large and they are in the world to be paid.</li>
 * </ul>
 * Bring Them In (a bound foe walked to the guardhouse for double) and Most Wanted are not built.
 */
public final class Posters implements TownEvents.Listener {
    public static final Posters INSTANCE = new Posters();
    static final String SKILL = "bounty_hunting", BOUNTY_COIN = "bounty_hunting.bounty_coin",
            RETAINER = "bounty_hunting.retainer";
    private static final int WANTED_TICKS = 40;
    /** How long the leader's place stays on a taker's compass bar after each look: a little over one look's wait. */
    private static final long WANTED_LEAD_TICKS = 60;

    private Posters() {}

    /** What the board offers for {@code l} while its poster stands. */
    static long offered(RaidLeader l) {
        return BountyRules.posted(l.raidsLed);
    }

    /** " Bounty: 1 topaz 50 garnets", for the poster's card. */
    static Component line(RaidLeader l) {
        return Component.translatable("exile_legends.lair.bounty", Coins.format(offered(l)));
    }

    static String key(UUID town, UUID who) {
        return town + "/" + who;
    }

    /**
     * The poster on {@code l} is cleared by {@code by} (the killer and their party near): each is paid their share from
     * {@code town}'s treasury and counted as having cleared one of its posters. Returns what each was paid, by player.
     */
    static Map<UUID, Long> pay(MinecraftServer server, SettlementData.Town town, RaidLeader l, List<ServerPlayer> by) {
        Map<UUID, Long> out = new HashMap<>();
        if (by.isEmpty()) return out;
        Settlement s = town.settlement;
        ReeveData data = ReeveData.get(server);
        long share = BountyRules.share(offered(l), by.size()), day = Towns.day(server);
        for (ServerPlayer p : by) {
            long paid = BountyRules.pays(share, ExileSkills.bonus(p, BOUNTY_COIN), s.market.treasury());
            if (paid > 0) {
                s.market.addTreasury(-paid);
                Purse.add(p, paid);
            }
            out.put(p.getUUID(), paid);
            String key = key(s.id, Characters.id(p));
            data.postersCleared.merge(key, 1, Integer::sum);
            data.retainerPaid.put(key, day);   // the first retainer comes a week after the poster
        }
        data.setDirty();
        SettlementData.get(server).setDirty();
        return out;
    }

    /** "Bounty paid: 1 topaz 50 garnets for Grask, from the treasury of Hollowmere." */
    static Component paid(long copper, RaidLeader l, Settlement s) {
        return Component.translatable("exile_legends.lair.paid", Coins.format(copper), l.name, s.name);
    }

    /** The town's day: every hunter in the world whose retainer here is due is paid it. */
    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Towns.server().ifPresent(server -> retain(server, s, Towns.day(server)));
    }

    /** Pays the retainers due from {@code s} on {@code day}; returns the copper paid in all. */
    static long retain(MinecraftServer server, Settlement s, long day) {
        ReeveData data = ReeveData.get(server);
        if (data.postersCleared.isEmpty() || !ReeveRules.hasReeve(s)) return 0;
        boolean atLarge = !LairAsks.open(server, s).isEmpty();
        long total = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            String key = key(s.id, Characters.id(p));
            if (!BountyRules.retainerDue(ExileSkills.has(p, RETAINER), data.postersCleared.getOrDefault(key, 0), atLarge,
                    data.retainerPaid.getOrDefault(key, day), day)) continue;
            long paid = BountyRules.retainer(s.market.treasury());
            if (paid <= 0) continue;   // an empty treasury owes it still: paid the first day it can
            s.market.addTreasury(-paid);
            Purse.add(p, paid);
            data.retainerPaid.put(key, day);
            total += paid;
            Cue.read(p, List.of(Component.translatable("exile_legends.retainer.paid", Coins.format(paid), s.name)));
        }
        if (total > 0) {
            data.setDirty();
            SettlementData.get(server).setDirty();
        }
        return total;
    }

    /** Wanted: every two seconds, each taken poster's leader near its taker is put on their compass bar. */
    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % WANTED_TICKS != 0) return;
        ReeveData data = ReeveData.get(server);
        if (data.lairTakers.isEmpty()) return;
        RaidData raids = RaidData.get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer) continue;
            int level = CrimeActs.level(p, SKILL);
            if (level < BountyRules.WANTED) continue;
            UUID me = Characters.id(p);
            for (RaidLeader l : raids.leaders.values()) {
                if (!LairAsks.stands(l)) continue;
                boolean took = data.lairTakers.getOrDefault(LairAsks.id(l), Set.of()).contains(me);
                Optional<Entity> body = Optional.ofNullable(raids.leaderEntities.get(l.id)).map(id -> p.serverLevel().getEntity(id));
                if (body.isPresent() && body.get().isAlive()
                        && BountyRules.shown(level, took, Math.sqrt(body.get().distanceToSqr(p)))) {
                    NavigationPerks.lead(p, body.get().blockPosition(), WANTED_LEAD_TICKS);
                }
            }
        }
    }
}
