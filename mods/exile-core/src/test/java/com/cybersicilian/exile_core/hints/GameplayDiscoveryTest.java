package com.cybersicilian.exile_core.hints;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.hints.DiscoveryDeck;
import com.cybersicilian.exile_core.skills.ProgressNbt;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GameplayDiscoveryTest {
    @Test void everyTopicHasEvidenceAndEachActionChangesOnlyItsOwnClue() throws IOException {
        try (var in = getClass().getResourceAsStream("/assets/exile_core/lore/loading_discoveries.txt")) {
            assertNotNull(in);
            var leads = DiscoveryDeck.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
            assertEquals(36, leads.size());
            for (var lead : leads) assertFalse(lead.evidence().isEmpty(), lead.key());
            for (var action : GameplayDiscovery.values()) {
                var progress = new Progress();
                var matches = leads.stream().filter(l -> l.evidence().contains(action.key)).toList();
                assertEquals(1, matches.size(), action.name());
                var lead = matches.getFirst();
                assertEquals("discovery:" + lead.key(), action.key);
                assertEquals(4, lead.weight(h -> false, progress::seen));
                assertEquals(2, lead.weight(h -> true, progress::seen));
                action.record(progress);
                action.record(progress);
                assertEquals(Set.of(action.key), progress.firsts());
                assertEquals(1, lead.weight(h -> false, progress::seen));
                assertEquals(1, lead.weight(h -> true, progress::seen));
                assertEquals(4, lead.weight(h -> false, new Progress()::seen));
            }
        }
    }

    @Test void actionFirstsSurviveCharacterSaveWithoutChangingOtherProgress() {
        var progress = new Progress();
        progress.first("scan:minecraft:stone");
        var before = ProgressNbt.write(progress);
        for (var action : GameplayDiscovery.values()) action.record(progress);
        var restored = ProgressNbt.read(ProgressNbt.write(progress));
        assertEquals(10, restored.firsts().size());
        assertTrue(restored.seen("scan:minecraft:stone"));
        for (var action : GameplayDiscovery.values()) assertTrue(restored.seen(action.key));
        var after = ProgressNbt.write(restored);
        before.remove("firsts");
        after.remove("firsts");
        assertEquals(before, after);
    }
}
