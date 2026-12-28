package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The verbs and prices of peoples that are neither a body's nor a fight's alone ({@link CharacterVerbs} names the rest). */
final class PeopleVerbs {
    /** Umvuthana: crouched still in daylight, you and everyone near heal. */
    static final String SUN_DANCE = "sun_dance";
    /** Piglin: sprinting into a foe gores it. */
    static final String TUSKS = "tusks";
    /** Endling: sneak and use an empty hand to blink where you look. */
    static final String BLINK = "blink";
    /** Illager: blows finish a common foe left under a fifth of its health. */
    static final String FINISHER = "finisher";
    /** Myrmid: the mandibles harden, to iron and to diamond, as the character levels. */
    static final String IRON_MANDIBLES = "mandibles_iron", DIAMOND_MANDIBLES = "mandibles_diamond";
    /** Starborn: blows throw this body twice as far. */
    static final String LIGHT_THROWN = "light_thrown";
    /** Shardborn: above half Resonance this body glows and is seen from twice as far. */
    static final String LIT_WITHIN = "lit_within";
    /** Torfolk: no animal carries this body. */
    static final String TOO_BIG = "too_big";
    /** Scentfolk: thunder overhead slows and weakens, out from under a roof. */
    static final String THUNDER_SHY = "thunder_shy";

    static final int DANCE_TICKS = 20 * 6, GORE_EVERY = 20 * 8, BLINK_EVERY = 20 * 30, IRON_AT = 15, DIAMOND_AT = 35;
    static final double DANCE_RANGE = 6, BLINK_REACH = 10, LIT_SEEN = 2, LIT_ABOVE = 0.5, THROWN = 2, GORE_PUSH = 1.4;
    static final float DANCE_HEALS = 1f, GORE_HARM = 4f, FINISH_UNDER = 0.15f;

    private static final Set<UUID> LIT = ConcurrentHashMap.newKeySet();
    /** A finishing blow is landing: what outlives it is not finished again by its own finish. */
    private boolean finishing;

    static void tick(ServerPlayer p) {
        if (Characters.has(p, SUN_DANCE) && p.tickCount % DANCE_TICKS == 0 && CharacterVerbs.still(p) && CharacterVerbs.underOpenDay(p)) dance(p);
        if (Characters.has(p, THUNDER_SHY) && p.level().canSeeSky(p.blockPosition().above()) && Sky.thunderingNear(p.level(), p.blockPosition())) {
            CharacterVerbs.sap(p, true);
        }
        int cap = ResonancePool.capacity(p);
        if (Characters.has(p, LIT_WITHIN) && cap > 0 && ResonancePool.amount(p) > cap * LIT_ABOVE) {
            LIT.add(p.getUUID());
            Cue.motes(p.serverLevel(), p.position().add(0, 1, 0), ParticleTypes.END_ROD, 3, 0.4);
        } else {
            LIT.remove(p.getUUID());
        }
    }

    /** How much further this body is seen for what it is carrying inside. */
    static boolean lit(Player p) { return LIT.contains(p.getUUID()); }

    /** The verbs a body has grown into, added to those it was made with. */
    static Set<String> grown(ServerPlayer p, Set<String> verbs) {
        if (!verbs.contains(CharacterVerbs.MANDIBLES)) return verbs;
        int level = ExileXp.of(p).progress().characterLevel();
        if (level < IRON_AT) return verbs;
        Set<String> out = new HashSet<>(verbs);
        out.add(level < DIAMOND_AT ? IRON_MANDIBLES : DIAMOND_MANDIBLES);
        return Set.copyOf(out);
    }

    private static void dance(ServerPlayer p) {
        for (ServerPlayer near : p.serverLevel().players()) {
            if (near.distanceTo(p) > DANCE_RANGE || !near.isAlive() || ExileBody.unhurtTicks(near) < 20 * 5
                    || Characters.has(near, CharacterVerbs.UNMENDABLE)) continue;
            if (ExileBody.knit(near, DANCE_HEALS) > 0) Cue.motes(p.serverLevel(), near.position().add(0, 1.6, 0), ParticleTypes.WAX_ON, 4, 0.3);
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isSprinting() || p.tickCount % 2 != 0) return;
        if (!Characters.has(p, TUSKS) || p.isPassenger() || !StrikeVerbs.ready(p, TUSKS)) return;
        Vec3 ahead = p.getLookAngle().multiply(1, 0, 1).normalize().scale(0.7);
        for (LivingEntity l : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().move(ahead).inflate(0.2, 0, 0.2),
                l -> l != p && l.isAlive() && (l instanceof Enemy || l instanceof Mob m && m.getTarget() == p) && !l.isAlliedTo(p))) {
            StrikeVerbs.spend(p, TUSKS, GORE_EVERY);
            l.hurt(p.damageSources().playerAttack(p), GORE_HARM);
            l.knockback(GORE_PUSH, -ahead.x, -ahead.z);
            p.level().playSound(null, p.blockPosition(), SoundEvents.GOAT_RAM_IMPACT, SoundSource.PLAYERS, 1f, 0.8f);
            return;
        }
    }

    @SubscribeEvent
    public void onHit(LivingDamageEvent.Post e) {
        LivingEntity struck = e.getEntity();
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || !Characters.has(p, FINISHER)) return;
        if (e.getNewDamage() <= 0 || !struck.isAlive() || struck instanceof Player || struck.getType().is(Tags.EntityTypes.BOSSES)) return;
        if (struck.getHealth() > struck.getMaxHealth() * FINISH_UNDER) return;
        if (finishing) return;
        finishing = true;
        try {
            struck.invulnerableTime = 0;
            struck.hurt(p.damageSources().playerAttack(p), struck.getMaxHealth() * 10);
        } finally {
            finishing = false;
        }
        Cue.burst(p.serverLevel(), struck.position().add(0, 1, 0), SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.6f, ParticleTypes.CRIT, 10);
    }

    @SubscribeEvent
    public void onKnockBack(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Characters.has(p, LIGHT_THROWN)) e.setStrength((float) (e.getStrength() * THROWN));
    }

    @SubscribeEvent
    public void onMount(EntityMountEvent e) {
        if (!e.isMounting() || !(e.getEntityMounting() instanceof Player p) || !Characters.has(p, TOO_BIG)) return;
        // A foe's grip holds even the biggest: it is seated on, but it doesn't carry.
        if (!(e.getEntityBeingMounted() instanceof LivingEntity) || e.getEntityBeingMounted() instanceof Enemy) return;
        e.setCanceled(true);
        if (p instanceof ServerPlayer sp) Cue.no(sp, e.getEntityBeingMounted(), Why.TURNED);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { LIT.remove(e.getEntity().getUUID()); }

    /** Where the look ends, ten blocks off at most, or as near it as the body fits. */
    static void blink(ServerPlayer p) {
        if (!StrikeVerbs.ready(p, BLINK)) {
            Cue.no(p, Why.TIME);
            return;
        }
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Vec3 end = level.clip(new ClipContext(eye, eye.add(look.scale(BLINK_REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        double far = end.distanceTo(eye);
        for (double d = far; d >= 1.5; d -= 0.5) {
            Vec3 to = eye.add(look.scale(d)).subtract(0, p.getEyeHeight(), 0);
            AABB body = p.getBoundingBox().move(to.subtract(p.position()));
            if (!level.noCollision(p, body)) {
                to = to.add(0, p.getEyeHeight() / 2, 0);   // a floor under the far end: stand on it
                if (!level.noCollision(p, body.move(0, p.getEyeHeight() / 2, 0))) continue;
            }
            StrikeVerbs.spend(p, BLINK, BLINK_EVERY);
            Cue.burst(level, p.position().add(0, 1, 0), SoundEvents.ENDERMAN_TELEPORT, 1f, 1f, ParticleTypes.PORTAL, 24);
            p.teleportTo(to.x, to.y, to.z);
            p.resetFallDistance();
            Cue.burst(level, to.add(0, 1, 0), SoundEvents.ENDERMAN_TELEPORT, 1f, 1f, ParticleTypes.PORTAL, 24);
            return;
        }
        Cue.no(p, Why.PLACE);
    }
}
