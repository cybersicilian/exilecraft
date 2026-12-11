package com.cybersicilian.exile.rules.artifact;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.artifact.ArtRecipe.Layer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/** The parts library's ids and the sprite assembler (#1425, docs/realms.md R9). */
class ArtSpriteTest {
    private static final int N = ArtSprite.SIZE * ArtSprite.SIZE;
    private static final int RED = 0xFFFF0000, BLUE = 0xFF0000FF, MARK = 0xFFFFFFFF;
    /** The checked-in list the build-time tools draw and fit from (tools/artifacts/). */
    private static final Path MANIFEST = Path.of("../../tools/artifacts/library.txt");

    /** A square whose pixels in {@code [from, to)} are {@code argb}. */
    private static int[] fill(int from, int to, int argb) {
        int[] px = new int[N];
        for (int i = from; i < to; i++) px[i] = argb;
        return px;
    }

    @Test
    void layersStackBottomFirstAndOverlaysClipToTheInkBeneath() {
        Map<String, int[]> lib = Map.of(
                "blade/handle/oak", fill(0, 64, RED),
                "blade/head/silver", fill(32, 96, BLUE),
                "blade/engraving/battle_2", fill(0, N, MARK));
        ArtRecipe r = new ArtRecipe(List.of(new Layer(ArtSlot.ENGRAVING, "blade/engraving/battle_2"),
                new Layer(ArtSlot.HEAD, "blade/head/silver"), new Layer(ArtSlot.GRIP, "blade/handle/oak")));
        ArtSprite.Sprite s = ArtSprite.compose(r, id -> Optional.ofNullable(lib.get(id)));
        assertTrue(s.whole());
        int[] px = s.argb();
        assertEquals(MARK, px[0], "the engraving is cut into the grip");
        assertEquals(MARK, px[95], "and into the head");
        assertEquals(0, px[96], "but never past the object");
        r = new ArtRecipe(List.of(new Layer(ArtSlot.HEAD, "blade/head/silver"), new Layer(ArtSlot.GRIP, "blade/handle/oak")));
        px = ArtSprite.compose(r, id -> Optional.ofNullable(lib.get(id))).argb();
        assertEquals(RED, px[40], "the grip is drawn over the head");
        assertEquals(BLUE, px[70]);
    }

    @Test
    void aMissingEngravingTakesItsFirstDrawingAndAMissingMaterialIsReported() {
        Map<String, int[]> lib = Map.of("crown/setting/gold", fill(0, N, RED), "crown/engraving/star_0", fill(0, 1, MARK));
        ArtRecipe r = new ArtRecipe(List.of(new Layer(ArtSlot.BODY, "crown/setting/gold"),
                new Layer(ArtSlot.GEM, "crown/gem/amethyst"), new Layer(ArtSlot.ENGRAVING, "crown/engraving/star_3")));
        ArtSprite.Sprite s = ArtSprite.compose(r, id -> Optional.ofNullable(lib.get(id)));
        assertEquals(List.of("crown/gem/amethyst"), s.missing(), "no recolour stands in for a material");
        assertEquals(MARK, s.argb()[0]);
        assertEquals(RED, s.argb()[1]);
        assertEquals(Optional.empty(), ArtLibrary.fallback("crown/setting/gold"));
        assertEquals(Optional.empty(), ArtLibrary.fallback("crown/engraving/star_0"));
    }

    @Test
    void halfAlphaBlendsAndAWrongSizedPartIsRefused() {
        int half = ArtSprite.over(0x80FF0000, 0xFF000000);
        assertEquals(0xFF, half >>> 24, "over an opaque pixel it stays opaque");
        assertEquals(0x80, half >>> 16 & 0xFF, 1, "half its red");
        assertEquals(BLUE, ArtSprite.over(0, BLUE));
        ArtRecipe r = new ArtRecipe(List.of(new Layer(ArtSlot.BODY, "x")));
        assertThrows(IllegalArgumentException.class, () -> ArtSprite.compose(r, id -> Optional.of(new int[3])));
    }

    @Test
    void everyGeneratedRecipeNamesOnlyRequiredPartsAndFineHasNoWear() {
        Map<ArtifactForm, List<String>> need = ArtLibrary.required(ArtifactMaterials.STARTER);
        Set<String> all = new HashSet<>();
        need.values().forEach(all::addAll);
        assertEquals(all.size(), need.values().stream().mapToInt(List::size).sum(), "no id twice");
        boolean sawFine = false;
        for (long seed = 0; seed < 1500; seed++) {
            List<ArtifactRequest.LifeEvent> life = seed % 3 == 0 ? List.of()
                    : List.of(new ArtifactRequest.LifeEvent(ArtifactRequest.Deed.WAR, 10, "House Vey", "Ashford"));
            Artifact a = ArtifactGenerator.generate(new ArtifactRequest(seed, Optional.empty(), (int) (seed % 11),
                    "Orla", "House Vey", 40, life), ArtifactMaterials.STARTER);
            for (Layer l : a.art().layers()) assertTrue(need.get(a.form()).contains(l.part()), l.part());
            if (life.isEmpty()) {
                sawFine = true;
                assertTrue(a.art().layers().stream().noneMatch(l -> l.slot() == ArtSlot.WEAR));
            }
        }
        assertTrue(sawFine);
        assertTrue(need.get(ArtifactForm.BLADE).contains("blade/gem/starglass"));
        assertFalse(need.get(ArtifactForm.AXE).stream().anyMatch(id -> id.contains("/gem/")), "an axe takes no gem");
    }

    @Test
    void aCardKeepsTheRecipeAndTakesTheToldTitle() {
        Artifact a = ArtifactGenerator.generate(new ArtifactRequest(11, Optional.of(ArtifactForm.BLADE), 4, "Orla",
                "House Vey", 40, List.of(new ArtifactRequest.LifeEvent(ArtifactRequest.Deed.WAR, 10, "Vey", "Ashford"))),
                ArtifactMaterials.STARTER);
        ArtifactCard card = ArtifactCard.of(a);
        assertEquals(a.art(), card.recipe(), "the slots come back from the ids");
        assertEquals(a.history(), card.history());
        assertEquals("Belarth", card.titled("Belarth").title());
        assertSame(card, card.titled(" "));
        assertEquals(ArtSlot.GRIP, ArtLibrary.slot("blade/binding/leather"));
        assertThrows(IllegalArgumentException.class, () -> ArtLibrary.slot("blade/head"));
        assertEquals(List.of("Silver: bane of", "the undead", "unbreakably-long"),
                ArtifactCard.wrap("  Silver: bane of the undead unbreakably-long ", 15));
        assertEquals(List.of(), ArtifactCard.wrap(" ", 10));
    }

    /** The manifest the build-time tools work from is this library's list, so the two never drift. */
    @Test
    void theCheckedInManifestIsTheRequiredList() throws IOException {
        Assumptions.assumeTrue(Files.isRegularFile(MANIFEST), "the tools folder is beside this library");
        List<String> want = new ArrayList<>();
        ArtLibrary.required(ArtifactMaterials.STARTER).values().forEach(want::addAll);
        List<String> got = Files.readAllLines(MANIFEST).stream().map(String::strip)
                .filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
        assertEquals(want, got, "regenerate tools/artifacts/library.txt (tools/artifacts/README.md)");
    }

    /** Prints the manifest, for tools/artifacts/README.md's regeneration step. */
    public static void main(String[] args) {
        Map<ArtifactForm, List<String>> need = ArtLibrary.required(ArtifactMaterials.STARTER);
        System.out.println("# The artifact parts library (#1425): every part a recipe can name with the starter table.");
        System.out.println("# Generated from ArtLibrary.required; ArtSpriteTest checks it. One id per line, by form.");
        need.values().forEach(ids -> {
            System.out.println();
            ids.forEach(System.out::println);
        });
    }
}
