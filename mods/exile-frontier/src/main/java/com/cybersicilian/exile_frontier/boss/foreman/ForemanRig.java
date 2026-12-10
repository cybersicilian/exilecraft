package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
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
 * The Crane Foreman's rig (docs/bosses/14-crane-foreman.md § Model and § Animations, #3000): its four heads, clips,
 * part zones, sounds and particles, and the controllers that play them. The model ({@code geo/entity/crane_foreman
 * .geo.json}, #2079) is a crane on four outriggers with four booms ({@code boom_<head>_0/1}), each with its hoses
 * ({@code hose_<head>}) and its head, a brass mast and the foreman helm with its lamp.
 *
 * <p>Zones (13 of the 32): the chassis ×{@link #CHASSIS_HIT} (it clangs), each boom ×{@link #BOOM_HIT}, each head ×1 on
 * its own pool ({@link #HEAD_SHARE}), each head's hoses ×{@link #HOSE_HIT} on the pool that cuts it limp
 * ({@link #HOSE_SHARE}) and only while a knot bares them (refused otherwise, {@code CraneForemanEntity.hurtPart}, as
 * the Leviathan's seams are), the furnace ×{@link #FURNACE_HIT} once phase two opens it (refused while shut), and the
 * helm ×1.
 */
final class ForemanRig {
    private ForemanRig() {
    }

    static final String MODEL = "crane_foreman";
    static final float SCALE = 1.0F;

    /** Its four heads: each its own tool, enamel colour, strike clip and event, and its own limp clip and event. */
    enum Head {
        BUCKET("bucket", "bucket_scoop", 70, 77, new Vector3f(0.95F, 0.78F, 0.1F), -1),
        TORCH("torch", "torch_sweep", 71, 84, new Vector3f(0.86F, 0.12F, 0.1F), 1),
        HOOK("hook", "hook_cast", 72, 85, new Vector3f(0.15F, 0.35F, 0.9F), -1),
        BALL("ball", "ball_swing", 73, 86, new Vector3f(0.94F, 0.92F, 0.86F), 1);

        final String name, strike, limp;
        final byte event, limpEvent;
        /** Its chalk and its tells on the sand, in its enamel. */
        final DustParticleOptions colour;
        /** Which side of the slew its shoulder stands: -1 its left, +1 its right. */
        final int side;

        Head(String name, String strike, int event, int limpEvent, Vector3f rgb, int side) {
            this.name = name;
            this.strike = strike;
            this.limp = "limp_" + name;
            this.event = (byte) event;
            this.limpEvent = (byte) limpEvent;
            this.colour = new DustParticleOptions(rgb, 1.6F);
            this.side = side;
        }

        /** Bucket and torch reach ahead, hook and ball behind. */
        boolean front() {
            return this == BUCKET || this == TORCH;
        }

        String hose() {
            return "hose_" + name;
        }

        String bone() {
            return "head_" + name;
        }

        String boom(int section) {
            return "boom_" + name + "_" + section;
        }

        int bit() {
            return 1 << ordinal();
        }
    }

    // ---- zones ----
    static final String CHASSIS = "chassis", FURNACE = "furnace", HELM = "head_foreman";
    static final float CHASSIS_HIT = 0.3F, BOOM_HIT = 0.5F, HOSE_HIT = 3.0F, FURNACE_HIT = 2.0F, HELM_HIT = 1.0F,
            HEAD_SHARE = 0.08F, HOSE_SHARE = 0.05F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        boxes.add(BossParts.Hitbox.of(CHASSIS));
        zones.add(BossParts.Zone.breaks(CHASSIS, CHASSIS_HIT, 0.0F, CHASSIS_HIT));
        for (Head h : Head.values()) {
            String boom = "boom_" + h.name;
            boxes.add(BossParts.Hitbox.of(h.boom(0), boom));
            boxes.add(BossParts.Hitbox.of(h.boom(1), boom));
            zones.add(BossParts.Zone.breaks(boom, BOOM_HIT, 0.0F, BOOM_HIT).chips(Blocks.IRON_BLOCK.defaultBlockState()));
            boxes.add(BossParts.Hitbox.of(h.hose()));
            zones.add(BossParts.Zone.breaks(h.hose(), HOSE_HIT, HOSE_SHARE, 0.0F).chips(Blocks.BLACK_CONCRETE.defaultBlockState()));
            boxes.add(BossParts.Hitbox.of(h.bone()));
            zones.add(BossParts.Zone.breaks(h.bone(), 1.0F, HEAD_SHARE, 1.0F));
        }
        boxes.add(BossParts.Hitbox.of(FURNACE));
        zones.add(BossParts.Zone.breaks(FURNACE, FURNACE_HIT, 0.0F, FURNACE_HIT).chips(Blocks.MAGMA_BLOCK.defaultBlockState()));
        boxes.add(BossParts.Hitbox.of(HELM));
        zones.add(BossParts.Zone.breaks(HELM, HELM_HIT, 0.0F, HELM_HIT).chips(Blocks.CUT_COPPER.defaultBlockState()));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.SAND.defaultBlockState(), SoundEvents.ANVIL_LAND, SoundEvents.ANVIL_DESTROY);
    }

    // ---- clips (animation.crane_foreman.<clip>) and their ticks (the plan's table) ----
    static final String IDLE = "idle", CRAWL = "crawl", IDLE_TALL = "idle_tall", STRIDE = "stride", DEATH = "death";
    static final int STRIKE_TELL = 24, HOOK_TELL = 20, BALL_TELL = 30, HAND_TELL = 30, KNOT_TICKS = 70, KNOT_TALL = 50,
            KNOT_OVERTIME = 40, WRENCH_TICKS = 16, LIMP_TICKS = 30, STAND_TICKS = 160, RAM_TELL = 30, RAM_LOW = 30,
            STRIDE_TELL = 24, GIRDER_TELL = 24, SLEW_TELL = 30, SLEW_TICKS = 40, SUMMON_TICKS = 100, DEATH_TICKS = 120;

    /** What the clients play by entity event: the plan's events 70 to 83 (the heads' strikes and limps in {@link Head}). */
    enum Act {
        TWO_HAND("two_hand", 74), KNOT("knot", 75), WRENCH("wrench", 76), STAND("stand", 78), RAM("ram", 79),
        GIRDER_DROP("girder_drop", 80), SLEW("slew", 81), SUMMON("summon", 82);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:boss.crane_foreman.<name>, sounds.json: vanilla stand-ins until its own .ogg) ----
    static final String S_IDLE = "idle", S_CRAWL = "crawl", S_LAMP = "lamp", S_CHALK = "chalk", S_WHISTLE = "whistle",
            S_KNOT = "knot", S_HOSE_CUT = "hose_cut", S_WRENCH = "wrench", S_STAND = "stand", S_RAM = "ram",
            S_SLEW = "slew", S_DEATH = "death";

    /** Each head's own sound: bucket, torch, hook, ball. */
    static String sound(Head h) {
        return h.name;
    }

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        BossSound.play(level, at, "boss." + MODEL + "." + name, volume, pitch);
    }

    // ---- particles (boss_particles/crane_foreman.json) ----
    static final String P_STEAM = "steam", P_SAND = "sand", P_FLAME = "flame", P_SCORCH = "scorch", P_SPARK = "spark",
            P_HOSE = "hose_spit", P_OIL = "oil", P_EMBER = "furnace_glow";
    /** Its own tells that are no head's: the lamp's amber (the Ram's circle, the chalk pass, a Stride's shadow). */
    static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1.0F, 0.62F, 0.15F), 1.6F);
    /** A blow's tally, chalked plain white on the sand where it landed: never a head's glyph or colour. */
    static final DustParticleOptions TALLY = new DustParticleOptions(new Vector3f(0.82F, 0.82F, 0.8F), 0.9F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its amber dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return AMBER;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE)),
            LOOP_CRAWL = RawAnimation.begin().thenLoop(anim(CRAWL)),
            LOOP_TALL = RawAnimation.begin().thenLoop(anim(IDLE_TALL)),
            LOOP_STRIDE = RawAnimation.begin().thenLoop(anim(STRIDE));

    /**
     * Its stance: {@code idle} and {@code crawl} in phase one, {@code idle_tall} and {@code stride} once it stands. One
     * action clip at a time by entity event, no blend; each head's limp clip on its own controller, held to the end.
     */
    static void register(CraneForemanEntity crane, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(crane, "move", 5, state -> {
            boolean tall = crane.phase() >= 2, moving = state.isMoving();
            return state.setAndContinue(tall ? (moving ? LOOP_STRIDE : LOOP_TALL) : (moving ? LOOP_CRAWL : LOOP_IDLE));
        }));
        for (Head h : Head.values()) {
            AnimationController<CraneForemanEntity> limp = new AnimationController<>(crane, h.limp, 0, state -> PlayState.STOP);
            limp.triggerableAnim(h.limp, RawAnimation.begin().thenPlayAndHold(anim(h.limp)));
            controllers.add(limp);
        }
        AnimationController<CraneForemanEntity> action = new AnimationController<>(crane, "action", 0, state -> PlayState.STOP);
        for (Head h : Head.values()) action.triggerableAnim(h.strike, RawAnimation.begin().thenPlay(anim(h.strike)));
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // steam, sand, flame, sparks, hose spit: its clips' own effects
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its own. */
    static boolean play(CraneForemanEntity crane, byte id) {
        for (Head h : Head.values()) {
            if (id == h.event) {
                crane.triggerAnim("action", h.strike);
                return true;
            }
            if (id == h.limpEvent) {
                crane.triggerAnim(h.limp, h.limp);
                return true;
            }
        }
        for (Act act : Act.values()) {
            if (id == act.event) {
                crane.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) crane.triggerAnim("action", DEATH);
        return false;
    }
}
