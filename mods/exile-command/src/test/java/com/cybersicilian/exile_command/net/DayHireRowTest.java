package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile_command.role.Task;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DayHireRowTest {
    private static <T> T roundTrip(StreamCodec<io.netty.buffer.ByteBuf, T> codec, T value) {
        var data = Unpooled.buffer();
        try {
            codec.encode(data, value);
            var read = codec.decode(data);
            assertEquals(value, read);
            assertFalse(data.isReadable());
            return read;
        } finally {
            data.release();
        }
    }

    @Test void aDayHireSurvivesBothTablesWithThePreviousTaskInFlight() {
        var outlook = new SkillNetwork.Outlook("", "", false, "", "");
        var profile = new SkillNetwork.Profile("warm", "", 100, "", List.of(), outlook);
        var needs = new SkillNetwork.Needs(50, 60, 70, 80, 90, 70);
        var state = roundTrip(SkillNetwork.State.CODEC, new SkillNetwork.State(Task.DAY_HIRE, 0,
                Task.DAY_HIRE, Task.HAULING, needs, profile));
        var camp = roundTrip(CampNetwork.Resident.CODEC, new CampNetwork.Resident(
                12, "Iris", "builder", Task.DAY_HIRE, Task.HAULING, true));
        assertEquals("day_hire", state.held());
        assertEquals("town.exile_command.now.day_hire", state.task().activityKey(state.duty()));
        assertEquals(state.task().activityKey(state.duty()), camp.task().activityKey(camp.duty()));
    }

    @Test void returningToTownRevealsActualWorkAndBreaks() {
        for (var task : Task.values()) {
            for (var duty : List.of("day_hire", "sleeping", "arriving", "away"))
                assertEquals("town.exile_command.now." + duty, task.activityKey(duty));
            assertEquals(task.langKey(), task.activityKey("available"));
        }
        assertEquals(Task.HAULING.langKey(), Task.HAULING.activityKey("build"));
        assertEquals("town.exile_command.now.build", Task.BUILDING.activityKey("build"));
        assertEquals("town.exile_command.now.off_shift", Task.IDLE.activityKey("off_shift"));
        assertEquals(Task.EATING.langKey(), Task.EATING.activityKey("off_shift"));
    }
}
