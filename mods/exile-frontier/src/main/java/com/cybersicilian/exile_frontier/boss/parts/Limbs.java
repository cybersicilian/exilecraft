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
 *   <li>a leg slows it by its {@link Loss#slow} (all lost limbs summed, at most {@link #MOST_SLOW}), and its body
 *   hangs on the legs it has left ({@link Sag}, drawn and hitboxes alike): a body of many legs lists toward the side it
 *   lost them on, sinks, and with too many gone lies on its belly or rolls onto that side (#2737); one of few legs leans
 *   {@link #LEAN} degrees a leg up to {@link #MOST_LEAN}; a biped that kneels doesn't lean (it is propped on its crutch
 *   arm). The slow is the pace of a mob that walks as it always has; where a
 *   stride is worked out for how it is now (a hobble, a crawl: {@link Gait#travel}), the stride sets the pace and the
 *   slow does nothing (#2738);</li>
 *   <li>a move is gone once every limb that makes it is lost ({@link #can}): one arm's swing ends with that arm, a slam
 *   either arm can make ends only with both. The boss asks before it starts one.</li>
 *   <li>a biped ({@link Builder#kneels}) that loses a leg goes down on that knee ({@link Stance#KNEEL}, Ian,
 *   2026-12-04, #2093): it hobbles, pushing off its good foot and dragging the stump, its moves play from the ground
 *   ({@link Kneel}), and the moves only a standing body makes (a stamp, a leap, a pirouette) are gone;</li>
 *   <li>a biped that {@link Builder#falls falls} and loses both legs topples onto its face and crawls on its arms
 *   ({@link Stance#PRONE}, Ian, 2026-12-07: "destroying the slag regent's feet should cause it to fall over and
 *   crawl"; {@link Gait}): only the moves it makes from the floor are left ({@link Builder#falls}). One that doesn't
 *   fall stays on both knees.</li>
 * </ul>
 * A boss declares its losses beside its spec, by model ({@link #declare}), and every parted mob finds them by its
 * spec's model ({@link Parted#limbs}), so no boss needs code of its own for any of this. {@code boss_checks.py} fails a
 * boss whose limb zone has no loss declared.
 */
public record Limbs(List<Loss> losses, boolean kneels, Set<String> standing, boolean falls, Set<String> prone) {
    public static final Limbs NONE = new Limbs(List.of(), false, Set.of(), false, Set.of());
    /** The most of its speed a mob's lost limbs may take. */
    public static final float MOST_SLOW = 0.7F;
    /** Ticks a mob reels when a limb comes off; a held tool reels it half as long. */
    public static final int REEL = 24;
    /** Degrees the drawn body leans toward a side for each leg lost there, and at most. */
    public static final float LEAN = 4.0F, MOST_LEAN = 14.0F;
    private static final ResourceLocation LIMPING = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "lost_limbs");
    private static final Map<ResourceLocation, Limbs> DECLARED = new ConcurrentHashMap<>();

    public enum Kind { LEG, ARM, HELD, TAIL }

    /**
     * How a mob's lost legs leave it standing: on its feet, down on a knee (or both, a biped that doesn't fall and has
     * lost both legs), or fallen on its face.
     */
    public enum Stance { STAND, KNEEL, PRONE }

    /** Which knee a kneeling biped is down on: the side it lost (left is its first leg), or both. */
    public enum Side {
        LEFT("left"), RIGHT("right"), BOTH("");

        public final String name;

        Side(String name) {
            this.name = name;
        }
    }

    /** One limb's loss: its zone, what kind it is, how much slower it leaves the mob, how long it reels, its moves. */
    public record Loss(String zone, Kind kind, float slow, int reel, Set<String> moves) {}

    public Limbs {
        losses = List.copyOf(losses);
        standing = Set.copyOf(standing);
        prone = Set.copyOf(prone);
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

    /**
     * How its lost legs leave it: a biped that {@link Builder#kneels kneels} is on a knee with one leg lost and fallen
     * with both, if it {@link Builder#falls falls} (else on both knees); anything else stands, however it limps.
     */
    public Stance stance(BossParts parts) {
        if (!kneels) return Stance.STAND;
        int lost = lost(parts, Kind.LEG);
        return lost == 0 ? Stance.STAND : lost >= 2 && falls ? Stance.PRONE : Stance.KNEEL;
    }

    /** Whether a biped is down on a knee (or both): it {@link Builder#kneels kneels} and has lost a leg, not both if it falls. */
    public boolean kneeling(BossParts parts) {
        return stance(parts) == Stance.KNEEL;
    }

    /** Whether a biped has fallen on its face: it {@link Builder#falls falls} and has lost both legs. */
    public boolean prone(BossParts parts) {
        return stance(parts) == Stance.PRONE;
    }

    /** The knee a kneeling biped is down on: the side of the leg it lost (its first leg is its left), or both. */
    public Side side(BossParts parts) {
        boolean left = false, right = false;
        int leg = 0;
        for (Loss loss : losses) {
            if (loss.kind() != Kind.LEG) continue;
            if (lost(parts, loss.zone())) {
                if (leg == 0) left = true;
                else right = true;
            }
            leg++;
        }
        return left && right ? Side.BOTH : right ? Side.RIGHT : Side.LEFT;
    }

    /**
     * Whether {@code move} can still be made: true unless every limb that makes it is lost, it is a move only a
     * standing body makes and the mob is on its knees, or the mob has fallen and it is not one it makes from the floor.
     */
    public boolean can(BossParts parts, String move) {
        Stance stance = stance(parts);
        if (stance == Stance.PRONE && !prone.contains(move)) return false;
        if (standing.contains(move) && stance != Stance.STAND) return false;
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
     * boss holds still ({@link FrontierBoss#reel}), any other mob stops where it is. A biped's last leg fells it
     * ({@link PartedBoss#topple}): it pitches onto its face, and reels until it has pushed itself up onto its arms.
     */
    public void lose(Mob mob, BossParts parts, String zone) {
        Loss loss = loss(zone);
        if (loss == null) return;
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        float slow = slow(parts);
        if (speed != null && slow > 0) {
            speed.addOrReplacePermanentModifier(new AttributeModifier(LIMPING, -slow, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (loss.kind() == Kind.LEG && mob instanceof PartedBoss felled && prone(parts)) felled.topple();
        else if (mob instanceof FrontierBoss boss) boss.reel(loss.reel());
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
        private final Set<String> prone = new HashSet<>();
        private boolean kneels, falls;

        /** Legs, each slowing the mob by {@code slow} once lost; it leans toward the side it lost them on. */
        public Builder legs(float slow, String... zones) {
            for (String zone : zones) losses.add(new Loss(zone, Kind.LEG, slow, REEL, Set.of()));
            return this;
        }

        /**
         * A biped's two legs ({@code left}, {@code right}, each a shin that breaks at the knee): losing either brings it
         * to its knees ({@link Kneel}), where the {@code standing} moves are gone. {@code slow} is its pace only while no
         * hobble is worked out for that knee (no gait file, or on both knees): a hobble's stride paces it otherwise.
         */
        public Builder kneels(float slow, String left, String right, String... standing) {
            legs(slow, left, right);
            kneels = true;
            this.standing.addAll(List.of(standing));
            return this;
        }

        /**
         * A biped that has lost both legs falls on its face and crawls on its arms ({@link Gait}), where the only moves
         * it makes are its strike from the floor ({@link Gait#STRIKE}) and the {@code moves} named here. Its model needs
         * the fallen clips and gait file {@code tools/textures/gait.py} writes.
         */
        public Builder falls(String... moves) {
            falls = true;
            prone.add(Gait.STRIKE);
            prone.addAll(List.of(moves));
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
            return new Limbs(losses, kneels, standing, falls, prone);
        }
    }
}
