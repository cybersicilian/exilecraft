package com.cybersicilian.exile_core.skills;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Lich's soulcraft (#2421), in the lich form. Souls are a count the lich carries (persistent data, at most 20); they
 * show as wisps round the lich, one more for each five.
 * <ul>
 *   <li><b>Reap</b>: every kill of yours (not a servant's) adds a soul.</li>
 *   <li><b>Soul Lantern</b>: carrying a soul in the dark, the air around you lights up, and the wisps glow for others.</li>
 *   <li><b>Soul Shield</b>: a blow of a heart and a half or more spends three souls and is turned aside.</li>
 *   <li><b>Soul Storm</b>: crouch and use an empty hand at nothing: every soul goes out as a storm, two harm each,
 *       shared over the hostiles within 6 blocks.</li>
 * </ul>
 */
public final class LichSouls {
    public static final String REAP = "lich.reap", LANTERN = "lich.soul_lantern", SHIELD = "lich.soul_shield", STORM = "lich.soul_storm";
    static final int MOST = 20, SHIELD_COST = 3, DARK = 7;
    static final float SHIELD_FLOOR = 3F, STORM_HARM = 2F;
    static final double STORM_REACH = 6;
    private static final String SOULS = "exile_lich_souls";

    private LichSouls() {}

    public static void init() {
        SkinPerks.lightsWhile(p -> souls(p) > 0 && LichPerks.has(p, LANTERN));
        ColdSpot.init();
        NeoForge.EVENT_BUS.addListener(LichSouls::onKill);
        NeoForge.EVENT_BUS.addListener(LichSouls::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LichSouls::onBlowTaken);
    }

    public static int souls(Player p) { return p.getPersistentData().getInt(SOULS); }

    static void set(ServerPlayer p, int n) { p.getPersistentData().putInt(SOULS, Math.max(0, Math.min(MOST, n))); }

    private static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p || Servants.isServant(e.getEntity())
                || !LichPerks.has(p, REAP)) return;
        set(p, souls(p) + 1);
        LivingEntity dead = e.getEntity();
        p.serverLevel().sendParticles(ParticleTypes.SOUL, dead.getX(), dead.getY(0.6), dead.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
    }

    /** Catch released souls by touching their wisps. Give the caster two seconds to move away. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        if (!LichPerks.lich(p)) return;
        int n = souls(p);
        if (n < MOST) {
            for (var soul : p.level().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class,
                    p.getBoundingBox().inflate(0.25), cloud -> cloud.isAlive() && cloud.tickCount >= 40
                            && cloud.getPersistentData().getBoolean("exile_loose_soul"))) {
                soul.discard();
                set(p, ++n);
                if (n == MOST) break;
            }
        }
        if (n <= 0) return;
        boolean lantern = ExileSkills.has(p, LANTERN) && p.level().getMaxLocalRawBrightness(p.blockPosition()) < DARK;
        p.serverLevel().sendParticles(lantern ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SOUL,
                p.getX(), p.getY(1.1), p.getZ(), 1 + n / 5, 0.5, 0.3, 0.5, 0.005);
    }

    private static void onBlowTaken(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() < SHIELD_FLOOR || !(e.getEntity() instanceof ServerPlayer p) || souls(p) < SHIELD_COST
                || !LichPerks.has(p, SHIELD)) return;
        set(p, souls(p) - SHIELD_COST);
        p.serverLevel().sendParticles(ParticleTypes.SOUL, p.getX(), p.getY(0.6), p.getZ(), 8, 0.4, 0.4, 0.4, 0.05);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SOUL_SAND_BREAK, SoundSource.PLAYERS, 1F, 0.6F);
        e.setCanceled(true);
    }

    /** Soul Storm, from the empty-handed crouch-use relay ({@code StrikeVerbs}). */
    public static void storm(ServerPlayer p) {
        int n = souls(p);
        if (n <= 0 || !p.isAlive() || !LichPerks.has(p, STORM)) return;
        ServerLevel level = p.serverLevel();
        var foes = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(STORM_REACH),
                o -> o != p && o instanceof Enemy && o.isAlive() && !Servants.servantOf(o, p));
        set(p, 0);
        level.sendParticles(ParticleTypes.SOUL, p.getX(), p.getY(0.5), p.getZ(), 6 * n, STORM_REACH / 2, 1, STORM_REACH / 2, 0.08);
        level.playSound(null, p.blockPosition(), SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.8F, 0.7F);
        if (foes.isEmpty()) return;
        float each = STORM_HARM * n / foes.size();
        for (LivingEntity foe : foes) foe.hurt(p.damageSources().indirectMagic(p, p), each);
    }
}
