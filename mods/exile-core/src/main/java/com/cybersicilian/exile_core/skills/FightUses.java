package com.cybersicilian.exile_core.skills;

import java.util.HashSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A fight ends after five quiet seconds with no pursuit. Only track players with spent abilities. */
public final class FightUses {
    private FightUses() {}
    private static final WeakHashMap<ServerPlayer, FightUses> LIVE = new WeakHashMap<>();
    private final Set<String> spent = new HashSet<>();
    private long lastContact;

    /** Spend this perk once in the current encounter, including actions implemented by compatibility mods. */
    public static boolean spend(ServerPlayer p, String perk) {
        FightUses fight = LIVE.computeIfAbsent(p, ignored -> new FightUses());
        if (!fight.spent.add(perk)) return false;
        fight.lastContact = p.level().getGameTime();
        return true;
    }

    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        FightUses fight = LIVE.get(p);
        if (fight == null) return;
        long now = p.level().getGameTime();
        if (!p.isAlive()) LIVE.remove(p);
        else if (HornPerks.fighting(p)) {
            if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 10
                    || p.getLastHurtMob() != null && p.tickCount - p.getLastHurtMobTimestamp() < 10) fight.lastContact = now;
        } else if (now - fight.lastContact >= 100) LIVE.remove(p);
    }
}
