package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile_command.net.BuildNetwork;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorksBookTest {
    private final UUID town = UUID.randomUUID();
    private final TownBuilds.Town sites = new TownBuilds.Town();

    private TownBuilds.Work add(String id) {
        var w = new TownBuilds.Work(id, 2);
        sites.works.put(id, w);
        return w;
    }

    private BuildNetwork.Order order(TownBuilds.Work w, BuildQueue.Change action) {
        return new BuildNetwork.Order(town, w.site, w.stage, w.policy.revision(), action.ordinal(), 0);
    }

    @Test void queueIsStableAndFollowsTheEditedSiteAcrossPages() {
        var first = add("hall");
        for (int i = 0; i < 24; i++) add("house" + i);
        var last = add("forge");
        assertEquals(24, WorksBook.page(sites.queue(), Integer.MAX_VALUE, ""));
        assertEquals(0, WorksBook.page(sites.queue(), -13, ""));
        assertEquals(12, WorksBook.page(sites.queue(), 0, "house11"));
        assertTrue(WorksBook.change(town, sites, order(last, BuildQueue.Change.PRIORITY)));
        assertEquals(0, WorksBook.page(sites.queue(), 24, last.site));
        assertEquals(List.of(last, first), sites.queue().subList(0, 2));
        assertTrue(WorksBook.change(town, sites, order(first, BuildQueue.Change.TOGGLE)));
        assertEquals(24, WorksBook.page(sites.queue(), 0, first.site));
        assertEquals("house0", sites.queue().get(1).site);
        assertEquals(0, WorksBook.page(List.of(), 12, first.site));
    }

    @Test void orderRequiresTheSameTownSiteStageAndUnchangedInstructions() {
        var w = add("granary");
        var first = order(w, BuildQueue.Change.PRIORITY);
        assertFalse(WorksBook.change(UUID.randomUUID(), sites, first));
        assertFalse(WorksBook.change(town, sites, new BuildNetwork.Order(town, "mill", 2, 0, 0, 0)));
        assertFalse(WorksBook.change(town, sites, new BuildNetwork.Order(town, w.site, 1, 0, 0, 0)));
        assertFalse(WorksBook.change(town, sites, new BuildNetwork.Order(town, w.site, 2, 0, 99, 0)));
        assertTrue(WorksBook.change(town, sites, first));
        assertFalse(WorksBook.change(town, sites, first));
        assertEquals(BuildQueue.Mode.FIRST, w.policy.mode());
    }

    @Test void saveKeepsHeldPiecesAndRestoresPriorityAcrossReload() {
        var w = add("forge");
        w.cursor = 91;
        w.outstanding.add(-224L);
        w.issued.put(-224L, 310L);
        w.issued.put(121L, 220L);
        assertTrue(WorksBook.change(town, sites, order(w, BuildQueue.Change.PRIORITY)));
        var pause = order(w, BuildQueue.Change.TOGGLE);
        assertTrue(WorksBook.change(town, sites, pause));
        var saved = TownBuilds.loadWork(TownBuilds.saveWork(w));
        sites.works.put(w.site, saved);
        assertEquals(w.policy, saved.policy);
        assertTrue(saved.policy.paused());
        assertEquals(w.cursor, saved.cursor);
        assertEquals(Map.of(-224L, 310L), saved.issued);
        assertFalse(WorksBook.change(town, sites, pause));
        assertTrue(WorksBook.change(town, sites, order(saved, BuildQueue.Change.TOGGLE)));
        assertEquals(BuildQueue.Mode.FIRST, saved.policy.mode());
        assertEquals(3, saved.policy.revision());
    }

    @Test void aLegacyWorkKeepsItsPositionWithoutClaimingAForeignPlan() {
        var nbt = new CompoundTag();
        nbt.putString("site", "hall");
        nbt.putInt("cursor", 5);
        nbt.putLongArray("outstanding", new long[]{44});
        var w = TownBuilds.loadWork(nbt);
        assertEquals(BuildQueue.Policy.DEFAULT, w.policy);
        assertTrue(w.grounded);
        assertTrue(w.outstanding.contains(44L));
        assertTrue(w.issued.isEmpty());
    }
}
