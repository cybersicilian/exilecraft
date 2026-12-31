package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.client.StationOffers.Hand;
import com.cybersicilian.exile_command.net.TownView;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static com.cybersicilian.exile_command.client.StationReview.Layout.Action.*;
import static org.junit.jupiter.api.Assertions.*;

final class StationReviewTest {
    @Test void aDoubleClickOnPlusCannotSubmit() {
        for (int width = 298; width < 530; width++) {
            var layout = new StationReview.Layout(width);
            assertTrue(layout.previous() >= 82);
            assertTrue(layout.next() > layout.previous() + 68);
            assertEquals(NONE, layout.action(10));
            assertEquals(PREVIOUS, layout.action(layout.previous()));
            assertEquals(NEXT, layout.action(layout.next()));
            assertEquals(SUBMIT, layout.action(layout.submit()));
            for (int at = width - 24; at < width; at++) assertEquals(CANCEL, layout.action(at));
            assertEquals(NONE, layout.action(width));
        }
    }

    @Test void refreshCannotHireADifferentWorkerOrFillAnotherStation() {
        var a = new Hand(4, new UUID(0,4), Component.literal("Alden"));
        var b = new Hand(7, new UUID(0,7), Component.literal("Birch"));
        var idle = new TownView.Station(BlockPos.ZERO, -1, TownView.State.IDLE);
        var r = new StationReview(idle, "Workbench", a);
        assertTrue(r.valid(idle, "Workbench", List.of(b,a)));
        assertFalse(r.valid(idle, "Workbench", List.of(b)));
        assertFalse(r.valid(idle, "Workbench", List.of(new Hand(a.id(),b.person(),a.name()))));
        assertFalse(r.valid(idle, "Workbench", List.of(new Hand(a.id(),a.person(),b.name()))));
        assertFalse(r.valid(idle, "Kiln", List.of(a)));
        assertFalse(r.valid(new TownView.Station(BlockPos.ZERO,7,TownView.State.WORKED), "Workbench", List.of(a)));
        assertFalse(r.valid(new TownView.Station(BlockPos.ZERO.north(),-1,TownView.State.IDLE), "Workbench", List.of(a)));
        assertFalse(r.presented());
        r.cycle(List.of(a,b),-1);
        assertEquals(b, r.hand());
        assertFalse(r.presented());
        r.cycle(List.of(b,a),1);
        assertEquals(a, r.hand());
    }
}
