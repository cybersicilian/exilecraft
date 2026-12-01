package com.cybersicilian.exile.rules.world;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Replay;
import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Stamp;
import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Update;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WorldUpdateLedgerTest {
    private static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether";
    private static final Replay TIN = new Replay("exile_ores:ore_tin", Replay.ANYWHERE);
    private static final Replay VENT = new Replay("exile_core:geothermal_vent", 6000);
    private static final Replay BAUXITE = new Replay("exile_ores:ore_bauxite", Replay.ANYWHERE);

    private static final WorldUpdateLedger LEDGER = WorldUpdateLedger.of(List.of(
            new Update(2, "bauxite", Set.of(OVERWORLD), List.of(BAUXITE, TIN)),
            new Update(1, "tin and vents", Set.of(OVERWORLD), List.of(TIN, VENT))));

    private static Stamp unused(int epoch) { return new Stamp(epoch, false, 0); }

    @Test
    void anEmptyLedgerLeavesEveryChunkAlone() {
        WorldUpdateLedger empty = WorldUpdateLedger.EMPTY;
        assertEquals(0, empty.latest());
        assertFalse(empty.stale(OVERWORLD, 0));
        assertFalse(empty.regenerates(OVERWORLD, unused(0)));
        assertTrue(empty.replays(OVERWORLD, unused(WorldUpdateLedger.UNSTAMPED)).isEmpty());
    }

    @Test
    void latestIsTheNewestEpochPerDimension() {
        assertEquals(2, LEDGER.latest());
        assertEquals(2, LEDGER.latest(OVERWORLD));
        assertEquals(0, LEDGER.latest(NETHER));
        assertEquals(List.of(1, 2), LEDGER.updates().stream().map(Update::epoch).toList());
    }

    @Test
    void aStaleChunkNothingUsedIsGeneratedAfresh() {
        assertTrue(LEDGER.regenerates(OVERWORLD, unused(0)));
        assertTrue(LEDGER.regenerates(OVERWORLD, unused(1)));
        assertFalse(LEDGER.regenerates(OVERWORLD, unused(2)), "current");
        assertFalse(LEDGER.regenerates(NETHER, unused(0)), "no update touches the Nether");
    }

    @Test
    void anyUseKeepsAChunk() {
        assertFalse(LEDGER.regenerates(OVERWORLD, new Stamp(1, true, 0)), "settled");
        assertFalse(LEDGER.regenerates(OVERWORLD, new Stamp(1, false, 1)), "inhabited");
        assertFalse(LEDGER.regenerates(OVERWORLD, unused(WorldUpdateLedger.UNSTAMPED)), "use never recorded");
        assertTrue(LEDGER.stale(OVERWORLD, WorldUpdateLedger.UNSTAMPED));
    }

    @Test
    void keptChunksGetTheFeaturesTheyMissedOnce() {
        assertEquals(List.of(TIN, VENT, BAUXITE), LEDGER.replays(OVERWORLD, new Stamp(0, true, 100)));
        assertEquals(List.of(BAUXITE, TIN), LEDGER.replays(OVERWORLD, new Stamp(1, true, 100)),
                "only updates after the stamp; tin is listed again in 2");
        assertTrue(LEDGER.replays(OVERWORLD, new Stamp(2, true, 100)).isEmpty());
        assertTrue(LEDGER.replays(NETHER, new Stamp(0, true, 100)).isEmpty());
    }

    @Test
    void aLimitedFeatureSkipsSettledBases() {
        assertEquals(List.of(TIN, BAUXITE), LEDGER.replays(OVERWORLD, new Stamp(0, true, 72_000)));
        assertTrue(LEDGER.replays(OVERWORLD, new Stamp(0, true, 6000)).contains(VENT));
    }

    @Test
    void epochsStartAtOne() {
        assertThrows(IllegalArgumentException.class, () -> new Update(0, "", Set.of(OVERWORLD), List.of()));
    }
}
