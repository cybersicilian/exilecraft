package com.cybersicilian.exile.rules.genome;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GeneLabTest {
    private static final Gene GENE = new Gene("yield", List.of(
            new Allele("wild", 0, Map.of(), Set.of()), new Allele("earned", 1, Map.of(), Set.of())));
    private static final GeneSet SET = new GeneSet("crop", List.of(GENE), Map.of());

    @Test void samplesOnlyCarriedEarnedAllelesAndImprintsOneCopy() {
        Genome donor = SET.wild("wheat").with("yield", AllelePair.of("wild", "earned"));
        assertTrue(GeneLab.sample(SET, SET.wild("wheat"), "yield", "earned").isEmpty());
        assertTrue(GeneLab.sample(SET, donor, "yield", "wild").isEmpty());
        var sample = GeneLab.sample(SET, donor, "yield", "earned").orElseThrow();
        Genome recipient = SET.wild("wheat").named("Line").with("future", AllelePair.twice("unknown"));
        Genome result = GeneLab.imprint(SET, sample, recipient, "wild").orElseThrow();
        assertEquals(AllelePair.of("wild", "earned"), result.genes().get("yield"));
        assertEquals(recipient.genes().get("future"), result.genes().get("future"));
        assertEquals(recipient.line(), result.line());
        assertTrue(GeneLab.imprint(SET, sample, SET.wild("carrot"), "wild").isEmpty());
        assertTrue(GeneLab.imprint(SET, sample, recipient.lock("yield"), "wild").isEmpty());
        assertTrue(GeneLab.imprint(SET, sample, result, "earned").isEmpty());
        assertTrue(GeneLab.imprint(SET, sample, recipient.with("yield", AllelePair.of("wild", "removed")), "wild").isEmpty());
    }
}
