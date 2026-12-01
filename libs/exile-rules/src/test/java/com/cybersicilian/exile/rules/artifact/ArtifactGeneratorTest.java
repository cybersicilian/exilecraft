package com.cybersicilian.exile.rules.artifact;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The artifact generator (#1425, docs/realms.md R9). */
class ArtifactGeneratorTest {
    private static final List<ArtifactMaterial> TABLE = ArtifactMaterials.STARTER;
    private static final List<LifeEvent> LIFE = List.of(
            new LifeEvent(Deed.TREASURED, 180, "House Vey", "Veyhall"),
            new LifeEvent(Deed.WAR, 150, "House Vey", "Ashford"),
            new LifeEvent(Deed.PLUNDERED, 149, "House Corrin", "Ashford"));

    private static ArtifactRequest req(long seed, ArtifactForm form, int act, List<LifeEvent> life) {
        return new ArtifactRequest(seed, Optional.ofNullable(form), act, "Mara Fenwick", "House Vey", 212, life);
    }

    private static Artifact gen(long seed, ArtifactForm form, int act) {
        return ArtifactGenerator.generate(req(seed, form, act, LIFE), TABLE);
    }

    @Test
    void sameRequestSameArtifact() {
        for (long seed = 0; seed < 50; seed++) {
            assertEquals(gen(seed, null, 4), gen(seed, null, 4));
        }
        assertNotEquals(gen(1, null, 4).id(), gen(2, null, 4).id());
    }

    @Test
    void neverAboveTheActBand() {
        for (int act = 0; act < Scaling.ACT_BANDS.length; act++) {
            int[] band = Scaling.ACT_BANDS[act];
            int cap = ArtifactGenerator.affixCap(act);
            for (long seed = 0; seed < 60; seed++) {
                Artifact a = gen(seed, null, act);
                assertTrue(a.level() >= band[0] && a.level() <= band[1], "level in band");
                assertTrue(a.rarity().ordinal() <= Scaling.maxRarity(band[1]).ordinal(), "rarity in band");
                for (Artifact.PartMaterial pm : a.materials())
                    assertTrue(pm.material().act() <= act, pm.material().id() + " opens after act " + act);
                switch (a.stats()) {
                    case Artifact.Legendary l -> assertTrue(
                            l.modifierSlots() < ArtifactGenerator.CRAFTED_MODIFIER_SLOTS, "fewer slots");
                    case Artifact.Accessory acc -> acc.affixes().forEach(f -> assertTrue(
                            f.points() >= 1 && f.points() <= cap, "affix under cap"));
                    case Artifact.Regalia r -> assertEquals(ArtifactGenerator.PASSIVE_POINTS, r.passive().points());
                }
            }
        }
    }

    @Test
    void everyFormGeneratesInEveryAct() {
        for (ArtifactForm form : ArtifactForm.values()) {
            for (int act = 0; act < Scaling.ACT_BANDS.length; act++) {
                Artifact a = gen(act * 31L + form.ordinal(), form, act);
                assertEquals(form, a.form());
                assertEquals(form.mainPart(), a.materials().get(0).part());
                for (Part p : form.parts)
                    assertTrue(a.materials().stream().anyMatch(pm -> pm.part() == p), form + " lacks " + p);
                Class<?> want = switch (form.kind) {
                    case LEGENDARY -> Artifact.Legendary.class;
                    case ACCESSORY -> Artifact.Accessory.class;
                    case REGALIA -> Artifact.Regalia.class;
                };
                assertInstanceOf(want, a.stats());
                assertEquals(1 + LIFE.size(), a.history().size(), "one line for the making, one per event");
                assertFalse(a.art().layers().isEmpty());
            }
        }
    }

    @Test
    void mainMaterialRoleIsTheTrait() {
        for (long seed = 0; seed < 200; seed++) {
            Artifact a = gen(seed, null, (int) (seed % 11));
            ArtifactMaterial main = a.mainMaterial();
            assertTrue(a.trait().text().contains(main.role()), a.trait().text());
            assertEquals("artifact_" + main.trait(), a.trait().id());
            if (a.stats() instanceof Artifact.Regalia r) assertTrue(r.text().contains(main.role()), r.text());
            if (a.stats() instanceof Artifact.Accessory acc)
                assertTrue(acc.affixes().stream().anyMatch(f -> f.stat().equals(main.trait())));
        }
    }

    @Test
    void namesAreUniqueAndFitTheAnvil() {
        Set<String> titles = new HashSet<>();
        for (long seed = 0; seed < 400; seed++) {
            Artifact a = gen(seed, null, (int) (seed % 11));
            assertTrue(a.title().length() <= Naming.MAX_LENGTH, a.title());
            assertTrue(a.title().startsWith(a.name()));
            assertTrue(titles.add(a.title()), "duplicate title " + a.title());
        }
    }

    @Test
    void takenNamesAreCoinedAgainAndNothingElseMoves() {
        Artifact first = gen(11, ArtifactForm.CHALICE, 2);
        Artifact again = ArtifactGenerator.generate(req(11, ArtifactForm.CHALICE, 2, LIFE), TABLE,
                Set.of(first.name()));
        assertNotEquals(first.name(), again.name());
        assertEquals(first.materials(), again.materials());
        assertEquals(first.stats(), again.stats());
        assertEquals(first.history(), again.history());
        assertEquals(first.art(), again.art());

        Set<String> ledger = new HashSet<>();
        for (long seed = 0; seed < 1000; seed++)
            assertTrue(ledger.add(ArtifactGenerator.generate(req(seed, null, 3, LIFE), TABLE, ledger).name()));
    }

    @Test
    void epithetFollowsTheMostTellingDeed() {
        Artifact a = gen(7, ArtifactForm.CROWN, 3);
        assertTrue(a.epithet().endsWith("Taken at Ashford"), a.epithet());
        Artifact plain = ArtifactGenerator.generate(req(7, ArtifactForm.RING, 3, List.of()), TABLE);
        assertTrue(plain.epithet().endsWith("Ring of House Vey"), plain.epithet());
        assertEquals(1, plain.history().size());
        assertTrue(plain.history().get(0).contains("212 years before the Wake"), plain.history().get(0));
    }

    @Test
    void artRecipeNamesPartsByFormAndMaterial() {
        Artifact a = gen(3, ArtifactForm.BLADE, 5);
        List<ArtRecipe.Layer> layers = a.art().layers();
        for (int i = 1; i < layers.size(); i++)
            assertTrue(layers.get(i - 1).slot().compareTo(layers.get(i).slot()) <= 0, "bottom layer first");
        String head = "blade/head/" + a.mainMaterial().id();
        assertTrue(layers.stream().anyMatch(l -> l.slot() == ArtSlot.HEAD && l.part().equals(head)));
        assertTrue(layers.stream().anyMatch(l -> l.part().equals("blade/wear/battered")), "war batters it");
        assertTrue(layers.stream().anyMatch(l -> l.part().startsWith("blade/engraving/battle_")));
    }

    @Test
    void aTableThatCannotFillAPartIsRefused() {
        List<ArtifactMaterial> noCloth = TABLE.stream().filter(m -> !m.fills(Part.CLOTH)).toList();
        assertThrows(IllegalArgumentException.class,
                () -> ArtifactGenerator.generate(req(1, ArtifactForm.BANNER, 3, LIFE), noCloth));
    }
}
