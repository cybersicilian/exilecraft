package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.company.Company.Rank;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder.Kind;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Present;
import com.cybersicilian.exile_legends.realm.CouncilFolio.Reserve;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Book;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Request;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Tab;
import com.cybersicilian.exile_legends.realm.CouncilNetwork.Turn;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouncilFolioTest {
    @Test void walkingAwayRetiresOnlyTheFolioThatIssuedTheRequest() {
        var book = Book.closed(123, Tab.TOWNS.ordinal());
        var buf = Unpooled.buffer();
        try {
            Book.CODEC.encode(buf, book);
            var wire = Book.CODEC.decode(buf);
            assertEquals(book, wire);
            assertEquals(123, wire.previous());
            assertEquals(0, wire.token());
            assertEquals("", wire.lines().getFirst().verb());
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }

    @Test void membershipAndAnOfficerAreDifferentSignatures() {
        for (Kind kind : Kind.values()) {
            assertEquals(kind == Kind.EXPOSE, CouncilFolio.authorized(Rank.MEMBER, kind));
            assertTrue(CouncilFolio.authorized(Rank.OFFICER, kind));
            assertTrue(CouncilFolio.authorized(Rank.LEADER, kind));
        }
    }

    @Test void giftsRequireTheSameSeasonHandAndRecipient() {
        var f = new CouncilFolio("A", 6);
        var offer = new Present(new HouseId(1), new HouseId(2), 3, "iron", 10, 450);
        f.offer(Tab.ROADS, "Hill", "Gift", "Iron", "Send", offer);
        var shown = f.rows(Tab.ROADS).getFirst();
        assertTrue(CouncilDesk.permits(shown, 6, f, Tab.ROADS, true));
        assertFalse(CouncilDesk.permits(shown, 6, f, Tab.ROADS, false));
        assertFalse(CouncilDesk.permits(shown, 5, f, Tab.ROADS, true));
        assertFalse(CouncilDesk.permits(shown, 6, f, Tab.TITLES, true));
        var now = new CouncilFolio("A", 6);
        now.offer(Tab.ROADS, "Hill", "Gift", "Iron", "Send",
                new Present(offer.house(), new HouseId(4), 3, "iron", 10, 450));
        assertFalse(CouncilDesk.permits(shown, 6, now, Tab.ROADS, true));
    }

    @Test void aSecondTownWithTheSameNameCannotSubstituteForTheReviewedRoad() {
        var before = new CouncilFolio("A", 1);
        var after = new CouncilFolio("A", 1);
        UUID sender = UUID.randomUUID();
        var change = new ExportPlan.Revision("grain", 50, 40);
        for (var f : java.util.List.of(before, after)) {
            f.offer(Tab.ROADS, "Hill → Ford", "+10", "Surplus", "Release", new Reserve(sender, UUID.randomUUID(), change));
        }
        var shown = before.rows(Tab.ROADS).getFirst();
        assertTrue(CouncilDesk.permits(shown, 1, before, Tab.ROADS, true));
        assertFalse(CouncilDesk.permits(shown, 1, after, Tab.ROADS, true));
    }

    @Test void pageRoundTripIncludesFinalRowButNeverItsAuthority() {
        var f = new CouncilFolio("A", 1);
        for (int i = 0; i < 211; i++) f.offer(Tab.TOWNS, "Town " + i, "High", "Cold", "Protect",
                new Reserve(UUID.randomUUID(), UUID.randomUUID(), new ExportPlan.Revision("grain", 0, 40)));
        var b = Unpooled.buffer();
        try {
            for (int i : new int[] { 0, 95, 96, 191, 210, Integer.MAX_VALUE }) {
                var page = f.page(100, 99, Tab.TOWNS, i, "");
                assertTrue(page.lines().size() <= CouncilNetwork.WINDOW);
                assertEquals("Town " + Math.min(i, 210), page.lines().get(page.focus() - page.first()).title());
                Book.CODEC.encode(b, page);
                assertEquals(page, Book.CODEC.decode(b));
                assertEquals(0, b.readableBytes());
            }
            var next = new Turn(100, Request.BROWSE.ordinal(), Tab.TOWNS.ordinal(), 192);
            Turn.CODEC.encode(b, next);
            assertEquals(next, Turn.CODEC.decode(b));
            assertEquals(0, b.readableBytes());
        } finally {
            b.release();
        }
    }
}
