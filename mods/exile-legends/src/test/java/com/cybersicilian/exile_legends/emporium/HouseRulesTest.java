package com.cybersicilian.exile_legends.emporium;

import static org.junit.jupiter.api.Assertions.*;
import com.cybersicilian.exile_legends.emporium.HouseRules.Station;
import com.cybersicilian.exile_legends.emporium.HouseRules.Step;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class HouseRulesTest {
    @Test void firstClockPulseCanFindAnArchBeforeExploring() {
        var search = new ArchSearch();
        BlockPos at = new BlockPos(8, 72, -7);
        assertEquals(at.east(48), search.seek(at, Direction.EAST, pos -> pos));
    }

    @Test void sparkBearingSurvivesBlockedGroundAndKeepsLooking() {
        var search = new ArchSearch();
        var seen = new HashSet<BlockPos>();
        BlockPos at = BlockPos.ZERO;
        assertNull(search.seek(at, Direction.NORTH, pos -> { seen.add(pos); return null; }));
        assertEquals(9, seen.size());
        assertEquals(at.north(48), search.aim());
        assertEquals(at.north(40), search.seek(at, Direction.EAST, pos -> pos));
        assertNull(search.seek(at.north(30), Direction.NORTH, pos -> null));
        assertEquals(at.north(78), search.aim());
    }

    @Test void anAbsentBearerCannotStrandAnotherPlayer() {
        var search = new ArchSearch();
        search.seek(BlockPos.ZERO, Direction.NORTH, pos -> null);
        BlockPos far = new BlockPos(812, 90, 135);
        assertEquals(far.south(48), search.seek(far, Direction.SOUTH, pos -> pos));
    }

    @Test void oldSavesKeepTheirArchAndNewSavesRememberTheRefit() {
        var old = new CompoundTag();
        BlockPos at = new BlockPos(-375, 90, 80);
        old.putLong("arch", at.asLong());
        var data = HouseData.load(old, null);
        assertEquals(at, data.arch);
        assertFalse(data.archUpgraded);
        data.archUpgraded = true;
        assertTrue(roundTrip(data).archUpgraded);
        assertEquals(at, roundTrip(data).arch);
    }

    @Test void theLastWarrantNamesTheTownThatGotTheGrain() {
        for (Step step : Step.values()) assertFalse(step.text("King’s Ford").contains("%s"));
        assertTrue(Step.CANCEL.text("King’s Ford").contains("miller of King’s Ford"));
        assertTrue(Step.CANCEL.text("King’s Ford").endsWith("VOID"));
    }

    @Test void oddSeedsPickOneOpeningPer512() {
        int hits = 0;
        for (long n = -51200; n < 51200; n++) if (HouseRules.privateDoor(n * 2 + 1)) hits++;
        assertEquals(200, hits);
    }

    @Test void seventeenDistinctSeatsSurroundTheTable() {
        var places = new HashSet<BlockPos>();
        for (var s : HouseRules.SEATS) {
            assertTrue(places.add(new BlockPos(s.x(), 0, s.z())));
            assertTrue(Math.abs(s.x()) == 4 && Math.abs(s.z()) <= 7 || s.x() == 0 && s.z() == -9);
        }
        assertEquals(17, places.size());
        assertEquals(17, new HashSet<>(HouseRules.ROLL).size());
        assertTrue(HouseRules.ROLL.stream().allMatch(name -> name.endsWith("ev")));
    }

    @Test void theMotionEndsInSilence() {
        assertEquals(-1, HouseRules.beat(0));
        var lines = HouseRules.SCRIPT;
        assertTrue(lines.get(HouseRules.beat(HouseRules.FREEZE)).line().isBlank());
        assertEquals(List.of("Rhev: This is a private function.", "Bev: Rhev, you left the bloody door on.",
                "Nev: Motion to have this never happen.", "Sev: Seconded."),
                lines.stream().skip(2).map(b -> b.speaker() + ": " + b.line()).toList());
        for (int i = 0; i < lines.size(); i++) assertEquals(i, HouseRules.beat(lines.get(i).tick()));
        assertEquals(-1, HouseRules.beat(HouseRules.CLOSE));
    }

    @Test void eachStationCommitsOnlyInOrderAndOnce() {
        Step step = Step.BLANK;
        int deliveries = 0;
        for (Station at : List.of(Station.INK, Station.LIGHT, Station.SCALES, Station.TOWN,
                Station.TOMB, Station.BELL, Station.SEAL)) {
            for (Station other : Station.values()) if (other != at) assertSame(step, step.use(other));
            if (step == Step.DELIVERY) deliveries++;
            assertNotSame(step, step.use(at));
            step = step.use(at);
            assertSame(step, step.use(at));
        }
        assertEquals(1, deliveries);
        assertEquals(Step.FILED, step);
        for (Station any : Station.values()) assertSame(step, step.use(any));
        assertEquals(HouseRules.CASES.size(), step.chapter);
    }

    @Test void crossingAndCharacterSurviveEveryCheckpointIndependently() {
        var data = HouseData.load(new CompoundTag(), null);
        assertTrue(data.files.isEmpty());
        assertFalse(data.spent);
        var player = UUID.randomUUID();
        var witness = UUID.randomUUID();
        var character = UUID.randomUUID();
        data.arch = new BlockPos(-312, 110, 702);
        data.furnished = true;
        data.invitation = -1023;
        data = roundTrip(data);
        assertEquals(-1023, data.invitation);
        data.spent = true;
        var visit = new HouseData.Journey("minecraft:overworld", data.arch.south(2), 40, null);
        var gallery = new HouseData.Journey("minecraft:the_nether", new BlockPos(0, 8, 7), 180,
                new BlockPos(0, 8, 6));
        data.visits.put(player, visit);
        data.visits.put(witness, gallery);
        data.files.put(character, new HouseData.File());
        for (Step expected : Step.values()) {
            data = roundTrip(data);
            assertEquals(visit, data.visits.get(player));
            assertEquals(gallery, data.visits.get(witness));
            assertEquals(visit.from().north(2), data.arch);
            assertTrue(data.spent && data.furnished);
            assertNull(data.performance);
            assertNull(data.files.get(witness));
            var file = data.files.get(character);
            assertEquals(expected, file.step);
            if (expected == Step.FILED) break;
            if (expected == Step.DELIVERY) file.town = "Lark";
            file.advance(expected.use(expected.station), 12 + expected.chapter);
        }
        assertEquals("Lark", data.files.get(character).town);
        assertArrayEquals(new long[]{12, 13, 14}, data.files.get(character).days);
    }

    @Test void reconnectRescuesOnlyTheWitnessAndKeepsTheOtherReturn() {
        var data = new HouseData();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        data.visits.put(a, new HouseData.Journey("minecraft:overworld", BlockPos.ZERO, 90, BlockPos.ZERO.east()));
        data.visits.put(b, new HouseData.Journey("minecraft:overworld", BlockPos.ZERO.south(), 45, null));
        data.performance = new PrivateFunction(a);
        assertFalse(data.rescue(a, HouseRooms.GALLERY));
        var restored = roundTrip(data);
        assertTrue(restored.rescue(a, HouseRooms.GALLERY));
        assertFalse(restored.rescue(b, HouseRooms.EXIT.north(2)));
        assertTrue(restored.rescue(b, HouseRooms.ARCHIVE.below(3)));
        restored.departed(a);
        assertFalse(restored.visits.containsKey(a));
        assertEquals(data.visits.get(b), restored.visits.get(b));
        assertTrue(restored.rescue(a, HouseRooms.ARCHIVE));
    }

    private static HouseData roundTrip(HouseData data) {
        return HouseData.load(data.save(new CompoundTag(), null).copy(), null);
    }
}
