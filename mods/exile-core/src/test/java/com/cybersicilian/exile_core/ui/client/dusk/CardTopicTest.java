package com.cybersicilian.exile_core.ui.client.dusk;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.sense.Figures;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import java.util.EnumSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CardTopicTest {
    @Test void oneDistinctSymbolAndNamePerTopic() {
        var icons = EnumSet.of(CardGlyph.DETAILS, CardGlyph.STALL, CardGlyph.BARS, CardGlyph.LOAF, CardGlyph.FLASK);
        for (var topic : CardTopic.values()) {
            assertTrue(icons.add(topic.icon));
            assertFalse(topic.label.isBlank());
        }
        assertEquals(EnumSet.allOf(CardGlyph.class), icons);
    }

    @Test void everyTabRemainsReachableAtNarrowWidths() {
        int count = CardGlyph.values().length;
        for (int width = 70; width <= 320; width++) for (int active = 0; active < count; active++) {
            var icons = TabWindow.fit(count, active, width, i -> 19);
            assertEquals(Math.min(count, width / 19) * 19, icons.width());
            var words = TabWindow.fit(count, active, width, i -> 30 + i * 2);
            for (var slice : new TabWindow[]{icons, words}) {
                assertTrue(slice.first() >= 0 && slice.first() <= active);
                assertTrue(slice.end() > active && slice.end() <= count);
                assertTrue(slice.width() <= width);
            }
        }
    }

    @Test void onlyLiveItemHandInsCount() {
        var person = new UUID(0, 1);
        var job = new Ask(Ask.Kind.DELIVERY, "job", person, person, "grain", 8, 3, 10);
        assertEquals("×5 · Mill · due today · Ready", ItemTopics.request(job, 10, "Mill", true));
        assertTrue(ItemTopics.request(job, 11, "", true).isEmpty());
        assertTrue(ItemTopics.request(job.withDone(8), 9, "", true).isEmpty());
        var hunt = new Ask(Ask.Kind.HUNT, "hunt", person, person, "rat", 2, 0, 10);
        assertTrue(ItemTopics.request(hunt, 10, "", false).isEmpty());
        var errand = new Ask(Ask.Kind.ERRAND, "job", person, person, "wood", 3, 0, Long.MAX_VALUE);
        assertEquals("×3", ItemTopics.request(errand, 0, "", false));
    }

    @Test void sniffAndFinePrintGateExactFigures() {
        var shelf = Spoilage.Shelf.ofRotDays(5);
        assertTrue(ItemTopics.remaining(shelf, 4, false).isEmpty());
        assertTrue(ItemTopics.remaining(Spoilage.Shelf.NEVER, 3, true).isEmpty());
        assertEquals("1 day at normal speed", ItemTopics.remaining(shelf, 4, true));
        assertEquals("0 days at normal speed", ItemTopics.remaining(shelf, 6, true));
        assertEquals("Worn", GearTopics.wear(44, 60, Figures.FINE_PRINT - 1));
        assertEquals("Nearly broken", GearTopics.wear(2, 60, 0));
        assertEquals("44 / 60", GearTopics.wear(44, 60, Figures.FINE_PRINT));
    }

    @Test void emptyHoldsRespectBothWeightAndSlots() {
        var barrow = VehicleKind.WHEELBARROW;
        assertEquals(24, barrow.fits(2, 64));
        assertEquals(480, barrow.fits(0.1F, 64));
        assertEquals(9, barrow.fits(0.1F, 1));
        assertEquals(0, barrow.fits(49, 64));
        assertEquals(25, barrow.haulCost(0.5F, 100));
        assertEquals(50, VehicleKind.SUPPLY_CART.haulCost(0.5F, 100));
    }
}
