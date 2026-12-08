package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * The Ooze Regent's rig in one place (docs/bosses/02-ooze-regent.md § Model, § Animations): its bone, clip, sound and
 * particle names as {@code tools/textures/boss_drafts/ooze_regent_rig.py} and its clips ship them, its monster parts
 * ({@link #PARTS}) and its four controllers, registered in the plan's order: move, gel (the ambient jiggle), gape (the
 * rinds and septum, which hold the gape between cues), action.
 *
 * <p>Every gel tier and the crown turn blows to a quarter (×{@link #GEL_HIT}); the nucleus takes them whole, and only
 * from inside it ({@link OozeInside}). The nucleus cracks by its own hits, the crown's crystals as it is hurt.
 */
final class OozeRig {
    private OozeRig() {
    }

    static final String MODEL = "ooze_regent";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String AIM = "aim", BASE = "base", MID = "mid", TOP = "top", CROWN = "crown", NUCLEUS = "nucleus";

    // ---- clips (animation.ooze_regent.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", GEL = "gel", GAPE_OPEN = "gape_open", GAPE_TWO = "gape_two",
            CLENCH = "clench", CLENCH_TWO = "clench_two", HALF_FRONT = "half_clench_front", HALF_BACK = "half_clench_back",
            SQUEEZE_FRONT = "half_squeeze_front", SQUEEZE_BACK = "half_squeeze_back", SUMMON = "summon", SETTLE = "settle",
            SPIT = "spit", SPRAY = "spray", CORKS = "corks", INHALE = "inhale", BUFFET = "buffet", DRINK = "drink",
            ERUPT = "erupt", SURGE = "surge", SKY_SLAM = "sky_slam", SUBSUME = "subsume", SUBSUME_KILL = "subsume_kill",
            EXPEL = "expel", WAKE = "wake", DEATH = "death";
    /** Ticks into a clip its blow lands (the clips' impact frames, § Animations). */
    static final int GAPE_TELL = 30, CLENCH_TELL = 40, HALF_TELL = 30, SETTLE_LANDS = 40, SURGE_LANDS = 30,
            SLAM_LOCKS = 24, SLAM_LANDS = 40, BUFFET_LANDS = 8, INHALE_PULL = 20, INHALE_ENDS = 80, ERUPT_BURST = 6,
            SUMMON_TICKS = 60, DRINK_TICKS = 60, WAKE_TICKS = 40, DEATH_TICKS = 70, SPIT_GLOB = 15, SPRAY_FAN = 20,
            CORKS_POP = 10;

    // ---- zones ----
    static final String GEL_ZONE = "gel", NUCLEUS_ZONE = "nucleus", CROWN_ZONE = "crown";
    static final float GEL_HIT = 0.25F, NUCLEUS_HIT = 1.0F;

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(BASE, GEL_ZONE), BossParts.Hitbox.of(MID, GEL_ZONE), BossParts.Hitbox.of(TOP, GEL_ZONE),
                    BossParts.Hitbox.of(CROWN, CROWN_ZONE), BossParts.Hitbox.of(NUCLEUS, NUCLEUS_ZONE)),
            List.of(BossParts.Zone.weak(GEL_ZONE, GEL_HIT),
                    BossParts.Zone.breaks(CROWN_ZONE, GEL_HIT, 1.0F, GEL_HIT).chips(Blocks.BLUE_ICE.defaultBlockState()),
                    BossParts.Zone.weak(NUCLEUS_ZONE, NUCLEUS_HIT)),
            Blocks.SLIME_BLOCK.defaultBlockState(), SoundEvents.SLIME_SQUISH, SoundEvents.SLIME_DEATH);

    /** Clips on the "action" controller by entity event (70 on). */
    enum Act {
        SUMMON(OozeRig.SUMMON, 70), SETTLE(OozeRig.SETTLE, 71), SPIT(OozeRig.SPIT, 72), SPRAY(OozeRig.SPRAY, 73),
        CORKS(OozeRig.CORKS, 74), INHALE(OozeRig.INHALE, 75), BUFFET(OozeRig.BUFFET, 76), DRINK(OozeRig.DRINK, 77),
        ERUPT(OozeRig.ERUPT, 78), SURGE(OozeRig.SURGE, 79), SKY_SLAM(OozeRig.SKY_SLAM, 80), SUBSUME(OozeRig.SUBSUME, 81),
        SUBSUME_KILL(OozeRig.SUBSUME_KILL, 82), EXPEL(OozeRig.EXPEL, 83), WAKE(OozeRig.WAKE, 84),
        SQUEEZE_FRONT(OozeRig.SQUEEZE_FRONT, 85), SQUEEZE_BACK(OozeRig.SQUEEZE_BACK, 86);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    /** Clips on the "gape" controller (90 on): each holds its last frame, so the rinds keep their state between cues. */
    enum Gape {
        OPEN(GAPE_OPEN, 90), TWO(GAPE_TWO, 91), CLENCH(OozeRig.CLENCH, 92), CLENCH_TWO(OozeRig.CLENCH_TWO, 93),
        HALF_FRONT(OozeRig.HALF_FRONT, 94), HALF_BACK(OozeRig.HALF_BACK, 95);

        final String clip;
        final byte event;

        Gape(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds: vanilla stand-ins until #2163's own ----

    private static final Map<String, SoundEvent> SOUND = Map.ofEntries(
            Map.entry("rise", SoundEvents.SLIME_BLOCK_PLACE), Map.entry("gape", SoundEvents.HONEY_BLOCK_SLIDE),
            Map.entry("creak", SoundEvents.SLIME_BLOCK_STEP), Map.entry("clench", SoundEvents.SLIME_SQUISH),
            Map.entry("gurgle", SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT), Map.entry("land", SoundEvents.SLIME_BLOCK_FALL),
            Map.entry("slosh", SoundEvents.BUCKET_EMPTY), Map.entry("slap", SoundEvents.SLIME_ATTACK),
            Map.entry("hiss", SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT), Map.entry("geyser", SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE),
            Map.entry("drink", SoundEvents.GENERIC_DRINK), Map.entry("death", SoundEvents.SLIME_DEATH),
            Map.entry("gulp", SoundEvents.HONEY_DRINK), Map.entry("spray", SoundEvents.SLIME_JUMP),
            Map.entry("splat", SoundEvents.HONEY_BLOCK_FALL), Map.entry("cork_pop", SoundEvents.SLIME_JUMP_SMALL),
            Map.entry("cork_seat", SoundEvents.HONEY_BLOCK_PLACE), Map.entry("cork_squish", SoundEvents.SLIME_HURT_SMALL),
            Map.entry("line", SoundEvents.LEASH_KNOT_PLACE), Map.entry("tug", SoundEvents.FISHING_BOBBER_RETRIEVE),
            Map.entry("pulse_hum", SoundEvents.AMETHYST_BLOCK_RESONATE), Map.entry("pulse", SoundEvents.AMETHYST_CLUSTER_BREAK),
            Map.entry("drip", SoundEvents.POINTED_DRIPSTONE_DRIP_WATER), Map.entry("melt", SoundEvents.HONEY_BLOCK_BREAK),
            Map.entry("curtain", SoundEvents.HONEY_BLOCK_SLIDE), Map.entry("wake", SoundEvents.BEACON_POWER_SELECT));

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        SoundEvent sound = SOUND.get(name);
        if (sound != null) level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ---- particles (boss_particles/ooze_regent.json) ----

    static final String P_GLOB = "glob", P_DRIP = "drip", P_BUBBLE = "bubble", P_SPRAY = "spray", P_MIST = "mist",
            P_SPARK = "spark", P_MOTE = "mote", P_CLOD = "clod";
    /** Tells on the floor: the gel's shadow, and the drawn lane. */
    static final DustParticleOptions SHADOW = new DustParticleOptions(new Vector3f(0.18F, 0.36F, 0.45F), 1.6F);
    static final DustParticleOptions GLINT = new DustParticleOptions(new Vector3f(0.55F, 0.85F, 0.95F), 1.3F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return GLINT;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));
    private static final RawAnimation LOOP_WALK = RawAnimation.begin().thenLoop(anim(WALK));
    private static final RawAnimation LOOP_GEL = RawAnimation.begin().thenLoop(anim(GEL));

    static void register(OozeRegentEntity regent, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(regent, "move", 5,
                state -> state.setAndContinue(state.isMoving() && !regent.revealing() && !regent.beneath() ? LOOP_WALK : LOOP_IDLE)));
        controllers.add(new WorldClockController<>(regent, "gel", 0, state -> state.setAndContinue(LOOP_GEL)));
        AnimationController<OozeRegentEntity> gape = new AnimationController<>(regent, "gape", 0, state -> PlayState.STOP);
        for (Gape g : Gape.values()) gape.triggerableAnim(g.clip, RawAnimation.begin().thenPlayAndHold(anim(g.clip)));
        controllers.add(gape);
        AnimationController<OozeRegentEntity> action = new AnimationController<>(regent, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) {
            action.triggerableAnim(act.clip, act == Act.DRINK ? RawAnimation.begin().thenPlayAndHold(anim(act.clip))
                    : RawAnimation.begin().thenPlay(anim(act.clip)));
        }
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // splashes, drips, bubbles: boss_drafts/ooze_regent.effects.json
    }

    static boolean play(OozeRegentEntity regent, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                regent.triggerAnim("action", act.clip);
                return true;
            }
        }
        for (Gape g : Gape.values()) {
            if (id == g.event) {
                regent.triggerAnim("gape", g.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) regent.triggerAnim("action", DEATH);
        return false;
    }
}
