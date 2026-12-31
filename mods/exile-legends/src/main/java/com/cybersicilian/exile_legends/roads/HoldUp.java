package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.world.Caravans;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Highway Robbery (#1501, docs/progression/skills-niche-6.md): "stand and deliver". A player who uses a peddler on
 * the road with a weapon drawn holds it up instead of trading. Held at weapon-point for {@link #HOLD_TICKS} (the robber
 * within {@link #REACH}, the weapon still drawn), it weighs the robbers about it against those walking with it, once:
 * outnumbered more than two to one by its escort it refuses and walks on; otherwise it hands over half of each good it
 * carries (an economy caravan's load is lost to the database too, {@link Caravans#lost}). The robbery trains Highway
 * Robbery (a level per four pieces, at most 8), costs the robber both towns' regard as a theft, and is reported as
 * {@link CrimeKind#THEFT} against the town it set out from, seen by whoever sees the robber. An envoy with a gift
 * (#3456) is held up the same way and gives up the whole casket ({@link #casket}). The skill's bonus hands over more
 * than half; Masked (70), Gentleman Thief (99), Legend of the Road and Over the Hedge are read at the hand-over, and
 * the rest of the Road Agent's trade is {@link RoadAgent}.
 *
 * <p>Cost: nothing while nobody holds anyone up; a look every half second at each hold-up in progress. A traveler is
 * never a player's, so co-op play is untouched.
 */
final class HoldUp {
    /** The Highway Robbery act ({@code act_xp/crime.json}). */
    static final ResourceLocation ROB = ResourceLocation.fromNamespaceAndPath("exile_legends", "highway_robbery");
    /** Three seconds at weapon-point. */
    static final long HOLD_TICKS = 60;
    /** How near the robber must stay, and how near a fellow robber counts. */
    static final double REACH = 6, GANG = 8;
    /** How far a witness sees the robbery (the lockpick's reach). */
    static final double WITNESS_RADIUS = 24;
    private static final int EVERY = 10;
    /** Copper in a topaz: what one level of Highway Robbery's credit is worth of an envoy's gift. */
    private static final long TOPAZ = 100;

    /** Who holds up which walker (by entity id), and since when. */
    private record Hold(UUID robber, UUID character, long since) {}

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();

    private HoldUp() {}

    static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(HoldUp::onTick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> HOLDS.clear());
    }

    /** True for a drawn weapon: a sword, an axe, a bow or a crossbow in the main hand. */
    static boolean armed(Player p) {
        ItemStack held = p.getMainHandItem();
        return held.is(ItemTags.SWORDS) || held.is(ItemTags.AXES) || held.getItem() instanceof ProjectileWeaponItem;
    }

    /**
     * {@code player} used {@code e}: armed, at a peddler with goods, it starts a hold-up. True when it did (the walker
     * then neither talks nor trades); false leaves the use to trading.
     */
    static boolean draw(ServerLevel level, TravelerEntity e, Player player) {
        if (!(player instanceof ServerPlayer p) || !NicheActs.real(p)) return false;
        if (e.role() != Traveler.Role.PEDDLER && e.role() != Traveler.Role.ENVOY) return false;
        Optional<Traveler> t = RoadsManager.find(level.getServer(), e);
        if (t.isEmpty()) return false;
        if (RoadAgent.sizeUp(level, e, t.get(), p)) return true;   // Size Them Up: a look, not a hold-up
        if (!armed(p)) return false;
        boolean envoy = t.get().role == Traveler.Role.ENVOY;
        if (envoy ? !RealmEnvoys.laden(t.get()) : t.get().cargoUnits() <= 0) return false;
        Hold held = HOLDS.get(e.getUUID());
        if (held != null && held.robber().equals(p.getUUID()) && Characters.is(p,held.character())) return true;   // already at weapon-point
        HOLDS.put(e.getUUID(), new Hold(p.getUUID(), Characters.id(p), level.getGameTime()));
        Cue.say(e, Component.translatable(envoy ? "message.exile_legends.envoy.held_up"
                : "message.exile_legends.peddler.held_up"));
        return true;
    }

    private static void onTick(ServerTickEvent.Post e) {
        if (HOLDS.isEmpty() || e.getServer().getTickCount() % EVERY != 0) return;
        MinecraftServer server = e.getServer();
        for (Map.Entry<UUID, Hold> en : List.copyOf(HOLDS.entrySet())) {
            Hold h = en.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(h.robber());
            TravelerEntity walker = p == null ? null
                    : p.serverLevel().getEntity(en.getKey()) instanceof TravelerEntity w ? w : null;
            if (walker == null || !walker.isAlive() || !Characters.is(p,h.character()) || !p.isAlive() || p.isSpectator()
                    || !armed(p) || walker.distanceTo(p) > REACH || !p.hasLineOfSight(walker)) {
                HOLDS.remove(en.getKey());   // broken off
                continue;
            }
            if (p.serverLevel().getGameTime() - h.since() < HOLD_TICKS) continue;
            HOLDS.remove(en.getKey());
            deliver(p.serverLevel(), walker, p);
        }
    }

    /**
     * The hold-up's end: {@code walker} weighs {@code p}'s gang against its escort and hands over or refuses. Returns
     * the pieces handed over (0 for a refusal or nothing to give).
     */
    static int deliver(ServerLevel level, TravelerEntity walker, ServerPlayer p) {
        Optional<Traveler> found = RoadsManager.find(level.getServer(), walker);
        if (found.isEmpty()) return 0;
        Traveler t = found.get();
        int gang = level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(GANG),
                o -> NicheActs.real(o) && armed(o)).size();
        int escort = RoadsManager.followers(t.id) + t.escorts().size();
        // Legend of the Road: masked, the name alone is enough; no peddler refuses it.
        boolean masked = RoadAgent.masked(p);
        boolean legend = masked && ExileSkills.has(p, RoadAgent.LEGEND_OF_THE_ROAD);
        if (!legend && escort > 2 * Math.max(1, gang)) {
            Cue.say(walker, Component.translatable("message.exile_legends.peddler.held_up.refused"));
            return 0;
        }
        if (t.role == Traveler.Role.ENVOY) return casket(level, walker, t, p);
        int skill = RoadAgent.level(p);
        // Gentleman Thief (99): a hold-up sheds no blood, so the best crate is given up whole.
        String best = skill >= RoadAgent.GENTLEMAN_THIEF ? best(t) : null;
        int pieces = 0;
        long worth = 0;
        for (Map.Entry<String, Integer> c : List.copyOf(t.cargo.entrySet())) {
            int took = RoadAgent.spill(walker,t,c.getKey(),c.getKey().equals(best) ? c.getValue() : RoadAgent.share(p,c.getValue()),false);
            if (took <= 0) continue;
            pieces += took;
            Optional<Commodity> good = DailyTick.goods.get(c.getKey());
            worth += good.map(Commodity::baseValue).orElse(1L) * took;
        }
        if (pieces == 0) return 0;
        if (t.caravan != null) Caravans.lost(t.caravan, pieces);
        RoadsData.get(level.getServer()).setDirty();
        Cue.say(walker, Component.translatable("message.exile_legends.peddler.held_up.delivered"));
        NicheActs.credit(p, ROB, null, Math.min(8, Math.max(1, pieces / 4)));
        UUID who = Characters.id(p);
        // Masked (70): they can only say "a highwayman": no town thinks the worse of the robber and no report names
        // them. Gentleman Thief (99): its people remember the robber fondly, so no grudge either way.
        boolean nameless = masked && (skill >= RoadAgent.MASKED
                || com.cybersicilian.exile_core.skills.FieldSociety.roadMask(p));
        if (!nameless && skill < RoadAgent.GENTLEMAN_THIEF) {
            SettlementData towns = SettlementData.get(level.getServer());
            towns.town(t.from).ifPresent(f -> RoadsManager.feel(f.settlement, who, Relationship.Event.THEFT));
            if (t.to != null) towns.town(t.to).ifPresent(to -> RoadsManager.feel(to.settlement, who, Relationship.Event.THEFT));
            towns.setDirty();
        }
        if (legend) {
            RoadAgent.named(level, walker.blockPosition());   // the roads round here are feared: twice the escort
            RoadsManager.record(level, "highwayman_named", walker.blockPosition(),
                    Map.of("from", t.fromName, "to", t.toName), List.of(), false);
        }
        if (nameless) return pieces;
        List<UUID> seenBy = new ArrayList<>();
        for (LivingEntity w : ExileServices.sight().witnesses(level, p, WITNESS_RADIUS)) if (!(w instanceof Player)) seenBy.add(w.getUUID());
        Crime crime = Crime.of(CrimeKind.THEFT, who, t.from, Math.max(1, worth));
        var prior = RoadAgent.pending(p);
        ExileServices.crimes().report(level, p.blockPosition(), crime, seenBy);
        if (!seenBy.isEmpty()) RoadAgent.robbed(p,t,prior);
        return pieces;
    }

    /** The good in {@code t}'s load worth the most in all: its best crate. Null for an empty load. */
    @javax.annotation.Nullable
    static String best(Traveler t) {
        String best = null;
        long most = -1;
        for (Map.Entry<String, Integer> c : t.cargo.entrySet()) {
            long worth = DailyTick.goods.get(c.getKey()).map(Commodity::baseValue).orElse(1L) * c.getValue();
            if (worth > most) {
                most = worth;
                best = c.getKey();
            }
        }
        return best;
    }

    /**
     * An envoy gives up its casket (#3456, {@link RealmEnvoys#heldUp}): the whole gift, since a casket is one thing.
     * It trains Highway Robbery by the gift's worth (a level a topaz, at most 8) and is a theft from the town at the
     * giving court, where one stands. Returns the levels' worth of pieces credited.
     */
    private static int casket(ServerLevel level, TravelerEntity walker, Traveler t, ServerPlayer p) {
        if (!RealmEnvoys.laden(t)) return 0;
        Cue.say(walker, Component.translatable("message.exile_legends.envoy.held_up.delivered"));
        RealmEnvoys.HeldUp took = RealmEnvoys.heldUp(level, walker, t, p);
        int pieces = (int) Math.min(8, Math.max(1, took.worth() / TOPAZ));
        NicheActs.credit(p, ROB, null, pieces);
        if (took.town().isPresent()) {
            List<UUID> seenBy = new ArrayList<>();
            for (LivingEntity w : ExileServices.sight().witnesses(level, p, WITNESS_RADIUS)) if (!(w instanceof Player)) seenBy.add(w.getUUID());
            ExileServices.crimes().report(level, p.blockPosition(),
                    Crime.of(CrimeKind.THEFT, Characters.id(p), took.town().get(), took.worth()), seenBy);
        }
        return pieces;
    }
}
