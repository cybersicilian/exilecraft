package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Lich;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Lich's necromancy and dread (#2421), in the lich form ({@link Lich}). Servants are {@link Servants}; souls are
 * {@link LichSouls}.
 * <ul>
 *   <li><b>Grave Calling</b>: a hostile you kill rises as your servant for a minute (not a boss, not a servant).</li>
 *   <li><b>Legion</b>: each such kill raises two.</li>
 *   <li><b>Lord of Bones</b>: your servants stay until they fall.</li>
 *   <li><b>Bone Armour</b>: a servant's fall shields you from the next hit.</li>
 *   <li><b>Corpse Burst</b>: a fallen servant bursts in bone, 4 harm to every hostile within 3 blocks.</li>
 *   <li><b>Undead Dominion</b>: an undead you strike (not a boss) turns and serves you instead of taking the blow.</li>
 *   <li><b>Chill Touch</b>: your own blows frost a foe and slow it.</li>
 *   <li><b>Frightful Presence</b>: hostiles weaker than you (less health at full) within 8 blocks flee.</li>
 *   <li><b>Withering Gaze</b>: a foe you look straight at within 12 blocks withers while you hold its eye.</li>
 *   <li><b>Death's Door</b>: once a fight, a killing blow turns you to a wraith instead: nothing touches you for three
 *       seconds, and you fade from sight.</li>
 * </ul>
 * At most eight servants answer to one lich.
 */
public final class LichPerks {
    public static final String CHILL_TOUCH = "lich.chill_touch", GRAVE_CALLING = "lich.grave_calling", LEGION = "lich.legion",
            LORD_OF_BONES = "lich.lord_of_bones", BONE_ARMOUR = "lich.bone_armour", CORPSE_BURST = "lich.corpse_burst",
            DOMINION = "lich.undead_dominion", PRESENCE = "lich.frightful_presence", GAZE = "lich.withering_gaze",
            DEATHS_DOOR = "lich.deaths_door";
    /** Chill Touch: Slowness I for three seconds, renewed by each blow. */
    static final int CHILL_TICKS = 60, CHILL_LEVEL = 0;
    static final int RISEN = 1200, WITHER = 60, WRAITH = 60, FIGHT = 1200;
    static final double PRESENCE_REACH = 8, GAZE_REACH = 12, GAZE_DOT = 0.985, BURST = 3;
    static final float BURST_HARM = 4F;
    private static final String SHIELDED = "exile_bone_armour";

    /** Death's Door: game time each lich's wraith lasts until. */
    private static final Map<UUID, Long> WRAITH_UNTIL = new ConcurrentHashMap<>();

    private LichPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LichPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(LichPerks::onKill);
        NeoForge.EVENT_BUS.addListener(LichPerks::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LichPerks::onStrike);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LichPerks::onBlowTaken);
        Servants.onFall(LichPerks::fell);
    }

    static boolean lich(ServerPlayer p) { return Forms.has(p, Lich.FORM) && NicheActs.real(p); }

    static boolean has(ServerPlayer p, String perk) { return lich(p) && ExileSkills.has(p, perk); }

    /** Chill Touch: a blow struck by the player's own hand (not a shot or a spell) that landed frosts what it hit. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || e.getNewDamage() <= 0 || !NicheActs.real(p)) return;
        LivingEntity hit = e.getEntity();
        if (hit == p || !ExileSkills.has(p, CHILL_TOUCH)) return;
        hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CHILL_TICKS, CHILL_LEVEL), p);
        if (hit.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SNOWFLAKE, hit.getX(), hit.getY(0.6), hit.getZ(), 8, 0.25, 0.3, 0.25, 0.02);
        }
    }

    /** Grave Calling and Legion: the kill rises a second later where it fell. */
    private static void onKill(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(dead instanceof Mob) || !(dead instanceof Enemy)
                || Servants.isServant(dead) || dead.getType().is(Tags.EntityTypes.BOSSES) || !has(p, GRAVE_CALLING)
                || !(dead.level() instanceof ServerLevel level)) return;
        EntityType<?> type = dead.getType();
        BlockPos at = dead.blockPosition();
        int rise = ExileSkills.has(p, LEGION) ? 2 : 1;
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + 20, () -> {
            long until = ExileSkills.has(p, LORD_OF_BONES) ? Servants.FOREVER : level.getGameTime() + RISEN;
            for (int i = 0; i < rise; i++) {
                if (!(type.spawn(level, at, MobSpawnType.MOB_SUMMONED) instanceof Mob m)) return;
                if (!Servants.bind(m, p, Servants.LICH, until)) {
                    m.discard();
                    return;
                }
                level.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY(0.5), m.getZ(), 12, 0.3, 0.5, 0.3, 0.03);
            }
            level.playSound(null, at, SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.4F, 0.6F);
        }));
    }

    /** Bone Armour and Corpse Burst. */
    private static void fell(ServerPlayer p, Mob servant) {
        if (!Servants.LICH.equals(Servants.kind(servant)) || !lich(p)) return;
        if (ExileSkills.has(p, BONE_ARMOUR)) p.getPersistentData().putBoolean(SHIELDED, true);
        if (!ExileSkills.has(p, CORPSE_BURST) || !(servant.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.POOF, servant.getX(), servant.getY(0.5), servant.getZ(), 20, 0.5, 0.5, 0.5, 0.1);
        level.playSound(null, servant.blockPosition(), SoundEvents.SKELETON_DEATH, SoundSource.PLAYERS, 0.8F, 0.6F);
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, servant.getBoundingBox().inflate(BURST),
                o -> o != servant && o instanceof Enemy && o.isAlive() && !Servants.isServant(o))) {
            foe.hurt(p.damageSources().indirectMagic(servant, p), BURST_HARM);
        }
    }

    /** Frightful Presence and Withering Gaze, once a second; the wraith's fading. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !lich(p)) return;
        boolean presence = ExileSkills.has(p, PRESENCE), gaze = ExileSkills.has(p, GAZE);
        if (!presence && !gaze) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(GAZE_REACH),
                m -> m.isAlive() && m instanceof Enemy && !m.getType().is(Tags.EntityTypes.BOSSES) && !Servants.isServant(m))) {
            if (presence && m instanceof PathfinderMob runner && m.getMaxHealth() < p.getMaxHealth()
                    && m.distanceToSqr(p) < PRESENCE_REACH * PRESENCE_REACH) {
                Vec3 away = DefaultRandomPos.getPosAway(runner, 16, 7, p.position());
                if (away != null) {
                    m.setTarget(null);
                    m.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
                }
            }
            Vec3 to = m.getEyePosition().subtract(eye);
            if (gaze && to.lengthSqr() <= GAZE_REACH * GAZE_REACH && to.normalize().dot(look) >= GAZE_DOT && p.hasLineOfSight(m)) {
                m.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHER, 0), p);
            }
        }
    }

    /** Undead Dominion: the strike binds instead of harming. */
    private static void onStrike(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p
                || !(e.getEntity() instanceof Mob m) || !m.getType().is(EntityTypeTags.UNDEAD) || m.getType().is(Tags.EntityTypes.BOSSES)
                || Servants.isServant(m) || !has(p, DOMINION)) return;
        long until = ExileSkills.has(p, LORD_OF_BONES) ? Servants.FOREVER : p.level().getGameTime() + RISEN;
        if (!Servants.bind(m, p, Servants.LICH, until)) return;
        e.setCanceled(true);
        p.serverLevel().sendParticles(ParticleTypes.SOUL, m.getX(), m.getY(0.7), m.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
    }

    /** Bone Armour's shield, Death's Door, and the wraith. */
    private static void onBlowTaken(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer p) || !lich(p)) return;
        long now = p.level().getGameTime();
        if (now < WRAITH_UNTIL.getOrDefault(p.getUUID(), 0L)) {
            e.setCanceled(true);
            return;
        }
        if (p.getPersistentData().getBoolean(SHIELDED)) {
            p.getPersistentData().remove(SHIELDED);
            p.level().playSound(null, p.blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.PLAYERS, 0.7F, 0.5F);
            e.setCanceled(true);
            return;
        }
        if (e.getAmount() < p.getHealth() || !ExileSkills.has(p, DEATHS_DOOR) || !NicheActs.rationed(p, "deaths_door", FIGHT)) return;
        WRAITH_UNTIL.put(p.getUUID(), now + WRAITH);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, WRAITH, 0, false, false));
        p.serverLevel().sendParticles(ParticleTypes.SCULK_SOUL, p.getX(), p.getY(0.5), p.getZ(), 16, 0.4, 0.6, 0.4, 0.02);
        p.level().playSound(null, p.blockPosition(), SoundEvents.VEX_CHARGE, SoundSource.PLAYERS, 1F, 0.7F);
        e.setCanceled(true);
    }
}
