package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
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
 * The vampire's perks (#2421, #1821), for a player in the vampire form ({@link Vampire}):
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
 *   <li><b>Blood Sense</b>: wounded creatures with blood within 16 blocks show private crimson wound pulses scaled to
 *       how badly they are hurt.</li>
 *   <li><b>Wall Crawl</b>: at night, pressing against a wall clings (crouched) or climbs upward cleanly.</li>
 *   <li><b>Shroud</b>: under a hat or hood, open daytime sun only weakens you instead of burning you (both native and
 *       Vampirism-bridged).</li>
 *   <li><b>Master of the House</b>: feeding a thrall inside or near your claimed home posts it as a standing guard
 *       that defends the house while you are away.</li>
 * </ul>
 * Bosses are never mesmerized, enthralled or hidden from.
 */
public final class VampirePerks {
    public static final String MESMERIZE = "vampire.mesmerize", HEMORRHAGE = "vampire.hemorrhage",
            SANGUINE_TIDE = "vampire.sanguine_tide", LORD_OF_NIGHT = "vampire.lord_of_night",
            ENTHRALL = "vampire.enthrall", BLOOD_BOND = "vampire.blood_bond", COMMAND = "vampire.command",
            CRIMSON_LASH = "vampire.crimson_lash", BLOOD_WARD = "vampire.blood_ward",
            BLOOD_SENSE = "vampire.blood_sense", WALL_CRAWL = "vampire.wall_crawl",
            SHROUD = "vampire.shroud", MASTER_OF_THE_HOUSE = "vampire.master_of_the_house";
    static final double LASH = 6, LASH_DOT = 0.97, BLOOD_REACH = 16, HOME_GUARD_REACH = 16;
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

    /** Wall Crawl every tick at night; Mesmerize, Blood Sense, and Shroud once a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !vampire(p)) return;
        if (p.horizontalCollision && !p.isInWater() && !p.onClimbable()
                && LocalSky.isNightAt(p.level(), p.blockPosition()) && ExileSkills.has(p, WALL_CRAWL)) {
            Vec3 v = p.getDeltaMovement();
            double vy = p.isShiftKeyDown() ? 0.0 : 0.22;
            if (v.y < vy) {
                p.setDeltaMovement(v.x, vy, v.z);
                p.hurtMarked = true;
            }
            p.resetFallDistance();
        }
        if (p.tickCount % 20 != 0) return;
        if (Vampire.shrouded(p) && Vampire.underSun(p)) {
            if (p.isOnFire()) p.clearFire();
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
        }
        if (ExileSkills.has(p, BLOOD_SENSE)) senseBlood(p);
        if (!ExileSkills.has(p, MESMERIZE)) return;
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

    /** Blood Sense: private crimson wound pulses over every hurt creature with blood within 16 blocks. */
    static void senseBlood(ServerPlayer p) {
        for (LivingEntity o : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(BLOOD_REACH),
                o -> o != p && Vampire.drinkable(o) && o.getHealth() < o.getMaxHealth())) {
            float missing = 1.0f - (o.getHealth() / Math.max(1.0f, o.getMaxHealth()));
            int pips = Math.max(1, Math.min(5, Math.round(missing * 5.0f)));
            p.serverLevel().sendParticles(p, ParticleTypes.DAMAGE_INDICATOR, true, o.getX(), o.getY(0.75), o.getZ(),
                    pips, 0.25, 0.25, 0.25, 0);
            if (missing >= 0.5f) {
                p.serverLevel().sendParticles(p, ParticleTypes.CRIMSON_SPORE, true, o.getX(), o.getY(0.5), o.getZ(),
                        2, 0.2, 0.3, 0.2, 0);
            }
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

    /** Enthrall, Blood Bond, and Master of the House, after a feed. */
    private static void thrall(ServerPlayer p, LivingEntity target) {
        if (!(target instanceof Mob m) || !m.isAlive() || m.getType().is(Tags.EntityTypes.BOSSES) || !NicheActs.real(p)) return;
        long now = p.level().getGameTime(), dawn = now + DAY - Math.floorMod(p.level().getDayTime(), DAY);
        if (Servants.servantOf(m, p)) {
            if (Servants.THRALL.equals(Servants.kind(m)) && ExileSkills.has(p, BLOOD_BOND)) Servants.extend(m, dawn + DAY);
            postAtHome(p, m);
        } else if (!Servants.isServant(m) && ExileSkills.has(p, ENTHRALL) && Servants.bind(m, p, Servants.THRALL, dawn)) {
            p.serverLevel().sendParticles(ParticleTypes.HEART, m.getX(), m.getY(1.1), m.getZ(), 3, 0.3, 0.2, 0.3, 0);
            postAtHome(p, m);
        }
    }

    /** Master of the House: a thrall bound or fed inside/near your claimed home stays posted to guard it while you're away. */
    public static boolean postAtHome(ServerPlayer p, Mob m) {
        if (!ExileSkills.has(p, MASTER_OF_THE_HOUSE) || !Servants.servantOf(m, p)) return false;
        Optional<BlockPos> bed = Houses.homeBed(p, p.level().dimension());
        boolean atHome = Houses.inHome(p, m.blockPosition())
                || (bed.isPresent() && m.blockPosition().closerThan(bed.get(), HOME_GUARD_REACH));
        if (!atHome) return false;
        BlockPos post = m.blockPosition().immutable();
        if (!Servants.guard(m, p, post)) return false;
        p.serverLevel().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, m.getX(), m.getY(1.0), m.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
        return true;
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
