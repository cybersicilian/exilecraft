package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;

/** The whistle brings birds here. Scattered seed leads them to a patch, where a fed flock can cover retreat. */
final class BirdCalls {
    static boolean free(Mob m, ServerPlayer p) {
        return FieldAnimals.bird(m) && FieldAnimals.ours(m, p) && !m.isPassenger() && !m.isVehicle()
                && !m.isLeashed() && !(m instanceof TamableAnimal pet && pet.isOrderedToSit())
                && m.getTarget() == null && !active(m, "scout") && p.hasLineOfSight(m);
    }

    static boolean fed(Mob m, ServerPlayer p) {
        return state(m).hasUUID("fedBy") && Characters.is(p, state(m).getUUID("fedBy"));
    }

    static boolean canCall(ServerPlayer p) {
        return !active(p, "birdCall") && near(p, Mob.class, 24).stream().anyMatch(m -> free(m, p));
    }

    static boolean whistle(ServerPlayer p) {
        if (!NicheActs.real(p) || active(p, "birdCall")) return false;
        boolean heard = false;
        for (Mob bird : near(p, Mob.class, 24)) {
            if (!free(bird, p)) continue;
            if (bird.getNavigation().moveTo(p.getX(), p.getY(), p.getZ(), 1.3)) heard = true;
        }
        if (!heard) return false;
        start(p, "birdCall", 40);
        Cue.burst(p.serverLevel(), p.getEyePosition(), SoundEvents.PARROT_AMBIENT, .8F, 1.3F, ParticleTypes.NOTE, 5);
        credit(p, "birdsong", 3);
        return true;
    }

    static boolean screen(ServerPlayer p, ItemStack feather) {
        if (active(p, "flockCall")) return false;
        var flock = near(p, Mob.class, 18).stream().filter(m -> free(m, p)).toList();
        if (flock.size() < 3 || flock.stream().noneMatch(m -> fed(m, p))) return false;
        boolean covered = false;
        for (Monster foe : near(p, Monster.class, 14)) {
            if (!p.hasLineOfSight(foe) || foe.getType().is(Tags.EntityTypes.BOSSES) || foe.isAlliedTo(p)
                    || !FieldAnimals.ours(foe, p) || flock.stream().noneMatch(m -> m.distanceToSqr(foe) <= 36
                    && m.hasLineOfSight(foe))) continue;
            // Blindness alone does not stop mob AI tracking players.
            start(foe, "murmuration", 100);
            foe.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            foe.setTarget(null);
            foe.getNavigation().stop();
            fx(foe, MobEffects.BLINDNESS, 100);
            fx(foe, MobEffects.MOVEMENT_SLOWDOWN, 100);
            Cue.burst(p.serverLevel(), foe.getEyePosition(), SoundEvents.PARROT_FLY, .7F, .9F, ParticleTypes.CLOUD, 10);
            covered = true;
        }
        if (!covered) return false;
        start(p, "flockCall", 300);
        if (!p.getAbilities().instabuild) feather.shrink(1);
        credit(p, "murmuration", 5);
        return true;
    }

    private static void credit(ServerPlayer p, String key, int amount) {
        ExileXp.awardFirst(p, Skill.named("bird_feeding"), amount, key + ":" + p.level().getDayTime() / 24000L);
    }
}
