package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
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
 * The Mossback Engine's rig in one place (docs/bosses/05-mossback-engine.md § Model, § Animations): its bone, clip,
 * sound and particle names as {@code tools/textures/boss_drafts/mossback_engine_rig.py} and its moves ship them, its
 * monster parts ({@link #PARTS}) and its GeckoLib controllers.
 *
 * <p>The brass shell turns blows (×{@link #SHELL_HIT}) and cracks from the middle plate out; the living woodlouse
 * between the bands and under the keel takes them whole; the heart, which shows only when it rears or lies flipped,
 * takes ×{@link #HEART_HIT}. Its legs break to their stumps (the rig's {@code leg_*_stump}).
 */
final class MossbackRig {
    private MossbackRig() {
    }

    static final String MODEL = "mossback_engine";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String HEAD = "head", TAIL = "tail", HEART = "heart", HEART_CORE = "heart_core", DRILL = "drill";
    static final List<String> PLATES = List.of("plate1", "plate2", "plate3", "plate4", "plate5");
    static final List<String> MOSS = List.of("moss_head", "moss1", "moss2", "moss3", "moss4", "moss5", "moss_tail");
    static final List<String> SEAMS = List.of("seam_1", "seam_2", "seam_3", "seam_4", "seam_5", "seam_6");
    static final List<String> MOUTHS = List.of("stack_l_mouth", "stack_r_mouth");
    static final List<String> LEGS = List.of("leg_l2", "leg_r2", "leg_l3", "leg_r3", "leg_l4", "leg_r4");

    // ---- clips (animation.mossback_engine.<clip>) ----
    static final String IDLE = "idle", WALK = "walk", SUMMON = "summon", DIG = "dig", LOCK = "lock", TUNNEL = "tunnel",
            ERUPT = "erupt", ERUPT_FLIP = "erupt_flip", FLIPPED = "flipped", RIGHT_ITSELF = "right_itself", GYRE = "gyre",
            SLAM = "slam", DOUBLE_SLAM_L = "double_slam_l", DOUBLE_SLAM_R = "double_slam_r", STAMP = "stamp",
            COG_TOSS = "cog_toss", COG_TOSS_TWO = "cog_toss_two", EXHAUST = "exhaust", DOCK = "dock",
            SHED_PLATES = "shed_plates", DEATH = "death", WHIRR = "whirr";
    /** Ticks into a clip its blow lands (the moves' impact frames). */
    static final int SLAM_IMPACT = 30, DOUBLE_SECOND = 50, STAMP_IMPACT = 7, EXHAUST_BLOW = 25, TOSS_RELEASE = 15;
    static final int SUMMON_TICKS = 100, DEATH_TICKS = 40;

    // ---- zones ----
    static final String SHELL = "shell", FLESH = "flesh", HEART_ZONE = "heart", LEG_ZONE = "legs";
    static final float SHELL_HIT = 0.6F, FLESH_HIT = 1.0F, HEART_HIT = 2.0F, LEG_HIT = 0.8F;
    /** A leg's share of its health before it snaps to its stump; the shell cracks but never comes off (Dissonant sheds). */
    static final float LEG_SHARE = 0.12F, SHELL_SHARE = 1.0F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        for (String plate : PLATES) boxes.add(BossParts.Hitbox.of(plate + "_shell", SHELL));
        boxes.add(BossParts.Hitbox.of("head_shell", SHELL));
        boxes.add(BossParts.Hitbox.of("tail_shell", SHELL));
        for (String plate : PLATES) boxes.add(BossParts.Hitbox.of(plate, FLESH));
        boxes.add(BossParts.Hitbox.of(HEAD, FLESH));
        boxes.add(BossParts.Hitbox.of(TAIL, FLESH));
        boxes.add(BossParts.Hitbox.of(HEART, HEART_ZONE));
        for (String leg : LEGS) {
            boxes.add(BossParts.Hitbox.of(leg, leg));
            zones.add(BossParts.Zone.breaks(leg, LEG_HIT, LEG_SHARE, 0.0F).chips(Blocks.POLISHED_ANDESITE.defaultBlockState()));
        }
        zones.add(BossParts.Zone.breaks(SHELL, SHELL_HIT, SHELL_SHARE, 1.0F).chips(Blocks.RAW_COPPER_BLOCK.defaultBlockState()));
        zones.add(BossParts.Zone.weak(FLESH, FLESH_HIT));
        zones.add(BossParts.Zone.weak(HEART_ZONE, HEART_HIT));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState(), SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK);
    }

    /** What the clients play by entity event: the design's numbers (71 to 78), 79 for the summon, 80 to 83 its others. */
    enum Act {
        ERUPT_FLIP(MossbackRig.ERUPT_FLIP, 71), RIGHT_ITSELF(MossbackRig.RIGHT_ITSELF, 72), ERUPT(MossbackRig.ERUPT, 73),
        DOUBLE_SLAM_L(MossbackRig.DOUBLE_SLAM_L, 74), STAMP(MossbackRig.STAMP, 75), COG_TOSS(MossbackRig.COG_TOSS, 76),
        EXHAUST(MossbackRig.EXHAUST, 77), SHED_PLATES(MossbackRig.SHED_PLATES, 78), SUMMON(MossbackRig.SUMMON, 79),
        SLAM(MossbackRig.SLAM, 80), DOUBLE_SLAM_R(MossbackRig.DOUBLE_SLAM_R, 81), COG_TOSS_TWO(MossbackRig.COG_TOSS_TWO, 82);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds: vanilla stand-ins until #2163's own (the plan's § Sound names each) ----

    /** Its sounds by the plan's names, each on its stand-in: pistons, grindstone, rooted dirt, anvil, flute. */
    private static final Map<String, Holder<SoundEvent>> SOUND = Map.ofEntries(
            Map.entry("wake", SoundEvents.NOTE_BLOCK_FLUTE),
            Map.entry("dig", Holder.direct(SoundEvents.GRINDSTONE_USE)),
            Map.entry("lock", SoundEvents.NOTE_BLOCK_FLUTE),
            Map.entry("tunnel", Holder.direct(SoundEvents.ROOTED_DIRT_BREAK)),
            Map.entry("erupt", Holder.direct(SoundEvents.ANVIL_LAND)),
            Map.entry("flipped", Holder.direct(SoundEvents.PISTON_EXTEND)),
            Map.entry("slam", Holder.direct(SoundEvents.ANVIL_LAND)),
            Map.entry("stamp", Holder.direct(SoundEvents.PISTON_CONTRACT)),
            Map.entry("vine_sprout", Holder.direct(SoundEvents.CAVE_VINES_PLACE)),
            Map.entry("vine_root", Holder.direct(SoundEvents.CAVE_VINES_BREAK)),
            Map.entry("root_break", Holder.direct(SoundEvents.VINE_BREAK)),
            Map.entry("dock", Holder.direct(SoundEvents.GRINDSTONE_USE)),
            Map.entry("burn_off", Holder.direct(SoundEvents.BLAZE_SHOOT)),
            Map.entry("exhaust", Holder.direct(SoundEvents.FIRE_EXTINGUISH)),
            Map.entry("brake", Holder.direct(SoundEvents.ANVIL_PLACE)),
            Map.entry("cog_toss", Holder.direct(SoundEvents.CHAIN_PLACE)),
            Map.entry("cog_bounce", Holder.direct(SoundEvents.COPPER_PLACE)),
            Map.entry("cog_hit", Holder.direct(SoundEvents.COPPER_HIT)),
            Map.entry("cog_stop", Holder.direct(SoundEvents.COPPER_FALL)),
            Map.entry("gyre_spin", Holder.direct(SoundEvents.GRINDSTONE_USE)),
            Map.entry("crank", Holder.direct(SoundEvents.CHAIN_HIT)),
            Map.entry("socket", Holder.direct(SoundEvents.COPPER_PLACE)),
            Map.entry("vent_rattle", Holder.direct(SoundEvents.COPPER_GRATE_HIT)),
            Map.entry("vent_burst", Holder.direct(SoundEvents.FIRE_EXTINGUISH)),
            Map.entry("death", Holder.direct(SoundEvents.IRON_GOLEM_DEATH)));

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        Holder<SoundEvent> sound = SOUND.get(name);
        if (sound != null) level.playSound(null, at.x, at.y, at.z, sound.value(), SoundSource.HOSTILE, volume, pitch);
    }

    // ---- particles (boss_particles/mossback_engine.json) ----

    static final String P_STEAM = "steam", P_JET = "jet", P_SOOT = "soot", P_SPARK = "spark", P_SWARF = "swarf",
            P_MOSS_FIRE = "moss_fire", P_DUST = "dust", P_HEAVE = "heave", P_CHIPS = "chips", P_CLOD = "clod",
            P_MOSS = "moss";
    /** Tells on the floor: crushed-moss dust for lanes, the gauges' amber for its lamp beam. */
    static final DustParticleOptions MOSS_DUST = new DustParticleOptions(new Vector3f(0.42F, 0.55F, 0.26F), 1.6F);
    static final DustParticleOptions LAMP = new DustParticleOptions(new Vector3f(1.0F, 0.72F, 0.25F), 1.2F);
    static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1.0F, 0.45F, 0.12F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its dust until the set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_MOSS_FIRE) || n.equals(P_SPARK) ? EMBER : MOSS_DUST;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static RawAnimation loop(String clip) {
        return RawAnimation.begin().thenLoop(anim(clip));
    }

    private static RawAnimation hold(String clip) {
        return RawAnimation.begin().thenPlayAndHold(anim(clip));
    }

    private static final RawAnimation LOOP_IDLE = loop(IDLE), LOOP_WALK = loop(WALK), LOOP_TUNNEL = loop(TUNNEL),
            LOOP_FLIPPED = loop(FLIPPED), LOOP_GYRE = loop(GYRE), LOOP_WHIRR = loop(WHIRR), HOLD_DIG = hold(DIG),
            HOLD_LOCK = hold(LOCK), HOLD_DOCK = hold(DOCK);

    /**
     * Its controllers: the stance's pose on the world clock ("move": walking, digging in, locked, tunnelling, flipped,
     * docked, the gyre); the heart and cogs turning all fight ("whirr"); one "action" clip at a time by entity event.
     */
    static void register(MossbackEngineEntity engine, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(engine, "move", 5, state -> state.setAndContinue(switch (engine.stance()) {
            case DIGGING -> HOLD_DIG;
            case LOCKED -> HOLD_LOCK;
            case TUNNELLING -> LOOP_TUNNEL;
            case FLIPPED -> LOOP_FLIPPED;
            case DOCKING -> HOLD_DOCK;
            case GYRE -> LOOP_GYRE;
            case DORMANT, WALK -> state.isMoving() && !engine.revealing() ? LOOP_WALK : LOOP_IDLE;
        })));
        controllers.add(new WorldClockController<>(engine, "whirr", 0, state -> state.setAndContinue(LOOP_WHIRR)));
        AnimationController<MossbackEngineEntity> action = new AnimationController<>(engine, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, hold(DEATH));
        controllers.add(BossFx.on(action)); // steam, sparks, clods: boss_drafts/mossback_engine.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(MossbackEngineEntity engine, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                engine.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) engine.triggerAnim("action", DEATH);
        return false;
    }
}
