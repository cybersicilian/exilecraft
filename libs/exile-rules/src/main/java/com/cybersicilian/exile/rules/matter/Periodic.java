package com.cybersicilian.exile.rules.matter;

import java.util.*;

/** Game-scale tendencies for experimental hypotheses only. Native chemistry is authoritative.
 * Bond count, reactivity, electrical response, stability and affinity use ordinal bands. */
public final class Periodic {
    private Periodic() {}
    public record Family(String name,int bonds,int reaction,int conduction,int stability,int affinity) {}
    private static final Map<String,Family> TABLE = new LinkedHashMap<>();
    private static void row(String symbols,String name,int bonds,int reaction,int conduction,int stability,int affinity) {
        var family=new Family(name,bonds,reaction,conduction,stability,affinity);
        for (String symbol:symbols.split(" "))
            if (TABLE.putIfAbsent(symbol,family)!=null) throw new IllegalArgumentException(symbol);
    }
    static {
        row("H","hydrogen",1,3,0,1,0);
        row("He Ne Ar Kr Xe Rn Og","noble gas",0,0,0,3,0);
        row("Li Na K Rb Cs Fr","alkali",1,3,2,1,0);
        row("Be Mg Ca Sr Ba Ra","alkaline earth",2,2,2,2,0);
        row("B Al Ga In Tl Nh","boron group",3,2,2,2,0);
        row("C Si Ge Sn Pb Fl","carbon group",4,1,1,3,0);
        row("N P As Sb Bi Mc","pnictogen",3,2,0,2,0);
        row("O S Se Te Po Lv","chalcogen",2,3,0,2,0);
        row("F Cl Br I At Ts","halogen",1,3,0,1,0);
        row("Sc Ti V Cr Mn Fe Co Ni Zn Y Zr Nb Mo Tc Ru Rh Pd Cd Hf Ta W Re Os Ir Rf Db Sg Bh Hs Mt Ds Rg Cn",
                "transition metal",2,1,2,2,0);
        row("Cu Ag Au Pt","conductive metal",1,1,3,3,0);
        row("Hg","liquid metal",2,1,1,2,0);
        row("La Ce Pr Nd Pm Sm Eu Gd Tb Dy Ho Er Tm Yb Lu","lanthanide",3,2,2,1,1);
        row("Ac Th Pa U Np Pu Am Cm Bk Cf Es Fm Md No Lr","actinide",4,2,1,1,0);
        row("Rs","resonant",2,1,1,2,3);
        row("Tn","tensile",4,1,2,3,1);
        row("Py","thermal",2,3,1,1,2);
        row("Fg","electrical",1,2,3,2,2);
        row("Px","optical",4,1,0,3,3);
        row("Nl","null",0,0,0,3,0);
        // Latent spectral line in the End. Only a validated separation yields this variant.
        row("Ve","extradimensional",2,1,1,2,3);
        row("U235","fissile variant",4,2,1,0,0);
        row("U238","fertile variant",4,2,1,2,0);
    }
    static Family base(String symbol) { return TABLE.get(symbol); }
    public static Optional<Family> of(String symbol) {
        var known=base(symbol);
        return known==null?SpectralSeries.decode(symbol).map(SpectralSeries.Line::family):Optional.of(known);
    }
    public static Set<String> symbols() { return Collections.unmodifiableSet(TABLE.keySet()); }
}
