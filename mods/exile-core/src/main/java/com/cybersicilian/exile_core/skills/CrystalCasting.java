package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.Stains;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import java.util.EnumSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import static com.cybersicilian.exile_core.skills.ArcanaCraftPerks.*;
import static com.cybersicilian.exile_core.skills.CrystalGrowth.*;
import static com.cybersicilian.exile_core.skills.PerkAction.tag;

final class CrystalCasting {
    static final String SHOT = "exile_shard_shot";
    private CrystalCasting() {}

    static boolean use(ServerPlayer p, ItemStack held) {
        if (held.isEmpty() || p.getCooldowns().isOnCooldown(held.getItem())) return false;
        var data = tag(held);
        var core = data.getCompound(CORE);
        if (!p.isSecondaryUseActive()) {
            if (!core.contains(ONE) || held.getCount() != 1) return false;
            var crystal = stats(core);
            int rays = switch (data.getString(FOCUS_SHAPE_KEY)) {
                case "cone" -> 3;
                case "ring" -> 8;
                default -> 1;
            };
            var before = p.getData(Spellcraft.MASTERY);
            boolean fired = false;
            for (int i = 0; i < crystal.draw(); i++) {
                String key = core.getBoolean("next") && core.contains(TWO) ? TWO : ONE;
                if (i > 0 && !core.contains(TWO)) break;
                var card = ItemStack.parseOptional(p.registryAccess(), core.getCompound(key));
                if (!card.isEmpty()) {
                    fired |= DeckRuntime.page(p, card, rays, rays == 8 ? 360 : 60);
                    core.put(key, card.save(p.registryAccess()));
                }
                core.putBoolean("next", key.equals(ONE));
            }
            CustomData.update(DataComponents.CUSTOM_DATA, held, t -> t.put(CORE, core));
            if (fired) {
                var missing = EnumSet.copyOf(crystal.schools());
                missing.removeIf(s -> p.getData(Spellcraft.MASTERY).marks(s) > before.marks(s));
                Spellcraft.mark(p, missing);
                p.getCooldowns().addCooldown(held.getItem(), 15);
            }
            return true;
        }
        if (!chip(held) || core.contains(ONE) || !ExileSkills.has(p, SHARD_SHOT)) return false;
        var shot = new Snowball(p.serverLevel(), p);
        shot.setItem(held.copyWithCount(1));
        shot.getPersistentData().putString(SHOT, school(held).id());
        shot.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 1.5f, 0.5f);
        if (!p.serverLevel().addFreshEntity(shot)) return false;
        p.getCooldowns().addCooldown(held.getItem(), 15);
        held.consume(1, p);
        ExileXp.awardFirst(p, Skill.ARCANA, 3.0, "shard_shot");
        return true;
    }

    static float shard(ServerPlayer p, LivingEntity target, java.util.Set<School> schools) {
        float damage = 0;
        for (School element : schools) {
            damage += Stains.spellHit(target, element, 4f / schools.size(), p);
            switch (element) {
                case NATURE -> PerkAction.fx(target, net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 40);
                case EVOCATION -> target.knockback(0.5, p.getX() - target.getX(), p.getZ() - target.getZ());
                case ENDER -> PerkAction.fx(target, net.minecraft.world.effect.MobEffects.LEVITATION, 15);
                default -> { } // Other schools apply their stains through spellHit.
            }
        }
        return damage;
    }

    static void impact(ProjectileImpactEvent e) {
        if (!(e.getProjectile() instanceof Snowball ball) || !(ball.getOwner() instanceof ServerPlayer p)
                || p.level() != ball.level() || !ball.getPersistentData().contains(SHOT)) return;
        School school = School.byId(ball.getPersistentData().getString(SHOT)).orElseThrow();
        var core = tag(ball.getItem()).getCompound(CORE);
        var schools = core.isEmpty() ? EnumSet.of(school) : stats(core).schools();
        var hit = e.getRayTraceResult().getLocation();
        e.setCanceled(true);
        ball.discard();
        for (var target : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(hit, hit).inflate(2),
                t -> t.isAlive() && t != p && !t.isAlliedTo(p) && !t.isInvulnerable())) {
            target.hurt(p.damageSources().indirectMagic(ball, p), shard(p,target,schools));
        }
        Spellcraft.mark(p, schools);
        Cue.burst(p.serverLevel(), hit, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8f, 1.4f, ParticleTypes.END_ROD, 12);
    }
}
