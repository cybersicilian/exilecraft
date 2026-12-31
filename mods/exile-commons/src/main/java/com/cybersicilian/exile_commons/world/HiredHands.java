package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.work.DayHire;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Townsfolk hired for the day ({@link Payroll#hireForDay}, #2508): who hired whom until when, saved with the overworld,
 * and what a hand does while hired. Once a second each hand keeps up with their employer, answers whatever attacks
 * either of them and, on an aggressive stance, goes after enemies near them. Guards and companions both fight
 * ({@link TownspersonEntity#fights}, #2516); a guard of the watch asks more. When the day is over they say so
 * and walk home; when they die their employer reads it in the Ledger.
 */
public final class HiredHands extends SavedData {
    static final String NAME = "exile_commons_hired_hands";
    private static final int EVERY = 20;
    private static final double FOLLOW_SPEED = 0.7, CLOSE = 4;
    /** How far from home a released hand may wander, as the town restricts them. */
    private static final int HOME_REACH = 12;

    /** Contracts by the hand's entity id. */
    final Map<UUID, DayHire.Contract> contracts = new HashMap<>();

    public static HiredHands get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HiredHands::new, HiredHands::load, null), NAME);
    }

    public static void init() {
        // Both ordinary work and the Counting House consult the same absence.
        // Consult the saved contract, even for an unloaded hand or a sleeping employer.
        Absences.register((town, person) -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server != null && server.isSameThread() && serving(server, person.id);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % EVERY == 0) tick(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(HiredHands::onDeath);
    }

    /** Whether {@code hand} is serving a contract now (the day not yet over). */
    static boolean serving(MinecraftServer server, UUID hand) {
        return get(server).serving(hand, now(server));
    }

    boolean serving(UUID hand, long tick) {
        DayHire.Contract c = contracts.get(hand);
        return c != null && !c.over(tick);
    }

    /** Game time contracts count by: the overworld's, the same in every dimension. */
    static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    private static void tick(MinecraftServer server) {
        HiredHands hands = get(server);
        if (hands.contracts.isEmpty()) return;
        long now = now(server);
        Iterator<Map.Entry<UUID, DayHire.Contract>> it = hands.contracts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, DayHire.Contract> e = it.next();
            TownspersonEntity hand = find(server, e.getKey());
            if (e.getValue().over(now)) {
                it.remove();
                hands.setDirty();
                if (hand != null) {
                    goHome(hand);
                    Cue.say(hand, Component.translatable("exile_commons.hire.over"));
                }
                continue;
            }
            ServerPlayer boss = Characters.awake(server, e.getValue().employer());
            if (hand != null && boss != null) serve(hand, boss, e.getValue().aggressive());
        }
    }

    /** One second of service: keep up, then pick a fight if there is one to pick. */
    private static void serve(TownspersonEntity hand, ServerPlayer boss, boolean aggressive) {
        hand.clearRestriction();
        if (boss.level() == hand.level()) {
            double d = hand.distanceTo(boss);
            if (d > DayHire.CATCH_UP) hand.teleportTo(boss.getX(), boss.getY(), boss.getZ());
            else if (d > CLOSE && hand.getTarget() == null) hand.getNavigation().moveTo(boss, FOLLOW_SPEED);
        }
        LivingEntity target = hand.getTarget();
        if (target != null && (target == boss || !target.isAlive() || target.distanceTo(hand) > DayHire.LOOK * 3)) {
            hand.setTarget(null);   // a stray blow from their employer is forgiven
        }
        if (hand.getTarget() != null) return;
        AABB around = hand.getBoundingBox().inflate(DayHire.LOOK, DayHire.LOOK_UP, DayHire.LOOK);
        List<Mob> near = hand.level().getEntitiesOfClass(Mob.class, around, m -> m.isAlive() && !(m instanceof Creeper));
        for (Mob m : near) {
            if (m.getTarget() == boss || m.getTarget() == hand) {
                hand.setTarget(m);
                return;
            }
        }
        if (!aggressive) return;
        near.stream().filter(m -> m instanceof Enemy && !(m instanceof TownspersonEntity))
                .min((a, b) -> Double.compare(a.distanceToSqr(hand), b.distanceToSqr(hand))).ifPresent(hand::setTarget);
    }

    static void goHome(TownspersonEntity hand) {
        hand.setTarget(null);
        if (hand.home() != null) hand.restrictTo(hand.home(), HOME_REACH);
    }

    static TownspersonEntity find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof TownspersonEntity t) return t;
        }
        return null;
    }

    /** A hand who dies on the job is reported to whoever hired them (Millénaire tells its player the same). */
    private static void onDeath(LivingDeathEvent event) {
        Entity dead = event.getEntity();
        if (!(dead instanceof TownspersonEntity) || !(dead.level() instanceof ServerLevel level)) return;
        HiredHands hands = get(level.getServer());
        DayHire.Contract c = hands.contracts.remove(dead.getUUID());
        if (c == null) return;
        hands.setDirty();
        LedgerNotes.add(level.getServer(), c.employer(), "exile_commons.ledger.note.hand_died");
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        contracts.forEach((hand, c) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("employer", c.employer());
            t.putLong("until", c.until());
            t.putBoolean("aggressive", c.aggressive());
            all.put(hand.toString(), t);
        });
        tag.put("contracts", all);
        return tag;
    }

    static HiredHands load(CompoundTag tag, HolderLookup.Provider registries) {
        HiredHands h = new HiredHands();
        CompoundTag all = tag.getCompound("contracts");
        for (String key : all.getAllKeys()) {
            CompoundTag t = all.getCompound(key);
            h.contracts.put(UUID.fromString(key), new DayHire.Contract(t.getUUID("employer"), t.getLong("until"),
                    t.getBoolean("aggressive")));
        }
        return h;
    }
}
