package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Two bits per limb, in fixed save order. The joint is separate from the implants socketed in it. */
public record LimbState(int bits) {
    public static final List<BodyPart> LIMBS = List.of(BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM,
            BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG);
    public static final LimbState WHOLE = new LimbState(0);

    public enum Kind {
        FLESH, MISSING, POWER, PRECISION;
        public boolean powered() { return this == POWER || this == PRECISION; }
    }

    public LimbState {
        if (bits < 0 || bits > 255) throw new IllegalArgumentException("Invalid limb state");
    }

    public Kind at(BodyPart part) {
        int index = LIMBS.indexOf(part);
        return index < 0 ? Kind.FLESH : Kind.values()[(bits >> (2 * index)) & 3];
    }

    public long poweredCount() { return LIMBS.stream().filter(p -> at(p).powered()).count(); }

    /** Captured when quoted. Revalidate before taking payment, including an already performed operation. */
    public record Change(BodyPart part, Kind before, Kind after) {
        public boolean allowed(LimbState current, boolean hasLegs) {
            return LIMBS.contains(part) && (part.isArm() || hasLegs)
                    && before == current.at(part) && after != before;
        }

        public Optional<LimbState> perform(LimbState current, boolean hasLegs, BooleanSupplier charge) {
            if (!allowed(current,hasLegs)) return Optional.empty();
            int shift = 2 * LIMBS.indexOf(part);
            var result = new LimbState((current.bits & ~(3 << shift)) | (after.ordinal() << shift));
            return charge.getAsBoolean() ? Optional.of(result) : Optional.empty();
        }
    }

    /** Each value is a fraction of the base attribute, except for additive attack damage and safe fall distance. */
    public enum Stat { ATTACK_SPEED, MINING_SPEED, MOVEMENT_SPEED, DAMAGE, SAFE_FALL }
    public record Effect(Stat stat, double amount) {}

    public List<Effect> effects(BodyPart part, double strength) {
        return switch (at(part)) {
            case FLESH -> List.of();
            case MISSING -> part.isArm()
                    ? List.of(new Effect(Stat.ATTACK_SPEED,-.25),new Effect(Stat.MINING_SPEED,-.30))
                    : List.of(new Effect(Stat.MOVEMENT_SPEED,-.30));
            case POWER -> List.of(part.isArm() ? new Effect(Stat.DAMAGE,2*strength)
                    : new Effect(Stat.MOVEMENT_SPEED,.15*strength));
            case PRECISION -> part.isArm()
                    ? List.of(new Effect(Stat.ATTACK_SPEED,.12*strength),new Effect(Stat.MINING_SPEED,.30*strength))
                    : List.of(new Effect(Stat.SAFE_FALL,4*strength));
        };
    }
}
