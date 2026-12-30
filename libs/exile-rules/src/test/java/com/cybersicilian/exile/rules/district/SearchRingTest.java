package com.cybersicilian.exile.rules.district;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchRingTest {
    @Test void eachColumnIsVisitedOnceBeforeRestarting() {
        for (int radius : new int[]{1, 2, 5, 12, 64, 80}) {
            var search = new SearchRing(radius);
            var all = new HashSet<SearchRing.Offset>();
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
                if (x * x + z * z <= radius * radius && (x != 0 || z != 0)) all.add(new SearchRing.Offset(x, z));
            var first = search.next();
            assertTrue(all.remove(first));
            while (!all.isEmpty()) assertTrue(all.remove(search.next()));
            assertEquals(first, search.next());
        }
        assertThrows(IllegalArgumentException.class, () -> new SearchRing(0));
    }
}
