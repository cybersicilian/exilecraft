package com.cybersicilian.exile_frontier.boss.hundredcar;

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
 * The Hundredcar's rig (docs/bosses/30-hundredcar.md § Model and § Animations, #3078). Two models: the head
 * ({@code geo/entity/hundredcar.geo.json}), which is the boss entity, and the one car every car shares
 * ({@code hundredcar_car}), drawn once a car from the path buffer by {@code client/HundredcarRenderer}. The cars have
 * no clips in the game: their lid, lenses, lamp, drawbar and cutter are driven from what their piece is doing.
 *
 * <p>Zones (the head's): the six crown petals take ×0.5 and break one by one, each lengthening the Breach's tell; the
 * maw inside the open crown takes ×1.5; the lens eye ×1. Car plating (×0.25) and the couplings are not zones of the
 * head: they are {@link HundredcarCarEntity} boxes, kept only for cars near a player.
 */
final class HundredcarRig {
    private HundredcarRig() {
    }

    static final String MODEL = "hundredcar", CAR_MODEL = "hundredcar_car";
    static final float SCALE = 1.0F;
    static final int PETALS = 6;
    static final String MAW = "maw", EYE = "lens_eye";
    static final float PETAL_HIT = 0.5F, MAW_HIT = 1.5F, EYE_HIT = 1.0F, PLATING_HIT = 0.25F, PETAL_SHARE = 0.02F;

    static String petal(int i) {
        return "petal_" + i;
    }

    static final BossParts.Spec PARTS = parts();

    private static BossParts.Spec parts() {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        for (int i = 0; i < PETALS; i++) {
            boxes.add(BossParts.Hitbox.of(petal(i)));
            zones.add(BossParts.Zone.breaks(petal(i), PETAL_HIT, PETAL_SHARE, PETAL_HIT).chips(Blocks.IRON_BLOCK.defaultBlockState()));
        }
        boxes.add(BossParts.Hitbox.of(MAW));
        zones.add(BossParts.Zone.weak(MAW, MAW_HIT));
        boxes.add(BossParts.Hitbox.of(EYE));
        zones.add(BossParts.Zone.weak(EYE, EYE_HIT));
        return new BossParts.Spec(ExileFrontier.id(MODEL), SCALE, boxes, zones, Blocks.IRON_BLOCK.defaultBlockState(),
                SoundEvents.ANVIL_LAND, SoundEvents.ANVIL_DESTROY);
    }

    // ---- clips (animation.hundredcar.<clip>) and their ticks (the plan's table) ----

    static final String IDLE = "idle", DEATH = "death";
    static final int THUMP_TICKS = 60, RISE_TICKS = 100, REAR_TICKS = 24, STAGGER_TICKS = 24, DEATH_TICKS = 200;

    /** What the clients play by entity event. */
    enum Act {
        CROWN_OPEN("crown_open", 70), BITE("bite", 71), REAR("rear", 72), SLAM("slam", 73), STAGGER("stagger", 78),
        RISE("rise", 79);

        final String clip;
        final byte event;

        Act(String clip, int event) {
            this.clip = clip;
            this.event = (byte) event;
        }
    }

    // ---- sounds (exile_frontier:boss.hundredcar.<name>, sounds.json: vanilla stand-ins until its own .ogg) ----

    static final String S_THUMP = "thump", S_RUMBLE = "rumble", S_GRIND = "grind", S_CLATTER = "clatter", S_HUM = "hum",
            S_WHINE = "whine", S_CRACK = "crack", S_LID = "lid", S_SHRIEK = "shriek", S_CLANG = "clang";

    static void sound(Level level, Vec3 at, String name, float volume, float pitch) {
        BossSound.play(level, at, "boss." + MODEL + "." + name, volume, pitch);
    }

    // ---- particles (boss_particles/hundredcar.json) ----

    static final String P_SPOIL = "spoil", P_BEAM = "lens_beam", P_SPARK = "coupling_spark", P_DUST = "crest_dust";
    /** The amber of the end-of-train lamps: Hollow's deep tail shows as an amber crest. */
    static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1.0F, 0.66F, 0.1F), 1.4F);
    /** Hollow's leash wall. */
    static final DustParticleOptions WALL = new DustParticleOptions(new Vector3f(0.75F, 0.88F, 1.0F), 1.6F);
    private static final DustParticleOptions STAND_IN = new DustParticleOptions(new Vector3f(0.6F, 0.55F, 0.5F), 1.4F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}; a grey dust if its set is missing, never a crash mid-fight. */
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

    static void register(HundredcarEntity head, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(head, "move", 5, state -> state.setAndContinue(LOOP_IDLE)));
        AnimationController<HundredcarEntity> action = new AnimationController<>(head, "action", 0, state -> PlayState.STOP);
        for (Act act : Act.values()) action.triggerableAnim(act.clip, RawAnimation.begin().thenPlay(anim(act.clip)));
        action.triggerableAnim(DEATH, RawAnimation.begin().thenPlayAndHold(anim(DEATH)));
        controllers.add(BossFx.on(action));
    }

    /** Client: plays the clip entity event {@code id} names. True when the event was one of its own. */
    static boolean play(HundredcarEntity head, byte id) {
        for (Act act : Act.values()) {
            if (id == act.event) {
                head.triggerAnim("action", act.clip);
                return true;
            }
        }
        if (id == EntityEvent.DEATH) head.triggerAnim("action", DEATH);
        return false;
    }
}
