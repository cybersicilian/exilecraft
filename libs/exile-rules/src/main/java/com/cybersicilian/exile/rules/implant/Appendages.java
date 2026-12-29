package com.cybersicilian.exile.rules.implant;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Accessory anatomy. A zero digit leaves the underlying species and all its native parts intact. */
public record Appendages(int bits) {
    public enum Site {
        BROW("Third Eye",0), BACK("Wings",2), SPINE("Tail",4);
        public final String label;
        final int shift;
        Site(String label,int shift) { this.label=label; this.shift=shift; }
    }

    // Codes are local to their site and persist in worlds and on the wire.
    public enum Organ {
        CLAIM(Site.BROW,1,"Skritchi Salvage Eye",14200,
                "Crouch to see dropped objects and loose experience through walls within 16 blocks.",
                "It spotted a missing button during the operation. Inside you."),
        GRAVE(Site.BROW,2,"Revenari Wake Eye",16500,
                "Crouch to see undead creatures through walls within 24 blocks. Only you see the outlines.",
                "It insists the cemetery is rather full for a Tuesday."),
        HUNGER(Site.BROW,3,"Canidi Rearview Eye",18200,
                "Crouch to see which creatures are hunting you through walls within 24 blocks.",
                "I had to turn it round. It kept looking at me."),
        GALE(Site.BACK,1,"Aviari Bellows",23800,
                "Crouch while falling to blow yourself forward and drift down for three seconds. Rests eight seconds.",
                "Do excuse the feathers. We counted them before we put them in."),
        ORBIT(Site.BACK,2,"Astrali Moonwings",28700,
                "Crouch and jump to send nearby monsters drifting upward for two seconds. Rests twelve seconds.",
                "If a wolf gets stuck on the ceiling, tempt it down with a second wolf."),
        SPORE(Site.BACK,3,"Myconi Veil",20100,
                "A melee attacker shakes out a cloud of spores. Nearby monsters lose your scent and you vanish for three seconds. Rests fifteen seconds.",
                "If the wings flower, congratulations. You are a garden."),
        EMBER(Site.SPINE,1,"Draconi Wick",20800,
                "While burning, strike a monster in melee to pass the fire to it and put yourself out. Rests six seconds.",
                "Your trousers are now the second most flammable thing about you."),
        COIL(Site.SPINE,2,"Ssarith Garrote",19300,
                "A monster that hits you up close gets caught in your coils for three seconds. Rests eight seconds.",
                "If it squeezes twice it likes you. Three times, call me."),
        RING(Site.SPINE,3,"Bandari Flyswatter",22800,
                "Crouch to swat an incoming monster arrow back at its sender. Rests five seconds.",
                "It will also swat flies. The flies were my idea.");

        public final Site site;
        public final int code;
        public final String label, effect, quip;
        public final long price;
        Organ(Site site,int code,String label,long price,String effect,String quip) {
            this.site=site;
            this.code=code;
            this.label=label;
            this.price=price;
            this.effect=effect;
            this.quip=quip;
        }
    }

    public static final int MAX_BITS=63;
    public static final Appendages NONE=new Appendages(0);
    private static final Organ[][] CATALOG=new Organ[Site.values().length][4];
    static {
        for (var o : Organ.values()) {
            if (CATALOG[o.site.ordinal()][o.code]!=null) throw new IllegalStateException(o.name());
            CATALOG[o.site.ordinal()][o.code]=o;
        }
    }

    public Appendages {
        if (bits<0 || bits>MAX_BITS) throw new IllegalArgumentException("Invalid appendages");
    }

    public Organ at(Site site) { return CATALOG[site.ordinal()][(bits >> site.shift) & 3]; }
    public boolean has(Organ organ) { return organ==at(organ.site); }
    public Change change(Site site, Organ next) { return new Change(site,at(site),next); }

    /** The tray is independent of the current fit. Buying one specimen cannot reroll the next. */
    public static List<Organ> tray(Site site, long visit, UUID patient) {
        var options=Arrays.stream(Organ.values()).filter(o -> o.site==site).toList();
        var rng=new SplittableRandom(visit ^ patient.getMostSignificantBits()
                ^ Long.rotateLeft(patient.getLeastSignificantBits(),19) ^ (0x632be59bd9b4e019L*(site.shift+1)));
        int first=rng.nextInt(options.size());
        return List.of(options.get(first),options.get((first+1+rng.nextInt(options.size()-1))%options.size()));
    }

    public record Change(Site site, Organ before, Organ after) {
        public Optional<Appendages> perform(Appendages body,BooleanSupplier charge) {
            if (body.at(site)!=before || before==after || (after!=null && after.site!=site)) return Optional.empty();
            int code=after==null ? 0 : after.code;
            int result=(body.bits & ~(3 << site.shift)) | (code << site.shift);
            return charge.getAsBoolean() ? Optional.of(new Appendages(result)) : Optional.empty();
        }
    }
}
