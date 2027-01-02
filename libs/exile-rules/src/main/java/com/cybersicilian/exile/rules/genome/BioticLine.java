package com.cybersicilian.exile.rules.genome;

import java.util.Optional;

/** The two source lines and the traits fixed when a piece starts growing. */
public record BioticLine(Genome wheat, Genome sheep, Rib rib, Fleece fleece) {
    public enum Rib { SPRING, STIFF }
    public enum Fleece { CLASP, SLIP }
    public enum Form { SPEAR, COAT }

    public static Optional<BioticLine> imprint(GeneSet crops, Genome seed, GeneSet animals, Genome wool) {
        if (!seed.species().equals("minecraft:wheat") || !wool.species().equals("minecraft:sheep")) return Optional.empty();
        var rib = crops.gene("rib");
        var fleece = animals.gene("fleece");
        if (rib.isEmpty() || fleece.isEmpty() || !rib.get().appliesTo(seed.species())
                || !fleece.get().appliesTo(wool.species())) return Optional.empty();
        String stem = crops.showing(seed, rib.get()).id();
        String fibre = animals.showing(wool, fleece.get()).id();
        if (!stem.equals("spring") && !stem.equals("stiff")) return Optional.empty();
        if (!fibre.equals("clasp") && !fibre.equals("slip")) return Optional.empty();
        return Optional.of(new BioticLine(seed, wool, stem.equals("spring") ? Rib.SPRING : Rib.STIFF,
                fibre.equals("clasp") ? Fleece.CLASP : Fleece.SLIP));
    }

    /** A named line must still carry the same tissue. Unnamed stock matches by its inherited pair. */
    public boolean matches(BioticLine stock, GeneSet crops, GeneSet animals) {
        return rib == stock.rib && fleece == stock.fleece
                && sameSource(wheat, stock.wheat, crops, "rib") && sameSource(sheep, stock.sheep, animals, "fleece");
    }

    public static boolean sameSource(Genome original, Genome fresh, GeneSet set, String gene) {
        return original.species().equals(fresh.species()) && original.line().equals(fresh.line())
                && set.gene(gene).filter(g -> g.appliesTo(original.species()))
                .map(g -> set.pair(original, g).equals(set.pair(fresh, g))).orElse(false);
    }
}
