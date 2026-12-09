package com.cybersicilian.exile_core.skills.passive;

import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.world.SaltLicks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The odd jobs' own passives, read where {@code event/NicheActs} and {@code event/NicheTicks} pay the act that trains
 * them (docs/progression/passives.md, kind {@code custom}): each is rationed by its act's own limit, so none can be farmed.
 */
public final class OddJobs {
    /** How far in front a sneeze reaches, and how wide (the cosine of its half-angle). */
    static final double SNEEZE_REACH = 3, SNEEZE_CONE = 0.5;

    private OddJobs() {}

    /** Bird Feeding: a wild bird you feed may drop a feather. */
    public static void fedBird(ServerPlayer p, Entity bird) {
        if (p.getRandom().nextDouble() < ExileSkills.bonus(p, "bird_feeding.feathers")) bird.spawnAtLocation(Items.FEATHER);
        com.cybersicilian.exile_core.skills.QuirkPerks.fedBird(p, bird);   // Trinket
        com.cybersicilian.exile_core.skills.HandfulPerks.fedBird(p, bird);   // Molt
    }

    /** Hugging: the one you hug gets back a share of the health they're missing. */
    public static void hugged(ServerPlayer p, LivingEntity other) {
        double share = ExileSkills.bonus(p, "hugging.healing_hugs");
        if (share > 0) other.heal((float) (share * (other.getMaxHealth() - other.getHealth())));
    }

    /** Licking: a lick of salt gives back a share of your stamina. */
    public static void licked(ServerPlayer p, BlockState state) {
        double share = ExileSkills.bonus(p, "licking.salt_licks");
        if (share > 0 && state.is(SaltLicks.LICK)) Stamina.restore(p, (float) (share * Stamina.max(p)));
    }

    /** Napping: a night slept through gives back a share of the health you're missing. */
    public static void slept(ServerPlayer p) {
        double share = ExileSkills.bonus(p, "napping.rested");
        if (share > 0) p.heal((float) (share * (p.getMaxHealth() - p.getHealth())));
    }

    /** Allergies: whether the pollen's sneeze comes at all (a trained nose sneezes less). */
    public static boolean sneezes(ServerPlayer p) { return !com.cybersicilian.exile_core.skills.QuirkPerks.honeyed(p) && p.getRandom().nextDouble() >= ExileSkills.bonus(p, "allergies.sneezes"); }

    /** Allergies: a sneeze shoves whatever stands just in front of you. */
    public static void sneezed(ServerPlayer p) {
        com.cybersicilian.exile_core.skills.QuirkPerks.sneezed(p);   // Snot Rocket, Sneeze of Doom
        double shove = ExileSkills.bonus(p, "allergies.sneeze_knockback");
        if (shove <= 0) return;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SNEEZE_REACH), e -> e != p)) {
            Vec3 to = e.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 0 && to.normalize().dot(look) >= SNEEZE_CONE) e.knockback(shove, -look.x, -look.z);
        }
    }
}
