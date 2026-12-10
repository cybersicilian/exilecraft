package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The vampire's perks (#2421), for a player in the vampire form ({@link Vampire}):
 * <ul>
 *   <li><b>Mesmerize</b>: a creature you look straight at within 8 blocks stops, forgets its mark and stares back.</li>
 *   <li><b>Hemorrhage</b>: a creature you've fed from bleeds when you strike it (Monster Expansion's bleeding where it
 *       is loaded, else a wound that withers).</li>
 *   <li><b>Sanguine Tide</b>: one feed drinks from every creature with blood within 3 blocks.</li>
 *   <li><b>Lord of Night</b>: at night nothing takes you as its mark until you strike; a blow shows you for ten
 *       seconds.</li>
 *   <li><b>Enthrall</b>: a creature you've fed from (not a boss) follows you as your thrall ({@link Servants}) until
 *       dawn.</li>
 *   <li><b>Blood Bond</b>: feeding from your thrall keeps it bound through the coming day, to the dawn after.</li>
 *   <li><b>Command</b>: your thralls go for whatever you strike, and whatever strikes you.</li>
 *   <li><b>Crimson Lash</b>: crouch and use an empty hand at nothing: you feed from the creature you look at within
 *       6 blocks, through a lash of blood.</li>
 *   <li><b>Blood Ward</b>: the same, with no creature in your eye: two hearts of your own blood become a four-heart
 *       shield for thirty seconds, once every ten.</li>
 * </ul>
 * Bosses are never mesmerized, enthralled or hidden from.
 */
public final class VampirePerks {
    public static final String MESMERIZE = "vampire.mesmerize", HEMORRHAGE = "vampire.hemorrhage",
            SANGUINE_TIDE = "vampire.sanguine_tide", LORD_OF_NIGHT = "vampire.lord_of_night",
            ENTHRALL = "vampire.enthrall", BLOOD_BOND = "vampire.blood_bond", COMMAND = "vampire.command",
            CRIMSON_LASH = "vampire.crimson_lash", BLOOD_WARD = "vampire.blood_ward";
    static final double LASH = 6, LASH_DOT = 0.97;
    static final int WARD_TICKS = 600, WARD_EVERY = 200, WARD_LEVEL = 1;
    static final float WARD_COST = 4F;
    static final long DAY = 24000L;
    static final double GAZE = 8, GAZE_DOT = 0.985, TIDE = 3;
    static final int STARE = 30, BLEED = 100, SEEN = 200;
    private static final String FED_BY = "exile_fed_by", STRUCK = "exile_vampire_struck";
    private static final ResourceLocation BLEEDING = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "bleeding");

    private VampirePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(VampirePerks::onTick);
        NeoForge.EVENT_BUS.addListener(VampirePerks::onHit);
        NeoForge.EVENT_BUS.addListener(VampirePerks::onTarget);
    }

    private static boolean vampire(ServerPlayer p) {
        return Forms.has(p, Vampire.FORM) && NicheActs.real(p);
    }

    /**
     * Called by {@link Vampire} after a feed from {@code target}: it is marked as fed from (Hemorrhage), and with
     * Sanguine Tide the drink is shared out over every creature with blood round it. {@code drinkable} is the form's test.
     */
    public static void fed(ServerPlayer p, LivingEntity target, float damage, float heal, Predicate<LivingEntity> drinkable) {
        target.getPersistentData().putUUID(FED_BY, p.getUUID());
        QuirkPerks.drunkFrom(p, target);   // Rotproof's Sour Blood
        thrall(p, target);
        if (!ExileSkills.has(p, SANGUINE_TIDE)) return;
        for (LivingEntity other : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TIDE),
                o -> o != target && o != p && drinkable.test(o))) {
            other.hurt(p.damageSources().playerAttack(p), damage);
            other.getPersistentData().putUUID(FED_BY, p.getUUID());
            p.heal(heal);
            p.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR, other.getX(), other.getY(0.6), other.getZ(), 3, 0.2, 0.2, 0.2, 0);
        }
    }

    /** Mesmerize, once a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !vampire(p) || !ExileSkills.has(p, MESMERIZE)) return;
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(GAZE), m -> m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES))) {
            Vec3 to = m.getEyePosition().subtract(eye);
            if (to.lengthSqr() > GAZE * GAZE || to.normalize().dot(look) < GAZE_DOT || !p.hasLineOfSight(m)) continue;
            m.setTarget(null);
            m.getNavigation().stop();
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STARE, 9), p);
            m.getLookControl().setLookAt(p, 30F, 30F);
        }
    }

    /** Hemorrhage, and the blow that shows a Lord of Night. */
    private static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || !vampire(p)) return;
        p.getPersistentData().putLong(STRUCK, p.level().getGameTime());
        LivingEntity foe = e.getEntity();
        var data = foe.getPersistentData();
        if (!data.hasUUID(FED_BY) || !data.getUUID(FED_BY).equals(p.getUUID()) || !ExileSkills.has(p, HEMORRHAGE)) return;
        var bleed = BuiltInRegistries.MOB_EFFECT.getHolder(BLEEDING);
        foe.addEffect(bleed.<MobEffectInstance>map(h -> new MobEffectInstance(h, BLEED, 0))
                .orElseGet(() -> new MobEffectInstance(MobEffects.WITHER, BLEED, 0)), p);
    }

    /** Lord of Night: a fresh mark at night doesn't take, unless the vampire has struck lately. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || e.getEntity().getType().is(Tags.EntityTypes.BOSSES)
                || !LocalSky.isNightAt(p.level(), p.blockPosition()) || !vampire(p) || !ExileSkills.has(p, LORD_OF_NIGHT)) return;
        var data = p.getPersistentData();
        if (data.contains(STRUCK) && p.level().getGameTime() - data.getLong(STRUCK) < SEEN) return;
        e.setCanceled(true);
    }

    /** Enthrall and Blood Bond, after a feed. */
    private static void thrall(ServerPlayer p, LivingEntity target) {
        if (!(target instanceof Mob m) || !m.isAlive() || m.getType().is(Tags.EntityTypes.BOSSES) || !NicheActs.real(p)) return;
        long now = p.level().getGameTime(), dawn = now + DAY - Math.floorMod(p.level().getDayTime(), DAY);
        if (Servants.servantOf(m, p)) {
            if (Servants.THRALL.equals(Servants.kind(m)) && ExileSkills.has(p, BLOOD_BOND)) Servants.extend(m, dawn + DAY);
        } else if (!Servants.isServant(m) && ExileSkills.has(p, ENTHRALL) && Servants.bind(m, p, Servants.THRALL, dawn)) {
            p.serverLevel().sendParticles(ParticleTypes.HEART, m.getX(), m.getY(1.1), m.getZ(), 3, 0.3, 0.2, 0.3, 0);
        }
    }

    /** Crimson Lash or Blood Ward, from the empty-handed crouch-use relay ({@code StrikeVerbs}). */
    public static void gesture(ServerPlayer p) {
        if (!vampire(p) || !p.isAlive()) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        if (ExileSkills.has(p, CRIMSON_LASH)) {
            LivingEntity mark = null;
            double best = 0;
            for (LivingEntity o : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(LASH),
                    o -> o != p && Vampire.drinkable(o) && p.hasLineOfSight(o))) {
                Vec3 to = o.getEyePosition().subtract(eye);
                double dot = to.normalize().dot(look);
                if (to.lengthSqr() <= LASH * LASH && dot >= LASH_DOT && dot > best) {
                    best = dot;
                    mark = o;
                }
            }
            if (mark != null) {
                Vec3 b = mark.getEyePosition();
                for (int i = 1; i < 12; i++) {
                    Vec3 at = eye.lerp(b, i / 12.0);
                    p.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                }
                Vampire.feed(p, mark);
                return;
            }
        }
        if (!ExileSkills.has(p, BLOOD_WARD) || p.getHealth() <= WARD_COST || !NicheActs.rationed(p, "blood_ward", WARD_EVERY)) return;
        p.hurt(p.damageSources().magic(), WARD_COST);
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, WARD_TICKS, WARD_LEVEL), p);
        p.serverLevel().sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY(0.6), p.getZ(), 10, 0.4, 0.5, 0.4, 0.05);
    }
}
