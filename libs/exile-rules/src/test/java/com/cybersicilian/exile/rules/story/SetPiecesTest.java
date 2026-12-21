package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Layouts;
import com.cybersicilian.exile.rules.story.delve.SetPiece;
import com.cybersicilian.exile.rules.story.delve.SetPieces;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for DCSS-inspired delve set pieces (#3241): parsing, vary rules, orientation, matching, determinism. */
class SetPiecesTest {

    private static final String SAMPLE_PIECE = """
            name: test_pillared_hall
            fit: room
            weight: 12
            once: true
            rotate: true
            mirror: true
            shells: keep, crypt
            roles: story, burial
            acts: 1-6
            decays: worn, old
            vary: w = x 3, c 1
            vary: nsub 2 r = . x
            vary: shuffle = a b
            MAP
            w.r.w
            .p.p.
            a.r.b
            .p.p.
            w.r.w
            ---
            w...w
            .p.p.
            .....
            .p.p.
            w...w
            ENDMAP
            """;

    @Test
    void parsesHeadersMultiLayerAndVariants() {
        SetPiece p = SetPiece.parse("fallback", SAMPLE_PIECE);
        assertEquals("test_pillared_hall", p.name());
        assertEquals(SetPiece.Fit.ROOM, p.fit());
        assertEquals(12, p.weight());
        assertTrue(p.once());
        assertEquals(5, p.width());
        assertEquals(5, p.length());
        assertEquals(2, p.height());
        assertTrue(p.tags().shells().contains(Delve.Shell.CRYPT));
        assertTrue(p.tags().roles().contains(Delve.Room.Kind.BURIAL));
        assertEquals(3, p.variants().size());
        // The n-of rule's right side is glyphs, not weighted options: "nsub 2 r = . x" turns two r to floor, the rest to x.
        SetPiece.Variant nsub = p.variants().get(1);
        assertEquals(SetPiece.Variant.Kind.NSUBST, nsub.kind());
        assertEquals('r', nsub.glyph());
        assertEquals(2, nsub.count());
        assertEquals(List.of(new SetPiece.Option('.', 1), new SetPiece.Option('x', 1)), nsub.options());
        assertEquals(List.of(new SetPiece.Option('x', 3), new SetPiece.Option('c', 1)), p.variants().get(0).options());
    }

    @Test
    void transformsRotateMirrorAndApplyVaryDeterministically() {
        SetPiece p = SetPiece.parse("sample", SAMPLE_PIECE);
        List<List<String>> a = SetPieces.transform(p, 90, true, 4242L);
        List<List<String>> b = SetPieces.transform(p, 90, true, 4242L);
        assertEquals(a, b, "transform is deterministic");

        // All 'w' must be replaced by 'x' or 'c'; nsub 2 r = . x leaves exactly two '.' from 'r' and one 'x'
        int wCount = 0;
        for (List<String> layer : a) {
            for (String row : layer) {
                for (int i = 0; i < row.length(); i++) {
                    if (row.charAt(i) == 'w') wCount++;
                    assertNotEquals('r', row.charAt(i), "nsub replaces all 'r' with '.' or 'x'");
                }
            }
        }
        assertEquals(0, wCount, "subst replaces every 'w'");
    }

    @Test
    void matchesDeterministicallyWithinBoxAndHonorsOnceAndOmens() {
        SetPiece normal = SetPiece.parse("normal", """
                name: crypt_alcoves
                fit: room
                weight: 10
                once: true
                shells: crypt
                roles: burial
                MAP
                .p.
                .g.
                .p.
                ENDMAP
                """);
        SetPiece flooded = SetPiece.parse("flooded", """
                name: flooded_basins
                fit: room
                weight: 100
                shells: crypt
                roles: burial
                omens: flood
                MAP
                www
                w.w
                www
                ENDMAP
                """);

        Delve delve = new Delve(
                new Ref.SiteRef(new Ids.SiteId(42)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 40, new ActBand(2, 4),
                List.of(
                        new Delve.Room(0, Delve.Room.Kind.THRESHOLD, 0, Delve.Room.Size.MEDIUM, List.of()),
                        new Delve.Room(1, Delve.Room.Kind.BURIAL, 1, Delve.Room.Size.MEDIUM, List.of()),
                        new Delve.Room(2, Delve.Room.Kind.BURIAL, 2, Delve.Room.Size.MEDIUM, List.of())),
                List.of(new Delve.Passage(0, 1), new Delve.Passage(1, 2)));

        DelveLayout dry1 = Layouts.lay(delve, 999L, List.of(normal, flooded), 1, Set.of());
        DelveLayout dry2 = Layouts.lay(delve, 999L, List.of(normal, flooded), 1, Set.of());
        assertEquals(dry1.pieces(), dry2.pieces(), "deterministic per (world, site, depth)");
        assertEquals(1, dry1.pieces().size(), "once=true piece placed at most once; flood piece excluded when dry");
        assertEquals("crypt_alcoves", dry1.pieces().get(0).pieceName());

        // Placement fits strictly inside its room box
        SetPiece.Placement pl = dry1.pieces().get(0);
        DelveLayout.Box box = dry1.box(pl.room()).orElseThrow();
        assertTrue(pl.x0() >= box.min().x() && pl.x0() + pl.width() - 1 <= box.max().x());
        assertTrue(pl.y0() >= box.min().y() && pl.y0() + pl.height() - 1 <= box.max().y());
        assertTrue(pl.z0() >= box.min().z() && pl.z0() + pl.length() - 1 <= box.max().z());

        // With flood omen active, flooded piece matches both burial rooms (once=false)
        DelveLayout wet = Layouts.lay(delve, 999L, List.of(normal, flooded), 2, Set.of("exile_legends:flood"));
        assertFalse(wet.pieces().isEmpty());
        assertTrue(wet.pieces().stream().anyMatch(x -> x.pieceName().equals("flooded_basins")));
    }
    @Test
    void roleGlyphsRelocateOnlyExistingMatchingContents() {
        Delve.Room room = new Delve.Room(0, Delve.Room.Kind.STORY, 0, Delve.Room.Size.MEDIUM,
                List.of(new Delve.Content.Telling(List.of(7L))));
        Delve delve = new Delve(new Ref.SiteRef(new Ids.SiteId(42)), Site.Kind.TOMB, Delve.Shell.CRYPT,
                new Ids.CultureId("hollowed"), Delve.Decay.OLD, 40, new ActBand(2, 4), List.of(room), List.of());
        DelveLayout base = Layouts.lay(delve, 999L);
        DelveLayout.Box box = base.rooms().get(0);
        int x = box.min().x(), z = box.min().z(), y = box.min().y();
        DelveLayout.Cell target = new DelveLayout.Cell(x, y, z);
        // Keep the fixture independent of where the entrance and original telling happen to land.
        while (target.equals(base.entrance()) || target.equals(base.things().get(0).at())) {
            target = new DelveLayout.Cell(++x, y, z);
        }
        SetPiece.Placement piece = new SetPiece.Placement("roles", 0, x, y, z, 0, false,
                List.of(List.of("tg")));
        List<DelveLayout.Thing> anchored = SetPieces.anchorContents(delve, base, List.of(piece));
        assertEquals(1, anchored.size(), "a grave glyph cannot invent a grave");
        assertEquals(target, anchored.get(0).at());
        assertEquals(base.things().get(0).index(), anchored.get(0).index());
    }

}
