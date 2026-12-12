package com.cybersicilian.exile_core.compat.ponder;

import com.cybersicilian.exile_core.cue.Verb;
import com.cybersicilian.exile_core.process.client.Processes;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.element.InputElementBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * The floating tell a station shows in play (docs/diegetic-tells.md, layer 2), shown in a Ponder scene beside the
 * block a step works: the steel verb mark (ADD, FUEL, WORK, TAKE, WAIT) and, for ADD, FUEL and WORK, what goes in or
 * the tool. So a scene teaches the same marks the player then meets in the world (Ian, 2026-12-12: scenes "should also
 * show some of the diegetic components").
 *
 * <p>Which mark a beat shows, first match wins: the beat's own {@code "tell"} ({@code "add"}, ..., or {@code "none"});
 * the process card's {@code lit} map (the step a block says is next, read backwards); else a guess from the beat: a
 * left click with a tool is WORK, a right click with an item on a block an earlier beat stood up is ADD, and an
 * empty-handed beat at such a block that reads as a tell is WAIT.
 */
final class SceneTells {
    private SceneTells() {}

    /** Each beat's mark (beats counted from 1); beats with none are absent. */
    static Map<Integer, Verb> verbs(ProcessScene scene, Map<BlockPos, Integer> claims) {
        Map<Integer, String> keyed = new HashMap<>();
        if (scene.title() == null) {
            Processes.all().stream().filter(p -> p.id().equals(scene.process())).findFirst()
                    .ifPresent(p -> p.lit().forEach((key, n) -> keyed.putIfAbsent(n, key)));
        }
        Map<Integer, Verb> out = new HashMap<>();
        for (int n = 1; n <= scene.beats().size(); n++) {
            ProcessScene.Beat b = scene.beats().get(n - 1);
            Verb v = b.tell() != null ? named(b.tell()) : keyed.containsKey(n) ? fromKey(keyed.get(n)) : guess(scene, b, n, claims);
            if (v != null) out.put(n, v);
        }
        return out;
    }

    /** Shows {@code verb} beside {@code at} for {@code ticks}, with the held item as its ghost where the mark takes one. */
    static void show(SceneBuilder scene, SceneBuildingUtil util, BlockPos at, Verb verb, ItemStack held, int ticks) {
        InputElementBuilder mark = scene.overlay()
                .showControls(util.vector().blockSurface(at, Direction.EAST), Pointing.LEFT, ticks)
                .showing((g, x, y) -> g.blit(verb.sprite(), x, y, 0, 0, 16, 16, 16, 16));
        boolean ghost = verb == Verb.ADD || verb == Verb.FUEL || verb == Verb.WORK;
        if (ghost && !held.isEmpty()) mark.withItem(held);
    }

    @Nullable
    private static Verb named(String name) {
        try {
            return "none".equals(name) ? null : Verb.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** A {@code Tells.key}: {@code load:fuel}, {@code load:<what>}, {@code stroke[:what]}, {@code take}, {@code wait}. */
    @Nullable
    private static Verb fromKey(String key) {
        if (key.equals("load:fuel")) return Verb.FUEL;
        if (key.startsWith("load:")) return Verb.ADD;
        if (key.startsWith("stroke")) return Verb.WORK;
        if (key.equals("take")) return Verb.TAKE;
        if (key.equals("wait")) return Verb.WAIT;
        return null;   // blocked: the scene's why-mark says it
    }

    @Nullable
    private static Verb guess(ProcessScene scene, ProcessScene.Beat b, int n, Map<BlockPos, Integer> claims) {
        Integer stood = claims.get(b.focus());
        boolean standing = stood != null && stood < n;
        if (b.item() == null) return standing && b.say() != null && scene.tells(b.focus()) ? Verb.WAIT : null;
        if (b.left()) return Verb.WORK;
        return standing ? Verb.ADD : null;
    }
}
