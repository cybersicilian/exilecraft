package com.cybersicilian.exile.rules.artifact;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Scaling;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Pure checks for {@link ArtifactProfile} extraction across Legendary, Accessory and Regalia forms (#3287). */
final class ArtifactProfileTest {
    @Test
    void legendaryBladeExtractsPartsSlotsAndTrait() {
        Artifact early = ArtifactGenerator.generate(
                new ArtifactRequest(42L, Optional.of(ArtifactForm.BLADE), 2, "Maren", "Ashford", -120, List.of()), ArtifactMaterials.all());
        ArtifactProfile p = ArtifactProfile.of(early);
        assertEquals(ArtifactForm.BLADE, p.form());
        assertEquals(ArtifactForm.Kind.LEGENDARY, p.kind());
        assertEquals(1, p.modifierSlots(), "below Act 6 legendaries carry 1 modifier slot");
        List<Part> parts = p.parts().stream().map(ArtifactProfile.PartSpec::part).toList();
        assertEquals(List.of(Part.HEAD, Part.BINDING, Part.HANDLE), parts.subList(0, 3),
                "a blade carries head, binding, handle");
        assertTrue(parts.size() == 3 || parts.get(3) == Part.GEM, "and at most an optional gem: " + parts);
        assertTrue(p.traitId().startsWith("artifact_"));
        assertTrue(p.affixes().isEmpty());
        assertTrue(p.regaliaVerb().isEmpty());

        Artifact late = ArtifactGenerator.generate(
                new ArtifactRequest(99L, Optional.of(ArtifactForm.AXE), 7, "Torin", "Coldwater", -40, List.of()), ArtifactMaterials.all());
        ArtifactProfile lp = ArtifactProfile.of(late);
        assertEquals(2, lp.modifierSlots(), "Act 6+ legendaries carry 2 modifier slots");
    }

    @Test
    void accessoryExtractsTwoAffixesWithinTopTier() {
        Artifact ring = ArtifactGenerator.generate(
                new ArtifactRequest(77L, Optional.of(ArtifactForm.RING), 4, "Sera", "Greymantle", -210, List.of()), ArtifactMaterials.all());
        ArtifactProfile p = ArtifactProfile.of(ring);
        assertEquals(ArtifactForm.Kind.ACCESSORY, p.kind());
        assertEquals(0, p.modifierSlots());
        assertEquals(2, p.affixes().size());
        assertNotEquals(p.affixes().get(0).affix(), p.affixes().get(1).affix());
        for (ArtifactProfile.AffixSpec a : p.affixes()) {
            assertTrue(a.tier().ordinal() <= AccessoryAffix.TOP_TIER.ordinal());
        }
        assertTrue(p.regaliaVerb().isEmpty());
    }

    @Test
    void regaliaExtractsVerbAndCommonPassiveAffix() {
        List<ArtifactForm> regalia = List.of(
                ArtifactForm.CROWN, ArtifactForm.CHALICE, ArtifactForm.IDOL,
                ArtifactForm.BANNER, ArtifactForm.BOOK, ArtifactForm.INSTRUMENT);
        for (ArtifactForm f : regalia) {
            Artifact a = ArtifactGenerator.generate(
                    new ArtifactRequest(100L + f.ordinal(), Optional.of(f), 3, "Vael", "Alder", -80, List.of()), ArtifactMaterials.all());
            ArtifactProfile p = ArtifactProfile.of(a);
            assertEquals(ArtifactForm.Kind.REGALIA, p.kind());
            assertEquals(Optional.of(a.power().power().name().toLowerCase(java.util.Locale.ROOT)), p.regaliaVerb());
            assertTrue(f.affixes.size() > 1 && f.affixes.contains(p.affixes().getFirst().affix()));
            assertEquals(1, p.affixes().size());
            assertEquals(Scaling.Rarity.COMMON, p.affixes().get(0).tier());
        }
    }
}
