package com.cybersicilian.exile_core.motion;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import com.cybersicilian.exile.rules.stealth.Alert;
import com.cybersicilian.exile_core.api.ExileServices;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Hostiles notice players through the stealth senses (Ian, 2026-12-07: "Yes, use stealth"; #2722,
 * docs/natural-movement.md). Vanilla targets anyone in a clear line of sight within follow range; now a hostile hunts a
 * player only once {@link Alert} says it has spotted them by what {@link ExileServices#sight()} notices (light, view
 * cone, cover, crouching, footsteps), turns to look while it is unsure, and gives up a player it has not noticed for
 * {@link Alert#LOSE_TICKS}. A hostile the player struck still turns on them, and {@code #exile_core:own_senses} (bosses,
 * the warden) keeps its own senses.
 */
public final class Wariness {
    /** Hostiles that keep vanilla's or their own way of finding players. */
    public static final TagKey<EntityType<?>> OWN_SENSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("exile_core", "own_senses"));

    /** One hostile's reading of one player. */
    private record Watch(double alert, long looked, long lastNoticed) {}

    private static final Map<Mob, Map<UUID, Watch>> WATCHES = Collections.synchronizedMap(new WeakHashMap<>());

    private Wariness() {}

    /** Whether the stealth senses decide whether {@code mob} hunts {@code target}. */
    public static boolean applies(Mob mob, LivingEntity target) {
        return target instanceof Player
                && mob instanceof Enemy
                && !mob.level().isClientSide
                && !mob.getType().is(OWN_SENSES)
                && mob.getLastHurtByMob() != target;
    }

    /** Whether {@code mob} has spotted {@code player}; while unsure it turns to look. */
    public static boolean spots(Mob mob, LivingEntity player) {
        Watch w = look(mob, player);
        if (Alert.suspicious(w.alert())) mob.getLookControl().setLookAt(player, 10f, mob.getMaxHeadXRot());
        return Alert.spotted(w.alert());
    }

    /** Whether {@code mob}, hunting {@code player}, still keeps after them. */
    public static boolean keeps(Mob mob, LivingEntity player) {
        Watch w = look(mob, player);
        return !Alert.lost(mob.level().getGameTime() - w.lastNoticed());
    }

    /**
     * How alert {@code mob} is to {@code player} by its last look, 0..1 (1: spotted), without looking again; 0 when it
     * hasn't looked lately. The stealth eye reads it ({@code stealth.Stealth}).
     */
    public static double alertness(Mob mob, LivingEntity player) {
        Map<UUID, Watch> mine = WATCHES.get(mob);
        Watch w = mine == null ? null : mine.get(player.getUUID());
        if (w == null || mob.level().getGameTime() - w.looked() > 4L * NaturalMotion.LOOK_EVERY) return 0;
        return w.alert();
    }

    /** The reading, taken afresh at most every {@link NaturalMotion#LOOK_EVERY} ticks (a look casts rays). */
    private static Watch look(Mob mob, LivingEntity player) {
        long now = mob.level().getGameTime();
        Map<UUID, Watch> mine = WATCHES.computeIfAbsent(mob, m -> new HashMap<>());
        Watch w = mine.get(player.getUUID());
        if (w != null && now - w.looked() < NaturalMotion.LOOK_EVERY) return w;
        double notice = ExileServices.sight().noticed(mob, player); // the real Sight already applies every damp
        long gap = w == null ? NaturalMotion.LOOK_EVERY : now - w.looked();
        double alert = Alert.next(w == null ? 0 : w.alert(), notice, gap / 20.0);
        long lastNoticed = notice >= Alert.FAINT || w == null ? now : w.lastNoticed();
        Watch next = new Watch(alert, now, lastNoticed);
        mine.put(player.getUUID(), next);
        return next;
    }
}
