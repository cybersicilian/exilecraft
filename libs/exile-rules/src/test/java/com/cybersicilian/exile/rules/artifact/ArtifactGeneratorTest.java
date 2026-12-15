package com.cybersicilian.exile.rules.artifact;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.LifeEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** The artifact generator (#1425, docs/realms.md R9). */
class ArtifactGeneratorTest {
    private static final List<ArtifactMaterial> TABLE = ArtifactMaterials.all();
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
            for (long seed = 0; seed < 60; seed++) {
                Artifact a = gen(seed, null, act);
                assertTrue(a.level() >= band[0] && a.level() <= band[1], "level in band");
                assertTrue(a.rarity().ordinal() <= Scaling.maxRarity(band[1]).ordinal(), "rarity in band");
                for (Artifact.PartMaterial pm : a.materials())
                    assertTrue(pm.material().act() <= act, pm.material().id() + " opens after act " + act);
                switch (a.stats()) {
                    case Artifact.Legendary l -> assertTrue(
                            l.modifierSlots() < ArtifactGenerator.CRAFTED_MODIFIER_SLOTS, "fewer slots");
                    case Artifact.Accessory acc -> {
                        assertEquals(2, acc.affixes().stream().map(Artifact.Affix::affix).distinct().count());
                        for (Artifact.Affix f : acc.affixes()) {
                            assertTrue(a.form().affixes.contains(f.affix()), "from the form's pool");
                            assertEquals(AccessoryAffix.tier(a.rarity()), f.tier());
                            assertTrue(f.tier().ordinal() <= AccessoryAffix.TOP_TIER.ordinal(), "a defined tier");
                        }
                    }
                    case Artifact.Regalia r -> assertEquals(ArtifactGenerator.PASSIVE_TIER, r.passive().tier());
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
    void mainMaterialRoleIsTheTraitWordedForTheForm() {
        for (long seed = 0; seed < 200; seed++) {
            Artifact a = gen(seed, null, (int) (seed % 11));
            ArtifactMaterial main = a.mainMaterial();
            assertEquals(ArtifactGenerator.trait(a.form(), main), a.trait());
            main.use(a.form().family).ifPresent(use -> {
                assertTrue(a.trait().text().contains(use), a.trait().text());
                assertEquals("artifact_" + main.trait(), a.trait().id());
                if (a.stats() instanceof Artifact.Regalia r) assertTrue(r.text().contains(use), r.text());
            });
        }
    }

    /** Every form x material pair: the trait is its family's wording of the role, or the form's verb, nothing else. */
    @Test
    void traitTextIsFromTheFormsFamilyOnly() {
        for (ArtifactForm form : ArtifactForm.values()) {
            for (ArtifactMaterial m : TABLE) {
                Artifact.Trait t = ArtifactGenerator.trait(form, m);
                assertEquals(m.id(), t.material());
                Optional<String> use = m.use(form.family);
                if (use.isPresent()) {
                    assertEquals("artifact_" + m.trait(), t.id());
                    assertEquals(m.word() + ": " + use.get(), t.text());
                } else {
                    assertEquals("artifact_" + form.verb.id(), t.id());
                    assertTrue(t.text().endsWith(form.verb.text()), t.text());
                }
                for (ArtifactForm.Family other : ArtifactForm.Family.values()) {
                    Optional<String> theirs = m.use(other);
                    if (other == form.family || theirs.isEmpty() || use.map(u -> u.contains(theirs.get())).orElse(false))
                        continue;
                    assertFalse(t.text().contains(theirs.get()),
                            form + " of " + m.id() + " borrows the " + other + " wording: " + t.text());
                }
                if (form.family != ArtifactForm.Family.ARMOUR)
                    assertFalse(t.text().contains("light armour"), t.text());
            }
        }
    }

    @Test
    void aLeatherBookRecallsRatherThanArmours() {
        ArtifactMaterial leather = TABLE.stream().filter(m -> m.id().equals("leather")).findFirst().orElseThrow();
        Artifact.Trait t = ArtifactGenerator.trait(ArtifactForm.BOOK, leather);
        assertEquals("artifact_recall", t.id());
        assertEquals("Leather Book: read aloud in a ruin, it names what the ruin was", t.text());
        for (long seed = 0; seed < 20; seed++) {
            Artifact a = gen(seed, ArtifactForm.BOOK, 0);
            assertEquals("leather", a.mainMaterial().id());
            assertEquals(t, a.trait());
            Artifact.Regalia r = assertInstanceOf(Artifact.Regalia.class, a.stats());
            assertFalse(r.text().contains("armour"), r.text());
        }
    }

    @Test
    void fallbackTraitsNeverCollideWithMaterialTraits() {
        Set<String> verbs = Arrays.stream(ArtifactForm.values()).map(f -> f.verb.id()).collect(Collectors.toSet());
        assertEquals(ArtifactForm.values().length, verbs.size(), "one verb per form");
        for (String v : verbs) assertFalse(ArtifactMaterials.TRAITS.contains(v), v);
    }

    /** Unasked, forms come by weight: every form turns up, and no relic (books least of all) crowds the rest. */
    @Test
    void formMixOverTwoThousandSeeds() {
        int n = 2000;
        Map<ArtifactForm, Integer> count = new EnumMap<>(ArtifactForm.class);
        for (long seed = 0; seed < n; seed++) count.merge(gen(seed, null, 4).form(), 1, Integer::sum);
        for (ArtifactForm f : ArtifactForm.values()) {
            double want = (double) f.weight / ArtifactForm.TOTAL_WEIGHT;
            double got = count.getOrDefault(f, 0) / (double) n;
            assertTrue(got > want * 0.6 && got < want * 1.4, f + " at " + got + ", want about " + want);
        }
        assertTrue(count.get(ArtifactForm.BOOK) < n * 0.08, "books at " + count.get(ArtifactForm.BOOK));
        int relics = Arrays.stream(ArtifactForm.values()).filter(f -> f.family == ArtifactForm.Family.REGALIA)
                .mapToInt(f -> count.getOrDefault(f, 0)).sum();
        assertTrue(relics < n / 2, "relics at " + relics);
        assertEquals(ArtifactForm.BLADE, ArtifactForm.byWeight(0));
        assertEquals(ArtifactForm.INSTRUMENT, ArtifactForm.byWeight(ArtifactForm.TOTAL_WEIGHT - 1));
        assertThrows(IllegalArgumentException.class, () -> ArtifactForm.byWeight(ArtifactForm.TOTAL_WEIGHT));
    }

    @Test
    void historyFollowsTheLifeGiven() {
        List<LifeEvent> wed = List.of(new LifeEvent(Deed.WED, 100, "House Orrin", "Veyhall"),
                new LifeEvent(Deed.LOST, 60, "House Orrin", "the Sunken Stair"));
        Artifact a = ArtifactGenerator.generate(req(5, ArtifactForm.RING, 2, wed), TABLE);
        assertEquals(3, a.history().size());
        assertTrue(a.history().get(1).contains("House Orrin") && a.history().get(1).contains("100 years"),
                a.history().get(1));
        assertTrue(a.history().get(2).contains("the Sunken Stair"), a.history().get(2));
        assertNotEquals(gen(5, ArtifactForm.RING, 2).history(), a.history());
    }

    @Test
    void everyStarterMaterialCarriesAKnownVerbOfItsOwn() {
        Set<String> seen = new HashSet<>();
        for (ArtifactMaterial m : TABLE) {
            assertTrue(ArtifactMaterials.TRAITS.contains(m.trait()), m.id() + " carries an unknown trait " + m.trait());
            assertTrue(seen.add(m.trait()), "two materials share " + m.trait());
        }
        assertEquals(ArtifactMaterials.TRAITS, seen, "every known trait is some material's");
        for (String notAVerb : List.of("cupel", "carries_power", "noble", "ultramarine", "oscillator", "focus_shard"))
            assertFalse(seen.contains(notAVerb), notAVerb + " is a non-gear signature, not an item's verb");
    }

    @Test
    void accessoryAffixesAreThePacksOwn() throws IOException {
        Path dir = Path.of("../../mods/exile-tinkers/src/main/resources/data/exile_tinkers/affixes/accessory",
                "attribute");
        Assumptions.assumeTrue(Files.isDirectory(dir), "the exile-tinkers sources are beside this library");
        Set<String> files;
        try (Stream<Path> s = Files.list(dir)) {
            files = s.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).collect(Collectors.toSet());
        }
        Set<String> ours = Arrays.stream(AccessoryAffix.values()).map(AccessoryAffix::id).collect(Collectors.toSet());
        assertEquals(files, ours);
        assertEquals(Scaling.Rarity.MYTHIC, AccessoryAffix.tier(Scaling.Rarity.ANCIENT));
        assertEquals(Scaling.Rarity.RARE, AccessoryAffix.tier(Scaling.Rarity.RARE));
    }

    @Test
    void stolenEpithetAndHistoryNameTheSameThief() {
        List<LifeEvent> life = List.of(new LifeEvent(Deed.STOLEN, 40, "House Corrin", "Veyhall"));
        for (long seed = 0; seed < 20; seed++) {
            Artifact a = ArtifactGenerator.generate(req(seed, ArtifactForm.CROWN, 3, life), TABLE);
            assertTrue(a.epithet().endsWith("Stolen by House Corrin"), a.epithet());
            String told = a.history().get(1);
            assertTrue(told.startsWith("House Corrin stole it")
                    || told.endsWith("still names House Corrin for it."), told);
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

    /** A coined name stays short enough to say (#1562): never Halesricithast. */
    @Test
    void coinedNamesStayShort() {
        java.util.SplittableRandom rng = new java.util.SplittableRandom(1562);
        for (int i = 0; i < 5000; i++) {
            String name = ArtifactNames.coin(rng, Set.of());
            assertTrue(name.length() <= 11, name);   // the longest head, middle and tail: Thalithmere
        }
    }
}
