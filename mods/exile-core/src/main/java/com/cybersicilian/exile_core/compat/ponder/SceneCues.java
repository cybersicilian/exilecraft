package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Verb;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.process.client.Processes;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Cue kit (docs/diegetic-tells.md, cue/Cue) played in a Ponder scene as in the world, so a scene teaches the same
 * feedback the player then meets (Ian, 2026-12-12: "ponder should use cues"). Each cue looks as it does in play:
 * <ul>
 *   <li>{@code want}: the dust, and a bobbing ghost of each thing wanted in turn;</li>
 *   <li>{@code no}: the dust, and the why-mark, named (with ghosts of the answer when {@code items} are given);</li>
 *   <li>{@code mark}: a puff of dust at a spot (the gap in a kiln's lining);</li>
 *   <li>{@code show}: a ghost of what is in it;</li>
 *   <li>{@code glance}: the brass dial, its needle settling on {@code share} in its gauge's tint;</li>
 *   <li>{@code done}: the motes of a finish; {@code made}: the made things pop up over the block and are gone;</li>
 *   <li>{@code took}: a set-down settling; {@code stirred}: splashes; {@code burst}: a burst of {@code particle}.</li>
 * </ul>
 * Scenes don't play sound, so the knock, chime and slosh are seen, not heard. A beat lists its own {@code "cues"}; on
 * top of those every scene plays what its steps would cue in play ({@link #auto}).
 */
final class SceneCues {
    /** One cue: its kind, the cell it plays at (the beat's focus when absent), and what it carries. */
    record Play(String cue, @Nullable BlockPos at, List<String> items, @Nullable String why, @Nullable String gauge,
                double share, @Nullable String particle) {
        static Play of(String cue, List<String> items) { return new Play(cue, null, items, null, null, 0, null); }
    }

    private SceneCues() {}

    static List<Play> parse(@Nullable JsonArray a) {
        List<Play> out = new ArrayList<>();
        if (a == null) return out;
        for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            List<String> items = new ArrayList<>();
            if (o.has("items")) for (JsonElement i : o.getAsJsonArray("items")) items.add(i.getAsString());
            BlockPos at = null;
            if (o.has("at")) {
                JsonArray p = o.getAsJsonArray("at");
                at = new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
            }
            out.add(new Play(o.get("cue").getAsString(), at, items, str(o, "why"), str(o, "gauge"),
                    o.has("share") ? o.get("share").getAsDouble() : 1, str(o, "particle")));
        }
        return out;
    }

    /**
     * What a step cues in play without being told: a thing set in ({@code ADD}, {@code FUEL}) is taken with a knock, a
     * stroke ({@code WORK}) knocks dust from the block, a refusal ({@code why}) is the knock, the dust and the named
     * mark, and the scene's last step finishes: the motes, and what the process makes pops up.
     */
    static List<Play> auto(ProcessScene scene, ProcessScene.Beat beat, int n, @Nullable Verb verb) {
        List<Play> out = new ArrayList<>();
        if (verb == Verb.ADD || verb == Verb.FUEL) out.add(Play.of("took", List.of()));
        if (verb == Verb.WORK) out.add(Play.of("mark", List.of()));
        if (n == scene.beats().size() && scene.title() == null) {
            out.add(Play.of("done", List.of()));
            Processes.all().stream().filter(p -> p.id().equals(scene.process())).findFirst()
                    .map(p -> p.out().stream().filter(id -> !id.startsWith("#")).limit(3).toList())
                    .filter(made -> !made.isEmpty())
                    .ifPresent(made -> out.add(Play.of("made", made)));
        }
        return out;
    }

    /** Plays {@code cue} at {@code focus} (or the cue's own cell). */
    static void play(SceneBuilder scene, SceneBuildingUtil util, BlockPos focus, Play cue) {
        BlockPos at = cue.at() != null ? cue.at() : focus;
        Vec3 c = util.vector().centerOf(at);
        List<ItemStack> items = cue.items().stream().map(ProcessScene::stack).filter(s -> !s.isEmpty()).toList();
        switch (cue.cue().toLowerCase(Locale.ROOT)) {
            case "want" -> {
                dust(scene, c);
                add(scene, new Cue.Show(Cue.WANT, c, 0, 0, items));
            }
            case "no" -> {
                dust(scene, c);
                Why why = why(cue.why());
                if (why == null && items.isEmpty()) return;   // a plain refusal is the knock and dust alone
                add(scene, new Cue.Show(items.isEmpty() ? Cue.NO : Cue.WANT, c, 0, 0, items,
                        (byte) (why == null ? -1 : why.ordinal()), why != null));
            }
            case "mark" -> dust(scene, c);
            case "show" -> add(scene, new Cue.Show(Cue.SHOW, c, 0, 0, items));
            case "glance" -> add(scene, new Cue.Show(Cue.GLANCE, c, (float) Math.max(0, Math.min(1, cue.share())),
                    gauge(cue.gauge()).tint, items));
            case "done" -> motes(scene, c.add(0, 0.4, 0), ParticleTypes.WAX_OFF, 6);
            case "made" -> {
                motes(scene, c.add(0, 0.9, 0), ParticleTypes.POOF, 3);
                add(scene, new Cue.Show(Cue.SHOW, c.add(0, 0.65, 0), 0, 0, items));
            }
            case "took" -> motes(scene, c.add(0, 0.5, 0), ParticleTypes.SMOKE, 2);
            case "stirred" -> motes(scene, c.add(0, 0.4, 0), ParticleTypes.SPLASH, 8);
            case "burst" -> motes(scene, c.add(0, 0.4, 0), particle(cue.particle()), 8);
            default -> {}
        }
    }

    /** The dust where something was tried: four wisps of smoke at the top of the block, as CueRenderer puffs them. */
    private static void dust(SceneBuilder scene, Vec3 c) {
        scene.effects().emitParticles(c.add(0, 0.45, 0),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.SMOKE, new Vec3(0, 0.01, 0)), 4, 1);
    }

    private static void motes(SceneBuilder scene, Vec3 at, ParticleOptions particle, int count) {
        scene.effects().emitParticles(at, scene.effects().simpleParticleEmitter(particle, new Vec3(0, 0.02, 0)), count, 1);
    }

    private static void add(SceneBuilder scene, Cue.Show show) {
        scene.addInstruction(s -> s.addElement(new SceneCueElement(show).bornAt(s.getCurrentTime())));
    }

    @Nullable
    private static Why why(@Nullable String name) {
        if (name == null) return null;
        try {
            return Why.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Cue.Gauge gauge(@Nullable String name) {
        try {
            return name == null ? Cue.Gauge.PROGRESS : Cue.Gauge.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Cue.Gauge.PROGRESS;
        }
    }

    private static ParticleOptions particle(@Nullable String id) {
        ResourceLocation rl = id == null ? null : ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.PARTICLE_TYPE.get(rl) instanceof SimpleParticleType t ? t : ParticleTypes.POOF;
    }

    @Nullable
    private static String str(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : null;
    }
}
