package com.cybersicilian.exile_wilderness.geo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Named landforms (#1038): every named microbiome kind gets a clean name in its region's voice, fixed by the seed. */
class SiteNameTest {
    /** The microbiomes gen_microbiomes.py records as sites (all but the deadfalls). */
    static final List<String> KINDS = List.of("cinder_cone", "crater_lake", "kettle_pond", "dry_basin", "warm_spring",
            "spring_head", "sinkhole", "tor", "erratic", "salt_lick", "fumarole_field", "travertine_terraces",
            "basalt_causeway", "flowstone", "tar_pit");

    private final Geography g = GeoFixtures.geography(GeoFixtures.riverland());

    @Test
    void everyKindIsNamedCleanlyInEveryVoice() {
        Region home = g.regionAt(300, 300);
        for (Voice v : g.voices().all()) {
            if (!v.words().containsKey("stem")) {
                continue;
            }
            Region r = new Region(home.key(), home.kind(), v.id(), home.stem(), home.name(), home.x(), home.z(), null);
            for (String kind : KINDS) {
                for (int i = 0; i < 40; i++) {
                    String name = g.siteName(kind, i * 37, i * 53, r);
                    assertNotNull(name, kind + " in " + v.id());
                    assertFalse(name.isBlank());
                    assertFalse(name.contains("%s"), name);
                    assertTrue(Character.isUpperCase(name.charAt(0)) || name.startsWith("the "), name);
                    assertFalse(name.matches("(?i).*([a-z])\\1\\1.*"), name);
                }
            }
        }
    }

    @Test
    void aSiteKeepsItsNameAndSitesDiffer() {
        Region r = g.regionAt(300, 300);
        assertEquals(g.siteName("tor", 104, 72, r), g.siteName("tor", 104, 72, r));
        assertEquals(g.siteName("tor", 104, 72, r), g.siteName("tor", 100, 76, r), "the chunk, not the block, names it");
        Set<String> names = new HashSet<>();
        boolean regionStem = false;
        for (int i = 0; i < 60; i++) {
            String n = g.siteName("tor", i * 160, 40, r);
            names.add(n);
            regionStem |= n.contains(r.stem());
        }
        assertTrue(names.size() > 20, "tors should not share a handful of names: " + names);
        assertTrue(regionStem, "some take their region's stem, so the land reads as one place");
    }

    @Test
    void aKindWithoutFormsIsUnnamed() {
        assertNull(g.siteName("deadfall", 0, 0, g.regionAt(300, 300)));
    }
}
