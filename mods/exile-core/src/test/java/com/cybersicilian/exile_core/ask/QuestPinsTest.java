package com.cybersicilian.exile_core.ask;

import com.cybersicilian.exile_core.ask.QuestPins.Page;
import com.cybersicilian.exile_core.ask.QuestPins.Rank;
import com.cybersicilian.exile_core.ask.QuestPins.Target;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuestPinsTest {
    private static final ResourceLocation HERE = ResourceLocation.parse("minecraft:overworld");
    private static final ResourceLocation AWAY = ResourceLocation.parse("minecraft:the_nether");

    private static Target target(int x, String name, Rank rank) {
        return new Target(HERE.toString(), x, -76, Component.literal(name), rank);
    }

    private static Page page(boolean perk, Target... targets) {
        return new Page(HERE, QuestPins.select(HERE.toString(), new ArrayList<>(List.of(targets))), perk);
    }

    @Test void letterAnswerAndResolution() {
        Target letter = target(55, "Court day", Rank.LETTER);
        var waiting = page(true, letter);
        assertTrue(waiting.pins().getFirst().letter());
        assertNull(QuestPins.bearing(waiting, HERE));
        Target road = target(72, "Bring the petition", Rank.CALL);
        assertNull(QuestPins.bearing(page(false, road), HERE));
        assertEquals(72, QuestPins.bearing(page(true, road), HERE).x());
        assertTrue(page(true).pins().isEmpty());
        assertNull(QuestPins.bearing(null, HERE));
    }

    @Test void privateToThisDimension() {
        Target here = target(55, "Court", Rank.CALL);
        Target away = new Target(AWAY.toString(), 7, 8, Component.literal("Quarry"), Rank.TRAVEL);
        var mixed = page(true, away, here);
        assertEquals(page(true, here), mixed);
        assertNull(QuestPins.bearing(mixed, AWAY));
        assertTrue(page(true, away).pins().isEmpty());
    }

    @Test void crowdedCourtKeepsNamesAndOnlyOneBearing() {
        Target letter = target(9, "Court day", Rank.LETTER);
        var result = page(true, target(6, "Hunt", Rank.TRAVEL), target(8, "Watch", Rank.STORY),
                target(7, "Letter home", Rank.RETURN), letter, target(10, "Audience", Rank.CALL),
                target(9, "Deliver", Rank.RETURN), letter);
        assertEquals(List.of(10, 9, 8), result.pins().stream().map(QuestPins.Pin::x).toList());
        assertEquals("Court day\nDeliver", result.pins().get(1).label().getString());
        assertFalse(result.pins().get(1).letter());
        assertEquals(10, QuestPins.bearing(result, HERE).x());
    }
}
