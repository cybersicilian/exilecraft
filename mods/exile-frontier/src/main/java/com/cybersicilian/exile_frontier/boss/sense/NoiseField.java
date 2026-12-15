package com.cybersicilian.exile_frontier.boss.sense;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Who a blind hunter hears (docs/bosses/09-warden.md § How it hears; README's NoiseField). Every player in the fight
 * has a noise, 0 to {@link #MAX}: what they do adds to it ({@link #add}) and stillness takes it away
 * ({@link #quiet}). The hunter hears each source as its noise times a falloff with distance and takes the loudest one
 * above {@link #HEARD}; a new source must beat the one it holds by {@link #STICKY} to take it, so its attention is
 * passed on purpose rather than twitching. A decoy is a noise at a spot for a while (a thrown thing's landing, a rung
 * bell). A player it has just struck hard is cleared: noise 0 and not to be heard for a while, which hands the hunter
 * on. Nothing here names the Warden: any mob that hunts by sound can hold one.
 */
public final class NoiseField {
    public static final float MAX = 100.0F;
    /** A source is heard above this. */
    public static final float HEARD = 20.0F;
    /** What a new source must beat the held one by. */
    public static final float STICKY = 15.0F;
    /** Full loudness within {@link #NEAR} blocks, falling to {@link #FAR_SHARE} of it at {@link #FAR}. */
    public static final double NEAR = 8.0, FAR = 24.0, FAR_SHARE = 0.5;

    /** A noise that is not a player's: where, how loud, and the game time it ends. */
    public record Decoy(Vec3 at, float loud, long until) {
    }

    /** What the hunter hears: a player (or null for a decoy), where, and how loud it came through. */
    public record Source(@Nullable UUID player, Vec3 at, float loud) {
    }

    private final Map<UUID, Float> noise = new HashMap<>();
    private final Map<UUID, Long> deafTo = new HashMap<>();
    private final List<Decoy> decoys = new ArrayList<>();
    private @Nullable Source held;

    /** The share of a noise that comes through over {@code distance} blocks. */
    public static double falloff(double distance) {
        if (distance <= NEAR) return 1.0;
        if (distance >= FAR) return FAR_SHARE;
        return 1.0 - (1.0 - FAR_SHARE) * (distance - NEAR) / (FAR - NEAR);
    }

    public float noise(UUID player) {
        return noise.getOrDefault(player, 0.0F);
    }

    /** Adds to a player's noise (a step, a blow, a block set down), held to 0..{@link #MAX}. */
    public void add(UUID player, float amount) {
        noise.put(player, Math.max(0.0F, Math.min(MAX, noise(player) + amount)));
    }

    /** Takes {@code amount} off a player's noise (sneaking, standing still). */
    public void quiet(UUID player, float amount) {
        add(player, -amount);
    }

    /** A noise at a spot until game time {@code now + ticks}. */
    public void decoy(Vec3 at, float loud, long now, int ticks) {
        decoys.add(new Decoy(at, loud, now + ticks));
    }

    /** Hears a player at once at {@code loud}, whatever their own noise (caught moving in a Listen, sniffed out). */
    public void expose(UUID player, float loud) {
        noise.put(player, Math.max(noise(player), Math.min(MAX, loud)));
    }

    /** A hard hit clears a player: their noise goes to 0 and they are not heard for {@code ticks}. */
    public void clear(UUID player, long now, int ticks) {
        noise.put(player, 0.0F);
        deafTo.put(player, now + ticks);
        if (held != null && player.equals(held.player())) held = null;
    }

    /** Whether the hunter cannot hear this player yet (the ringing in its ears). */
    public boolean cleared(UUID player, long now) {
        return deafTo.getOrDefault(player, Long.MIN_VALUE) > now;
    }

    /** The source it holds now, as of the last {@link #hear}. */
    public @Nullable Source held() {
        return held;
    }

    /** Lets go of the held source (a set piece, a reset). */
    public void forget() {
        held = null;
    }

    /** Forgets everyone (a reset). */
    public void reset() {
        noise.clear();
        deafTo.clear();
        decoys.clear();
        held = null;
    }

    /**
     * What the hunter at {@code ear} hears now.
     *
     * @param where each player in the fight and where they stand; a player not in it is dropped
     * @param gain what a player's noise is multiplied by before the falloff (amplifiers, muffling); 1 for none
     * @param flat whether a player's noise skips the falloff (inside an amplifier's reach)
     */
    public @Nullable Source hear(Vec3 ear, Map<UUID, Vec3> where, ToDoubleFunction<UUID> gain, Function<UUID, Boolean> flat,
            long now) {
        decoys.removeIf(d -> d.until() <= now);
        deafTo.values().removeIf(until -> until <= now);
        noise.keySet().retainAll(where.keySet());
        Source loudest = null;
        for (Map.Entry<UUID, Vec3> e : where.entrySet()) {
            UUID id = e.getKey();
            if (cleared(id, now)) continue;
            double fall = Boolean.TRUE.equals(flat.apply(id)) ? 1.0 : falloff(ear.distanceTo(e.getValue()));
            float loud = (float) Math.min(MAX * 2.0, noise(id) * gain.applyAsDouble(id) * fall);
            if (loudest == null || loud > loudest.loud()) loudest = new Source(id, e.getValue(), loud);
        }
        for (Decoy d : decoys) {
            float loud = (float) (d.loud() * falloff(ear.distanceTo(d.at())));
            if (loudest == null || loud > loudest.loud()) loudest = new Source(null, d.at(), loud);
        }
        Source kept = null;
        if (held != null) {
            if (held.player() == null) {
                for (Decoy d : decoys) {
                    if (d.at().equals(held.at())) kept = new Source(null, d.at(), (float) (d.loud() * falloff(ear.distanceTo(d.at()))));
                }
            } else if (where.containsKey(held.player()) && !cleared(held.player(), now)) {
                UUID id = held.player();
                Vec3 at = where.get(id);
                double fall = Boolean.TRUE.equals(flat.apply(id)) ? 1.0 : falloff(ear.distanceTo(at));
                kept = new Source(id, at, (float) Math.min(MAX * 2.0, noise(id) * gain.applyAsDouble(id) * fall));
            }
            if (kept != null && kept.loud() <= HEARD) kept = null;
        }
        if (loudest != null && loudest.loud() <= HEARD) loudest = null;
        if (kept == null) {
            held = loudest;
        } else if (loudest != null && !same(loudest, kept) && loudest.loud() >= kept.loud() + STICKY) {
            held = loudest;
        } else {
            held = kept;
        }
        return held;
    }

    private static boolean same(Source a, Source b) {
        return a.player() == null ? b.player() == null && a.at().equals(b.at()) : a.player().equals(b.player());
    }

    public void save(CompoundTag tag, String key) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Float> e : noise.entrySet()) {
            CompoundTag one = new CompoundTag();
            one.putUUID("Id", e.getKey());
            one.putFloat("Noise", e.getValue());
            list.add(one);
        }
        tag.put(key, list);
    }

    public void load(CompoundTag tag, String key) {
        reset();
        for (Tag t : tag.getList(key, Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            if (one.hasUUID("Id")) noise.put(one.getUUID("Id"), one.getFloat("Noise"));
        }
    }
}
