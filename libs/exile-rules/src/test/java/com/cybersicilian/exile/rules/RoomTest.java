package com.cybersicilian.exile.rules;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RoomTest {
    /** A box room: walls on the shell of [0..w+1] x [0..h+1] x [0..d+1], open inside. */
    static final class Box implements BlockGrid {
        final int w, h, d;
        final Map<Pos, Kind> overrides = new HashMap<>();
        final Map<Pos, FurnitureSpec> furniture = new HashMap<>();
        boolean openRoof;

        Box(int w, int h, int d) { this.w = w; this.h = h; this.d = d; }

        @Override
        public Kind kind(int x, int y, int z) {
            Kind o = overrides.get(new Pos(x, y, z));
            if (o != null) return o;
            boolean inside = x >= 1 && x <= w && y >= 1 && y <= h && z >= 1 && z <= d;
            if (inside) return Kind.OPEN;
            boolean shell = x >= 0 && x <= w + 1 && y >= 0 && y <= h + 1 && z >= 0 && z <= d + 1;
            if (shell && !(openRoof && y == h + 1)) return Kind.WALL;
            return Kind.OPEN; // outdoors
        }

        @Override
        public FurnitureSpec furniture(int x, int y, int z) { return furniture.get(new Pos(x, y, z)); }
    }

    static final FurnitureSpec BED = new FurnitureSpec("bed", "bed", 6, "bedroom", 0);
    static final FurnitureSpec CHAIR = new FurnitureSpec("chair", "seat", 3, "hall", 0);
    static final FurnitureSpec TABLE = new FurnitureSpec("table", "table", 4, "hall", 0);
    static final FurnitureSpec LAMP = new FurnitureSpec("lamp", "lamp", 2, "any", 1);

    @Test
    void enclosedRoomWithDoorBedAndLightIsValid() {
        Box box = new Box(6, 3, 6);
        box.overrides.put(new Pos(0, 1, 3), BlockGrid.Kind.DOOR);
        box.overrides.put(new Pos(7, 2, 3), BlockGrid.Kind.WINDOW);
        box.furniture.put(new Pos(2, 1, 2), BED);
        RoomScan.Room room = RoomScan.scan(box, new Pos(1, 1, 3), RoomScan.DEFAULT_MAX_VOLUME);
        assertTrue(room.enclosed());
        assertEquals(6 * 3 * 6, room.volume());
        assertEquals(36, room.floorArea());
        assertEquals(1, room.doors().size());
        assertTrue(HomeScore.valid(room));
        assertTrue(HomeScore.roomScore(room, 0) > 0);
    }

    @Test
    void decoratedBoundaryScoresOnceAndStillEncloses() {
        Box box = room(List.of(BED));
        Pos wall = new Pos(0, 2, 3);
        box.furniture.put(wall, new FurnitureSpec("carving", "carving", 3, "any", 1));
        RoomScan.Room room = RoomScan.scan(box, new Pos(1, 1, 3), 4096);
        assertTrue(room.enclosed());
        assertEquals(1, room.furniture().stream().filter(p -> p.pos().equals(wall)).count());
        assertTrue(HomeScore.houseRoomScore(room, 0) > HomeScore.houseRoomScore(
                RoomScan.scan(room(List.of(BED)), new Pos(1, 1, 3), 4096), 0));
    }

    @Test
    void decorationCountsUpToItsCap() {
        FurnitureSpec chipped = new FurnitureSpec("chipped:*", HomeScore.DECORATION, 0.25, "any", 0);
        double bare = HomeScore.houseRoomScore(RoomScan.scan(room(List.of(BED)), new Pos(1, 1, 3), 4096), 0);
        double some = HomeScore.houseRoomScore(RoomScan.scan(walled(4, chipped), new Pos(1, 1, 3), 4096), 0);
        double more = HomeScore.houseRoomScore(RoomScan.scan(walled(8, chipped), new Pos(1, 1, 3), 4096), 0);
        Box full = walled(60, chipped);
        RoomScan.Room fullRoom = RoomScan.scan(full, new Pos(1, 1, 3), 4096);
        assertEquals(60, fullRoom.furniture().stream().filter(p -> p.spec() == chipped).count(), "the scan counts wall decoration");
        double capped = HomeScore.houseRoomScore(fullRoom, 0);
        assertTrue(some > bare && more > some, "each decorated block adds in full below the cap");
        double perPoint = (more - some) / 1.0; // four more pieces, 0.25 each
        assertEquals(bare + HomeScore.DECORATION_CAP * perPoint, capped, 1e-9, "a room full of decoration stops at the cap");
        assertEquals(HomeScore.DECORATION_CAP, HomeScore.decoration(java.util.Collections.nCopies(60, 0.25)));
        assertEquals(1.0, HomeScore.decoration(List.of(0.25, 0.25, 0.25, 0.25)));
    }

    @Test
    void finerGlassMakesAFinerRoom() {
        double plain = glazed(null), clear = glazed(1.0), crystal = glazed(4.0);
        assertTrue(plain < clear && clear < crystal, "the glass counts by what it is");
        assertTrue(crystal - plain < 8.0 * 1.25, "a wall of it adds less than two of the best");
    }

    /** A bedroom's score with six windows of one glass, worth {@code value} each (null: glass with no row). */
    private static double glazed(Double value) {
        Box box = room(List.of(BED));
        for (int z = 1; z <= 6; z++) {
            box.overrides.put(new Pos(7, 2, z), BlockGrid.Kind.WINDOW);
            if (value != null) box.furniture.put(new Pos(7, 2, z), new FurnitureSpec("glass", HomeScore.WINDOW, value, "any", 0));
        }
        return HomeScore.houseRoomScore(RoomScan.scan(box, new Pos(1, 1, 3), 4096), 0);
    }

    /** {@link #room} with a bed and {@code n} decorated blocks in its walls (n up to the shell's own size). */
    private static Box walled(int n, FurnitureSpec deco) {
        Box box = room(List.of(BED));
        int placed = 0;
        for (int y = 1; y <= 3 && placed < n; y++)
            for (int x = 1; x <= 6 && placed < n; x++)
                for (int z : new int[] {0, 7}) {
                    if (placed < n) {
                        box.furniture.put(new Pos(x, y, z), deco);
                        placed++;
                    }
                }
        for (int x : new int[] {0, 7})
            for (int y = 1; y <= 3 && placed < n; y++)
                for (int z = 1; z <= 6 && placed < n; z++) {
                    if (x == 0 && y == 1 && z == 3) continue; // the door
                    box.furniture.put(new Pos(x, y, z), deco);
                    placed++;
                }
        return box;
    }

    @Test
    void roomOpenToTheSkyIsNotEnclosed() {
        Box box = new Box(4, 3, 4);
        box.openRoof = true;
        box.overrides.put(new Pos(0, 1, 2), BlockGrid.Kind.DOOR);
        RoomScan.Room room = RoomScan.scan(box, new Pos(1, 1, 2), 500);
        assertFalse(room.enclosed());
        assertFalse(HomeScore.valid(room));
    }

    @Test
    void repeatedFurnitureHasDiminishingReturns() {
        Box chairs = room(List.of(CHAIR, CHAIR, CHAIR, CHAIR, BED));
        Box mixed = room(List.of(CHAIR, TABLE, LAMP, BED, CHAIR));
        double sChairs = HomeScore.roomScore(RoomScan.scan(chairs, new Pos(1, 1, 3), 4096), 0);
        double sMixed = HomeScore.roomScore(RoomScan.scan(mixed, new Pos(1, 1, 3), 4096), 0);
        assertTrue(sMixed > sChairs, "variety should win: " + sMixed + " vs " + sChairs);
    }

    @Test
    void garbageLowersTheScore() {
        Box box = room(List.of(BED, TABLE, LAMP));
        RoomScan.Room r = RoomScan.scan(box, new Pos(1, 1, 3), 4096);
        assertTrue(HomeScore.roomScore(r, 3) < HomeScore.roomScore(r, 0));
    }

    @Test
    void garbageHeapsInTheRoomCostScoreAndAddNoValue() {
        FurnitureSpec heap = new FurnitureSpec("garbage", HomeScore.GARBAGE_CATEGORY, 1, "any", 0);
        double clean = HomeScore.roomScore(RoomScan.scan(room(List.of(BED, TABLE, LAMP)), new Pos(1, 1, 3), 4096), 0);
        double dirty = HomeScore.roomScore(RoomScan.scan(room(List.of(BED, TABLE, LAMP, heap, heap)), new Pos(1, 1, 3), 4096), 0);
        assertEquals(clean - 2 * HomeScore.GARBAGE_PENALTY, dirty, 1e-9);
    }

    @Test
    void homeMultiplierRunsFromOneTowardThree() {
        RulesConfig cfg = RulesConfig.DEFAULTS;
        assertEquals(1.0, HomeScore.homeMultiplier(0, cfg));
        assertEquals(2.0, HomeScore.homeMultiplier(cfg.homeHalfScore(), cfg), 1e-9);
        assertTrue(HomeScore.homeMultiplier(1e9, cfg) < cfg.homeMax());
        assertEquals(30.0, HomeScore.homeScore(List.of(10.0, 20.0, 5.0, 1.0)), 1e-9 + 7.5);
        assertEquals(6.0, XpMultiplier.of(2.0, 3.0, cfg));
        assertEquals(0.5, XpMultiplier.of(0.5, 1.0, cfg));
    }

    @Test
    void scannedHomeAndMealsIncreaseSkillXp() {
        RulesConfig cfg = RulesConfig.DEFAULTS;
        RoomScan.Room room = RoomScan.scan(room(List.of(BED, TABLE, LAMP)), new Pos(1, 1, 3), 4096);
        double home = HomeScore.homeMultiplier(HomeScore.houseScore(List.of(
                new HomeScore.HouseRoom("bedroom", HomeScore.houseRoomScore(room, 0), true))), cfg);
        Stomach stomach = new Stomach(cfg);
        stomach.eat(new Food("stew", 900, new Nutrients(12, 18, 12, 15),
                Spoilage.FoodGroup.COOKED.shelf(), FoodTier.COMPLEX), 1);
        double meals = stomach.mealsMultiplier();
        long withoutHome = XpMultiplier.award(100, XpMultiplier.of(meals, 1, cfg), true);
        long withHome = XpMultiplier.award(100, XpMultiplier.of(meals, home, cfg), true);
        Progress progress = new Progress();
        progress.addXp(Skill.MINING, withHome);
        assertTrue(home > 1);
        assertTrue(withHome > withoutHome);
        assertEquals(withHome, progress.xp(Skill.MINING));
        assertEquals(0, XpMultiplier.award(100, XpMultiplier.of(meals, home, cfg), false));
    }

    private static Box room(List<FurnitureSpec> pieces) {
        Box box = new Box(6, 3, 6);
        box.overrides.put(new Pos(0, 1, 3), BlockGrid.Kind.DOOR);
        box.overrides.put(new Pos(3, 3, 3), BlockGrid.Kind.LIGHT);
        int x = 2;
        for (FurnitureSpec f : pieces) box.furniture.put(new Pos(x++, 1, 5), f);
        return box;
    }

    @Test
    void qualityAndAestheticsAddUpToTheScore() {
        FurnitureSpec picture = new FurnitureSpec("painting", "picture", 2, "any", 0);
        RoomScan.Room room = RoomScan.scan(room(List.of(BED, CHAIR, CHAIR, LAMP, picture)), new Pos(1, 1, 3), 4096);
        RoomScore s = RoomScore.of(room, 0);
        assertEquals(HomeScore.houseRoomScore(room, 0), s.total(), 1e-9);
        double factors = s.size() * s.light();
        assertEquals((6 + 3 + 1.5 + 2) * factors, s.quality(), 1e-9, "bed, a chair and half the second, lamp");
        assertEquals(2 * factors, s.aesthetics(), 1e-9, "the picture is looked at, not used");
        RoomScore.Part seats = s.parts().stream().filter(p -> p.category().equals("seat")).findFirst().orElseThrow();
        assertEquals(2, seats.count());
        RoomScan.Room third = RoomScan.scan(room(List.of(BED, CHAIR, CHAIR, CHAIR, LAMP, picture)), new Pos(1, 1, 3), 4096);
        assertEquals(s.share(seats, seats.next()), RoomScore.of(third, 0).quality() - s.quality(), 1e-9, "next is what one more adds");
    }

    @Test
    void bareWallsCostOnlyLooksAndLitterComesOffLooksFirst() {
        FurnitureSpec picture = new FurnitureSpec("painting", "picture", 2, "any", 0);
        RoomScan.Room worked = RoomScan.scan(room(List.of(BED, LAMP, picture)), new Pos(1, 1, 3), 4096);
        RoomScan.Room dug = new RoomScan.Room(true, worked.interior(), worked.doors(), worked.windowCells(), worked.lights(),
                worked.furniture(), worked.floorArea(), worked.walls(), worked.walls());
        assertTrue(worked.walls() > 0);
        RoomScore fine = RoomScore.of(worked, 0), rough = RoomScore.of(dug, 0);
        assertEquals(fine.quality(), rough.quality(), 1e-9);
        assertEquals(fine.aesthetics() * RoomScore.BARE_FINISH, rough.aesthetics(), 1e-9);
        RoomScore littered = RoomScore.of(worked, 2);
        assertEquals(Math.max(0, fine.total() - 2 * HomeScore.GARBAGE_PENALTY), littered.total(), 1e-9);
        assertEquals(0, littered.aesthetics(), 1e-9, "4 points of litter outweigh the picture");
        assertTrue(littered.quality() < fine.quality());
    }

    @Test
    void houseSharesSayWhatEachRoomCounts() {
        double[] shares = HomeScore.houseShares(List.of(new HomeScore.HouseRoom("kitchen", 5, false),
                new HomeScore.HouseRoom("bedroom", 9, true), new HomeScore.HouseRoom("kitchen", 8, false),
                new HomeScore.HouseRoom("kitchen", 4, false), new HomeScore.HouseRoom("study", 0, false)));
        assertArrayEquals(new double[] {0.25, 1, 1, 0, 0}, shares);
    }
}
