package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Gossip by ear (#3017): two townsfolk standing together are talking, and a player within {@link #REACH} of them
 * overhears it. Checked every 30 seconds per player; it pays act {@code exile_commons:eavesdrop} (Gossip, its row in
 * Core's {@code act_xp/niche.json}) once a day per townsperson overheard, so standing by the same pair pays once.
 * Chatting to someone yourself pays Gossip in Core's {@code Talk}.
 */
public final class Overhearing {
    public static final ResourceLocation ACT = ExileCommons.id("eavesdrop");
    /** Ticks between checks: the niche table's seconds acts pay per 30 s. */
    static final int EVERY = 600;
    /** How near the pair a listener stands, and how near each other two townsfolk stand to be talking. */
    static final double REACH = 8, PAIR = 3;

    private Overhearing() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Overhearing::onTick);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % EVERY != 0 || !NicheActs.real(p)) return;
        overhear(p);
    }

    /** Whether {@code p} overhears two townsfolk talking now; pays Gossip when they do. Public so GameTests can call it. */
    public static boolean overhear(ServerPlayer p) {
        if (p.isSleeping() || p.isSpectator()) return false;
        List<TownspersonEntity> near = p.serverLevel().getEntitiesOfClass(TownspersonEntity.class,
                p.getBoundingBox().inflate(REACH * (1 + ExileSkills.bonus(p, "gossip.rumour_range"))), Overhearing::chatting);
        for (int i = 0; i < near.size(); i++) {
            for (int j = i + 1; j < near.size(); j++) {
                TownspersonEntity a = near.get(i), b = near.get(j);
                if (a.distanceToSqr(b) > PAIR * PAIR || !NicheActs.oncePerDay(a, "overheard:" + p.getUUID())) continue;
                NicheActs.credit(p, ACT, null, 0);
                return true;
            }
        }
        return false;
    }

    /** Awake, unhurried and not after anyone: free to talk. */
    private static boolean chatting(TownspersonEntity t) {
        return t.isAlive() && !t.isSleeping() && t.getTarget() == null;
    }
}
