package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.saksolm.monsterexpansion.api.PlayerRollEvent;

/**
 * Perks on the pack's one dodge, Monster Expansion's roll (#2421, {@link OneDodge}):
 * <ul>
 *   <li><b>Dodging's Dance Partner</b>: roll through a foe's swing and you come up behind it.</li>
 *   <li><b>Dodging's Taunt</b>: a foe whose blows your rolls evade twice within five seconds staggers itself (slowed
 *       and weakened for two seconds).</li>
 *   <li><b>Resilience's Roll With It</b>: after a hit lands on you, your next roll costs nothing.</li>
 *   <li><b>Agility's Combat Roll</b>: a roll begun with a foe that's after you within 3 blocks is untouchable twice as
 *       long.</li>
 *   <li><b>Agility's Flip</b>: a roll that evades a blow leaves you untouchable for half a second more as you come up.</li>
 *   <li><b>Dodging's Friendly Fire</b>: a shot your roll evades flies on into the nearest creature behind you (not its
 *       shooter), within 8 blocks of its line.</li>
 *   <li><b>Dodging's Matador</b>: roll aside from a foe coming at you fast and it carries on into whatever is behind you:
 *       a wall stuns and hurts it, a creature takes its blow.</li>
 *   <li><b>Dodging's Bullet Time</b>: once a fight, the first roll that evades a blow slows everything within 16 blocks
 *       for two seconds, shots in the air too.</li>
 * </ul>
 */
public final class DodgePerks {
    public static final String DANCE_PARTNER = "dodging.dance_partner", TAUNT = "dodging.taunt", ROLL_WITH_IT = "resilience.roll_with_it",
            COMBAT_ROLL = "agility.combat_roll", FLIP = "agility.flip", FRIENDLY_FIRE = "dodging.friendly_fire", MATADOR = "dodging.matador",
            BULLET_TIME = "dodging.bullet_time";
    static final double SHOT_REACH = 8, CHARGING = 0.2, SLOW_REACH = 16;
    static final int SLOWED = 40, FIGHT = 1200;
    static final float WALL_HARM = 4F, SHOT_HARM = 4F;
    static final double CLOSE = 3;
    static final int FLIP_TICKS = 10;
    static final long TAUNT_WINDOW = 100;
    static final int STAGGER = 40;
    static final double BEHIND = 1.5;
    private static final String MISSES = "exile_taunt_misses", MISSED_AT = "exile_taunt_at", HIT_AT = com.cybersicilian.exile_core.skills.ResiliencePerks.FREE_ROLL, FLIP_UNTIL = "exile_flip_until";

    private DodgePerks() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, DodgePerks::checkCasting);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DodgePerks::start);
        NeoForge.EVENT_BUS.addListener(DodgePerks::evaded);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DodgePerks::flipped);
    }

    /** Flip follows the roll’s damage exceptions and exclusive end tick. */
    private static void checkCasting(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        var roll = p.getCapability(net.saksolm.monsterexpansion.capabilities.ModCapabilities.ROLL_DATA);
        if (roll == null || !roll.isRolling()) return;
        if (com.cybersicilian.exile_core.combat.ParryWindow.guard(e.getItemStack())) {
            if (!ExileSkills.has(p, "sentinel.shield_up")) e.setCanceled(true);
        } else if (com.cybersicilian.exile_core.spellcraft.deck.CastHandling.focus(e.getItemStack())
                && !ExileSkills.has(p,"channeling.storm_within")) e.setCanceled(true);
    }

    static void flipped(LivingIncomingDamageEvent e) {
        if (!e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && e.getEntity() instanceof ServerPlayer p
                && p.getPersistentData().contains(FLIP_UNTIL) && p.level().getGameTime() < p.getPersistentData().getLong(FLIP_UNTIL)) {
            e.setCanceled(true);
        }
    }

    static void start(PlayerRollEvent.Start e) {
        ServerPlayer p = e.getEntity();
        if (NicheActs.real(p) && ExileSkills.has(p, COMBAT_ROLL) && !p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                p.getBoundingBox().inflate(CLOSE), m -> m.getTarget() == p && m.isAlive()).isEmpty()) {
            e.setIframeTicks(e.iframeTicks() * 2);
        }
    }

    static boolean freeRoll(ServerPlayer p) {
        return p.getPersistentData().contains(HIT_AT) && ExileSkills.has(p, ROLL_WITH_IT);
    }

    static boolean spendFreeRoll(ServerPlayer p) {
        if (!freeRoll(p)) return false;
        p.getPersistentData().remove(HIT_AT);
        return true;
    }

    static void evaded(PlayerRollEvent.Evaded e) {
        ServerPlayer p = e.getEntity();
        if (!NicheActs.real(p)) return;
        if (ExileSkills.has(p, BULLET_TIME) && NicheActs.rationed(p, "bullet_time", FIGHT)) bulletTime(p);
        if (e.source().getDirectEntity() instanceof Projectile shot && ExileSkills.has(p, FRIENDLY_FIRE)) friendlyFire(p, shot);
        if (e.source().getDirectEntity() instanceof Mob bull && !bull.getType().is(Tags.EntityTypes.BOSSES)
                && bull.getDeltaMovement().horizontalDistance() > CHARGING && ExileSkills.has(p, MATADOR)) matador(p, bull);
        if (!(e.source().getDirectEntity() instanceof LivingEntity foe) || foe == p) return;
        if (e.source().getEntity() == foe && !e.source().is(DamageTypeTags.IS_PROJECTILE)
                && ExileSkills.has(p, FLIP)) p.getPersistentData().putLong(FLIP_UNTIL, p.level().getGameTime() + FLIP_TICKS);
        if (foe.getType().is(Tags.EntityTypes.BOSSES)) return;
        if (ExileSkills.has(p, TAUNT)) taunt(p, foe);
        if (ExileSkills.has(p, DANCE_PARTNER)) {
            Vec3 back = foe.position().subtract(foe.getLookAngle().multiply(1, 0, 1).normalize().scale(BEHIND));
            if (p.level().noCollision(p, p.getBoundingBox().move(back.subtract(p.position())))) {
                p.teleportTo(back.x, foe.getY(), back.z);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getEyePosition());
            }
        }
    }

    private static void taunt(ServerPlayer p, LivingEntity foe) {
        var data = foe.getPersistentData();
        long now = p.level().getGameTime();
        int misses = data.contains(MISSED_AT) && now - data.getLong(MISSED_AT) <= TAUNT_WINDOW ? data.getInt(MISSES) + 1 : 1;
        data.putLong(MISSED_AT, now);
        if (misses < 2) {
            data.putInt(MISSES, misses);
            return;
        }
        data.remove(MISSES);
        com.cybersicilian.exile_core.skills.CombatBalance.stagger(foe, STAGGER, 3, 2);
    }

    /** Bullet Time: everything near slows for two seconds, and shots in flight lose most of their speed. */
    private static void bulletTime(ServerPlayer p) {
        var box = p.getBoundingBox().inflate(SLOW_REACH);
        for (LivingEntity o : p.level().getEntitiesOfClass(LivingEntity.class, box, o -> o != p && o.isAlive() && !(o instanceof Player))) {
            o.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWED, 4), p);
            o.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, SLOWED, 2), p);
        }
        for (Projectile shot : p.level().getEntitiesOfClass(Projectile.class, box, s -> s.getOwner() != p)) {
            shot.setDeltaMovement(shot.getDeltaMovement().scale(0.2));
            shot.hurtMarked = true;
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 0.5F);
    }

    /** Friendly Fire: the nearest creature behind the player, along the shot's line, takes it. */
    private static void friendlyFire(ServerPlayer p, Projectile shot) {
        Vec3 line = shot.getDeltaMovement().normalize();
        if (line.lengthSqr() == 0) return;
        Entity shooter = shot.getOwner();
        Mob behind = null;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SHOT_REACH), m -> m.isAlive() && m != shooter)) {
            Vec3 to = m.getBoundingBox().getCenter().subtract(p.getEyePosition());
            double along = to.dot(line);
            if (along <= 0 || to.subtract(line.scale(along)).length() > 1.5) continue;
            if (behind == null || m.distanceToSqr(p) < behind.distanceToSqr(p)) behind = m;
        }
        if (behind == null) return;
        float harm = shot instanceof AbstractArrow arrow ? (float) (arrow.getBaseDamage() * shot.getDeltaMovement().length()) : SHOT_HARM;
        behind.hurt(p.damageSources().mobProjectile(shot, shooter instanceof LivingEntity l ? l : null), Math.max(1F, harm));
    }

    /** Matador: the charging foe runs on past the player into what stands behind them. */
    private static void matador(ServerPlayer p, Mob bull) {
        Vec3 dir = p.position().subtract(bull.position()).multiply(1, 0, 1).normalize();
        Vec3 past = p.position().add(dir.scale(1.5));
        BlockPos wall = BlockPos.containing(past.x, p.getY() + 0.5, past.z);
        LivingEntity struck = p.level().getEntitiesOfClass(LivingEntity.class, new AABB(past, past).inflate(1, 1, 1),
                o -> o != p && o != bull && o.isAlive()).stream().findFirst().orElse(null);
        bull.setDeltaMovement(dir.scale(0.9).add(0, 0.1, 0));
        bull.hurtMarked = true;
        if (struck != null) {
            struck.hurt(p.level().damageSources().mobAttack(bull), (float) bull.getAttributeValue(Attributes.ATTACK_DAMAGE));
        } else if (p.level().getBlockState(wall).isCollisionShapeFullBlock(p.level(), wall)) {
            bull.hurt(p.level().damageSources().flyIntoWall(), WALL_HARM);
            bull.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWED, 5), p);
            p.level().playSound(null, wall, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6F, 0.6F);
        }
    }
}
