package com.cybersicilian.exile_frontier.boss.fx;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A boss's own sound events, {@code exile_frontier:<path>} as {@code assets/exile_frontier/sounds.json} lists them
 * (#2070, #2163, #2200). The code names the event and never the sound behind it: an event may stand in for a vanilla
 * one in sounds.json (marked {@code "_doc": "Stand-in ..."}) until its own {@code .ogg} is made, and the swap touches
 * sounds.json alone. The events are not registered: a variable-range event plays by its id on every client, as the
 * clips' sound keyframes ({@code BossFxClient.sound}) and the scenes' cues do.
 */
public final class BossSound {
    private static final Map<String, SoundEvent> EVENTS = new ConcurrentHashMap<>();

    private BossSound() {
    }

    /** The event {@code exile_frontier:<path>}, as {@code "entity.kaplan.stride"}. */
    public static SoundEvent event(String path) {
        return EVENTS.computeIfAbsent(path, p -> SoundEvent.createVariableRangeEvent(ExileFrontier.id(p)));
    }

    /** Plays {@code path} at {@code x y z} to everyone near, from {@code source}. */
    public static void play(Level level, double x, double y, double z, String path, SoundSource source, float volume,
            float pitch) {
        level.playSound(null, x, y, z, event(path), source, volume, pitch);
    }

    /** Plays {@code path} at {@code at}, as a hostile sound. */
    public static void play(Level level, Vec3 at, String path, float volume, float pitch) {
        play(level, at.x, at.y, at.z, path, SoundSource.HOSTILE, volume, pitch);
    }

    /** Plays {@code path} at {@code from}, from its own sound source. */
    public static void play(Entity from, String path, float volume, float pitch) {
        play(from.level(), from.getX(), from.getY(), from.getZ(), path, from.getSoundSource(), volume, pitch);
    }
}
