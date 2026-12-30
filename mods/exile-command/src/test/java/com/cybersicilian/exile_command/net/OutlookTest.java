package com.cybersicilian.exile_command.net;

import io.netty.buffer.Unpooled;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OutlookTest {
    @Test void theWorkersRowCarriesItsWarningLessonAndAllSevenSkills() {
        var skills = Collections.nCopies(7, new SkillNetwork.Cell(225L, 2));
        var outlook = new SkillNetwork.Outlook("exile_legends.thought.memory.gift", "clay", true, "apprentice", "mining");
        var profile = new SkillNetwork.Profile("warm", "Bri", 74, "mining", skills, outlook);
        var data = Unpooled.buffer();
        try {
            SkillNetwork.Profile.CODEC.encode(data, profile);
            assertEquals(profile, SkillNetwork.Profile.CODEC.decode(data));
            assertFalse(data.isReadable());
        } finally {
            data.release();
        }
    }
}
