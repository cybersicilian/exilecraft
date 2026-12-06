package com.cybersicilian.exile_core.scene;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * First sight (Exile Core): a scene that plays to a player the first time they lay eyes on something, a person or a
 * place. A caller polls {@link #look} from the subject's tick (every second is plenty); a player who is near, faces
 * it and has a clear view of it is queued with {@link Scenes#playWhenSafe}, so the scene still waits for a safe
 * moment. What they have seen is {@link Scenes#seen}, kept on them through death, so it plays once per player; a
 * scene with {@code "seen": 0} never plays again, and one with a short form replays only that.
 *
 * <p>The view is the scene's own rule, not the mob's: it looks through what is drawn see-through (bars, panes,
 * leaves' gaps), using the visual shape, so a prisoner behind bars is seen as the player sees him.
 */
public final class FirstSight {
    /** How directly the player must face it: the cosine of the widest angle off their look (about 50°). */
    private static final double FACING = 0.64;
    /** Players queued for a scene and waiting for their safe moment, by player and scene. */
    private static final Set<String> QUEUED = new HashSet<>();

    private FirstSight() {}

    /**
     * Queues {@code scene} for each player within {@code range} who sees {@code subject} and hasn't seen the scene.
     * {@code started} runs when it plays (true) or gives up (false); {@code onEnd} when their view ends.
     */
    public static void look(Entity subject, ResourceLocation scene, double range,
            Function<ServerPlayer, Scenes.Anchor> anchor, @Nullable BiConsumer<ServerPlayer, Boolean> started,
            @Nullable BiConsumer<ServerPlayer, Entity> onEnd) {
        if (!(subject.level() instanceof ServerLevel level) || !Scenes.exists(scene)) return;
        for (ServerPlayer p : level.players()) {
            String key = p.getUUID() + "|" + scene;
            if (p.isSpectator() || !p.isAlive() || p.distanceToSqr(subject) > range * range
                    || QUEUED.contains(key) || Scenes.seen(p, scene) || !sees(p, subject)) {
                continue;
            }
            QUEUED.add(key);
            Scenes.playWhenSafe(p, scene, anchor, (who, played) -> {
                QUEUED.remove(key);
                if (started != null) started.accept(who, played);
            }, onEnd == null ? null : who -> onEnd.accept(who, subject));
        }
    }

    /** Whether the player is facing {@code subject} with nothing drawn solid between their eyes and its eyes. */
    public static boolean sees(ServerPlayer p, Entity subject) {
        Vec3 eye = p.getEyePosition();
        Vec3 target = subject.getEyePosition();
        Vec3 to = target.subtract(eye);
        if (to.lengthSqr() < 1.0E-4) return true;
        if (p.getViewVector(1.0F).dot(to.normalize()) < FACING) return false;
        return p.level().clip(new ClipContext(eye, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p))
                .getType() == HitResult.Type.MISS;
    }

    /** Forgets a player who left while queued ({@link Scenes} drops their wait unannounced), so it can queue again. */
    static void forget(UUID player) { QUEUED.removeIf(k -> k.startsWith(player + "|")); }
}
