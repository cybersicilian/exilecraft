package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.FightUses;
import com.cybersicilian.exile_core.skills.MishapPerks;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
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
 *   <li><b>Friendly Fire</b> passes an evaded arrow hit on to the first enemy behind you.</li>
 *   <li><b>Matador</b> leads a charging enemy into a wall or a second foe.</li>
 *   <li><b>Bullet Time</b> slows nearby enemies and their incoming shots on the first evaded attack per fight.</li>
 * </ul>
 */
public final class DodgePerks {
    public static final String DANCE_PARTNER = "dodging.dance_partner", TAUNT = "dodging.taunt", ROLL_WITH_IT = "resilience.roll_with_it",
            COMBAT_ROLL = "agility.combat_roll", FLIP = "agility.flip", FRIENDLY_FIRE = "dodging.friendly_fire", MATADOR = "dodging.matador",
            BULLET_TIME = "dodging.bullet_time";
    static final double SHOT_REACH = 8, CHARGING = 0.2, SLOW_REACH = 16;
    static final int SLOWED = 40;
    static final float WALL_HARM = 4F;
    static final double CLOSE = 3;
    static final int FLIP_TICKS = 10;
    static final long TAUNT_WINDOW = 100;
    static final int STAGGER = 40;
    static final double BEHIND = 1.5;
    private record Miss(java.util.UUID character, long tick) {}
    private static final java.util.Map<LivingEntity,Miss> MISSES = new java.util.WeakHashMap<>();
    private static final String HIT_AT = com.cybersicilian.exile_core.skills.ResiliencePerks.FREE_ROLL, FLIP_UNTIL = "exile_flip_until";

    private DodgePerks() {}

    public static void install() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, DodgePerks::checkCasting);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DodgePerks::start);
        NeoForge.EVENT_BUS.addListener(DodgePerks::evaded);
        NeoForge.EVENT_BUS.addListener(DodgePerks::landed);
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
        if (e.source().getEntity() instanceof Mob attacker && MishapPerks.hostile(p,attacker)) {
            if (e.source().getDirectEntity() instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)
                    && arrow.getOwner()==attacker && e.amount()>0 && ExileSkills.has(p,FRIENDLY_FIRE)) friendlyFire(p,arrow,e);
            if (ExileSkills.has(p,BULLET_TIME) && FightUses.spend(p,BULLET_TIME)) bulletTime(p);
        }
        if (!(e.source().getDirectEntity() instanceof LivingEntity foe) || foe == p) return;
        if (e.source().getEntity() == foe && !e.source().is(DamageTypeTags.IS_PROJECTILE)
                && ExileSkills.has(p, FLIP)) p.getPersistentData().putLong(FLIP_UNTIL, p.level().getGameTime() + FLIP_TICKS);
        if (!(foe instanceof Mob m) || !MishapPerks.hostile(p,m) || e.source().getEntity()!=foe
                || e.source().is(DamageTypeTags.IS_PROJECTILE) || e.source().is(DamageTypeTags.IS_EXPLOSION)
                || e.source().is(net.minecraft.world.damagesource.DamageTypes.THORNS)
                || p.distanceToSqr(foe)>25 || !p.hasLineOfSight(foe)) return;
        if (ExileSkills.has(p,TAUNT)) taunt(p,foe);
        if (ExileSkills.has(p,MATADOR) && charging(p,m)) matador(p,m);
        if (ExileSkills.has(p,DANCE_PARTNER)) behind(p,m);
    }

    private static void landed(LivingDamageEvent.Post e) {
        if (e.getEntity().level().isClientSide || MISSES.isEmpty() || e.getNewDamage()<=0) return;
        if (e.getSource().getEntity() instanceof LivingEntity attacker) MISSES.remove(attacker);
    }

    static void taunt(ServerPlayer p, LivingEntity foe) {
        if (secondMiss(foe,Characters.id(p),p.level().getGameTime()))
            com.cybersicilian.exile_core.skills.CombatBalance.stagger(foe,STAGGER,3,2);
    }

    static boolean secondMiss(LivingEntity foe, java.util.UUID player, long now) {
        var last = MISSES.put(foe,new Miss(player,now));
        if (last==null || !last.character.equals(player) || now<=last.tick || now-last.tick>TAUNT_WINDOW) return false;
        MISSES.remove(foe);
        return true;
    }

    /** Face the attacker to pass through. A sideways or retreating roll stays under the player's control. */
    private static void behind(ServerPlayer p, Mob foe) {
        if (p.isPassenger() || !foe.onGround() || p.getLookAngle().dot(foe.position().subtract(p.position()).normalize()) < .5) return;
        Vec3 facing = foe.getLookAngle().multiply(1,0,1).normalize();
        if (facing.lengthSqr()<.9) return;
        Vec3 back = foe.position().subtract(facing.scale(BEHIND));
        BlockPos feet = BlockPos.containing(back);
        var l = p.serverLevel();
        if (!l.hasChunkAt(feet) || !l.getWorldBorder().isWithinBounds(feet)
                || !l.getBlockState(feet.below()).isFaceSturdy(l,feet.below(),net.minecraft.core.Direction.UP)
                || !l.getFluidState(feet).isEmpty() || !l.getFluidState(feet.above()).isEmpty()
                || !l.noCollision(p,p.getBoundingBox().move(back.subtract(p.position())))
                || l.getBlockCollisions(p,p.getBoundingBox().deflate(.01).expandTowards(back.subtract(p.position()))).iterator().hasNext()) return;
        p.teleportTo(back.x,back.y,back.z);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getEyePosition());
    }

    private static void bulletTime(ServerPlayer p) {
        var box = p.getBoundingBox().inflate(SLOW_REACH);
        for (Mob m : p.level().getEntitiesOfClass(Mob.class,box,
                m -> MishapPerks.hostile(p,m) && m.distanceToSqr(p)<=SLOW_REACH*SLOW_REACH && p.hasLineOfSight(m))) {
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,SLOWED,4),p);
            m.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN,SLOWED,2),p);
        }
        for (Projectile shot : p.level().getEntitiesOfClass(Projectile.class,box,
                s -> s.getOwner() instanceof Mob owner && MishapPerks.hostile(p,owner)
                        && s.distanceToSqr(p)<=SLOW_REACH*SLOW_REACH && p.hasLineOfSight(s)
                        && s.getDeltaMovement().dot(p.position().subtract(s.position()))>0)) {
            shot.setDeltaMovement(shot.getDeltaMovement().scale(.2));
            shot.hurtMarked = true;
        }
        p.level().playSound(null,p.blockPosition(),SoundEvents.BEACON_DEACTIVATE,SoundSource.PLAYERS,.8F,.5F);
    }

    private static net.minecraft.world.phys.BlockHitResult wall(Entity source, Vec3 start, Vec3 end) {
        return source.level().clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source));
    }

    /** First body before the wall. An ally blocks the line without being selected as a victim. */
    private static LivingEntity first(ServerPlayer p, Vec3 start, Vec3 end) {
        var hit = ProjectileUtil.getEntityHitResult(p,start,end,new AABB(start,end).inflate(1),
                t -> t instanceof LivingEntity && t.isPickable() && !t.isSpectator() && t.isAlive(),start.distanceToSqr(end));
        return hit==null ? null : (LivingEntity)hit.getEntity();
    }

    private static void friendlyFire(ServerPlayer p, AbstractArrow arrow, PlayerRollEvent.Evaded dodge) {
        Vec3 line = arrow.getDeltaMovement().normalize();
        if (line.lengthSqr()==0 || arrow.isRemoved()) return;
        Vec3 from = p.getBoundingBox().getCenter();
        Vec3 end = wall(p,from,from.add(line.scale(SHOT_REACH))).getLocation();
        if (!(first(p,from,end) instanceof Mob behind) || behind==arrow.getOwner() || !MishapPerks.hostile(p,behind)) return;
        // The original incoming damage has already been cancelled. Transfer that one hit, before slowing other shots.
        arrow.discard();
        behind.hurt(dodge.source(),dodge.amount());
    }

    private static boolean charging(ServerPlayer p, Mob bull) {
        Vec3 travel = bull.getDeltaMovement().multiply(1,0,1);
        Vec3 toward = p.position().subtract(bull.position()).multiply(1,0,1);
        return travel.length() > CHARGING && travel.normalize().dot(toward.normalize()) > .75;
    }

    private static void matador(ServerPlayer p, Mob bull) {
        Vec3 dir = p.position().subtract(bull.position()).multiply(1,0,1).normalize();
        Vec3 from = p.getBoundingBox().getCenter();
        var stop = wall(p,from,from.add(dir.scale(2)));
        LivingEntity struck = first(p,from,stop.getLocation());
        if (struck!=null && (!(struck instanceof Mob m) || m==bull || !MishapPerks.hostile(p,m))) return;
        bull.setDeltaMovement(dir.scale(.9).add(0,.1,0));
        bull.hurtMarked = true;
        if (struck!=null) {
            var damage = bull.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage!=null) struck.hurt(p.damageSources().mobAttack(bull),(float)damage.getValue());
        } else if (stop.getType()==HitResult.Type.BLOCK) {
            bull.hurt(p.damageSources().flyIntoWall(),WALL_HARM);
            bull.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,SLOWED,5),p);
            p.level().playSound(null,stop.getBlockPos(),SoundEvents.ANVIL_LAND,SoundSource.HOSTILE,.6F,.6F);
        }
    }
}
