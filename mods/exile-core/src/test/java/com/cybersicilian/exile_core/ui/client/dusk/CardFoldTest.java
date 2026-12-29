package com.cybersicilian.exile_core.ui.client.dusk;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_core.ui.client.IconLine;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.junit.jupiter.api.Test;

class CardFoldTest {
    private static final String PROSE = "This tool cuts through the hardest stone.";

    private static List<Either<FormattedText, TooltipComponent>> lines(String... text) {
        List<Either<FormattedText, TooltipComponent>> rows = new ArrayList<>();
        for (String s : text) rows.add(Either.left(FormattedText.of(s)));
        return rows;
    }

    @Test
    void onePromptCoversHiddenProseAndMultipleIconRows() {
        var rows = lines("Hammer", "", PROSE, "and continues here", "Damage 7");
        var icon = IconLine.Piece.meter(3, 5, -1);
        var original = new IconLine(List.of(icon, IconLine.Piece.hint()));
        rows.add(Either.right(original));
        rows.add(Either.right(original));
        var title = rows.getFirst();
        CardFold.arrange(rows, 3, true);
        assertEquals(5, rows.size());
        assertSame(title, rows.getFirst());
        var rule = assertInstanceOf(CardRule.class, rows.get(1).right().orElseThrow());
        assertTrue(rule.hint);
        assertEquals(3, rule.rank);
        assertEquals("Damage 7", rows.get(2).left().orElseThrow().getString());
        for (var row : rows.subList(3, 5))
            assertEquals(List.of(icon), assertInstanceOf(IconLine.class, row.right().orElseThrow()).pieces());
        assertEquals(2, original.pieces().size());
    }

    @Test
    void expandedCardKeepsWordsHoverTargetsAndForeignComponents() {
        var rows = lines("Hammer", "", PROSE, "", "", "Damage 7", "");
        var image = new TooltipComponent() {};
        rows.add(5, Either.right(image));
        CardFold.arrange(rows, 0, false);
        assertEquals(6, rows.size());
        assertFalse(assertInstanceOf(CardRule.class, rows.get(1).right().orElseThrow()).hint);
        assertEquals(PROSE, rows.get(2).left().orElseThrow().getString());
        assertSame(CardRule.Gap.INSTANCE, rows.get(3).right().orElseThrow());
        assertSame(image, rows.get(4).right().orElseThrow());
        assertEquals("Damage 7", rows.getLast().left().orElseThrow().getString());
    }

    @Test
    void onlyRankedNamesNeedSpaceForGems() {
        for (int rank = 0; rank <= 4; rank++) {
            var rows = lines("A");
            CardFold.arrange(rows, rank, true);
            if (rank == 0) assertEquals(1, rows.size());
            else {
                var rule = assertInstanceOf(CardRule.class, rows.getLast().right().orElseThrow());
                assertTrue(rule.getWidth(null) >= 7 * rank);
                assertTrue(rule.getHeight() >= 5);
            }
        }
    }

    @Test
    void foldedDescriptionAloneStillAdvertisesAlt() {
        var rows = lines("Hammer", PROSE);
        CardFold.arrange(rows, 0, true);
        assertEquals(2, rows.size());
        assertTrue(assertInstanceOf(CardRule.class, rows.getLast().right().orElseThrow()).hint);
    }

    @Test
    void customFirstComponentDoesNotBecomeAnItemHeading() {
        var rows = lines(PROSE);
        rows.addFirst(Either.right(new TooltipComponent() {}));
        var original = List.copyOf(rows);
        CardFold.arrange(rows, 4, true);
        assertEquals(original, rows);
    }

    @Test
    void aReusedElementListDoesNotGrowAnotherDivider() {
        var rows = lines("Hammer", "Damage 7");
        CardFold.arrange(rows, 1, true);
        var once = List.copyOf(rows);
        CardFold.arrange(rows, 1, true);
        assertEquals(once, rows);
    }

    @Test
    void inkPreservesStyleMetadataAndCustomDyes() {
        Style link = Style.EMPTY.withUnderlined(true).withInsertion("term");
        assertEquals(link.withColor(Dusk.HEADING), ink(link, Dusk.HEADING));
        assertEquals(link.withColor(Dusk.RARE), ink(link.withColor(0xFFFFFF), Dusk.RARE));
        assertEquals(link.withColor(Dusk.TEXT), ink(link, -1));
        assertEquals(link.withColor(0x123ABC), ink(link.withColor(0x123ABC), Dusk.RARE));
    }

    private static Style ink(Style style, int name) {
        var text = CardInk.inked(FormattedText.of("Term", style), name, true);
        return text.visit((run, words) -> Optional.of(run), Style.EMPTY).orElseThrow();
    }
}
