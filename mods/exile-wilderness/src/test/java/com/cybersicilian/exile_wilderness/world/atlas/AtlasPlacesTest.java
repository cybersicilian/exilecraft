package com.cybersicilian.exile_wilderness.world.atlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces.Mark;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces.Place;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPlaces.Seen;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import java.util.List;
import org.junit.jupiter.api.Test;

class AtlasPlacesTest {
    private static final int[] PLATE = {0, 0, 200, 100};

    @Test
    void aPlaceOnTwoSheetsIsListedOnceWhereTheFinestPutsIt() {
        assertEquals(List.of(new Place(Label.LANDMARK, "Old Watch", 101, 200)), AtlasPlaces.merge(List.of(
                new Seen(Label.LANDMARK, "Old Watch", 104, 196, 3), new Seen(Label.LANDMARK, "Old Watch", 101, 200, 1))));
    }

    @Test
    void namesakesFarApartOrOfAnotherKindAreBothListed() {
        assertEquals(3, AtlasPlaces.merge(List.of(new Seen(Label.PEAK, "Crow", 0, 0, 1),
                new Seen(Label.PEAK, "Crow", 900, 0, 1), new Seen(Label.SITE, "Crow", 0, 0, 1))).size());
    }

    @Test
    void listedByName() {
        assertEquals(List.of("ash", "Birch"), AtlasPlaces.merge(List.of(new Seen(Label.PEAK, "Birch", 0, 0, 1),
                new Seen(Label.PEAK, "ash", 50, 0, 1))).stream().map(Place::name).toList());
    }

    @Test
    void onlyPlacesWithOneSpotAreListed() {
        assertTrue(AtlasPlaces.listed(Label.VILLAGE));
        assertFalse(AtlasPlaces.listed(Label.REGION));
        assertFalse(AtlasPlaces.listed(Label.WATER));
    }

    @Test
    void aPlaceOffThePlateIsPointedToFromItsEdge() {
        assertEquals(new Mark(150, 60, true), AtlasPlaces.onPlate(PLATE, 150, 60, 10));
        assertEquals(new Mark(190, 50, false), AtlasPlaces.onPlate(PLATE, 1000, 50, 10));
        Mark corner = AtlasPlaces.onPlate(PLATE, 100, -500, 10);
        assertEquals(new Mark(100, 10, false), corner);
    }
}
