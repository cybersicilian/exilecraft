package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.logic.Stance;
import com.cybersicilian.exile_command.net.TownView;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.order.OrderKind;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Task;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StationOffersTest {
    @Test void quickFillNeverBorrowsAGuardOrCancelsAnExistingOrder() {
        for (var role : RoleKind.values()) for (var task : Task.values()) for (int flags = 0; flags < 16; flags++) {
            var state = new UnitState(5, role, task, (flags & 1) == 0 ? 20 : 0, 20,
                    (flags & 2) == 0 ? Optional.empty() : Optional.of(OrderKind.WORK), Stance.DEFENSIVE,
                    List.of(), (flags & 4) == 0 ? Optional.empty() : Optional.of(new UUID(3, 2)),
                    (flags & 8) == 0 ? Optional.empty() : Optional.of(BlockPos.ZERO));
            boolean free = role == RoleKind.CIVILIAN || role == RoleKind.WORKER;
            boolean idle = task == Task.IDLE || task == Task.VISITING;
            assertEquals(flags == 0 && free && idle, StationOffers.eligible(state));
        }
    }

    @Test void anExistingHandOrShortStationCannotOfferAVacancy() {
        for (var state : TownView.State.values()) for (int id : new int[]{-1, 0, 17}) {
            var st = new TownView.Station(BlockPos.ZERO, id, state);
            assertEquals(state == TownView.State.IDLE && id == -1, StationOffers.vacant(st));
        }
    }
}
