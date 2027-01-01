package com.cybersicilian.exile.rules.matter;

import com.cybersicilian.exile.rules.chemistry.*;
import java.util.*;
import static com.cybersicilian.exile.rules.matter.WorldWeights.*;

/** One finite experiment. Source lots remain distinct even when two forms share the same symbols.
 * Units are charges of stock, not moles. Never use rough makeup shares to mint vanilla resources. */
public final class Laboratory {
    private Laboratory() {}
    public enum Phase { ITEM, PART, BLOCK, LIQUID, GAS, POWDER, MAGIC, SOLUTION, MELT }
    public enum Method { MIX, PRESS, FIRE, PULSE, INFUSE, SEPARATE }
    public enum Change { GRIND, MELT, CAST, DISSOLVE, EVAPORATE, CONDENSE }
    public record Lot(String id,Phase phase,Makeup makeup,int grade,String structure) {
        public Lot {
            if (!id.matches("[a-z0-9._:/-]{1,90}") || grade<0 || grade>3 || makeup.isEmpty()
                    || !structure.matches("[A-Za-z0-9._:+/-]{1,70}")) throw new IllegalArgumentException("Invalid lot");
            Objects.requireNonNull(phase);
        }
        String describe(int count) {
            var parts=new StringJoiner(",");
            for (var p:makeup.parts()) parts.add(p.compound().id()+"="+p.parts());
            return count+"*"+id+"("+phase+","+structure+",grade="+grade+","+String.join(".",makeup.elements())
                    +(makeup.parts().isEmpty()?"":","+parts)+")";
        }
        public String assay() {
            String symbol=makeup.elements().getFirst();
            var family=Periodic.of(symbol);
            return phase+" · "+family.map(Periodic.Family::name).orElse("unknown family")
                    +" · wet response "+Corrosion.of(makeup.elements());
        }
    }

    /** Effective conditions, never operator identity, player knowledge or measurement precision. */
    public record Setup(Method method,int degree,int humidity,int pressure,String atmosphere,
                        String vessel,String catalyst,String school,int seconds,int drive) {
        public Setup {
            if (degree < -273 || degree>10000 || humidity<0 || humidity>100 || pressure<1 || pressure>3
                    || seconds<1 || seconds>60 || drive<0 || drive>3) throw new IllegalArgumentException("Out of range");
            for (String s:List.of(atmosphere,vessel,catalyst,school))
                if (!s.matches("[a-zA-Z0-9:,._+/-]{1,100}")) throw new IllegalArgumentException("Invalid equipment");
            if (method==Method.INFUSE && school.equals("none")) throw new IllegalArgumentException("No focus");
        }
        public String procedure() {
            return method+" "+seconds+"s, "+degree+" C, humidity "+humidity+"%, pressure band "+pressure
                    +", "+atmosphere+", "+vessel+", catalyst "+catalyst+", focus "+school+", drive "+drive;
        }
    }

    /** A sealed specimen retains the whole charge across phase changes. Solvent remains in the vessel. */
    public record Product(List<String> elements,Material.Form form,Phase phase,int grade) {
        public Product {
            elements=List.copyOf(elements);
            if (elements.isEmpty() || elements.size()>48 || grade<0 || grade>3
                    || elements.stream().anyMatch(e->!e.matches("[A-Z][a-z]?[0-9]{0,3}")))
                throw new IllegalArgumentException("Invalid composition");
            Objects.requireNonNull(form);
            Objects.requireNonNull(phase);
        }
        public Optional<Product> change(Change step,boolean hot,boolean closed,boolean water) {
            Phase next=switch(step) {
                case GRIND -> phase==Phase.BLOCK || phase==Phase.ITEM?Phase.POWDER:null;
                case MELT -> hot && closed && (phase==Phase.BLOCK || phase==Phase.POWDER || phase==Phase.ITEM)?Phase.MELT:null;
                case CAST -> !hot && phase==Phase.MELT?Phase.BLOCK:null;
                case DISSOLVE -> water && phase==Phase.POWDER?Phase.SOLUTION:null;
                case EVAPORATE -> closed && hot && (phase==Phase.SOLUTION || phase==Phase.LIQUID)?Phase.GAS:null;
                case CONDENSE -> closed && !hot && phase==Phase.GAS?Phase.LIQUID:null;
            };
            return next==null?Optional.empty():Optional.of(new Product(elements,form,next,grade));
        }
        public Material material(String id) {
            return new Material(id,Makeup.of(List.of(),elements),form,0,false);
        }
    }

    public record Run(Lot first,int n,Lot second,int m,Setup setup) {
        public Run {
            if (n<1 || n>4 || m<1 || m>4) throw new IllegalArgumentException("Charge must be 1 to 4");
            Objects.requireNonNull(first);
            Objects.requireNonNull(second);
            Objects.requireNonNull(setup);
        }
        public String charge() { return n+" × "+first.id+" → "+m+" × "+second.id; }
        public String procedure() { return charge()+" · "+setup.procedure(); }

        /** Material form is a bounded proposal to Jev, never permission to skip an established recipe. */
        public Product proposal() {
            var symbols=new LinkedHashSet<String>();
            if (setup.method==Method.SEPARATE) {
                if (setup.pressure>=2 && setup.drive==2 && first.id.startsWith("sample:")) {
                    var line=SpectralSeries.separate(first,n,second,m);
                    return new Product(List.of(line.symbol()),Material.Form.CRYSTAL,Phase.MAGIC,Math.min(first.grade,second.grade));
                }
                if (!first.id.equals("minecraft:ender_pearl") || !second.id.equals("exile_core:prismium_dust")
                        || !setup.atmosphere.startsWith("minecraft:the_end,") || setup.pressure<2 || setup.drive==0 || n!=1 || m!=1)
                    throw new IllegalArgumentException("No isolated spectral line");
                return new Product(List.of("Ve"),Material.Form.CRYSTAL,Phase.MAGIC,1);
            }
            Lot major=n>=m?first:second, minor=n>=m?second:first;
            symbols.addAll(major.makeup.elements());
            symbols.addAll(minor.makeup.elements());
            boolean silicate=symbols.contains("Si") && symbols.contains("O");
            boolean ceramic=silicate && symbols.contains("Al");
            boolean metal=symbols.stream().anyMatch(e->Periodic.of(e).map(f->f.conduction()>=2).orElse(false)
                    && !e.equals("Al"));
            Material.Form form=switch(setup.method) {
                case FIRE -> ceramic && metal && setup.degree>=600?Material.Form.REFRACTORY:
                        ceramic?Material.Form.FIRED:silicate?Material.Form.GLASS:Material.Form.ROCK;
                case PRESS -> ceramic?Material.Form.BRICK:Material.Form.ROCK;
                case INFUSE, PULSE, SEPARATE -> Material.Form.CRYSTAL;
                case MIX -> Material.Form.GRAIN;
            };
            Phase phase=switch(setup.method) {
                case MIX -> first.phase==Phase.LIQUID || second.phase==Phase.LIQUID?Phase.SOLUTION:Phase.POWDER;
                case INFUSE, SEPARATE -> Phase.MAGIC;
                default -> Phase.BLOCK;
            };
            return new Product(List.copyOf(symbols),form,phase,Math.min(first.grade,second.grade));
        }

        public Discovery.Trial trial() {
            Product p=proposal();
            int mask=1<<(6+setup.method.ordinal());
            for (String e:p.elements) {
                var f=Periodic.of(e);
                if (f.isEmpty()) continue;
                var family=f.get();
                if (family.affinity()>1) mask|=1<<12;
                if (family.conduction()>=2) mask|=1<<13;
                if (family.reaction()>1) mask|=1<<14;
                if (family.stability()>1) mask|=1<<15;
                if (family.bonds()>=3) mask|=1<<16;
            }
            if (setup.pressure>1) mask|=1<<17;
            if (setup.degree>=400) mask|=1<<18;
            if (setup.seconds>=5) mask|=1<<19;
            if (!setup.catalyst.equals("none")) mask|=1<<20;
            if (n>m) mask|=1<<21;
            mask|=1<<(22+p.phase.ordinal());
            String key="v1/LAB/"+first.describe(n)+" then "+second.describe(m)+"/"+setup.method
                    +"/"+setup.seconds+"s/p="+setup.pressure+"/air="+setup.atmosphere+"/vessel="+setup.vessel
                    +"/catalyst="+setup.catalyst+"/school="+setup.school+"/drive="+setup.drive
                    +"/candidate="+p.form+"."+p.phase+(setup.method==Method.SEPARATE?"."+p.elements.getFirst()+"+residue":"")
                    +"/gameHumidityPct="+setup.humidity;
            if (setup.method==Method.SEPARATE) {
                var line=SpectralSeries.decode(p.elements.getFirst());
                if (line.isPresent()) {
                    var f=line.get().family();
                    key+="/bonds,react,conduct,stable,affinity="+f.bonds()+","+f.reaction()+","+f.conduction()+","+f.stability()+","+f.affinity();
                }
            }
            return new Discovery.Trial(Discovery.Process.LAB,new Input(key,setup.degree,mask));
        }
    }
}
