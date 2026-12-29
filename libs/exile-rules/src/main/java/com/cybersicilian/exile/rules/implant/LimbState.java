package com.cybersicilian.exile.rules.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** The low byte preserves the original two bits per limb. Bits 8..11 extend each slot. The joint is separate from the implants socketed in it. */
public record LimbState(int bits) {
    public static final List<BodyPart> LIMBS = List.of(BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM,
            BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG);

    public static final int MAX_BITS = (1<<28)-1;
    // Four bits of inherited variation per joint, above the twelve anatomy bits.
    public enum Trait {
        PLAIN("",null,0,""),
        VELVET("Velvet",Stat.SNEAK,.22,"+0.22 sneak speed"),
        BUOYANT("Buoyant",Stat.GRAVITY,-.15,"−15% gravity"),
        BARNACLED("Barnacled",Stat.BRACE,.25,"+25% knockback resistance"),
        GILLED("Gilled",Stat.OXYGEN,2,"+2 oxygen bonus"),
        DREDGING("Dredging",Stat.DREDGE,.40,"+0.4 underwater mining speed"),
        STILTED("Stilted",Stat.STEP,.5,"+½ block step height"),
        BOGBRED("Bogbred",Stat.TERRAIN,.35,"+0.35 movement efficiency on slow terrain"),
        LASHING("Lashing",Stat.SWEEP,.25,"+25% sweeping damage");

        public final String title;
        private final Stat stat;
        private final double amount;
        public final String effect;
        Trait(String title, Stat stat, double amount, String effect) {
            this.title=title;
            this.stat=stat;
            this.amount=amount;
            this.effect=effect;
        }
        public String describe(String organ) { return this==PLAIN ? organ : title+" "+organ; }
    }
    public enum Kind {
        // Never reorder the saved codes. The species keys are the character catalog IDs.
        FLESH, MISSING, POWER, PRECISION,
        KRAKENI("mantlefolk", BodyPart.Kind.ARM, "Krakeni Tentacle"),
        CARCINI("crustfolk", BodyPart.Kind.ARM, "Carcini Pincer"),
        RANARI("marshling", BodyPart.Kind.LEG, "Ranari Hopper"),
        MERROW("tidekin", BodyPart.Kind.LEG, "Merrow Flipper");

        private final String species;
        private final BodyPart.Kind slot;
        private final String label;
        Kind() { this("",null,""); }
        Kind(String species, BodyPart.Kind slot, String label) {
            this.species=species;
            this.slot=slot;
            this.label=label;
        }
        public boolean living() { return this==FLESH || graft(); }
        public boolean graft() { return slot!=null; }
        public boolean fits(BodyPart part) { return LIMBS.contains(part) && (slot==null || slot==part.kind); }
        public static Kind nativeGraft(BodyPart part, String species) {
            for (Kind k : values()) if (k.graft() && k.fits(part) && k.species.equals(species)) return k;
            return FLESH;
        }
        public String label(BodyPart part) {
            return switch (this) {
                case POWER -> part.isArm() ? "Piston Arm" : "Piston Leg";
                case PRECISION -> part.isArm() ? "Clockwork Hand" : "Shock Absorber";
                case FLESH -> "Flesh";
                case MISSING -> "Missing";
                default -> label;
            };
        }
        public boolean powered() { return this == POWER || this == PRECISION; }
    }

    private static final Trait[] TRAITS = Trait.values();
    private static final Kind[] KINDS = Kind.values();
    public static final LimbState WHOLE = new LimbState(0);
    private static Kind decode(int bits, int index) {
        return KINDS[((bits >> (2*index)) & 3) | (((bits >> (8+index)) & 1) << 2)];
    }

    public LimbState {
        if (bits < 0 || bits > MAX_BITS) throw new IllegalArgumentException("Invalid limb state");
        for (int i=0;i<LIMBS.size();i++) {
            var kind = decode(bits,i);
            int trait = (bits >> (12+4*i)) & 15;
            if (!kind.fits(LIMBS.get(i)) || trait>=TRAITS.length || (trait!=0 && !kind.living()))
                throw new IllegalArgumentException("Invalid graft");
        }
    }

    public Kind at(BodyPart part) {
        int index = LIMBS.indexOf(part);
        return index < 0 ? Kind.FLESH : decode(bits,index);
    }

    public Trait trait(BodyPart part) {
        int index = LIMBS.indexOf(part);
        return index<0 ? Trait.PLAIN : TRAITS[(bits >> (12+4*index)) & 15];
    }

    public Change change(BodyPart part, Kind target, Trait next) {
        return new Change(part,at(part),target,trait(part),next);
    }

    public boolean has(Kind kind) {
        return at(BodyPart.LEFT_ARM)==kind || at(BodyPart.RIGHT_ARM)==kind
                || at(BodyPart.LEFT_LEG)==kind || at(BodyPart.RIGHT_LEG)==kind;
    }

    public long poweredCount() { return LIMBS.stream().filter(p -> at(p).powered()).count(); }

    /** Captured when quoted. Revalidate before taking payment, including an already performed operation. */
    public record Change(BodyPart part, Kind before, Kind after, Trait prior, Trait next) {
        public Change(BodyPart part, Kind before, Kind after) {
            this(part,before,after,Trait.PLAIN,Trait.PLAIN);
        }
        public boolean allowed(LimbState current, boolean hasLegs) {
            return after.fits(part) && (part.isArm() || hasLegs)
                    && before==current.at(part) && prior==current.trait(part)
                    && (after.living() || next==Trait.PLAIN) && (after!=before || next!=prior);
        }

        public Optional<LimbState> perform(LimbState current, boolean hasLegs, BooleanSupplier charge) {
            if (!allowed(current,hasLegs)) return Optional.empty();
            int index = LIMBS.indexOf(part);
            int shift = 2*index;
            int high = 1 << (8+index);
            int traitShift = 12+4*index;
            int clear = (current.bits & ~((3 << shift) | high | (15 << traitShift))) | (next.ordinal()<<traitShift);
            var result = new LimbState(clear | ((after.ordinal() & 3) << shift) | (after.graft() ? high : 0));
            return charge.getAsBoolean() ? Optional.of(result) : Optional.empty();
        }
    }

    /** Speed and jump use fractions of the base attribute. Other effects use native attribute units. */
    public enum Stat { ATTACK_SPEED, MINING_SPEED, MOVEMENT_SPEED, DAMAGE, SAFE_FALL, REACH, ARMOR, KNOCKBACK, JUMP, WATER, SNEAK, GRAVITY, BRACE, OXYGEN, DREDGE, STEP, TERRAIN, SWEEP }
    public record Effect(Stat stat, double amount) {}

    public List<Effect> effects(BodyPart part, double strength) {
        var trait = trait(part);
        if (trait==Trait.PLAIN) return baseEffects(part,strength);
        var effects = new java.util.ArrayList<>(baseEffects(part,strength));
        effects.add(new Effect(trait.stat,trait.amount*strength));
        return List.copyOf(effects);
    }

    private List<Effect> baseEffects(BodyPart part, double strength) {
        return switch (at(part)) {
            case FLESH -> List.of();
            case MISSING -> part.isArm()
                    ? List.of(new Effect(Stat.ATTACK_SPEED,-.25),new Effect(Stat.MINING_SPEED,-.30))
                    : List.of(new Effect(Stat.MOVEMENT_SPEED,-.30));
            case KRAKENI -> List.of(new Effect(Stat.REACH,1.5*strength),new Effect(Stat.ATTACK_SPEED,-.10));
            case CARCINI -> List.of(new Effect(Stat.ARMOR,2*strength),new Effect(Stat.KNOCKBACK,.5*strength),
                    new Effect(Stat.MINING_SPEED,-.15));
            case RANARI -> List.of(new Effect(Stat.JUMP,.20*strength),new Effect(Stat.SAFE_FALL,strength));
            case MERROW -> List.of(new Effect(Stat.WATER,.4*strength),new Effect(Stat.MOVEMENT_SPEED,-.08));
            case POWER -> List.of(part.isArm() ? new Effect(Stat.DAMAGE,2*strength)
                    : new Effect(Stat.MOVEMENT_SPEED,.15*strength));
            case PRECISION -> part.isArm()
                    ? List.of(new Effect(Stat.ATTACK_SPEED,.12*strength),new Effect(Stat.MINING_SPEED,.30*strength))
                    : List.of(new Effect(Stat.SAFE_FALL,4*strength));
        };
    }
}
