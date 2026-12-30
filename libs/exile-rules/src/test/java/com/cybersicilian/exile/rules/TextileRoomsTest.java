package com.cybersicilian.exile.rules;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextileRoomsTest {
    private static RoomScan.Placed piece(String category, int value) {
        return new RoomScan.Placed(new Pos(0,0,0),new FurnitureSpec(category,category,value,"any",0));
    }

    private static RoomScore room(RoomScan.Placed... pieces) {
        return RoomScore.of(new RoomScan.Room(true,Set.of(),List.of(),List.of(),1,List.of(pieces),9,0,0),0);
    }

    @Test void tentScalesLikeOneSmallBedroom() {
        assertEquals(room(piece("bed",10)).quality(),RoomScore.shelter(9,1,10),1e-8);
    }

    @Test void distinctStylesAndRepeatedWork() {
        var cloth=piece("patterned_cloth",2);
        var leather=piece("tooled_leather",2);
        assertEquals(2,room(cloth,leather).parts().size());
        assertTrue(room(cloth,leather).looks()>room(cloth,cloth).looks());
        assertEquals(0,room(cloth,leather).quality());
    }

    @Test void oneAdditionalCategoryOnlyWithDecor() {
        var bare=room(piece("bed",10),piece(HomeScore.WINDOW,2));
        assertSame(bare,bare.withTapestry());
        var furnished=room(piece("bed",10),piece("patterned_cloth",2),piece("tooled_leather",2));
        var extra=furnished.withTapestry();
        assertSame(extra,extra.withTapestry());
        assertEquals(4,extra.parts().size());
        assertEquals(furnished.quality(),extra.quality());
        assertEquals(1.5*furnished.looks(),extra.looks(),1e-8);
    }

    @Test void rowsAndAmmoGrowIndependently() {
        for(int mask=0;mask<8;mask++) {
            boolean quiver=(mask&1)!=0, pouches=(mask&2)!=0, expedition=(mask&4)!=0;
            int rows=Inventory.openRows((pouches?1:0)+(expedition?1:0));
            assertEquals(9+9*Integer.bitCount(mask&6),rows*Inventory.ROW);
            assertEquals(1+Integer.bitCount(mask&3),Ammo.slots(key -> switch(key) {
                case "tailoring.quivers" -> quiver;
                case "tailoring.pouches" -> pouches;
                default -> false;
            }));
        }
        assertEquals(3,Inventory.openRows(3));
    }
}
