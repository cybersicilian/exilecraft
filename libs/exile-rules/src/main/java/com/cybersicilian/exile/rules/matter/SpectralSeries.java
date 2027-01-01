package com.cybersicilian.exile.rules.matter;

import java.util.*;
import com.cybersicilian.exile.rules.matter.Laboratory.*;

/** Candidate spectra, never an unlock table. Q + seed initial + encoded second letter + band
 * is reversible without a mutable global registry. A stable trial in this world is still required
 * to manufacture each line. Freeze this encoding and the v1 tendencies for saved specimens. */
public final class SpectralSeries {
    private SpectralSeries() {}
    public record Line(String symbol,String seed,int band,Periodic.Family family) {
        public String reading() {
            return symbol+" · "+family.name()+" · bonds "+family.bonds()+" · reaction "+family.reaction()
                    +" · conduction "+family.conduction()+" · stability "+family.stability()+" · affinity "+family.affinity();
        }
    }

    public static Optional<Line> candidate(String seed,int band) {
        if (band<1 || band>4 || !seed.matches("[A-Z][a-z]?") || seed.equals("Ve")) return Optional.empty();
        var base=Periodic.base(seed);
        if (base==null || base.bonds()==0) return Optional.empty();
        int code=seed.length()==1?0:seed.charAt(1)-'a'+1;
        String symbol="Q"+Character.toLowerCase(seed.charAt(0))+(10*code+band);
        // Shared bonding backbone. Heavier lines trade mobility for stability and resonance.
        var family=new Periodic.Family(seed+" Veil Series",base.bonds(),
                Math.clamp(base.reaction()+(band==1?1:band==4?-1:0),0,3),
                Math.clamp(base.conduction()+(band==2?1:band==4?-1:0),0,3),
                Math.clamp(base.stability()+(band>=3?1:-1),0,3),
                Math.clamp((base.affinity()+band+1)/2,1,3));
        return Optional.of(new Line(symbol,seed,band,family));
    }

    public static Optional<Line> decode(String symbol) {
        if (!symbol.matches("Q[a-z][1-9][0-9]{0,2}")) return Optional.empty();
        int number=Integer.parseInt(symbol.substring(2));
        if (number/10>26) return Optional.empty();
        String seed=""+Character.toUpperCase(symbol.charAt(1));
        if (number>=10) seed+=(char)('a'+number/10-1);
        return candidate(seed,number%10).filter(l->l.symbol.equals(symbol));
    }

    static Line separate(Lot trace,int count,Lot seed,int band) {
        if (count!=1 || !trace.id().startsWith("sample:") || trace.phase()!=Phase.MAGIC
                || !trace.makeup().elements().equals(List.of("Ve"))
                || seed.makeup().elements().size()!=1 || seed.phase()==Phase.GAS || seed.phase()==Phase.LIQUID)
            throw new IllegalArgumentException("Use one Veil Trace and a single-element seed");
        return candidate(seed.makeup().elements().getFirst(),band).orElseThrow(
                ()->new IllegalArgumentException("No compatible line"));
    }
}
