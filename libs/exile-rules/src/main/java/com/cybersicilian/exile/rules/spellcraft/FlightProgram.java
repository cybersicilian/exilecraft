package com.cybersicilian.exile.rules.spellcraft;

import java.io.*;
import java.util.*;
import java.util.regex.Pattern;

/** Portable draft. Glyphs are item ids, never player data, NBT, paid materials, appraisal or stored charge. */
public record FlightProgram(Page page, Flight flight, String weave, Map<Integer,Page> seals) {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_.\\-/]+");
    public record Page(String name, List<String> glyphs) {
        public Page {
            glyphs=List.copyOf(glyphs);
            if (name.length()>64 || name.codePoints().anyMatch(c -> Character.isISOControl(c) || c=='§'
                    || Character.getType(c)==Character.FORMAT || Character.getType(c)==Character.SURROGATE
                    || c==0x2028 || c==0x2029)) throw new IllegalArgumentException("Invalid spell name");
            if (glyphs.size()<2 || glyphs.size()>32 ||
                    glyphs.stream().anyMatch(g -> g.length()>128 || !ID.matcher(g).matches()))
                throw new IllegalArgumentException("Invalid glyph list");
        }
    }

    public FlightProgram {
        Objects.requireNonNull(page); Objects.requireNonNull(flight);
        seals=Map.copyOf(seals);
        if (weave.isEmpty()) {
            if (!seals.isEmpty()) throw new IllegalArgumentException("Unreferenced seals");
        } else {
            var pattern=Weave.decode(weave).orElseThrow(IllegalArgumentException::new);
            Set<Integer> slots=new HashSet<>();
            for (int i=0;i<pattern.strands().size();i++) {
                var strand=pattern.strands().get(i);
                if (strand.impossible() || pattern.shadowed(i)) throw new IllegalArgumentException("Unreachable strand");
                slots.add(strand.seal());
            }
            if (slots.contains(pattern.source()) || !slots.equals(seals.keySet()))
                throw new IllegalArgumentException("Unmatched weave");
        }
    }

    public FlightProgram(Page page, Flight flight) { this(page,flight,"",Map.of()); }
    public static FlightProgram example(FlightExample example) {
        return new FlightProgram(new Page(example.title,List.of("ars_nouveau:glyph_projectile",
                "ars_nouveau:glyph_"+example.effect)),example.flight);
    }

    // Append-only. Unlisted and add-on glyphs keep their full namespaced id.
    private static final List<String> WORDS = List.of(("projectile touch harm amplify ignite freeze firework "
            + "lightning wither split pierce sensitive accelerate decelerate aoe dampen extend_time duration_down "
            + "break harvest place_block pickup interact toss rotate name redstone_signal delay cut evaporate exchange "
            + "phantom_block prestidigitation light leap pull slowfall glide bounce smelt bubble conjure_water grow "
            + "snare gust wind_burst launch gravity dispel blink ender_inventory intangible sense_magic randomize "
            + "extract fortune flare fangs cold_snap hex explosion crush wind_shear summon_wolves summon_steed "
            + "summon_undead summon_vex summon_decoy animate_block heal invisibility fell craft infuse").split(" "));
    private static final String PREFIX="ars_nouveau:glyph_";

    private static void write(DataOutputStream out, Page page) throws IOException {
        var examples=FlightExample.values();
        int name=0;
        for (int i=0; i<examples.length; i++) if (examples[i].title.equals(page.name)) name=i+1;
        out.writeByte(name);
        if (name==0) out.writeUTF(page.name);
        out.writeByte(page.glyphs.size());
        for (String id : page.glyphs) {
            int word=id.startsWith(PREFIX) ? WORDS.indexOf(id.substring(PREFIX.length()))+1 : 0;
            out.writeByte(word);
            if (word==0) out.writeUTF(id);
        }
    }
    private static Page read(DataInputStream in) throws IOException {
        int label=in.readUnsignedByte();
        String name=label==0 ? in.readUTF() : FlightExample.values()[label-1].title;
        int n=in.readUnsignedByte();
        if (n<2 || n>32) throw new IOException("Glyph count");
        var glyphs=new ArrayList<String>();
        for (int i=0; i<n; i++) {
            int word=in.readUnsignedByte();
            glyphs.add(word==0 ? in.readUTF() : PREFIX+WORDS.get(word-1));
        }
        return new Page(name,glyphs);
    }

    public String inscription(boolean latin) { return RuneMemory.inscribe(bytes(),latin); }

    private byte[] bytes() {
        try {
            var bytes=new ByteArrayOutputStream();
            var out=new DataOutputStream(bytes);
            out.writeByte(1);
            write(out,page);
            out.writeByte(flight.form().ordinal());
            out.writeByte(flight.mods().size());
            for (var m : Flight.Mod.values()) if (flight.has(m)) out.writeByte(m.ordinal());
            int changed=0;
            var choices=flight.look().choices();
            for (int i=0; i<8; i++) if (choices.get(i).ordinal()!=0) changed|=1<<i;
            out.writeByte(changed);
            for (var choice:choices) if (choice.ordinal()!=0) out.writeByte(choice.ordinal());
            if (!weave.isEmpty()) {
                out.writeUTF(weave);
                for (int slot:new TreeSet<>(seals.keySet())) write(out,seals.get(slot));
            }
            return bytes.toByteArray();
        } catch (IOException ex) { throw new IllegalArgumentException("Spell too long", ex); }
    }

    public static Optional<FlightProgram> recall(String inscription) {
        return RuneMemory.recall(inscription).flatMap(program -> {
            try {
                var in=new DataInputStream(new ByteArrayInputStream(program));
                if (in.readUnsignedByte()!=1) return Optional.empty();
                Page page=read(in);
                var form=Flight.Form.values()[in.readUnsignedByte()];
                int n=in.readUnsignedByte();
                if (n>Flight.MAX_MODS) return Optional.empty();
                var mods=EnumSet.noneOf(Flight.Mod.class);
                for (int i=0; i<n; i++) if (!mods.add(Flight.Mod.values()[in.readUnsignedByte()]))
                    return Optional.empty();
                int changed=in.readUnsignedByte();
                int[] v=new int[8];
                for (int i=0; i<v.length; i++) if ((changed & (1<<i))!=0) v[i]=in.readUnsignedByte();
                var flight=new Flight(form,mods,FlightLook.of(v));
                String weave="";
                var seals=new TreeMap<Integer,Page>();
                if (in.available()!=0) {
                    weave=in.readUTF();
                    var pattern=Weave.decode(weave).orElseThrow(IllegalArgumentException::new);
                    Set<Integer> used=new TreeSet<>();
                    for (var strand:pattern.strands()) used.add(strand.seal());
                    for (int slot:used) seals.put(slot,read(in));
                }
                if (in.available()!=0) return Optional.empty();
                var decoded=new FlightProgram(page,flight,weave,seals);
                // Reject a second spelling of an instruction, disordered mods and hidden trailing values.
                return Arrays.equals(program,decoded.bytes()) ? Optional.of(decoded) : Optional.empty();
            } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException ex) {
                return Optional.empty();
            }
        });
    }
}
