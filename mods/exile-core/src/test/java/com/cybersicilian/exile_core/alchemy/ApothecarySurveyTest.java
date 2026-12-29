package com.cybersicilian.exile_core.alchemy;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

class ApothecarySurveyTest {
    @Test void ignoresClocksAndRepeatedSurveysButSavesChangedPotsAndFans() {
        var hub = new CompoundTag();
        var memo = new CompoundTag();
        assertFalse(ApothecaryHub.updateSurvey(hub, memo, List.of()));
        memo.putString("42","full");
        assertTrue(ApothecaryHub.updateSurvey(hub, memo, List.of()));
        hub.putInt("idle", 5);
        assertFalse(ApothecaryHub.updateSurvey(hub, memo.copy(), List.of()));
        assertTrue(ApothecaryHub.updateSurvey(hub, memo.copy(), List.of(42L)));
        assertFalse(ApothecaryHub.updateSurvey(hub, memo.copy(), List.of(42L)));
        assertTrue(ApothecaryHub.updateSurvey(hub, new CompoundTag(), List.of()));
        assertTrue(hub.getCompound("memo").isEmpty());
        assertEquals(0,hub.getLongArray("fans").length);
    }
}
