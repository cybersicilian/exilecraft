package com.cybersicilian.exile_core.character.client;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile.rules.look.LookKit.Worn;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class OutfitFitTest {
    private static Worn part(String slot, int firm) {
        return new Worn(slot, slot, new Layers("", List.of()), firm);
    }

    @Test void reuseAndInvalidate() {
        var fit = new OutfitFit();
        var look = List.of(part("hair", 1), part("back", 5));
        var clothes = new ArrayList<>(List.of("hat"));
        var before = fit.parts(look, false, clothes);
        assertEquals(List.of("back", "hat"), before.getFirst().around());
        assertSame(before, fit.parts(look, false, List.of("hat")));
        assertEquals(List.of("back"), fit.garmentCuts(look));
        clothes.set(0, "hood");
        assertEquals(List.of("back", "hood"), fit.parts(look, false, clothes).getFirst().around());
        var hidden = fit.parts(look, true, clothes);
        assertEquals(1, hidden.size());
        assertEquals(List.of("hood"), hidden.getFirst().around());
        assertNotSame(hidden, fit.parts(new ArrayList<>(look), true, clothes));
        assertTrue(fit.garmentCuts(List.of(part("hair", 1))).isEmpty());
    }

    @Test void matchesDirectFittingAcrossOutfits() {
        var fit = new OutfitFit();
        Random random = new Random(3798);
        for (int trial = 0; trial < 500; trial++) {
            var look = List.of(part("hair", random.nextInt(6)), part("horns", random.nextInt(6)),
                    part("back", random.nextInt(6)), part("face", random.nextInt(6)));
            boolean hide = random.nextBoolean();
            List<String> clothes = random.nextBoolean() ? List.of("hood", "coat") : List.of();
            List<Worn> drawn = look.stream().filter(w -> !hide || !w.slot().equals("back")).toList();
            List<Worn> all = new ArrayList<>(drawn);
            for (String shape : clothes) {
                all.add(LookKit.garment(shape));
                assertEquals(LookKit.around(LookKit.garment(shape), look), fit.garmentCuts(look));
            }
            var parts = fit.parts(look, hide, clothes);
            assertEquals(drawn, parts.stream().map(OutfitFit.Part::worn).toList());
            for (var part : parts) assertEquals(LookKit.around(part.worn(), all), part.around());
        }
    }
}
