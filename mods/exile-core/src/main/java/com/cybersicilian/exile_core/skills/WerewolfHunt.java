package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Werewolf;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * The werewolf's hunting perks (#2421), Scent Trail and Pounce work in either shape:
 * <ul>
 *   <li><b>Scent Trail</b>: the last creature you hit leaves tracks for two minutes, its last ten steps a few seconds
 *       apart, seen by you alone from any distance.</li>
 *   <li><b>Pounce</b>: a sprinting jump that lands on a foe strikes it for half again your blow and bowls it over.</li>
 *   <li><b>Run Them Down</b>: a creature within 16 blocks running from you (farther each second, not after you) is
 *       slowed.</li>
 *   <li><b>Moonsworn</b>: use an empty hand on a crouching friend and your bite passes the curse to them.</li>
 *   <li><b>Lord of the Hunt</b>: the wolves you've tamed within 24 blocks share your beast's strength and speed.</li>
 *   <li><b>Silverscar</b> (any time): once a silver wound has struck you and you live, silver bites you no harder than
 *       anyone.</li>
 * </ul>
 */
public final class WerewolfHunt {
    public static final String SCENT = "werewolf.scent_trail", POUNCE = "werewolf.pounce", RUN_DOWN = "werewolf.run_them_down",
            MOONSWORN = "werewolf.moonsworn", LORD = "werewolf.lord_of_the_hunt", SILVERSCAR = "werewolf.silverscar";
    static final int SCENT_TICKS = 2400, STEPS = 10, STEP_EVERY = 60, HOLD = 60, POUNCE_GAP = 20;
    static final double CHASE = 16, PACK = 24;
    static final float POUNCE_SHARE = 1.5F;
    /** Silver oil marks the game time of its bite here ({@code OilVerbs}); a werewolf who outlives it scars. */
    public static final String SILVER_STRUCK = "exile_silver_struck", SCARRED = "exile_silverscar";
    private static final DustParticleOptions TRACK = new DustParticleOptions(new Vector3f(0.45F, 0.1F, 0.08F), 1.2F);

    private record Scent(LivingEntity quarry, long until, Deque<Vec3> steps) {}

    private static final Map<UUID, Scent> SCENTS = new ConcurrentHashMap<>();
    /** Pounce: who left the ground at a sprint. */
    private static final Map<UUID, Boolean> LEAPING = new ConcurrentHashMap<>();
    /** Run Them Down: each creature's distance from the beast a second ago. */
    private static final Map<LivingEntity, Double> GAP = new WeakHashMap<>();

    private WerewolfHunt() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(WerewolfHunt::onHit);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.isSprinting() && NicheActs.real(p)
                    && Forms.has(p, Werewolf.FORM) && ExileSkills.has(p, POUNCE)) LEAPING.put(p.getUUID(), true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> {
            SCENTS.remove(e.getEntity().getUUID());
            LEAPING.remove(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener(WerewolfHunt::onTick);
        NeoForge.EVENT_BUS.addListener(WerewolfHunt::onUsePlayer);
    }

    private static boolean beast(ServerPlayer p) { return Werewolf.beast(p) && NicheActs.real(p); }

    /** Whether silver has lost its extra bite on this player ({@code Forms.silverBane} asks). */
    public static boolean scarred(ServerPlayer p) { return p.getPersistentData().getBoolean(SCARRED) && ExileSkills.has(p, SILVERSCAR); }

    /** Scent Trail's quarry, and Silverscar. */
    private static void onHit(LivingDamageEvent.Post e) {
        LivingEntity hurt = e.getEntity();
        if (hurt instanceof ServerPlayer p && hurt.isAlive() && p.getPersistentData().getLong(SILVER_STRUCK) == p.level().getGameTime()
                && Forms.has(p, Werewolf.FORM) && ExileSkills.has(p, SILVERSCAR)) {
            p.getPersistentData().putBoolean(SCARRED, true);
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || hurt == p || e.getNewDamage() <= 0
                || !NicheActs.real(p) || !Forms.has(p, Werewolf.FORM) || !ExileSkills.has(p, SCENT)) return;
        Scent old = SCENTS.get(p.getUUID());
        Deque<Vec3> steps = old != null && old.quarry() == hurt ? old.steps() : new ArrayDeque<>();
        if (steps.isEmpty()) steps.addLast(hurt.position());
        SCENTS.put(p.getUUID(), new Scent(hurt, p.level().getGameTime() + SCENT_TICKS, steps));
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (LEAPING.containsKey(p.getUUID())) pounce(p);
        if (p.tickCount % 20 != 0 || !NicheActs.real(p)) return;
        if (SCENTS.containsKey(p.getUUID())) {
            if (Forms.has(p, Werewolf.FORM) && ExileSkills.has(p, SCENT)) trail(p);
            else SCENTS.remove(p.getUUID());
        }
        if (!beast(p)) return;
        if (ExileSkills.has(p, RUN_DOWN)) runDown(p);
        if (ExileSkills.has(p, LORD)) {
            for (Wolf w : p.level().getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(PACK), w -> w.isAlive() && w.isOwnedBy(p))) {
                w.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, HOLD, 0, true, false), p);
                w.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, HOLD, 0, true, false), p);
            }
        }
    }

    private static void pounce(ServerPlayer p) {
        boolean landed = p.onGround();
        if (landed || p.isInWater() || p.isFallFlying() || p.isPassenger() || p.getAbilities().flying) {
            LEAPING.remove(p.getUUID());
            if (!landed || p.isInWater() || p.isPassenger() || p.getAbilities().flying) return;
        }
        if (!landed && p.fallDistance <= 0 || !ExileSkills.has(p, POUNCE) || !Forms.has(p, Werewolf.FORM)) return;
        LivingEntity foe = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.4),
                m -> m != p && m.isAlive() && p.canAttack(m) && p.hasLineOfSight(m) && !m.isAlliedTo(p)
                        && !Servants.servantOf(m, p) && !SentinelPerks.ally(p, m)
                        && (!(m instanceof ServerPlayer q) || p.canHarmPlayer(q))
                        && m.getY() <= p.getY() + 0.25).stream()
                .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
        if (foe == null || !NicheActs.rationed(p, "pounce", POUNCE_GAP)) return;
        LEAPING.remove(p.getUUID());
        if (!foe.hurt(p.damageSources().playerAttack(p), (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * POUNCE_SHARE)) return;
        Vec3 push = foe.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        foe.knockback(0.8, -push.x, -push.z);
        p.level().playSound(null, foe.blockPosition(), SoundEvents.WOLF_GROWL, SoundSource.PLAYERS, 1F, 0.6F);
    }

    /** Scent Trail: a step every three seconds, every step shown each second. */
    private static void trail(ServerPlayer p) {
        Scent s = SCENTS.get(p.getUUID());
        if (s == null) return;
        LivingEntity q = s.quarry();
        if (!q.isAlive() || q.level() != p.level() || p.level().getGameTime() > s.until()) {
            SCENTS.remove(p.getUUID());
            return;
        }
        if (p.tickCount % STEP_EVERY == 0 && s.steps().peekLast().distanceToSqr(q.position()) > 0.25) {
            s.steps().addLast(q.position());
            while (s.steps().size() > STEPS) s.steps().removeFirst();
        }
        for (Vec3 at : s.steps()) p.serverLevel().sendParticles(p, TRACK, true, at.x, at.y + 0.1, at.z, 3, 0.15, 0, 0.15, 0);
    }

    private static void runDown(ServerPlayer p) {
        for (PathfinderMob m : p.level().getEntitiesOfClass(PathfinderMob.class, p.getBoundingBox().inflate(CHASE),
                m -> m.isAlive() && m.getTarget() != p && !m.getType().is(Tags.EntityTypes.BOSSES) && !Servants.servantOf(m, p)
                        && !(m instanceof Wolf w && w.isOwnedBy(p)))) {
            double d = m.distanceTo(p);
            Double was = GAP.put(m, d);
            if (was != null && d > was + 0.5 && m.getNavigation().isInProgress()) {
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HOLD, 1), p);
            }
        }
    }

    /** Moonsworn. */
    private static void onUsePlayer(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
                || !(e.getTarget() instanceof ServerPlayer friend) || !friend.isShiftKeyDown() || !beast(p) || !ExileSkills.has(p, MOONSWORN)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!Forms.afflict(friend, Werewolf.FORM)) return;
        p.level().playSound(null, friend.blockPosition(), SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, 1F, 0.9F);
    }
}
