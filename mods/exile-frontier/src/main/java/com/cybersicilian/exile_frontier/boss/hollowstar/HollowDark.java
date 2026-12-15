package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/**
 * Phase 3's dark and the sky (docs/bosses/20-hollow-star.md, "Phase 3", "The memorable moment"; #3200).
 *
 * <p><b>The Inhale of Light</b> closes the Opening (its ticks 180 to 240): a long inward rush, then the realm is dark
 * but for the heart, the petal seams, the carried stars and the stars already home, and the key lamps fly to the
 * bridge. <b>Sight</b> is how far a player then sees ({@link HollowStarEntity#sight}, the clients' fog): {@link #SIGHT}
 * blocks, less {@link #SIGHT_STEP} for every star taken back in the fight, never under {@link #SIGHT_MIN}. In
 * Dissonant's <b>Starless</b> (phase 4) it shrinks a block every {@link #STARLESS_EVERY} ticks and each delivery buys
 * {@link #STARLESS_BACK} back.
 *
 * <p><b>The stars home</b> hang over the Landing through the fight, one glint for each delivered. <b>The Sky Fills</b>
 * (its death, 300 ticks): the petals crumble from their edges inward (0 to 100) while everyone is held up and carried
 * back to the Landing, 40 ticks of silence, then every star rises and the sky fills over the last 160.
 */
final class HollowDark {
    static final int SIGHT = 40, SIGHT_STEP = 2, SIGHT_MIN = 12, INHALE_AT = 180, DARK_AT = 240;
    static final int STARLESS_EVERY = 100, STARLESS_BACK = 6;
    static final int CRUMBLE = 100, RISE_AT = 140, SKY_HIGH = 28;

    private final HollowStarEntity star;
    private boolean dark;
    private int starless, starlessIn = STARLESS_EVERY;

    HollowDark(HollowStarEntity star) {
        this.star = star;
    }

    // ---- the Opening's last beats ----

    /** The Inhale of Light begins: every light in the realm is drawn in toward the heart. */
    void inhale(ServerLevel level) {
        Vec3 h = star.heart();
        BossSound.play(level, h, HollowStarRig.S_LIGHT_INHALE, 8.0F, 1.0F);
        RandomSource r = star.getRandom();
        for (int i = 0; i < 160; i++) {
            double a = r.nextDouble() * Math.PI * 2.0, d = 14.0 + r.nextDouble() * 30.0;
            Vec3 at = new Vec3(h.x + Math.cos(a) * d, h.y - 4.0 + r.nextDouble() * 16.0, h.z + Math.sin(a) * d);
            Vec3 in = h.subtract(at).normalize();
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), at.x, at.y, at.z, 0, in.x, in.y, in.z, 1.2);
        }
    }

    /** The dark falls, and the key lamps fly to the bridge's tip. */
    void fall(ServerLevel level) {
        dark = true;
        star.arena().lampsToBridge(level);
    }

    /** Dissonant's Starless begins: the dark starts to close. */
    void starless(ServerLevel level) {
        starlessIn = STARLESS_EVERY;
        BossSound.play(level, star.heart(), HollowStarRig.S_LIGHT_INHALE, 6.0F, 0.6F);
    }

    /** How far a player sees now, or 0 while the realm is lit. */
    int sight() {
        return dark ? Math.max(SIGHT_MIN, SIGHT - SIGHT_STEP * star.hoard().takenBack() - starless) : 0;
    }

    /** A star came home: in Starless, it buys light back. */
    void delivered() {
        starless = Math.max(0, starless - STARLESS_BACK);
    }

    void tick(ServerLevel level) {
        if (dark && star.phase() >= 4 && --starlessIn <= 0) {
            starlessIn = STARLESS_EVERY;
            if (sight() > SIGHT_MIN) starless++;
        }
        star.sight(sight());
        if (star.tickCount % 10 == 0) sky(level, 0.0);
    }

    /** The stars already home, over the Landing: the brightest things in the sky. */
    private void sky(ServerLevel level, double lift) {
        Vec3 l = star.landing();
        int home = Math.min(star.hoard().delivered(), HollowHoard.STARS);
        for (int i = 0; i < home; i++) {
            double a = i * 2.39996, d = 1.5 + Math.sqrt(i) * 1.4;
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), l.x + Math.cos(a) * d,
                    l.y + SKY_HIGH + i % 7 * 1.7 + lift, l.z + Math.sin(a) * d, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    // ---- the Sky Fills ----

    /** One tick of its death, {@code t} from 1 to 300. */
    void death(ServerLevel level, int t, HollowHeart petals) {
        if (t <= CRUMBLE && t % 4 == 0) petals.crumble(level, t / (double) CRUMBLE);
        carryHome(level, t);
        if (t < RISE_AT) {
            if (t % 10 == 0) sky(level, 0.0);
            return;
        }
        if (t == RISE_AT) BossSound.play(level, star.landing().add(0.0, 8.0, 0.0), HollowStarRig.S_SKY_FILLS, 12.0F, 1.0F);
        star.sight(SIGHT + (t - RISE_AT) * 2); // the dark thins as the sky fills
        if (t % 2 != 0) return;
        sky(level, (t - RISE_AT) * 0.35);
        // And with them the hoard of every star it ever drew back, out of where its heart was.
        Vec3 h = star.heart();
        RandomSource r = star.getRandom();
        for (int i = 0; i < 6; i++) {
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), h.x + r.nextGaussian() * 6.0, h.y + r.nextDouble() * 4.0,
                    h.z + r.nextGaussian() * 6.0, 0, r.nextGaussian() * 0.05, 1.0, r.nextGaussian() * 0.05, 0.6 + r.nextDouble() * 0.6);
        }
    }

    /**
     * Nobody falls with the floor: whoever is off the ground is held up at once, and from the silence on is carried
     * gently back over the Landing and set down.
     */
    private void carryHome(ServerLevel level, int t) {
        Vec3 goal = star.landing().add(0.0, 2.5, 0.0);
        for (ServerPlayer p : level.getPlayers(p -> p.isAlive() && !p.isSpectator() && star.inFight(p.position()))) {
            if (star.arena().onLanding(p.position()) && p.onGround()) continue;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
            p.fallDistance = 0.0F;
            Vec3 to = goal.subtract(p.position());
            Vec3 flat = new Vec3(to.x, 0.0, to.z);
            double rise = Math.max(-0.08, Math.min(0.25, to.y * 0.1));
            if (t < CRUMBLE) {
                if (p.onGround()) continue; // the floor still holds them
                p.setDeltaMovement(p.getDeltaMovement().x * 0.8, rise, p.getDeltaMovement().z * 0.8);
            } else if (flat.length() > 1.0) {
                Vec3 v = flat.normalize().scale(Math.min(0.7, flat.length() * 0.08));
                p.setDeltaMovement(v.x, rise, v.z);
            } else {
                p.setDeltaMovement(0.0, -0.08, 0.0);
            }
            p.hurtMarked = true;
        }
    }

    /** The reseal: the realm is lit again. */
    void reset() {
        dark = false;
        starless = 0;
        star.sight(0);
    }

    void save(CompoundTag tag) {
        tag.putBoolean("Dark", dark);
        tag.putInt("Starless", starless);
    }

    void load(CompoundTag tag) {
        dark = tag.getBoolean("Dark");
        starless = tag.getInt("Starless");
    }
}
