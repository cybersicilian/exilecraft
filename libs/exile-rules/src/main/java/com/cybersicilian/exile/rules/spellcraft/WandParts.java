package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import static com.cybersicilian.exile.rules.spellcraft.WandParts.Part.*;

/** Typed fittings for a material vessel. A rank is a property of one part, never a level granted to its owner. */
public final class WandParts {
    private WandParts() {}
    public enum Rank {
        APPRENTICE(3,2,4,1,2,1),
        ADEPT(5,3,8,2,3,2),
        MAGE(7,5,14,3,4,4),
        ARCHMAGE(10,7,22,4,5,6),
        ASTRAL(13,8,32,5,6,8),
        MYTHIC(16,9,48,6,8,10);

        public final int slots, circle, complexity, sockets, parallel, act;
        Rank(int slots,int circle,int complexity,int sockets,int parallel,int act) {
            this.slots=slots;
            this.circle=circle;
            this.complexity=complexity;
            this.sockets=sockets;
            this.parallel=parallel;
            this.act=act;
        }
        static Rank forCapacity(int slots) {
            Rank result=APPRENTICE;
            for (Rank rank:values()) if (slots>=rank.slots) result=rank;
            return result;
        }
        public String label() { return title(name()); }
    }

    public enum Place { FOCUS, SHAFT, BINDING, CONDUIT, SOCKET, INSCRIPTION }

    /** Stable ids for saves and item registration. Each part has exactly one seating position except socket stones. */
    public enum Part {
        APPRENTICE_FOCUS(Place.FOCUS, Rank.APPRENTICE), ADEPT_FOCUS(Place.FOCUS, Rank.ADEPT),
        MAGE_FOCUS(Place.FOCUS, Rank.MAGE), ARCHMAGE_FOCUS(Place.FOCUS, Rank.ARCHMAGE),
        ASTRAL_FOCUS(Place.FOCUS, Rank.ASTRAL), MYTHIC_FOCUS(Place.FOCUS, Rank.MYTHIC),
        APPRENTICE_CONDUIT(Place.CONDUIT, Rank.APPRENTICE), ADEPT_CONDUIT(Place.CONDUIT, Rank.ADEPT),
        MAGE_CONDUIT(Place.CONDUIT, Rank.MAGE), ARCHMAGE_CONDUIT(Place.CONDUIT, Rank.ARCHMAGE),
        ASTRAL_CONDUIT(Place.CONDUIT, Rank.ASTRAL), MYTHIC_CONDUIT(Place.CONDUIT, Rank.MYTHIC),
        WILLOW_SHAFT(Place.SHAFT,1,"Flexible · 30% faster recovery between draws, 1° wider"),
        OAK_SHAFT(Place.SHAFT,1,"Steady · quarter spread, 10% more reach"),
        BLAZE_ROD_SHAFT(Place.SHAFT,4,"Volatile · +25% Fire strength, +4° scatter"),
        OBSIDIAN_SHAFT(Place.SHAFT,4,"Anchored · +2 slots, 35% longer between draws"),
        AMETHYST_BINDING(Place.BINDING,2,"Harmonic · 15% less Resonance, 15% longer recharge"),
        SILK_BINDING(Place.BINDING,1,"Quick · 35% shorter recharge, 10% more Resonance"),
        COPPER_SOCKET(Place.SOCKET,1,"Conductive · Lightning leaps to another nearby target"),
        ENDER_PEARL_SOCKET(Place.SOCKET,8,"Spatial · 25% more reach, 25% less Resonance for Ender"),
        STARGLASS_SOCKET(Place.SOCKET,1,"Celestial · +4 complexity"),
        NETHER_STAR_SOCKET(Place.SOCKET,9,"Transcendent · +1 circle, up to 9, within your skill"),
        QUARTZ_SOCKET(Place.SOCKET,4,"Prism · halve spread for a steadier shot"),
        HIVE_SOCKET(Place.SOCKET,3,"Hive · +1 parallel cast and longer summons"),
        SWIFT_INSCRIPTION(Place.INSCRIPTION,2,"Quick Verse · 15% less delay and recharge"),
        ECHO_INSCRIPTION(Place.INSCRIPTION,3,"Echo · +3 complexity and +1 parallel cast"),
        ELEMENTAL_INSCRIPTION(Place.INSCRIPTION,4,"Accord · 15% less Resonance on single-school spells"),
        FAMILIAR_INSCRIPTION(Place.INSCRIPTION,4,"Familiar · longer summons, +1 parallel cast and a second zone"),
        ARTIFICER_INSCRIPTION(Place.INSCRIPTION,2,"Workshop · 20% less Resonance on Artifice and Nature");

        public final Place place;
        public final Rank rank;
        public final int act;
        public final String description;
        Part(Place place,int act,String description) {
            this.place=place; this.act=act; this.description=description; this.rank=null;
        }
        Part(Place place,Rank rank) {
            this.place=place; this.act=rank.act; this.rank=rank;
            this.description=place==Place.FOCUS
                    ? rank.slots+" slots · circle "+rank.circle+" · "+rank.sockets+" sockets · keeps the cut's schools"
                    : rank.complexity+" complexity · "+rank.parallel+" parallel casts";
        }
        public String id() { return name().toLowerCase(Locale.ROOT); }
        public String label() { return title(name()); }
        public static Optional<Part> lookup(String id) {
            for (Part p:values()) if (p.id().equals(id)) return Optional.of(p);
            return Optional.empty();
        }
    }

    private static String title(String name) {
        var words=new StringJoiner(" ");
        for (String word:name.split("_")) words.add(word.charAt(0)+word.substring(1).toLowerCase(Locale.ROOT));
        return words.toString();
    }

    public record Limits(int slots,int power,int complexity,int sockets,int parallel,Set<School> schools) {
        public Limits { schools=Set.copyOf(schools); }
    }

    /** The original cut carries affinity and draw. Neither a fitter nor a socket changes the school gate. */
    public record Build(List<Part> parts) {
        public static final Build BARE = new Build(List.of());
        public Build {
            parts=List.copyOf(parts);
            var unique=EnumSet.noneOf(Part.class);
            var taken=EnumSet.noneOf(Place.class);
            int stones=0;
            for (Part part:parts) {
                if (!unique.add(part)) throw new IllegalArgumentException("Repeated part");
                if (part.place==Place.SOCKET) stones++;
                else if (!taken.add(part.place)) throw new IllegalArgumentException("Occupied seat");
            }
            if (stones>Rank.MYTHIC.sockets) throw new IllegalArgumentException("Too many stones");
        }
        public boolean has(Part part) { return parts.contains(part); }
        public int sockets() { return (int)parts.stream().filter(p -> p.place==Place.SOCKET).count(); }
        public Optional<Part> at(Place place) { return parts.stream().filter(p -> p.place==place).findFirst(); }
        public int act() { return parts.stream().mapToInt(p -> p.act).max().orElse(0); }
        public Optional<Build> replace(Part old,Part next) {
            if (old==next || old!=null && !has(old) || next!=null && has(next)
                    || old!=null && next!=null && old.place!=next.place) return Optional.empty();
            var list=new ArrayList<>(parts);
            if (old!=null) list.remove(old);
            if (next!=null) list.add(next);
            try { return Optional.of(new Build(list)); }
            catch (IllegalArgumentException invalid) { return Optional.empty(); }
        }
        /** Invalid or unknown saved fittings fail closed. IDs, not enum positions, survive catalog additions. */
        public static Optional<Build> decode(List<String> ids) {
            if (ids.size()>5+Rank.MYTHIC.sockets) return Optional.empty();
            var parts=new ArrayList<Part>();
            for (String id:ids) {
                var part=Part.lookup(id);
                if (part.isEmpty()) return Optional.empty();
                parts.add(part.get());
            }
            try { return Optional.of(new Build(parts)); }
            catch (IllegalArgumentException invalid) { return Optional.empty(); }
        }
        public List<String> ids() { return parts.stream().map(Part::id).toList(); }
        public Rank focus(Vessel.Stats cut) {
            int scale=cut.staff()?Vessel.STAFF_CAPACITY:1;
            return at(Place.FOCUS).map(p -> p.rank).orElse(Rank.forCapacity(cut.crystal().capacity()/scale));
        }
        public Limits limits(Vessel.Stats cut) {
            Rank focus=focus(cut);
            Rank conduit=at(Place.CONDUIT).map(p -> p.rank).orElse(Rank.APPRENTICE);
            int scale=cut.staff()?Vessel.STAFF_CAPACITY:1;
            int cap=at(Place.FOCUS).isPresent()?focus.slots*scale:cut.crystal().capacity();
            return new Limits(cap+(has(OBSIDIAN_SHAFT)?2:0),
                    Math.min(Circles.MAX,focus.circle+(has(NETHER_STAR_SOCKET)?1:0)),
                    conduit.complexity+(has(STARGLASS_SOCKET)?4:0)+(has(ECHO_INSCRIPTION)?3:0),
                    focus.sockets,conduit.parallel+(has(HIVE_SOCKET)?1:0)+(has(ECHO_INSCRIPTION)?1:0)
                            +(has(FAMILIAR_INSCRIPTION)?1:0),cut.crystal().schools());
        }
        public Vessel.Stats stats(Vessel.Stats cut) {
            if (parts.isEmpty()) return cut;
            var limits=limits(cut);
            int delay=cut.shaft().castDelay(), recharge=cut.binding().recharge();
            float spread=cut.shaft().spread(), burn=cut.binding().burn();
            float speed=has(SWIFT_INSCRIPTION)?.85f:1;
            if (has(OBSIDIAN_SHAFT)) speed*=1.35f;
            if (has(WILLOW_SHAFT)) { speed*=.7f; spread+=1; }
            if (has(OAK_SHAFT)) spread*=.25f;
            if (has(BLAZE_ROD_SHAFT)) spread+=4;
            float rest=has(SWIFT_INSCRIPTION)?.85f:1;
            if (has(QUARTZ_SOCKET)) spread*=.5f;
            if (has(AMETHYST_BINDING)) { rest*=1.15f; burn*=.85f; }
            if (has(SILK_BINDING)) { rest*=.65f; burn*=1.1f; }
            var crystal=new Vessel.Crystal(limits.slots,Math.min(limits.slots,cut.crystal().draw()),limits.schools);
            return new Vessel.Stats(crystal,new Vessel.Shaft(ticks(delay,speed),spread),
                    new Vessel.Binding(ticks(recharge,rest),burn),cut.staff(),cut.shuffle());
        }
        private static int ticks(int ticks,float factor) { return ticks==0?0:Math.max(1,Math.round(ticks*factor)); }
        public float reach() { return (has(OAK_SHAFT)?1.1f:1f)*(has(ENDER_PEARL_SOCKET)?1.25f:1f); }
        public float strength(Set<School> tags) { return has(BLAZE_ROD_SHAFT) && tags.contains(School.FIRE)?1.25f:1f; }
        public float duration() { return 1f+(has(HIVE_SOCKET)?.25f:0)+(has(FAMILIAR_INSCRIPTION)?.50f:0); }
        public float burn(float base,Set<School> tags) {
            if (has(ENDER_PEARL_SOCKET) && tags.contains(School.ENDER)) base*=.75f;
            if (has(ELEMENTAL_INSCRIPTION) && tags.size()==1) base*=.85f;
            if (has(ARTIFICER_INSCRIPTION) && (tags.contains(School.ARTIFICE)||tags.contains(School.NATURE))) base*=.8f;
            return base;
        }
    }
}
