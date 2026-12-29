package com.cybersicilian.exile.rules.body;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Per-patient medicine, measured in online seconds. No world or client clock is trusted. */
public final class Herbalism {
    public enum Preparation {
        FRESH, DRIED, POULTICE, TEA, SALVE, TINCTURE, DRAUGHT;

        public String id() { return name().toLowerCase(Locale.ROOT); }
        public boolean concentrated() { return this == TINCTURE || this == DRAUGHT; }
        public boolean bottled() { return this == TEA || concentrated(); }
    }

    public enum Family { MILD, WARM, COOL, SEDATIVE, STIMULANT, VENOM }

    public enum Verdict { READY, ACTIVE, CONFLICT, OVERDOSE }

    public static final int LIMIT = 6, CLEAR_SECONDS = 30;

    public static boolean incompatible(Family a, Family b) {
        return switch (a) {
            case WARM -> b == Family.COOL;
            case COOL -> b == Family.WARM;
            case SEDATIVE -> b == Family.STIMULANT || b == Family.SEDATIVE;
            case STIMULANT -> b == Family.SEDATIVE || b == Family.STIMULANT;
            case VENOM -> b == Family.VENOM;
            default -> false;
        };
    }

    /** Stable names for saves. Bit positions are used only for the paired client's compact display. */
    public enum Herb {
        YARROW(Preparation.TEA), MEADOWSWEET(Preparation.TEA), CHIME_LILY(Preparation.TEA),
        RIBWORT(Preparation.POULTICE), NETTLE(Preparation.TEA, Family.STIMULANT),
        LAVENDER(Preparation.TEA, Family.SEDATIVE), HYSSOP(Preparation.TEA),
        GINGER(Preparation.FRESH), LEMONGRASS(Preparation.SALVE), GARLIC(Preparation.SALVE),
        MINT(Preparation.TEA, Family.COOL), GOLDENROD(Preparation.POULTICE),
        ALOE(Preparation.SALVE, Family.COOL), ELDERBERRY(Preparation.TEA),
        HIBISCUS(Preparation.TEA, Family.COOL), JUNIPER(Preparation.TINCTURE), ROOIBOS(Preparation.TEA),
        SUNWORT(Preparation.FRESH), NIGHTLACE(Preparation.TINCTURE, Family.SEDATIVE),
        RAINLEAF(Preparation.FRESH, Family.COOL), FROSTSPINE(Preparation.SALVE, Family.COOL),
        GRAVEBELL(Preparation.TINCTURE), CINDERBLOOM(Preparation.TEA, Family.WARM),
        STORMBLOOM(Preparation.TINCTURE), FLICKERROOT(Preparation.TINCTURE, Family.STIMULANT),
        WEEPWORT(Preparation.POULTICE), SPIRIT_BLOOM(Preparation.TEA), GHOST_FERN(Preparation.TINCTURE),
        STARWORT(Preparation.DRAUGHT), WOLFSBANE(Preparation.TINCTURE), MANDRAKE(Preparation.TINCTURE, Family.SEDATIVE),
        SNOW_GENTIAN(Preparation.TEA, Family.WARM), FOXGLOVE(Preparation.DRAUGHT, Family.STIMULANT),
        HENBANE(Preparation.DRAUGHT, Family.SEDATIVE), DEADLY_NIGHTSHADE(Preparation.DRAUGHT, Family.VENOM);

        public final Preparation form;
        public final Family family;
        public final String id;

        Herb(Preparation form) { this(form, Family.MILD); }
        Herb(Preparation form, Family family) {
            this.form = form;
            this.family = family;
            this.id = name().toLowerCase(Locale.ROOT);
        }

        public boolean hazardous() { return this == FOXGLOVE || this == HENBANE || this == DEADLY_NIGHTSHADE; }
        public int cost() { return hazardous() ? 4 : form.concentrated() ? 2 : 1; }
        public long bit() { return 1L << ordinal(); }
        public int duration() {
            return switch (form) {
                case FRESH -> 45;
                case TINCTURE -> 120;
                case DRAUGHT -> 180;
                default -> 90;
            };
        }
    }

    private final Map<Herb, Integer> left = new EnumMap<>(Herb.class);
    private int burden;
    private long mask;

    public boolean active(Herb h) { return (mask & h.bit()) != 0; }
    public long mask() { return mask; }
    public int burden() { return burden; }
    public int load() { return (burden + CLEAR_SECONDS - 1) / CLEAR_SECONDS; }

    public static Verdict assess(long active, int load, Herb next) {
        if ((active & next.bit()) != 0) return Verdict.ACTIVE;
        for (Herb h : Herb.values()) {
            if ((active & h.bit()) != 0 && incompatible(h.family, next.family)) return Verdict.CONFLICT;
        }
        return load + next.cost() > LIMIT ? Verdict.OVERDOSE : Verdict.READY;
    }

    /** No mutation on refusal or when the remedy found nothing to treat. */
    public boolean apply(Herb h, Predicate<Herb> treatment) {
        if (assess(mask, load(), h) != Verdict.READY || !treatment.test(h)) return false;
        burden += CLEAR_SECONDS * h.cost();
        restore(h, h.duration());
        return true;
    }

    public void tick() {
        if (burden > 0) burden--;
        if (mask == 0) return;
        var it = left.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            if (e.getValue() <= 1) {
                mask &= ~e.getKey().bit();
                it.remove();
            } else e.setValue(e.getValue() - 1);
        }
    }

    public void finish(Herb h) { mask &= ~h.bit(); left.remove(h); }
    public void save(BiConsumer<Herb, Integer> writer) { left.forEach(writer); }
    public void restoreLoad(int seconds) { burden = Math.clamp(seconds, 0, CLEAR_SECONDS * LIMIT); }
    public void restore(Herb h, int seconds) {
        if (seconds <= 0) return;
        left.put(h, Math.min(h.duration(), seconds));
        mask |= h.bit();
    }
}
