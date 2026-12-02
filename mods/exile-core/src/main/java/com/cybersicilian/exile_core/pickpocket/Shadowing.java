package com.cybersicilian.exile_core.pickpocket;

import static com.cybersicilian.exile.rules.pickpocket.PickpocketRules.*;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Shadow, Pickpocketing's level-70 unlock (#1430): a townsperson you follow at a distance
 * ({@value com.cybersicilian.exile.rules.pickpocket.PickpocketRules#SHADOW_NEAR} to
 * {@value com.cybersicilian.exile.rules.pickpocket.PickpocketRules#SHADOW_FAR} blocks, the nearest such) for
 * ten seconds doesn't notice you for a minute: their catch rolls as if unseen. Checked once a second, only for players
 * with the unlock; the memory is the server's and lapses on restart, as a minute's would.
 */
final class Shadowing {
    private Shadowing() {}

    record Follow(UUID mark, long since) {}

    static final Map<UUID, Follow> FOLLOWING = new HashMap<>();
    static final Map<UUID, Map<UUID, Long>> BLIND = new HashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(Shadowing::tick);
    }

    /** Whether {@code mark} is blind to {@code thief} at {@code now}. */
    static boolean blind(ServerPlayer thief, LivingEntity mark, long now) {
        Long until = BLIND.getOrDefault(thief.getUUID(), Map.of()).get(mark.getUUID());
        return until != null && now < until;
    }

    /** {@code mark} won't notice {@code thief} until {@code until}. */
    static void blind(ServerPlayer thief, LivingEntity mark, long now, long until) {
        Map<UUID, Long> mine = BLIND.computeIfAbsent(thief.getUUID(), k -> new HashMap<>());
        mine.values().removeIf(t -> t <= now);
        mine.put(mark.getUUID(), until);
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        if (Pickpocket.level(p) < SHADOW) { FOLLOWING.remove(p.getUUID()); return; }
        long now = p.serverLevel().getGameTime();
        LivingEntity mark = p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SHADOW_FAR),
                        v -> v.getType().is(Pickpocket.TOWNSFOLK) && v.isAlive() && following(v.distanceTo(p)))
                .stream().min(Comparator.comparingDouble(v -> v.distanceToSqr(p))).orElse(null);
        if (mark == null) { FOLLOWING.remove(p.getUUID()); return; }
        Follow f = FOLLOWING.get(p.getUUID());
        if (f == null || !f.mark().equals(mark.getUUID())) {
            FOLLOWING.put(p.getUUID(), new Follow(mark.getUUID(), now));
        } else if (shadowed(f.since(), now) && !blind(p, mark, now)) {
            blind(p, mark, now, now + SHADOW_LASTS);
            FOLLOWING.remove(p.getUUID()); // a fresh ten seconds earns the next minute
        }
    }
}
