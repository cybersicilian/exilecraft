package com.cybersicilian.exile_frontier.boss.leviathan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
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
 * The Sapper Leviathan's rig (docs/bosses/13-sapper-leviathan.md § Model and § Animations, #2999): its bones, clips,
 * part zones, sounds and particles, and the controllers that play them. The model ({@code geo/entity/sapper_leviathan
 * .geo.json}, #2079) is one chained GeckoLib model: a collar and three-jawed head before fourteen ring segments, each
 * the parent of the next, each with its bronze plate and, behind it, the raw seam to the one before.
 *
 * <p>Zones (31 of the 32 a parted mob may have): each plate ×{@link #PLATE_HIT} (it clangs) that breaks at
 * {@link #PLATE_SHARE} and leaves its flesh bare at ×{@link #BARE} for the rest of the fight; each seam ×{@link #SEAM_HIT}
 * while open and nothing while shut (its hitbox refuses the blow, {@code SapperLeviathanEntity.hurtPart}); the maw
 * ×{@link #MAW_HIT}; the goad-seat on its own pool of {@link #GOAD_SHARE}; the three tooth clusters as one zone; the
 * tail's flesh. While it crawls, lunges or swims its rings ride the shared {@code SpinePath} ({@link #arcOf}),
 * the hitboxes with them (the spec's solver); a clip that poses the whole body takes over while it plays.
 */
public final class LeviathanRig {
    private LeviathanRig() {
    }

    static final String MODEL = "sapper_leviathan";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String HEAD = "head", GOAD = "goad_seat", TAIL = "tail";
    static final String TEETH_TOP = "teeth_top", TEETH_L = "teeth_l", TEETH_R = "teeth_r";
    static final int PLATES = 14, SEAMS = 13;
    /** Every seam open, and Dissonant's twin lunge's middle six ({@code seam_03} to {@code seam_08}). */
    static final int ALL_SEAMS = (1 << SEAMS) - 1, MIDDLE_SEAMS = 0b111111 << 3;

    static String plate(int i) {
        return String.format("plate_%02d", i);
    }

    static String seam(int i) {
        return String.format("seam_%02d", i);
    }

    /** Which seam a bone is ({@code seam_07} is 7), or -1 for any other bone. */
    static int seamOf(String bone) {
        if (!bone.startsWith("seam_")) return -1;
        try {
            return Integer.parseInt(bone.substring(5));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Blocks between two ring segments, and from the collar back to the first. */
    public static final double SEGMENT = 2.5, NECK = 2.5;

    /**
     * How far behind the collar a body bone rides on the spine path: plate {@code i} at {@code NECK + i} segments, the
     * seam behind it half a segment on, the tail past the last plate. -1 for a bone the path does not carry (the head).
     */
    public static double arcOf(String bone) {
        try {
            if (bone.startsWith("plate_") || bone.startsWith("seg_")) return NECK + SEGMENT * Integer.parseInt(bone.substring(bone.indexOf('_') + 1));
            if (bone.startsWith("seam_")) return NECK + SEGMENT * (Integer.parseInt(bone.substring(5)) + 0.5);
        } catch (NumberFormatException e) {
            return -1.0;
        }
        return bone.equals(TAIL) ? NECK + SEGMENT * PLATES : -1.0;
    }

    // ---- zones ----
    static final String MAW = "maw", TEETH = "teeth";
    static final float PLATE_HIT = 0.2F, PLATE_SHARE = 0.04F, BARE = 1.0F, SEAM_HIT = 2.5F, MAW_HIT = 1.2F,
            GOAD_SHARE = 0.04F, TEETH_SHARE = 0.06F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        boxes.add(BossParts.Hitbox.of(HEAD, MAW));
        zones.add(BossParts.Zone.breaks(MAW, MAW_HIT, 0.0F, MAW_HIT));
        for (String t : List.of(TEETH_TOP, TEETH_L, TEETH_R)) boxes.add(BossParts.Hitbox.of(t, TEETH));
        zones.add(BossParts.Zone.breaks(TEETH, 1.0F, TEETH_SHARE, 0.0F).chips(Blocks.TUFF.defaultBlockState()));
        boxes.add(BossParts.Hitbox.of(GOAD));
        zones.add(BossParts.Zone.breaks(GOAD, 1.0F, GOAD_SHARE, 0.0F).chips(Blocks.CUT_COPPER.defaultBlockState()));
        for (int i = 0; i < PLATES; i++) {
            boxes.add(BossParts.Hitbox.of(plate(i)));
            zones.add(BossParts.Zone.breaks(plate(i), PLATE_HIT, PLATE_SHARE, BARE)
                    .chips(Blocks.OXIDIZED_CUT_COPPER.defaultBlockState()));
        }
        for (int i = 0; i < SEAMS; i++) {
            boxes.add(BossParts.Hitbox.of(seam(i)));
            zones.add(BossParts.Zone.breaks(seam(i), SEAM_HIT, 0.0F, SEAM_HIT));
        }
        boxes.add(BossParts.Hitbox.of(TAIL));
        zones.add(BossParts.Zone.breaks(TAIL, 1.0F, 0.0F, 1.0F));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.COARSE_DIRT.defaultBlockState(), SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK,
                (boss, bone, posed) -> boss instanceof SapperLeviathanEntity worm ? worm.ride(bone, posed) : posed);
    }

    // ---- clips (animation.sapper_leviathan.<clip>) and their ticks (the plan's table) ----
    static final String IDLE = "idle", DEATH = "death";
    static final int REAR_TICKS = 24, LUNGE_TICKS = 10, STRETCH_TICKS = 50, STRETCH_LOOSE = 30, STRETCH_SOLO = 60,
            RECOIL_TICKS = 16, SWEEP_TELL = 30, RETCH_TELL = 40, DIVE_TICKS = 20, SURFACE_TICKS = 16, THRASH_TELL = 20,
            BREACH_TICKS = 50, COIL_TELL = 40, CHAIN_BREAK_TICKS = 140, UNSEAM_TICKS = 30, SUMMON_TICKS = 100,
            DEATH_TICKS = 120;

    /** What the clients play by entity event: the plan's events 70 to 83 (its death is vanilla's death event). */
    enum Act {
        REAR("rear", 70), LUNGE("lunge", 71), STRETCH("stretch", 72), RECOIL("recoil", 73), SWEEP("sweep", 74),
        RETCH("retch", 75), DIVE("dive", 76), SURFACE("surface", 77), THRASH("thrash", 78), BREACH("breach", 79),
        COIL("coil", 80), CHAIN_BREAK("chain_break", 81), UNSEAM("unseam", 82), SUMMON("summon", 83);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:boss.sapper_leviathan.<name>, sounds.json: vanilla stand-ins until its own .ogg) ----
    static final String S_REAR = "rear", S_LUNGE = "lunge", S_TAUT = "taut", S_STRETCH = "stretch", S_RECOIL = "recoil",
            S_LINK_POP = "link_pop", S_SWEEP = "sweep", S_RETCH = "retch", S_BURROW = "burrow", S_BURST = "burst",
            S_GOAD = "goad", S_CHAIN_DRAG = "chain_drag", S_ANCHOR = "anchor", S_UNSEAM = "unseam", S_DEATH = "death";

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        BossSound.play(level, at, "boss." + MODEL + "." + name, volume, pitch);
    }

    // ---- particles (boss_particles/sapper_leviathan.json) ----
    static final String P_SPOIL = "spoil", P_DUST = "spoil_dust", P_GRIT = "grit", P_BILE = "bile", P_BLOOD = "blood",
            P_GOAD = "goad_spark", P_CHAIN = "chain_spark";
    /** Tells drawn on the floor: a lane of dun spoil dust. */
    static final DustParticleOptions TELL = new DustParticleOptions(new Vector3f(0.62F, 0.5F, 0.34F), 1.6F);
    /** The new reach after a link pops: a line of orange chain sparks. */
    static final DustParticleOptions SPARK_LINE = new DustParticleOptions(new Vector3f(1.0F, 0.55F, 0.18F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its tell dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return TELL;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));

    /** Its idle swell on the world clock, always; one "action" clip at a time by entity event, with no blend. */
    static void register(SapperLeviathanEntity worm, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(worm, "move", 5, state -> state.setAndContinue(LOOP_IDLE)));
        AnimationController<SapperLeviathanEntity> action = new AnimationController<>(worm, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // spoil, grit, bile, goad and chain sparks: its clips' own effects
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(SapperLeviathanEntity worm, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                worm.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) worm.triggerAnim("action", DEATH);
        return false;
    }
}
