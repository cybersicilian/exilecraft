package com.cybersicilian.exile_legends.story;

import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.roads.RoadsInit;
import com.cybersicilian.exile_legends.roads.Traveler;
import com.cybersicilian.exile_legends.roads.TravelerEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The story's people in a body (docs/exile-ai.md § What a questline is, #1660, #1699): a figure of the ledger standing
 * at their court, the actors of a road scene. Each is a {@link TravelerEntity} cast under a key the story knows it
 * by ({@code figure:<person>}, {@code scene:<id>:<n>}); what is said to one, and its death, go to whoever registered
 * the key's prefix. Bodies are this session's only, as the roads' walkers are: one saved with a chunk never joins
 * the world again, and the story stands a new one when a player comes near.
 */
public final class StoryActors {
    /** Blocks within which a player must be for a body to be stood, and beyond which it is taken away. */
    public static final double NEAR = 80, GONE = 128;

    /** What a kind of actor does when spoken to and when it falls. */
    public interface Part {
        void spoke(ServerLevel level, TravelerEntity body, String key, ServerPlayer by);

        void fell(ServerLevel level, TravelerEntity body, String key, DamageSource source);
    }

    private static final Map<String, Part> PARTS = new HashMap<>();
    /** Key to the body standing for it, this session. */
    private static final Map<String, UUID> BODIES = new HashMap<>();
    private static final Set<UUID> KNOWN = new HashSet<>();

    private StoryActors() {}

    /** Registers who plays the keys that start with {@code prefix} (up to and with its colon). */
    public static void part(String prefix, Part part) {
        PARTS.put(prefix, part);
    }

    static void reset() {
        BODIES.clear();
        KNOWN.clear();
    }

    /** Whether a walker that says it was cast is one this session stood. */
    public static boolean known(TravelerEntity t) {
        return KNOWN.contains(t.getUUID());
    }

    /** The body standing for {@code key}, if it is alive and loaded. */
    public static Optional<TravelerEntity> body(ServerLevel level, String key) {
        UUID id = BODIES.get(key);
        if (id == null) return Optional.empty();
        Entity e = level.getEntity(id);
        return e instanceof TravelerEntity t && t.isAlive() ? Optional.of(t) : Optional.empty();
    }

    /**
     * Stands {@code key}'s body at (x, z) on the ground if it has none; the body, or empty where nothing can stand
     * (the chunk is not ticking).
     */
    public static Optional<TravelerEntity> stand(ServerLevel level, String key, String guise, UUID look, Component name,
                                                 int x, int z) {
        Optional<TravelerEntity> has = body(level, key);
        if (has.isPresent()) return has;
        forget(key);
        BlockPos probe = new BlockPos(x, level.getSeaLevel(), z);
        if (!level.isPositionEntityTicking(probe)) return Optional.empty();
        TravelerEntity e = RoadsInit.walkerType(Traveler.Role.PILGRIM).create(level);
        if (e == null) return Optional.empty();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        e.moveTo(x + 0.5, y, z + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        e.cast(key, guise, look, name);
        KNOWN.add(e.getUUID());
        BODIES.put(key, e.getUUID());
        if (!level.addFreshEntity(e)) {
            forget(key);
            return Optional.empty();
        }
        return Optional.of(e);
    }

    /** Takes {@code key}'s body away. */
    public static void dismiss(ServerLevel level, String key) {
        body(level, key).ifPresent(Entity::discard);
        forget(key);
    }

    private static void forget(String key) {
        UUID id = BODIES.remove(key);
        if (id != null) KNOWN.remove(id);
    }

    /** The keys with a body now, of one prefix. */
    public static List<String> standing(String prefix) {
        List<String> out = new ArrayList<>();
        for (String k : BODIES.keySet()) if (k.startsWith(prefix)) out.add(k);
        return out;
    }

    /** Takes away every body no player is near, and forgets those that are gone. */
    public static void sweep(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (String key : List.copyOf(BODIES.keySet())) {
            Optional<TravelerEntity> b = body(level, key);
            if (b.isEmpty()) forget(key);
            else if (level.getNearestPlayer(b.get(), GONE) == null) dismiss(level, key);
        }
    }

    /** A player spoke to one of the story's people ({@link TravelerEntity#mobInteract}). */
    public static void spoke(ServerLevel level, TravelerEntity body, ServerPlayer by) {
        body.actor().ifPresent(key -> part(key).ifPresent(p -> {
            try {
                p.spoke(level, body, key, by);
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("The story could not answer {}", key, ex);
            }
        }));
    }

    /** One of the story's people died ({@link TravelerEntity#die}). */
    public static void fell(ServerLevel level, TravelerEntity body, DamageSource source) {
        body.actor().ifPresent(key -> {
            forget(key);
            part(key).ifPresent(p -> {
                try {
                    p.fell(level, body, key, source);
                } catch (RuntimeException ex) {
                    ExileLegends.LOG.error("The story could not take in the death of {}", key, ex);
                }
            });
        });
    }

    private static Optional<Part> part(String key) {
        int colon = key.indexOf(':');
        return colon < 0 ? Optional.empty() : Optional.ofNullable(PARTS.get(key.substring(0, colon + 1)));
    }
}
