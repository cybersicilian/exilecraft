package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.court.Office;
import com.cybersicilian.exile.rules.realm.model.DeJure;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.sim.SimService;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouncilRegisterTest {
    private static final HouseId HOUSE = new HouseId(1);
    private static final HouseId OTHER = new HouseId(2);
    private static final Optional<PersonId> FIRST = Optional.of(new PersonId(5));
    private static final Optional<PersonId> NEXT = Optional.of(new PersonId(6));

    private static CouncilRegister reload(CouncilRegister r) {
        return CouncilRegister.load(r.save(new CompoundTag(), null), null);
    }

    private static SimService.Season quiet(int turn) {
        var after = new RealmState(1, turn, 50, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                new DeJure(new TreeMap<>(), new TreeMap<>()));
        return new SimService.Season(turn, List.of(), after);
    }

    @Test void officesAreLocalToTheHouseAndRequireTheExactPreviousAppointment() {
        var r = CouncilRegister.load(new CompoundTag(), null);
        var appoint = new CouncilFolio.Appointment(HOUSE, Office.STEWARD, Optional.empty(), FIRST);
        assertTrue(r.appoint(appoint));
        assertFalse(r.appoint(new CouncilFolio.Appointment(HOUSE, Office.SPYMASTER, Optional.empty(), NEXT)));
        r = reload(r);
        assertTrue(r.all().isEmpty());
        assertEquals(FIRST, r.holder(HOUSE, Office.STEWARD));
        assertTrue(r.holder(OTHER, Office.STEWARD).isEmpty());
        assertTrue(r.holder(HOUSE, Office.CHANCELLOR).isEmpty());
        assertFalse(r.appoint(appoint));
        assertTrue(r.appoint(new CouncilFolio.Appointment(HOUSE, Office.STEWARD, FIRST, NEXT)));
        assertFalse(r.appoint(new CouncilFolio.Appointment(HOUSE, Office.STEWARD, FIRST, Optional.empty())));
        assertEquals(NEXT, r.holder(HOUSE, Office.STEWARD));
        assertTrue(r.appoint(new CouncilFolio.Appointment(HOUSE, Office.STEWARD, NEXT, Optional.empty())));
        assertTrue(r.appoint(appoint));
        r.resolve(quiet(22));
        assertTrue(reload(r).holder(HOUSE, Office.STEWARD).isEmpty(), "absent adviser should vacate the office");
    }

    @Test void reloadPreservesPendingOrdersAndDisplaysOnlyEvidenceFromTheNextSeason() {
        var r = new CouncilRegister();
        var peace = new PlayerOrder(HOUSE, PlayerOrder.Kind.HOLD_PEACE, 0);
        assertTrue(r.add(20, peace, "Keep the Peace"));
        assertFalse(r.add(20, new PlayerOrder(HOUSE, PlayerOrder.Kind.DECLARE, 5), "Declare War"));
        assertTrue(r.add(20, new PlayerOrder(OTHER, PlayerOrder.Kind.DECLARE, 5), "Declare War"));
        r = reload(r);
        assertEquals(List.of(peace), r.queued(HOUSE));
        assertEquals(List.of("Queued"), receipts(r, HOUSE));
        CouncilRegister missed = reload(r);
        missed.resolve(quiet(22));
        assertEquals(List.of("Unverified"), receipts(missed, HOUSE));
        r.resolve(quiet(21));
        r = reload(r);
        assertTrue(r.all().isEmpty());
        assertEquals(List.of("No New War"), receipts(r, HOUSE));
        assertEquals(List.of("No Record"), receipts(r, OTHER));
        assertTrue(r.add(21, peace, "Keep the Peace"));
        r.resolve(null);
        assertEquals(List.of("Unverified"), receipts(r, HOUSE));
        assertEquals(List.of("No Record"), receipts(r, OTHER));
    }

    private static List<String> receipts(CouncilRegister r, HouseId h) {
        var book = new CouncilFolio("", 21);
        r.read(h, book);
        return book.rows(CouncilNetwork.Tab.COURT).stream().map(e -> e.text().figure()).toList();
    }
}
