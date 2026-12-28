package com.cybersicilian.exile.rules.artifact;

import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeirloomStyleTest {
    @Test void everyPowerVariesByIdentityAndSurvivesReload() {
        boolean[] mask = new boolean[256];
        Arrays.fill(mask, true);
        for (var power : HeirloomPower.values()) {
            var roll = new HeirloomPower.Roll(power, Optional.of(Deed.WED));
            var designs = new HashSet<Integer>();
            for (int id = 0; id < 64; id++) {
                var style = HeirloomStyle.roll(id, roll);
                var saved = HeirloomPower.decode(roll.encode()).orElseThrow();
                assertEquals(style, HeirloomStyle.roll(id, saved));
                designs.add(Arrays.hashCode(style.inlay(mask, 16)));
            }
            assertTrue(designs.size() >= 48, power.name());
        }
    }

    @Test void eachMemoryCutsADifferentJewel() {
        var cuts = new HashSet<Integer>();
        for (var deed : Deed.values()) {
            var roll = new HeirloomPower.Roll(HeirloomPower.THUNDER, Optional.of(deed));
            var style = HeirloomStyle.roll(17, roll);
            int silhouette = 0;
            for (int i = 0; i < 25; i++) {
                if (style.seal(i % 5, i / 5) != 0) silhouette |= 1 << i;
            }
            assertTrue((silhouette & (1 << 12)) != 0);
            assertTrue(cuts.add(silhouette));
        }
    }

    @Test void emptyAndThinSpritesNeverGrowNewPixels() {
        var power = new HeirloomPower.Roll(HeirloomPower.RIPOSTE, Optional.empty());
        for (int n : new int[]{16, 32}) {
            for (int id = 0; id < 64; id++) {
                var style = HeirloomStyle.roll(id, power);
                int[] pixels = new int[n * n];
                style.decorate(pixels, n);
                assertArrayEquals(new int[n * n], pixels);
                for (int i = 0; i < n; i++) pixels[i * (n + 1)] = 0x80123456;
                int[] before = pixels.clone();
                style.decorate(pixels, n);
                assertFalse(Arrays.equals(before, pixels));
                for (int i = 0; i < pixels.length; i++) assertEquals(before[i] >>> 24, pixels[i] >>> 24);
            }
        }
    }
}
