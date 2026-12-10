package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;

/**
 * The three Echoes' rigs in one place (docs/bosses/21-echoes.md § Model, § Animations), as
 * {@code tools/textures/boss_drafts/echoes_clips.py} writes them: each Echo's model, its clips by entity event (from 70,
 * in the plan's order), its parts and its sounds; the particles all three share ({@code boss_particles/echoes.json}).
 * Every Echo has an {@code idle} loop, a {@code rise} (its summon and omen: it climbs out of its shard of the Star's
 * shell) and {@code death}, set in the sky: the shell drifts off and the core rises as a point of light.
 */
public final class EchoesRig {
    private EchoesRig() {
    }

    static final String IDLE = "idle", RISE = "rise", SET_IN_SKY = "death", STAGGER = "stagger";
    /** The rise's length (the reveal holds it) and the death's: the core keeps rising for 100 ticks. */
    static final int RISE_TICKS = 80, DEATH_TICKS = 100;
    static final byte RISE_EVENT = 90;

    /** One Echo: its model, its own clips in event order (70 on), its parts and its death message key. */
    public enum Echo {
        /** The Remembered Fall, Foretold Ruin: a caged star with a burning tail; a ghost three seconds ahead. */
        FALL("remembered_fall", "fall_core", 2.25F, 5.0F, "fly", List.of("fall_tail_0"),
                List.of("dive_rise", "dive", "tail_coil", "tail_spin", "shell_open", "wedge_slam", "fall_climb", "fall",
                        "crater_dive", "trail", "stagger"),
                List.of("fall_shell_top", "fall_shell_bottom", "fall_shell_left", "fall_shell_right")),
        /** The Broken Chord, Sundered Harmony: a cracked cube leaking light, four crystal notes circling it. */
        CHORD("broken_chord", "chord_heart", 1.75F, 2.5F, "drift", List.of(),
                List.of("call", "arpeggio", "sweep", "stagger", "hold_the_chord"),
                List.of("chord_plate_n", "chord_plate_s", "chord_plate_e", "chord_plate_w", "chord_plate_up",
                        "chord_plate_down")),
        /** The First Voice, Mocking Chorus: a robed figure of light, a star for a head, cymbal-plates for hands. */
        VOICE("first_voice", "voice_head", 1.5F, 5.5F, "glide", List.of(),
                List.of("voice", "clap", "rod_fling", "sing_line", "fold", "glide", "stagger"),
                List.of("voice_left_plate", "voice_right_plate"));

        public final String model, core;
        public final float width, height;
        /** The loop its "move" controller plays while it travels (the idle while it holds still). */
        final String move;
        final List<String> clips, plates;
        final BossParts.Spec parts;

        Echo(String model, String core, float width, float height, String move, List<String> struck, List<String> clips,
             List<String> plates) {
            this.model = model;
            this.core = core;
            this.width = width;
            this.height = height;
            this.move = move;
            this.clips = clips;
            this.plates = plates;
            this.parts = parts(model, core, plates, struck);
        }

        /** The event that plays clip {@code clip} of this Echo. */
        byte event(String clip) {
            int i = clips.indexOf(clip);
            if (i < 0) throw new IllegalArgumentException(model + " has no clip " + clip);
            return (byte) (70 + i);
        }

        /** The clip event {@code id} plays, or null. */
        String clip(byte id) {
            if (id == RISE_EVENT) return RISE;
            int i = id - 70;
            return i >= 0 && i < clips.size() ? clips.get(i) : null;
        }

        String sound(String name) {
            return "boss." + model + "." + name;
        }

        String defeated() {
            return "exile_frontier.boss." + model + ".defeated";
        }
    }

    /** A shell plate cracks off under blows (a fifth of the Echo's health each) and takes 1.2 times; the core is the
     * Echo itself; {@code struck} bones (the Fall's burning tail) take blows on their own boxes and never break. */
    static final float PLATE_HIT = 1.2F, PLATE_SHARE = 0.2F;

    private static BossParts.Spec parts(String model, String core, List<String> plates, List<String> struck) {
        List<BossParts.Hitbox> boxes = new ArrayList<>();
        List<BossParts.Zone> zones = new ArrayList<>();
        // A struck bone has no zone of its own: its blows land on the core's (Hitbox.of(bone) alone names a zone after
        // the bone, which the Spec refuses at load: "unknown zone in Hitbox[bone=fall_tail_0]").
        for (String bone : struck) boxes.add(BossParts.Hitbox.of(bone, core));
        for (String plate : plates) {
            boxes.add(BossParts.Hitbox.of(plate));
            zones.add(BossParts.Zone.breaks(plate, PLATE_HIT, PLATE_SHARE, 0.0F));
        }
        boxes.add(BossParts.Hitbox.of(core));
        zones.add(BossParts.Zone.breaks(core, 1.0F, 0.0F, 1.0F));
        return new BossParts.Spec(ExileFrontier.id(model), 1.0F, List.copyOf(boxes), List.copyOf(zones),
                Blocks.BLACKSTONE.defaultBlockState(), SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_CLUSTER_BREAK);
    }

    // ---- particles (boss_particles/echoes.json, shared by the three) ----

    static final String PARTICLES = "echoes";
    static final String P_STARFIRE = "starfire", P_SHARD = "shell_shard", P_MOTE = "echo_mote", P_RING = "voice_ring",
            P_SPARK = "note_spark";
    static final DustParticleOptions SHELL = new DustParticleOptions(new Vector3f(0.1F, 0.09F, 0.14F), 1.4F);
    static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(0.85F, 0.92F, 1.0F), 1.2F);
    private static final Map<String, ParticleOptions> FX = new ConcurrentHashMap<>();

    /** Its own particle {@code name}, or its dust until the set ships. */
    static ParticleOptions fx(String name) {
        return FX.computeIfAbsent(name, n -> {
            try {
                return BossParticles.of(PARTICLES).get(n);
            } catch (IllegalStateException missing) {
                return n.equals(P_SHARD) ? SHELL : LIGHT;
            }
        });
    }
}
