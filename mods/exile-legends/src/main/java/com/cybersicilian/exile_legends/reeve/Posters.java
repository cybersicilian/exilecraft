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
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_legends.raids.RaidManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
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
 *   <li><b>Wanted Poster</b> (the Manhunter perk): taking a card hands the hunter the poster itself, a sheet of
 *       paper made out to the leader; held in either hand it turns the compass to the last reported sighting.</li>
 *   <li><b>Ask Around</b>: that poster used on a townsperson; they say which way the leader made off, if it raids
 *       their town or camps within {@link BountyRules#ASKED_REACH} blocks of it.</li>
 * </ul>
 * Bring Them In is {@link BringIn}; Most Wanted's poster is on {@link LairAsks}' board.
 */
public final class Posters implements TownEvents.Listener {
    public static final Posters INSTANCE = new Posters();
    static final String SKILL = "bounty_hunting", BOUNTY_COIN = "bounty_hunting.bounty_coin",
            RETAINER = "bounty_hunting.retainer", WANTED_POSTER = "bounty_hunting.wanted_poster",
            ASK_AROUND = "bounty_hunting.ask_around";
    /** Custom data on a poster sheet: its leader's id. */
    static final String POSTER = "exile_wanted";
    private static final int WANTED_TICKS = 40;
    /** How long the leader's place stays on a taker's compass bar after each look: a little over one look's wait. */
    private static final long WANTED_LEAD_TICKS = 60;

    private Posters() {}

    /** What the board offers for {@code l} while its poster stands. */
    static long offered(RaidLeader l) {
        return BountyRules.posted(l.raidsLed);
    }

    static String key(UUID town, UUID who) {
        return town + "/" + who;
    }

    /**
     * The poster on {@code l} is cleared by {@code by} (the killer and their party near): each is paid their share from
     * {@code town}'s treasury and counted as having cleared one of its posters; {@code alive}, the leader was handed to
     * the watch ({@link BringIn}) and the bounty is doubled. Returns what each was paid, by player.
     */
    static Map<UUID, Long> pay(MinecraftServer server, SettlementData.Town town, RaidLeader l, List<ServerPlayer> by,
                               boolean alive) {
        Map<UUID, Long> out = new HashMap<>();
        if (by.isEmpty()) return out;
        Settlement s = town.settlement;
        ReeveData data = ReeveData.get(server);
        long share = BountyRules.share(BountyRules.posted(l.raidsLed, alive), by.size()), day = Towns.day(server);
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

    // ---- The poster in the hand (Wanted Poster, Ask Around) -----------------------------------------------------------

    /** A sheet of paper made out as {@code l}'s poster: it carries the leader's id and reads "Wanted: Grask". */
    static ItemStack poster(RaidLeader l) {
        ItemStack sheet = new ItemStack(Items.PAPER);
        CustomData.update(DataComponents.CUSTOM_DATA, sheet, tag -> tag.putString(POSTER, l.id.toString()));
        sheet.set(DataComponents.ITEM_NAME, Component.translatable("exile_legends.poster.name", l.name));
        return sheet;
    }

    /** The leader a sheet is the poster of, alive or dead; empty for any other paper. */
    static Optional<RaidLeader> posterOf(MinecraftServer server, ItemStack stack) {
        if (!stack.is(Items.PAPER)) return Optional.empty();
        String id = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(POSTER);
        if (id.isEmpty()) return Optional.empty();
        try {
            return Optional.ofNullable(RaidData.get(server).leaders.get(UUID.fromString(id)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Wanted Poster (the Manhunter perk): a hunter with it who takes a poster's card at the board is handed the
     * poster itself, once (not while they still carry one for that leader). True when a sheet was handed over.
     */
    static boolean hand(ServerPlayer p, RaidLeader l) {
        if (!ExileSkills.has(p, WANTED_POSTER)) return false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (posterOf(p.server, p.getInventory().getItem(i)).filter(o -> o == l).isPresent()) return false;
        }
        ItemStack sheet = poster(l);
        if (!p.getInventory().add(sheet)) p.drop(sheet, false);
        return true;
    }

    /** The poster {@code p} holds in either hand whose leader is still at large, for the compass. */
    static Optional<RaidLeader> holding(ServerPlayer p) {
        for (InteractionHand hand : InteractionHand.values()) {
            Optional<RaidLeader> l = posterOf(p.server, p.getItemInHand(hand)).filter(LairAsks::stands);
            if (l.isPresent()) return l;
        }
        return Optional.empty();
    }

    /** What a townsperson of {@code town} says to {@code l}'s poster: where it made off to, that it was never seen, or that it is done for. */
    static Component asked(SettlementData.Town town, RaidLeader l, long day) {
        if (!LairAsks.stands(l)) return Component.translatable("exile_legends.poster.done");
        var seen = l.reports.get(town.settlement.id);
        if (seen == null || day < seen.day() || day - seen.day() >= 7)
            return Component.translatable("exile_legends.poster.unseen");
        return Component.translatable("exile_legends.poster.seen",
                RaidManager.compass(town.center.getX(), town.center.getZ(), seen.x(), seen.z()));
    }

    private static void observe(MinecraftServer server, RaidData data) {
        for (var entry : data.leaderEntities.entrySet()) {
            var leader = data.leaders.get(entry.getKey());
            if (leader == null || !LairAsks.stands(leader)) continue;
            for (var level : server.getAllLevels()) {
                var body = level.getEntity(entry.getValue());
                if (body == null || !body.isAlive()) continue;
                var at = new RaidLeader.Sighting(level.dimension().location().toString(), body.getBlockX(),
                        body.getBlockY(), body.getBlockZ(), Towns.day(server));
                for (var player : level.players())
                    if (!player.isSpectator() && !(player instanceof FakePlayer) && player.distanceToSqr(body) <= 48 * 48
                            && player.hasLineOfSight(body) && !body.isInvisibleTo(player)) {
                        if (leader.seen(at, null)) data.setDirty();
                        break;
                    }
                for (var npc : level.getEntitiesOfClass(TownspersonEntity.class, body.getBoundingBox().inflate(32),
                        n -> n.isAlive() && !n.isSleeping() && !body.isInvisible() && n.hasLineOfSight(body))) {
                    var home = Towns.find(server, npc.getUUID());
                    if (home.isPresent() && leader.seen(at, home.get().town().settlement.id)) data.setDirty();
                }
                break;
            }
        }
    }

    /** Ask Around (the Manhunter perk): a poster used on a townsperson; they say whether its leader passed their town. */
    static void onAsk(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getHand() != InteractionHand.MAIN_HAND
                || !(e.getTarget() instanceof TownspersonEntity person) || !ExileSkills.has(p, ASK_AROUND)) return;
        Optional<RaidLeader> l = posterOf(p.server, e.getItemStack());
        Optional<Towns.Found> home = Towns.find(p.server, person.getUUID());
        if (l.isEmpty() || home.isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        Cue.say(person, asked(home.get().town(), l.get(), Towns.day(p.server)));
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
        RaidData raids = RaidData.get(server);
        if (raids.leaders.isEmpty()) return;
        observe(server, raids);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer) continue;
            // Wanted Poster: the poster in hand turns the compass to the latest actual sighting.
            if (ExileSkills.has(p, WANTED_POSTER)) {
                holding(p).map(l -> l.lastSeen).filter(s -> s.dimension().equals(p.level().dimension().location().toString()))
                        .ifPresent(s -> NavigationPerks.lead(p, new BlockPos(s.x(), s.y(), s.z()), WANTED_LEAD_TICKS));
            }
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
