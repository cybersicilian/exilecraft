package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
 * The Crucible Wyrm's rig (docs/bosses/17-crucible-wyrm.md § Model and § Animations, #3104): its bones, clips, part
 * zones, limbs, sounds and particles, and the controllers that play them. The model is one chained GeckoLib model
 * ({@code geo/entity/crucible_wyrm.geo.json}: a crucible head, eighteen glass beads on iron collars, each bead its parent
 * of the next, a tail and a fluke), drawn by {@code tools/textures/boss_drafts/crucible_wyrm_moves.py}. The plan's
 * beads trail the path the head swam (#3145): their hitboxes by the spec's solver ({@link CrucibleWyrmEntity#rideBone}),
 * their bones by the model, on top of what the clips pose.
 */
final class WyrmRig {
    private WyrmRig() {
    }

    static final String MODEL = "crucible_wyrm";
    static final float SCALE = 1.0F;

    // ---- bones ----
    static final String HEAD = "head", JAW = "jaw", CREST = "crest", TAIL = "tail_a";
    static final int BEADS = 18;

    /** Bead {@code i}'s glass shell (1 to 18, head to tail): each its own zone, holding 5% of its health. */
    static String shell(int i) {
        return String.format("bead_%02d_shell", i);
    }

    /** How far behind the head bead {@code i}'s middle rides, in blocks of path: each bead is two blocks long. */
    static double arcOfBead(int i) {
        return 1.25 + 2.0 * (i - 1);
    }

    /** How far behind the head {@code bone}'s hitbox rides, or -1 for one its clips place (the head). */
    static double arcOf(String bone) {
        if (bone.equals(TAIL)) return arcOfBead(BEADS + 1);
        if (!bone.startsWith("bead_") || bone.length() < 7) return -1.0;
        try {
            return arcOfBead(Integer.parseInt(bone.substring(5, 7)));
        } catch (NumberFormatException e) {
            return -1.0;
        }
    }

    // ---- clips (animation.crucible_wyrm.<clip>) ----
    static final String SWIM = "swim", DEATH = "death", SUMMON = "summon";
    static final String BREACH = "breach", SPIT = "spit", BLOW = "blow", DIVE_TELL = "dive_tell", DIVE = "dive",
            TAIL_LASH = "tail_lash", SHATTER = "shatter", KILN_BREATH = "kiln_breath", BEACH_LUNGE = "beach_lunge",
            FLINCH = "flinch", FINAL_SET = "final_set", ROLL = "roll", GATE_RAM = "gate_ram", STAGGER = "stagger";
    /** Fired, the finisher: the coil closing round the player, and the coil firing white. */
    static final String COIL_SEIZE = "coil_seize", FIRE = "fire";
    /** The catch: the fins snap up under a stranded rider (riding is slice 2, #3145). */
    static final String SHRUG = "shrug";

    // ---- timings, ticks (the clips key the same beats) ----
    static final int SUMMON_TICKS = 80, BREACH_TELL = 40, BREACH_RUN = 20, SPIT_TELL = 20, LASH_TELL = 30,
            DIVE_TELL_TICKS = 15, DIVE_TICKS = 20, DEATH_TICKS = 100;
    /** Ticks into the finisher's clips the coil closes on the player and fires. */
    static final int SEIZE_IMPACT = 14, FIRE_IMPACT = 24;

    // ---- zones ----
    static final String HEAD_ZONE = "head";
    /** A bead's share of its max health (the plan's 5%, eighteen of them 90%); its dark core takes half once bare. */
    static final float BEAD_HIT = 1.0F, BEAD_SHARE = 0.05F, CORE_BARE = 0.5F, TAIL_HIT = 1.0F, TAIL_SHARE = 0.04F;

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        boxes.add(BossParts.Hitbox.of(HEAD, HEAD_ZONE));
        zones.add(BossParts.Zone.breaks(HEAD_ZONE, 1.0F, 0.0F, 1.0F));
        for (int i = 1; i <= BEADS; i++) {
            boxes.add(BossParts.Hitbox.of(shell(i)));
            zones.add(BossParts.Zone.breaks(shell(i), BEAD_HIT, BEAD_SHARE, CORE_BARE)
                    .chips(Blocks.ORANGE_STAINED_GLASS.defaultBlockState()));
        }
        boxes.add(BossParts.Hitbox.of(TAIL));
        zones.add(BossParts.Zone.breaks(TAIL, TAIL_HIT, TAIL_SHARE, 0.0F).chips(Blocks.ORANGE_STAINED_GLASS.defaultBlockState()));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, List.copyOf(boxes), List.copyOf(zones),
                Blocks.MAGMA_BLOCK.defaultBlockState(), SoundEvents.GLASS_HIT, SoundEvents.GLASS_BREAK,
                (boss, bone, posed) -> boss instanceof CrucibleWyrmEntity wyrm ? wyrm.rideBone(bone, posed) : posed);
    }

    /** Its tail snapped off at the first joint: the tail lash is gone, and it swims a little slower. */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder().tail("tail_a", 0.1F, TAIL_LASH).build());

    /** What the clients play by entity event: the plan's events from 70, its rise out of the glass 86. */
    enum Act {
        BREACH(WyrmRig.BREACH, 70), SPIT(WyrmRig.SPIT, 71), BLOW(WyrmRig.BLOW, 72), DIVE_TELL(WyrmRig.DIVE_TELL, 73),
        DIVE(WyrmRig.DIVE, 74), TAIL_LASH(WyrmRig.TAIL_LASH, 75), SHATTER(WyrmRig.SHATTER, 76),
        KILN_BREATH(WyrmRig.KILN_BREATH, 77), BEACH_LUNGE(WyrmRig.BEACH_LUNGE, 78), FLINCH(WyrmRig.FLINCH, 79),
        FINAL_SET(WyrmRig.FINAL_SET, 80), ROLL(WyrmRig.ROLL, 81), GATE_RAM(WyrmRig.GATE_RAM, 82),
        STAGGER(WyrmRig.STAGGER, 83), SHRUG(WyrmRig.SHRUG, 84), SUMMON(WyrmRig.SUMMON, 86);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:entity.crucible_wyrm.<name>, docs/bosses/17-crucible-wyrm.md § Sound) ----

    static final String S_BREACH_TELL = "breach_tell", S_SPIT_TELL = "spit_tell", S_TAIL_TELL = "tail_tell",
            S_DIVE_TELL = "dive_tell", S_BOIL = "boil", S_DEATH = "death";
    /** Slice 2 (#3145): the ride, the basin's working parts, the coil, the wake and the crabs. */
    static final String S_BOARDABLE = "boardable", S_RIDE = "ride", S_ROLL_TELL = "roll_tell", S_SHRUG = "shrug",
            S_DIVE = "dive", S_HISS = "hiss", S_SET = "set", S_FORGE_BELL = "forge_bell", S_CHAIN_SNAP = "chain_snap",
            S_COIL_TELL = "coil_tell", S_WAKE_TELL = "wake_tell", S_SLOP = "slop", S_CLACK = "crab_clack";
    /** The leftovers (#3453): the last ride's gate and set, the lunge's tell, Dissonant's cullet rain. */
    static final String S_LUNGE_TELL = "lunge_tell", S_GATE_RAM_TELL = "gate_ram_tell", S_GATE_RAM = "gate_ram",
            S_FINAL_SET = "final_set", S_CULLET = "cullet";

    /** Plays {@code exile_frontier:entity.crucible_wyrm.<name>} at {@code at}. */
    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        ResourceLocation id = ExileFrontier.id("entity." + MODEL + "." + name);
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        level.playSound(null, at.x, at.y, at.z, sound != null ? sound : SoundEvent.createVariableRangeEvent(id),
                SoundSource.HOSTILE, volume, pitch);
    }

    // ---- particles (boss_particles/crucible_wyrm.json) ----

    static final String P_EMBER = "glass_ember", P_SPLASH = "molten_splash", P_SPARK = "kiln_spark", P_SHARD = "glass_shard";
    /** Tells drawn on the floor: the white-hot seam of a lane or a ring. */
    static final DustParticleOptions KILN = new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.42F), 1.6F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; its tell dust until its set ships, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return KILN;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_SWIM = RawAnimation.begin().thenLoop(anim(SWIM));

    /**
     * Its controllers: the swim on the world clock, always (it is never still in the glass); one "action" clip at a
     * time by entity event, with no blend.
     */
    static void register(CrucibleWyrmEntity wyrm, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(wyrm, "move", 5, state -> state.setAndContinue(LOOP_SWIM)));
        AnimationController<CrucibleWyrmEntity> action = new AnimationController<>(wyrm, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(COIL_SEIZE, RawAnimation.begin().thenPlay(anim(COIL_SEIZE)));
        action.triggerableAnim(FIRE, RawAnimation.begin().thenPlay(anim(FIRE)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // embers, splashes, sparks, shards: boss_drafts/crucible_wyrm.effects.json
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its acts. */
    static boolean play(CrucibleWyrmEntity wyrm, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                wyrm.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) wyrm.triggerAnim("action", DEATH);
        return false;
    }
}
