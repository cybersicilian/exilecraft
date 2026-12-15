package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Overpour, the Slag Regent's Dissonant third phase (docs/bosses/07-slag-regent.md § Resonance modes, #3095), in
 * place of the twin slag waves. At a quarter health the furnace surges through it for {@link #CLIMB} ticks, its health
 * held at {@link #FLOOR}, and every damper bangs open. From then on the tap run stays seven wide ({@link RegentTap}),
 * the dampers crank half again as stiff ({@link RegentCrank}), it stokes every {@link #STOKE} ticks and a gutter lasts
 * {@link #GUTTER}, and it has two moves of its own:
 * <ul>
 * <li><b>Slag Trail:</b> every block it steps off is left molten, so its stoke walks draw hazards across the court.</li>
 * <li><b>Crucible Rain,</b> every {@link #RAIN_PERIOD} ticks: the ladle is raised for {@link #RAIN_TELL} ticks while
 * embers fall everywhere but in a circle of radius {@link #SHELTER} round the foot of every shut stack; then the rain
 * comes down on everyone outside one. No shut damper, no shelter. A broken ladle pours nothing.</li>
 * </ul>
 * The plan has it climb back into the furnace for the surge; until the court's furnace can hold it, it stands where it
 * is and the surge comes to it (the {@code overpour} clip).
 */
final class RegentOverpour {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "overpour";
    static final String RAIN_CLIP = "crucible_rain";
    /** The surge's length, and the tick in it every damper bangs open (the clip's marks). */
    static final int CLIMB = 60;
    static final int SURGE = 52;
    /** Through the surge (and from the start of phase two in a Dissonant world) its health can't fall below this share. */
    static final float FLOOR = 0.2F;
    static final int STOKE = 160;
    static final int GUTTER = 60;
    static final int RAIN_PERIOD = 600;
    static final int RAIN_TELL = 60;
    private static final int RAIN_LENGTH = 72;
    static final double SHELTER = 3.0;
    private static final double RAIN_REACH = 32.0;
    private static final int[][] UNDERFOOT = {{0, 0}};

    private final SlagRegentEntity regent;
    private boolean climbing;
    private long climbAt;
    private int rainTimer;
    private long rainAt = Long.MIN_VALUE / 2;
    private @Nullable BlockPos trod;

    RegentOverpour(SlagRegentEntity regent) {
        this.regent = regent;
    }

    /** Whether the surge is going through it. */
    boolean climbing() {
        return climbing;
    }

    /** Whether the surge or a Crucible Rain is playing (its other moves hold off). */
    boolean busy(long now) {
        return climbing || now - rainAt < RAIN_LENGTH;
    }

    /** The surge starts. Call when nothing else of its own is playing. */
    void begin(ServerLevel level) {
        climbing = true;
        climbAt = level.getGameTime();
        regent.getNavigation().stop();
        regent.cue(SlagRegentEntity.OVERPOUR_CUE);
        regent.windup(CLIMB, () -> {});
        regent.playSound(SoundEvents.BLAZE_AMBIENT, 5.0F, 0.3F);
        regent.playSound(SoundEvents.LAVA_AMBIENT, 5.0F, 0.4F);
        BossImpact.shake(level, regent.position(), 40.0, 0.5F, CLIMB);
    }

    /** Server, each tick: the surge. True while it plays; the tick it returns false after playing, the Overpour begins. */
    boolean tick(ServerLevel level) {
        if (!climbing) return false;
        int t = (int) (level.getGameTime() - climbAt);
        if (t == SURGE) {
            regent.openDampers(level);
            level.sendParticles(FX.get("blast"), regent.getX(), regent.getY() + 2.0, regent.getZ(), 6, 1.5, 1.0, 1.5, 0.0);
            regent.playSound(SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.5F);
        }
        if (t >= CLIMB || t < 0) {
            climbing = false;
            return false;
        }
        return true;
    }

    /** Slag Trail: the block it has just stepped off turns molten. */
    void trail(ServerLevel level) {
        BlockPos at = regent.blockPosition();
        if (at.equals(trod) || !regent.onGround()) return;
        if (trod != null) {
            for (BlockPos laid : RegentSlag.splash(level, trod, UNDERFOOT)) regent.rememberFire(laid);
        }
        trod = at;
    }

    /** Crucible Rain, once it is due and the Regent is free to raise its ladle. */
    void rain(ServerLevel level) {
        if (++rainTimer < RAIN_PERIOD) return;
        rainTimer = RAIN_PERIOD;
        long now = level.getGameTime();
        if (regent.windingUp() || regent.gait().prone() || regent.parts().broken("ladle")) return;
        if (!regent.director.admit(null, now, RAIN_TELL)) return;
        rainTimer = 0;
        rainAt = now;
        Vec3 centre = regent.position();
        regent.cue(SlagRegentEntity.RAIN_CUE);
        regent.playSound(SoundEvents.LAVA_AMBIENT, 5.0F, 0.7F);
        regent.windup(RAIN_TELL, (lvl, progress) -> embers(lvl, centre), () -> fall(level, centre));
        regent.windup(RAIN_LENGTH, () -> {});
    }

    /** The foot of every stack that doesn't draw: the cool circles. */
    private List<Vec3> shelters(ServerLevel level) {
        List<Vec3> out = new ArrayList<>();
        for (BlockPos vent : regent.flues().vents()) {
            if (!RegentFlues.draws(level, vent)) out.add(Vec3.atBottomCenterOf(vent.below(RegentFlues.HEIGHT)));
        }
        return out;
    }

    private static boolean sheltered(List<Vec3> shelters, double x, double z) {
        for (Vec3 s : shelters) {
            if ((x - s.x) * (x - s.x) + (z - s.z) * (z - s.z) <= SHELTER * SHELTER) return true;
        }
        return false;
    }

    /** The tell: embers fall across the court, and the floor round each shut stack stays clear. */
    private void embers(ServerLevel level, Vec3 centre) {
        List<Vec3> shelters = shelters(level);
        for (int i = 0; i < 36; i++) {
            double a = regent.getRandom().nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(regent.getRandom().nextDouble()) * 18.0;
            double x = centre.x + Math.cos(a) * r;
            double z = centre.z + Math.sin(a) * r;
            if (sheltered(shelters, x, z)) continue;
            level.sendParticles(FX.get("cinder"), x, centre.y + 5.0 + regent.getRandom().nextDouble() * 3.0, z, 0, 0.0, -1.0, 0.0, 0.35);
        }
        for (Vec3 s : shelters) { // the cool circle's edge
            for (int k = 0; k < 10; k++) {
                double a = regent.getRandom().nextDouble() * Math.PI * 2.0;
                level.sendParticles(FX.get("soot"), s.x + Math.cos(a) * SHELTER, s.y + 0.1, s.z + Math.sin(a) * SHELTER, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    /** The rain comes down: everyone in its forge outside a cool circle is burned. Guttered with the ladle up, it spills nothing. */
    private void fall(ServerLevel level, Vec3 centre) {
        if (regent.stands()) return;
        List<Vec3> shelters = shelters(level);
        float damage = (float) regent.getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB box = new AABB(centre, centre).inflate(RAIN_REACH, 12.0, RAIN_REACH);
        for (Player p : level.getEntitiesOfClass(Player.class, box, pl -> pl.isAlive() && !pl.isCreative() && !pl.isSpectator())) {
            if (sheltered(shelters, p.getX(), p.getZ())) continue;
            if (p.hurt(BossDamage.blow(regent, "slag_regent_rain"), damage)) p.igniteForSeconds(2.0F);
        }
        for (int i = 0; i < 80; i++) {
            double a = regent.getRandom().nextDouble() * Math.PI * 2.0;
            double r = Math.sqrt(regent.getRandom().nextDouble()) * 18.0;
            double x = centre.x + Math.cos(a) * r;
            double z = centre.z + Math.sin(a) * r;
            if (sheltered(shelters, x, z)) continue;
            level.sendParticles(FX.get("spatter"), x, centre.y + 0.3, z, 1, 0.2, 0.1, 0.2, 0.0);
            level.sendParticles(FX.get("slagfire"), x, centre.y + 0.3, z, 1, 0.2, 0.2, 0.2, 0.01);
        }
        regent.playSound(SoundEvents.LAVA_EXTINGUISH, 4.0F, 0.5F);
        regent.playSound(SoundEvents.BLAZE_SHOOT, 4.0F, 0.4F);
        BossImpact.shake(level, centre, 32.0, 0.4F, 14);
    }
}
