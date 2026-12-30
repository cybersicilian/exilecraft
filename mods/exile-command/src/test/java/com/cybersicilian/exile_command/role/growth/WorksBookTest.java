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

    private TownBuilds.Work draft() {
        var site = sites.add(net.minecraft.resources.ResourceLocation.parse("example:home"), "simple",
                net.minecraft.core.BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE);
        var w = new TownBuilds.Work(site.id, 0);
        w.policy = BuildQueue.Policy.DRAFT;
        sites.works.put(w.site, w);
        return w;
    }

    @Test void aDraftHoldsLandButNoStockWorkplaceOrActiveSlotAcrossReload() {
        var original = draft();
        var w = TownBuilds.loadWork(TownBuilds.saveWork(original));
        sites.works.put(w.site, w);
        assertTrue(sites.draft(sites.sites.get(w.site)));
        assertEquals(0, sites.activeWorks());
        assertTrue(sites.buildings().isEmpty());
        var stock = new BuildQueue.Stock<>(Map.of("oak", 3L));
        assertEquals(3, stock.available("oak", 3, w.policy.paused()));
        assertEquals(3, stock.available("oak", 3, false));
        assertFalse(WorksBook.change(town, sites, order(w, BuildQueue.Change.PRIORITY)));
        var erase = order(w, BuildQueue.Change.ERASE_DRAFT);
        var start = order(w, BuildQueue.Change.TOGGLE);
        assertTrue(WorksBook.change(town, sites, start));
        assertEquals(1, sites.activeWorks());
        assertEquals(1, sites.buildings().size());
        assertEquals(BuildQueue.Mode.NORMAL, w.policy.mode());
        assertFalse(WorksBook.change(town, sites, start));
        assertFalse(WorksBook.change(town, sites, erase));
        assertFalse(WorksBook.change(town, sites, order(w, BuildQueue.Change.ERASE_DRAFT)));
        assertTrue(WorksBook.change(town, sites, order(w, BuildQueue.Change.TOGGLE)));
        assertFalse(WorksBook.change(town, sites, order(w, BuildQueue.Change.ERASE_DRAFT)));
        assertEquals(1, sites.sites.size());
    }

    @Test void aWithdrawnLotCannotBeReactivatedOrConfusedWithItsReplacement() {
        var a = draft();
        var b = draft();
        var erase = order(a, BuildQueue.Change.ERASE_DRAFT);
        var start = order(a, BuildQueue.Change.TOGGLE);
        assertFalse(WorksBook.change(UUID.randomUUID(), sites, erase));
        assertFalse(WorksBook.change(town, sites, new BuildNetwork.Order(town, a.site, 0, 1, erase.change(), 0)));
        assertFalse(WorksBook.change(town, sites, new BuildNetwork.Order(town, a.site, 1, 0, erase.change(), 0)));
        assertTrue(WorksBook.change(town, sites, erase));
        assertEquals(List.of(b), sites.queue());
        assertFalse(sites.sites.containsKey(a.site));
        assertNotEquals(a.site, draft().site);
        assertFalse(WorksBook.change(town, sites, start));
        assertFalse(WorksBook.change(town, sites, erase));
        assertEquals(2, sites.sites.size());
        assertEquals(0, sites.activeWorks());
    }

    @Test void anyEvidenceOfARealJobPreventsErasure() {
        var w = draft();
        var erase = order(w, BuildQueue.Change.ERASE_DRAFT);
        w.grounded = true;
        assertFalse(WorksBook.change(town, sites, erase));
        w.grounded = false;
        w.due = 1;
        assertFalse(WorksBook.change(town, sites, erase));
        w.due = 0;
        w.outstanding.add(34L);
        assertFalse(WorksBook.change(town, sites, erase));
        w.outstanding.clear();
        w.scaffold.add(13L);
        assertFalse(WorksBook.change(town, sites, erase));
        w.scaffold.clear();
        w.issued.put(23L, 12L);
        assertFalse(WorksBook.change(town, sites, erase));
        w.issued.clear();
        w.cursor = 1;
        assertFalse(WorksBook.change(town, sites, erase));
        assertEquals(List.of(w), sites.queue());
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
