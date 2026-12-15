package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile.rules.crime.TaxRules;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile.rules.realm.trade.TradeLaw;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_legends.factions.CoreFactionHooks;
import com.cybersicilian.exile_legends.realm.RealmBorders;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Carrying taxable cargo into a land off its roads, round its toll posts (#1501, docs/progression/skills-niche-6.md
 * § Tax Evasion: "checked once, as you cross its bounds off a toll link with cargo"). {@link TollDodge} judges a
 * crossing near a post; this judges the rest. Every {@link #EVERY} ticks each player's land is looked up once. A
 * player found on a new land has crossed a border: the crossing waits {@link TaxRules#WAIT_TICKS} for a post to judge
 * it ({@link #cleared}: a toll paid, a pass shown, a dodge at the post), and if none did and the law between the two
 * lands tolls or shuts the way, it is a dodge of the toll the cargo owed: Tax Evasion's XP, and fraud against the
 * entered land's town when one of its people sees, as at a post.
 *
 * <p>Cost: one land lookup a player every five seconds; nothing a tick. Not saved: a restart forgets where everyone
 * stood, and the first look after it only notes the land.
 */
final class BorderDodge {
    static final int EVERY = 100;
    private static final Map<UUID, Integer> LAND = new HashMap<>();
    private static final Map<UUID, Long> CLEARED = new HashMap<>();
    private static final Map<UUID, Crossing> PENDING = new HashMap<>();

    /** A border crossed and not judged yet. */
    private record Crossing(int from, int to, long at) {}

    private BorderDodge() {}

    /** A toll post has judged {@code who}'s crossing (let them through, or caught them going round). */
    static void cleared(UUID who, long now) {
        CLEARED.put(who, now);
    }

    static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % EVERY != 0 || !RealmBorders.ready(server)) return;
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative() || !NicheActs.real(p)) continue;
            UUID who = Characters.id(p);
            Crossing due = PENDING.get(who);
            if (due != null && now - due.at() >= TaxRules.WAIT_TICKS) {
                PENDING.remove(who);
                if (TaxRules.offRoad(due.at(), now, CLEARED.get(who))) judge(level, p, due);
            }
            Optional<LandId> here = RealmBorders.landAt(level, p.blockPosition());
            if (here.isEmpty()) continue;   // open sea, unsurveyed ground: where they last stood stands
            Integer was = LAND.put(who, here.get().v());
            if (was != null && was != here.get().v()) PENDING.put(who, new Crossing(was, here.get().v(), now));
        }
    }

    /** The crossing no post judged: a dodge when the law between the lands tolls or shuts the way and there is cargo. */
    private static void judge(ServerLevel level, ServerPlayer p, Crossing c) {
        MinecraftServer server = level.getServer();
        LandId entered = new LandId(c.to());
        Optional<TradeLaw.Passage> law = RealmBorders.passage(server, new LandId(c.from()), entered);
        if (law.isEmpty()) return;
        dodged(level, p, entered, law.get(), RealmBorders.townIn(server, entered, p.blockPosition()));
    }

    /**
     * {@code p} came into {@code entered} off its roads under {@code law}, where {@code keeper} keeps the toll: the
     * toll the cargo owed is dodged ({@link TollDodge#fraud}). Returns that toll's weight in copper; 0 when the way
     * is open, they are waved through, no town keeps a toll there or they carry nothing taxable.
     */
    static long dodged(ServerLevel level, ServerPlayer p, LandId entered, TradeLaw.Passage law,
                       Optional<SettlementData.Town> keeper) {
        if (law.kind() == TradeLaw.Kind.OPEN) return 0;
        boolean shut = law.kind() == TradeLaw.Kind.CLOSED;
        if (!shut && CoreFactionHooks.has(p, CoreFactionHooks.TOLLS_WAIVED)) return 0;
        if (shut && CoreFactionHooks.has(p, CoreFactionHooks.COUNCIL_CHANCELLOR)) return 0;
        if (keeper.isEmpty()) return 0;   // no town of the entered land to keep a toll
        long weight = TollPost.dodged(TollGate.load(p, keeper), law.tollPermille(), shut);
        TollDodge.fraud(level, p, entered, keeper.get(), weight);
        return Math.max(0, weight);
    }
}
