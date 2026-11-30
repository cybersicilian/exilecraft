package com.cybersicilian.exile.rules.factory;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.factory.FactoryLayout.Cell;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Port;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Side;
import com.cybersicilian.exile.rules.factory.FactoryLayout.Size;
import com.cybersicilian.exile.rules.multiblock.Facing;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FactoryLayoutTest {
    /** The factory hall: a 7 by 7 shell five high (floor, three wall rows, roof) around a 32 by 12 by 32 room. */
    static final Size HALL = new Size(7, 5, 7);
    static final Size ROOM = new Size(32, 12, 32);

    @Test
    void plotsNeverShareAChunkAndRowsWrap() {
        Set<Long> chunks = new HashSet<>();
        for (int n = 0; n < FactoryLayout.PLOTS_PER_ROW * 2; n++) {
            Cell o = FactoryLayout.plotOrigin(n);
            assertEquals(FactoryLayout.FLOOR_Y, o.y());
            Cell max = FactoryLayout.interiorMax(o, ROOM).offset(1, 1, 1);
            for (int cx = o.x() >> 4; cx <= max.x() >> 4; cx++)
                for (int cz = o.z() >> 4; cz <= max.z() >> 4; cz++) assertTrue(chunks.add(((long) cx << 32) ^ cz), "plot " + n);
        }
        assertEquals(new Cell(0, 64, FactoryLayout.PLOT_SPACING), FactoryLayout.plotOrigin(FactoryLayout.PLOTS_PER_ROW));
        assertThrows(IllegalArgumentException.class, () -> FactoryLayout.plotOrigin(-1));
    }

    @Test
    void theDoorIsCentredInTheFrontWallOnTheFloor() {
        Cell o = new Cell(0, 64, 0);
        List<Cell> door = FactoryLayout.doorCells(o, ROOM);
        assertEquals(new Cell(17, 65, 33), door.get(0));
        assertEquals(new Cell(17, 66, 33), door.get(1));
        assertEquals(FactoryLayout.interiorMax(o, ROOM).z() + 1, door.get(0).z(), "in the front wall");
    }

    @Test
    void sidesFrontWinsCornersAndInnerCellsAreNone() {
        assertEquals(Side.FRONT, FactoryLayout.sideOf(new Cell(0, 2, 6), HALL).orElseThrow());
        assertEquals(Side.BACK, FactoryLayout.sideOf(new Cell(6, 2, 0), HALL).orElseThrow());
        assertEquals(Side.WEST, FactoryLayout.sideOf(new Cell(0, 2, 3), HALL).orElseThrow());
        assertEquals(Side.EAST, FactoryLayout.sideOf(new Cell(6, 2, 3), HALL).orElseThrow());
        assertEquals(Side.ROOF, FactoryLayout.sideOf(new Cell(3, 4, 3), HALL).orElseThrow());
        assertEquals(Side.FLOOR, FactoryLayout.sideOf(new Cell(3, 0, 3), HALL).orElseThrow());
        assertTrue(FactoryLayout.sideOf(new Cell(3, 2, 3), HALL).isEmpty());
        assertTrue(FactoryLayout.sideOf(new Cell(7, 2, 3), HALL).isEmpty());
    }

    @Test
    void portsLandOnTheSameFaceOfTheRoomAtTheSamePlace() {
        Cell o = new Cell(0, 64, 0);
        Cell min = FactoryLayout.interiorMin(o);
        // The east wall's middle cell, middle row: the room's east wall, middle.
        Port east = FactoryLayout.interiorPort(new Cell(6, 2, 3), HALL, o, ROOM).orElseThrow();
        assertEquals(Side.EAST, east.side());
        assertEquals(min.offset(32, 6, 16), east.cell());
        // The back wall's west corner, lowest wall row: the room's back wall, west end, floor level.
        Port back = FactoryLayout.interiorPort(new Cell(0, 1, 0), HALL, o, ROOM).orElseThrow();
        assertEquals(Side.BACK, back.side());
        assertEquals(min.offset(2, 2, -1), back.cell());
        // A roof port lands in the ceiling.
        Port roof = FactoryLayout.interiorPort(new Cell(3, 4, 3), HALL, o, ROOM).orElseThrow();
        assertEquals(min.offset(16, 12, 16), roof.cell());
        assertTrue(FactoryLayout.interiorPort(new Cell(3, 2, 3), HALL, o, ROOM).isEmpty());
    }

    @Test
    void everyWallCellMapsInsideTheRoomsWalls() {
        Cell o = FactoryLayout.plotOrigin(5);
        Cell min = FactoryLayout.interiorMin(o), max = FactoryLayout.interiorMax(o, ROOM);
        for (int x = 0; x < HALL.width(); x++)
            for (int y = 0; y < HALL.height(); y++)
                for (int z = 0; z < HALL.depth(); z++) {
                    var p = FactoryLayout.interiorPort(new Cell(x, y, z), HALL, o, ROOM);
                    if (p.isEmpty()) continue;
                    Cell c = p.get().cell();
                    boolean inX = c.x() >= min.x() && c.x() <= max.x(), inY = c.y() >= min.y() && c.y() <= max.y(),
                            inZ = c.z() >= min.z() && c.z() <= max.z();
                    int outside = (inX ? 0 : 1) + (inY ? 0 : 1) + (inZ ? 0 : 1);
                    assertEquals(1, outside, "a port is in exactly one wall, not in the room or an edge: " + c);
                }
    }

    @Test
    void scaleUsesCellCentresAndClamps() {
        assertEquals(2, FactoryLayout.scale(0, 7, 32));
        assertEquals(16, FactoryLayout.scale(3, 7, 32));
        assertEquals(29, FactoryLayout.scale(6, 7, 32));
        assertEquals(2, FactoryLayout.scale(-3, 3, 12), "clamped to the first cell");
        assertEquals(10, FactoryLayout.scale(9, 3, 12));
    }

    @Test
    void theDoorwayTurnsEachFrontToTheSouth() {
        int[] south = {0, 1};
        for (Facing f : Facing.values()) {
            int[] front = switch (f) {
                case SOUTH -> new int[] {0, 1};
                case WEST -> new int[] {-1, 0};
                case NORTH -> new int[] {0, -1};
                case EAST -> new int[] {1, 0};
            };
            assertArrayEquals(south, FactoryLayout.turn(front[0], front[1], FactoryLayout.yawQuarterTurns(f)), f.name());
        }
        assertArrayEquals(new int[] {0, -1}, FactoryLayout.turn(1, 0, 1), "a quarter turn takes east to north");
    }
}
