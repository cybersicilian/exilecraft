package com.cybersicilian.exile_frontier.boss.parts;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/**
 * What losing each limb costs a parted mob (Ian, 2026-12-03: "make sure all the bosses are destructible, respond to
 * the loss of limbs"). A limb is a breakable zone of its {@link BossParts.Spec}: a leg, an arm, a tool or weapon in
 * hand, a tail. When one breaks its {@link Loss} lands before the mob's own {@code onPartBroken}:
 * <ul>
 *   <li>it reels for {@link Loss#reel} ticks, starting nothing (a boss holds as through a wind-up), and the drawn body
 *   rocks back ({@code Cracks.flinch});</li>
 *   <li>a leg slows it by its {@link Loss#slow} (all lost limbs summed, at most {@link #MOST_SLOW}), and the drawn body
 *   leans toward the side it lost legs on, {@link #LEAN} degrees a leg up to {@link #MOST_LEAN};</li>
 *   <li>a move is gone once every limb that makes it is lost ({@link #can}): one arm's swing ends with that arm, a slam
 *   either arm can make ends only with both. The boss asks before it starts one.</li>
 *   <li>a biped ({@link Builder#kneels}) that loses either leg goes down on its knees ({@link #kneeling}, Ian,
 *   2026-12-04, #2093): it drags itself, its moves play from the ground ({@link Kneel}), and the moves only a standing
 *   body makes (a stamp, a leap, a pirouette) are gone.</li>
 * </ul>
 * A boss declares its losses beside its spec, by model ({@link #declare}), and every parted mob finds them by its
 * spec's model ({@link Parted#limbs}), so no boss needs code of its own for any of this. {@code boss_checks.py} fails a
 * boss whose limb zone has no loss declared.
 */
public record Limbs(List<Loss> losses, boolean kneels, Set<String> standing) {
    public static final Limbs NONE = new Limbs(List.of(), false, Set.of());
    /** The most of its speed a mob's lost limbs may take. */
    public static final float MOST_SLOW = 0.7F;
    /** Ticks a mob reels when a limb comes off; a held tool reels it half as long. */
    public static final int REEL = 24;
    /** Degrees the drawn body leans toward a side for each leg lost there, and at most. */
    public static final float LEAN = 4.0F, MOST_LEAN = 14.0F;
    private static final ResourceLocation LIMPING = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "lost_limbs");
    private static final Map<ResourceLocation, Limbs> DECLARED = new ConcurrentHashMap<>();

    public enum Kind { LEG, ARM, HELD, TAIL }

    /** One limb's loss: its zone, what kind it is, how much slower it leaves the mob, how long it reels, its moves. */
    public record Loss(String zone, Kind kind, float slow, int reel, Set<String> moves) {}

    public Limbs {
        losses = List.copyOf(losses);
        standing = Set.copyOf(standing);
    }

    /** Declares the losses of the mob whose spec draws {@code model}; returns them. */
    public static Limbs declare(ResourceLocation model, Limbs limbs) {
        DECLARED.put(model, limbs);
        return limbs;
    }

    /** The losses declared for {@code model}, or {@link #NONE}. */
    public static Limbs of(ResourceLocation model) {
        return DECLARED.getOrDefault(model, NONE);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** The loss of {@code zone}, or null when it is not a limb. */
    public @Nullable Loss loss(String zone) {
        for (Loss loss : losses) {
            if (loss.zone().equals(zone)) return loss;
        }
        return null;
    }

    /** Whether a biped is on its knees: it {@link Builder#kneels kneels} and has lost a leg. */
    public boolean kneeling(BossParts parts) {
        return kneels && lost(parts, Kind.LEG) > 0;
    }

    /**
     * Whether {@code move} can still be made: true unless every limb that makes it is lost, or it is a move only a
     * standing body makes and the mob is on its knees.
     */
    public boolean can(BossParts parts, String move) {
        if (standing.contains(move) && kneeling(parts)) return false;
        boolean made = false;
        for (Loss loss : losses) {
            if (!loss.moves().contains(move)) continue;
            if (!lost(parts, loss.zone())) return true;
            made = true;
        }
        return !made;
    }

    /** How many of its limbs of {@code kind} are lost. */
    public int lost(BossParts parts, Kind kind) {
        int n = 0;
        for (Loss loss : losses) {
            if (loss.kind() == kind && lost(parts, loss.zone())) n++;
        }
        return n;
    }

    /** The share of its speed its lost limbs take. */
    public float slow(BossParts parts) {
        float slow = 0.0F;
        for (Loss loss : losses) {
            if (lost(parts, loss.zone())) slow += loss.slow();
        }
        return Math.min(MOST_SLOW, slow);
    }

    /** Whether {@code zone} is lost: broken, on the server as on the client (its synced wear). */
    private static boolean lost(BossParts parts, String zone) {
        return parts.broken(zone);
    }

    /**
     * Server: {@code zone} of {@code mob} just broke. A limb slows it to what its lost limbs leave and makes it reel: a
     * boss holds still ({@link FrontierBoss#reel}), any other mob stops where it is.
     */
    public void lose(Mob mob, BossParts parts, String zone) {
        Loss loss = loss(zone);
        if (loss == null) return;
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        float slow = slow(parts);
        if (speed != null && slow > 0) {
            speed.addOrReplacePermanentModifier(new AttributeModifier(LIMPING, -slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (mob instanceof FrontierBoss boss) boss.reel(loss.reel());
        else mob.getNavigation().stop();
    }

    /** Server: every limb of {@code mob} grows back whole, and the limp its lost limbs gave it goes. */
    public void regrow(Mob mob, BossParts parts) {
        for (Loss loss : losses) parts.mend(loss.zone());
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(LIMPING);
    }

    /** Builds a mob's losses, a limb at a time. */
    public static final class Builder {
        private final List<Loss> losses = new ArrayList<>();
        private final Set<String> standing = new HashSet<>();
        private boolean kneels;

        /** Legs, each slowing the mob by {@code slow} once lost; it leans toward the side it lost them on. */
        public Builder legs(float slow, String... zones) {
            for (String zone : zones) losses.add(new Loss(zone, Kind.LEG, slow, REEL, Set.of()));
            return this;
        }

        /**
         * A biped's two legs ({@code left}, {@code right}, each a shin that breaks at the knee): losing either slows it by
         * {@code slow} and brings it to its knees ({@link Kneel}), where the {@code standing} moves are gone.
         */
        public Builder kneels(float slow, String left, String right, String... standing) {
            legs(slow, left, right);
            kneels = true;
            this.standing.addAll(List.of(standing));
            return this;
        }

        /** An arm: lost, the {@code moves} only it makes are gone. */
        public Builder arm(String zone, String... moves) {
            losses.add(new Loss(zone, Kind.ARM, 0.0F, REEL, Set.of(moves)));
            return this;
        }

        /** A tool or weapon in hand: lost, the {@code moves} only it makes are gone; it reels the mob half as long. */
        public Builder held(String zone, String... moves) {
            losses.add(new Loss(zone, Kind.HELD, 0.0F, REEL / 2, Set.of(moves)));
            return this;
        }

        /** A tail (or a fin, a wing): lost, it slows the mob by {@code slow} and the {@code moves} only it makes are gone. */
        public Builder tail(String zone, float slow, String... moves) {
            losses.add(new Loss(zone, Kind.TAIL, slow, REEL, Set.of(moves)));
            return this;
        }

        public Limbs build() {
            return new Limbs(losses, kneels, standing);
        }
    }
}
