package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_commons.town.Employment;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommonsBuildingTest {
    private final Settlement town = new Settlement(UUID.randomUUID(), "Bywater", 200);
    private final Townsperson resident = new Townsperson(UUID.randomUUID(), null);

    @Test void anUnemployedAdultCanStartTheFirstWorkshopWithinTheirShift() {
        assertTrue(town.rooms.isEmpty());
        assertTrue(CommonsBuilding.available(town, resident, 4000));
        assertFalse(CommonsBuilding.available(town, resident, 18000));
        assertNull(resident.profession);
        town.jobs.close("builder", true);
        assertFalse(CommonsBuilding.available(town, resident, 4000));
        town.jobs.close("builder", false);
        assertTrue(CommonsBuilding.available(town, resident, 4000));
    }

    @Test void aPriorityDoesNotRecruitChildrenWorkersSpecialistsOrPeopleWithAnAssignment() {
        assertFalse(CommonsBuilding.available(town, new Townsperson(UUID.randomUUID(), "nurse"), 4000));
        resident.grownOn = town.day + 1;
        assertFalse(CommonsBuilding.available(town, resident, 4000));
        resident.grownOn = town.day;
        resident.founder = true;
        assertFalse(CommonsBuilding.available(town, resident, 4000));
        resident.founder = false;
        resident.profession = "farmer";
        assertFalse(CommonsBuilding.available(town, resident, 4000));
        resident.profession = null;
        resident.post = 45L;
        assertFalse(CommonsBuilding.available(town, resident, 4000));
        resident.post = null;
        resident.employment = new Employment(35L, "minecraft:overworld", UUID.randomUUID(), Wages.Account.hired(town.day));
        assertFalse(CommonsBuilding.available(town, resident, 4000));
        resident.employment = null;
        town.jobs.pin(resident.id, "mason");
        assertFalse(CommonsBuilding.available(town, resident, 4000));
    }
}
