package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile.rules.boss.ConcordRules.Coupling;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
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
 * The Concord Engine's rig (docs/bosses/25-concord-engine.md § Model and § Animations, #2074). The three engines are
 * drawn by their own models, yoked in place; the Concord's own model ({@code geo/entity/concord_engine.geo.json},
 * {@code tools/textures/boss_drafts/concord_engine_rig.py}) is what couples them: the {@code bedplate} and its four
 * bolts under the crane's footing, the {@code reins} from the boom heads down to the worm's jaw hinges, the
 * {@code perch} bar and its clamp on the mast, each with its lamp, and the yard's four hoist chains.
 *
 * <p>Zones: the three couplings. The reins and the perch clang (×0): they are sprung by their engines' levers, never
 * by blows. The bedplate's bolts take blows only while an overreach has bared them
 * ({@code ConcordEngineEntity.hurtPart}).
 */
final class ConcordRig {
    private ConcordRig() {
    }

    static final String MODEL = "concord_engine";
    static final float SCALE = 1.0F;

    // ---- bones and zones ----
    static final String BEDPLATE = "bedplate", REINS = "reins", PERCH = "perch";

    /** The bone (and zone) a coupling is. */
    static String bone(Coupling c) {
        return switch (c) {
            case BEDPLATE -> BEDPLATE;
            case REINS -> REINS;
            case PERCH -> PERCH;
        };
    }

    static final BossParts.Spec PARTS = new BossParts.Spec(ExileFrontier.id(MODEL), SCALE,
            List.of(BossParts.Hitbox.of(BEDPLATE), BossParts.Hitbox.of(REINS), BossParts.Hitbox.of(PERCH)),
            List.of(BossParts.Zone.breaks(BEDPLATE, 1.0F, 0.0F, 1.0F).chips(Blocks.IRON_BLOCK.defaultBlockState()),
                    BossParts.Zone.breaks(REINS, 0.0F, 0.0F, 0.0F).chips(Blocks.CHAIN.defaultBlockState()),
                    BossParts.Zone.breaks(PERCH, 0.0F, 0.0F, 0.0F).chips(Blocks.IRON_BLOCK.defaultBlockState())),
            Blocks.IRON_BLOCK.defaultBlockState(), SoundEvents.ANVIL_LAND, SoundEvents.ANVIL_DESTROY);

    // ---- clips (animation.concord_engine.<clip>) and their ticks (the plan's table) ----
    static final String IDLE = "idle", DEATH = "death";
    static final int SUMMON_TICKS = 100, SPRING_TICKS = 40, DEATH_TICKS = 200;

    /** What the clients play by entity event. */
    enum Act {
        SUMMON("summon", 70), COUPLE("couple", 71), BEDPLATE_SPRING("bedplate_spring", 72),
        REINS_SPRING("reins_spring", 73), PERCH_SPRING("perch_spring", 74), RELOCK_BEDPLATE("relock_bedplate", 75),
        RELOCK_REINS("relock_reins", 76), RELOCK_PERCH("relock_perch", 77), STAGGER("stagger", 78), SPLIT("split", 79);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }

        static Act spring(Coupling c) {
            return c == Coupling.BEDPLATE ? BEDPLATE_SPRING : c == Coupling.REINS ? REINS_SPRING : PERCH_SPRING;
        }

        static Act relock(Coupling c) {
            return c == Coupling.BEDPLATE ? RELOCK_BEDPLATE : c == Coupling.REINS ? RELOCK_REINS : RELOCK_PERCH;
        }
    }

    // ---- sounds (exile_frontier:boss.concord_engine.<name>, sounds.json: vanilla stand-ins until its own .ogg) ----
    static final String S_MUSTER = "muster", S_COUPLE = "couple", S_SPRING = "spring", S_RELOCK = "relock";

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        BossSound.play(level, at, "boss." + MODEL + "." + name, volume, pitch);
    }

    // ---- particles (boss_particles/concord_engine.json: only what the coupling adds) ----
    static final String P_STEAM = "vent", P_ARC = "arc", P_PULSE = "pulse", P_PALL = "pall";
    /** The lamp's mark on a player: the Harrier's red, shown before the lunge it draws. */
    static final DustParticleOptions MARK = new DustParticleOptions(new Vector3f(1.0F, 0.18F, 0.12F), 1.6F);
    /** The bared bolts' line under the crane's footing. */
    static final DustParticleOptions BOLTS = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.4F), 1.2F);
    private static final DustParticleOptions STAND_IN = new DustParticleOptions(new Vector3f(0.85F, 0.9F, 1.0F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; a pale dust if its set is missing, never a crash mid-fight. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(MODEL).get(n);
            } catch (IllegalStateException missing) {
                return STAND_IN;
            }
        });
    }

    // ---- controllers ----

    private static String anim(String clip) {
        return "animation." + MODEL + "." + clip;
    }

    private static final RawAnimation LOOP_IDLE = RawAnimation.begin().thenLoop(anim(IDLE));

    /**
     * The couplings strain in {@code idle}; one action clip at a time by entity event, no blend. Which lamp is lit, the
     * hoists and the sheared bolts are not clips: {@code ConcordEngineGeoModel} reads them off the synced state.
     */
    static void register(ConcordEngineEntity concord, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(concord, "move", 5, state -> state.setAndContinue(LOOP_IDLE)));
        AnimationController<ConcordEngineEntity> action = new AnimationController<>(concord, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action)); // steam, arcs and the clank of each coupling: its clips' own effects
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its own. */
    static boolean play(ConcordEngineEntity concord, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                concord.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) concord.triggerAnim("action", DEATH);
        return false;
    }
}
