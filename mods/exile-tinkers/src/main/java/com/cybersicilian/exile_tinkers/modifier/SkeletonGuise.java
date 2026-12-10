package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/**
 * Skeleton guise, the Bone prefab's born trait (Immersive Armors' bone set; DESIGN-CALLS gear call 10, #3019): with the
 * full set on, the skeletons in {@link #FOOLED} (skeletons, strays and the swamp's bogged; not wither skeletons) take
 * the wearer for one of their own and won't take aim at them. Hitting one, by hand or by arrow, breaks the guise for
 * {@link #BROKEN_TICKS}, and every hit inside that time starts it again; a skeleton already shooting keeps shooting.
 * The trait itself is data ({@code tinkering/modifiers/skeleton_guise.json}, no modules).
 */
public final class SkeletonGuise {
    public static final ModifierId SKELETON_GUISE = new ModifierId(ExileTinkers.id("skeleton_guise"));
    /** Mobs the guise fools ({@code tags/entity_type/fooled_by_skeleton_guise.json}). */
    public static final TagKey<EntityType<?>> FOOLED =
            TagKey.create(Registries.ENTITY_TYPE, ExileTinkers.id("fooled_by_skeleton_guise"));
    /** Pieces that make the guise: a full set. */
    static final int FULL_SET = 4;
    /** How long a hit on a fooled mob lets them all see through the guise: 30 seconds. */
    static final long BROKEN_TICKS = 600;
    private static final String BROKEN_UNTIL = "exile_tinkers.skeleton_guise_broken_until";

    private SkeletonGuise() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SkeletonGuise::onChangeTarget);
        NeoForge.EVENT_BUS.addListener(SkeletonGuise::onIncomingDamage);
    }

    static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target != null && fools(event.getEntity(), target)) {
            event.setCanceled(true);
        }
    }

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().getType().is(FOOLED) && event.getSource().getEntity() instanceof LivingEntity attacker
                && Worn.any(attacker, SKELETON_GUISE)) {
            attacker.getPersistentData().putLong(BROKEN_UNTIL, attacker.level().getGameTime() + BROKEN_TICKS);
        }
    }

    /** Whether {@code looker} takes {@code target} for one of its own and won't aim at it. */
    public static boolean fools(LivingEntity looker, LivingEntity target) {
        return looker.getType().is(FOOLED) && Worn.pieces(target, SKELETON_GUISE) >= FULL_SET
                && target.level().getGameTime() >= target.getPersistentData().getLong(BROKEN_UNTIL);
    }
}
