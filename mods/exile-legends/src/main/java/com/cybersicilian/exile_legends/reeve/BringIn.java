package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile.rules.crime.BountyRules;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidLeader;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Bring Them In (Bounty Hunting 45, #1501): "bind a beaten named foe with rope and walk it to the guardhouse for
 * double the bounty". A lead used on a raid leader a poster stands for ({@link LairAsks#stands}), once it is beaten
 * down to a quarter of its health, binds it: it is roped to the hunter as a led beast is, and picks no fight while
 * bound. Walked within {@link BountyRules#HAND_OVER_REACH} blocks of a guard of the town that posted it, it is handed
 * over: the watch takes it, the poster is met and pays {@link BountyRules#ALIVE_TIMES} the bounty, and the chronicle
 * tells it as the leader's end. A rope that snaps (the vanilla lead's ten blocks), or a hunter who leaves, looses it
 * with all its fight back. Killed on the way, it pays as any poster does.
 */
final class BringIn {
    /** Persistent data on a bound leader: its hunter's player id. */
    static final String BOUND = com.cybersicilian.exile_core.crime.Bounty.BOUND;
    private static final int LOOK_TICKS = 20;
    /** Leaders bound now, by leader id (not saved; a bound leader loading again is found by its mark). */
    private static final Set<UUID> BOUND_NOW = new HashSet<>();

    private BringIn() {}

    static void init() {
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(BringIn::onUse);
        bus.addListener(BringIn::onTarget);
        bus.addListener(BringIn::onJoin);
        bus.addListener((ServerTickEvent.Post e) -> {
            if (!BOUND_NOW.isEmpty() && e.getServer().getTickCount() % LOOK_TICKS == 0) look(e.getServer());
        });
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> BOUND_NOW.clear());
    }

    /** The raid leader {@code e} is the body of, if any. */
    @Nullable
    static RaidLeader leaderOf(MinecraftServer server, Entity e) {
        RaidData raids = RaidData.get(server);
        for (Map.Entry<UUID, UUID> body : raids.leaderEntities.entrySet()) {
            if (body.getValue().equals(e.getUUID())) return raids.leaders.get(body.getKey());
        }
        return null;
    }

    static boolean bound(Entity foe) {
        return foe.getPersistentData().hasUUID(BOUND);
    }

    /** A lead on a postered leader: bound if the hunter has the skill and it is beaten; else a "no" that says which. */
    private static void onUse(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getHand() != InteractionHand.MAIN_HAND
                || !e.getItemStack().is(Items.LEAD) || !(e.getTarget() instanceof Mob foe)) return;
        RaidLeader l = leaderOf(p.server, foe);
        if (l == null || !LairAsks.stands(l)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (CrimeActs.level(p, Posters.SKILL) < BountyRules.BRING_THEM_IN) {
            Cue.no(p, foe, Why.UNSKILLED);
            return;
        }
        if (!bind(p, foe, l)) {
            Cue.no(p, foe);   // not beaten yet, or already on a rope
            return;
        }
        if (!p.getAbilities().instabuild) e.getItemStack().shrink(1);
        foe.level().playSound(null, foe.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 0.9f, 0.8f);
    }

    /** Binds {@code foe} to {@code p} if the rules allow ({@link BountyRules#binds}); the rope itself is the caller's. */
    static boolean bind(ServerPlayer p, Mob foe, RaidLeader l) {
        if (!BountyRules.binds(CrimeActs.level(p, Posters.SKILL), LairAsks.stands(l),
                BountyRules.beaten(foe.getHealth(), foe.getMaxHealth()), bound(foe))) return false;
        foe.getPersistentData().putUUID(BOUND, p.getUUID());
        foe.setTarget(null);
        foe.setLeashedTo(p, true);
        BOUND_NOW.add(l.id);
        return true;
    }

    /** A bound foe picks no fight. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() != null && bound(e.getEntity())) e.setCanceled(true);
    }

    /** A bound leader loading again (a restart mid-walk) is looked after again. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !bound(e.getEntity()) || e.getLevel().getServer() == null) return;
        RaidData raids = RaidData.get(e.getLevel().getServer());
        for (Map.Entry<UUID, UUID> body : raids.leaderEntities.entrySet()) {
            if (body.getValue().equals(e.getEntity().getUUID())) BOUND_NOW.add(body.getKey());
        }
    }

    /** Each second: a bound leader whose rope is lost is loosed; one walked up to its town's watch is handed over. */
    static void look(MinecraftServer server) {
        RaidData raids = RaidData.get(server);
        for (UUID id : List.copyOf(BOUND_NOW)) {
            RaidLeader l = raids.leaders.get(id);
            UUID bodyId = raids.leaderEntities.get(id);
            Mob foe = null;
            ServerLevel level = null;
            if (bodyId != null) {
                for (ServerLevel candidate : server.getAllLevels()) {
                    if (candidate.getEntity(bodyId) instanceof Mob m && m.isAlive()) {
                        foe = m;
                        level = candidate;
                    }
                }
            }
            if (l == null || foe == null || !bound(foe)) {
                BOUND_NOW.remove(id);   // dead, gone or unloaded: its mark brings it back if it loads again
                continue;
            }
            ServerPlayer hunter = server.getPlayerList().getPlayer(foe.getPersistentData().getUUID(BOUND));
            boolean held = BountyRules.held(hunter != null && hunter.level() == level, hunter != null && foe.getLeashHolder() == hunter);
            if (!held && LairAsks.stands(l) && com.cybersicilian.exile_core.crime.Bounty.cuffed(foe)) {
                // A parted rope, unloaded escort or logout leaves a cuffed captive in place.
                foe.getNavigation().stop();
                if (hunter == null || hunter.level() != level || !hunter.isAlive() || hunter.distanceToSqr(foe) > 36) continue;
                foe.setLeashedTo(hunter, true);
                held = foe.getLeashHolder() == hunter;
            }
            if (!held || !LairAsks.stands(l)) {
                loose(foe, id);
                continue;
            }
            Optional<TownspersonEntity> guard = guard(server, level, foe, l);
            if (guard.isPresent() && BountyRules.handedOver(true, guard.get().distanceTo(foe))) handOver(level, hunter, foe, l, guard.get());
        }
    }

    private static void loose(Mob foe, UUID leader) {
        foe.getPersistentData().remove(BOUND);
        BOUND_NOW.remove(leader);
    }

    /** The nearest guard of the town that posted {@code l}, within the hand-over reach of {@code foe}. */
    private static Optional<TownspersonEntity> guard(MinecraftServer server, ServerLevel level, Mob foe, RaidLeader l) {
        Optional<SettlementData.Town> town = SettlementData.get(server).town(l.town);
        if (town.isEmpty()) return Optional.empty();
        return level.getEntitiesOfClass(TownspersonEntity.class, foe.getBoundingBox().inflate(BountyRules.HAND_OVER_REACH),
                        g -> g.isAlive() && g.isGuard() && town.get().settlement.person(g.getUUID()).isPresent()).stream()
                .min(java.util.Comparator.comparingDouble(g -> g.distanceToSqr(foe)));
    }

    /**
     * The watch takes {@code foe}: the leader's raiding is over as if it had died at its camp, its poster is met and
     * pays double to {@code hunter}, Bounty Hunting trains as for the kill, and the body is gone (no trophy: the town
     * has the leader itself).
     */
    static void handOver(ServerLevel level, ServerPlayer hunter, Mob foe, RaidLeader l, @Nullable Entity guard) {
        MinecraftServer server = level.getServer();
        RaidData raids = RaidData.get(server);
        BOUND_NOW.remove(l.id);
        raids.leaderEntities.remove(l.id);
        l.die();
        raids.setDirty();
        CrimeActs.bountyHunted(hunter, l.raidsLed);
        LairAsks.ended(server, l, true, List.of(hunter), true);
        ChronicleData.record(level, "raid_leader_ended", foe.blockPosition(),
                Map.of("who", l.name, "by", Characters.name(hunter), "town", l.townName), List.of(hunter.getUUID()), true);
        if (guard != null) Cue.say(guard, Component.translatable("exile_legends.poster.taken_in"));
        foe.discard();
    }
}
