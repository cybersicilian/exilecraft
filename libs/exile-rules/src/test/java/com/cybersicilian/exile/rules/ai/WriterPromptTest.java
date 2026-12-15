package com.cybersicilian.exile.rules.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WriterPromptTest {
    private static final Sheet SHEET = new Sheet("questline", List.of("Maren Holt", "Greywater"),
            List.of(new Sheet.Fact("event:412", "Maren Holt lost the sword at Greywater.", "the 3rd of Thaw, 212"),
                    new Sheet.Fact("event:9", "House Holt holds Greywater.", "")),
            Optional.of("Maren Holt"), "dry", List.of("soldier"));

    @Test
    void theRequestCarriesEveryNameFactIdDateAndTag() {
        String r = WriterPrompt.request(SHEET, "One paragraph.", "");
        assertTrue(r.contains("Names you may use: Maren Holt; Greywater"));
        assertTrue(r.contains("- [event:412] Maren Holt lost the sword at Greywater. (the 3rd of Thaw, 212)"));
        assertTrue(r.contains("- [event:9] House Holt holds Greywater.\n"), "a standing fact has no date");
        assertTrue(r.contains("Teller: Maren Holt"));
        assertTrue(r.contains("The reader's tags: soldier"));
        assertTrue(r.contains("Brief: One paragraph."));
        assertFalse(r.contains("turned down"), "the first try has no note");
    }

    @Test
    void aRewriteSaysWhatWasWrong() {
        String r = WriterPrompt.request(SHEET, "One paragraph.", "the name Tobren is not on the sheet");
        assertTrue(r.contains("turned down: the name Tobren is not on the sheet."));
    }

    @Test
    void theSameRequestReadsTheSameEveryTime() {
        assertEquals(WriterPrompt.request(SHEET, "b", "n"), WriterPrompt.request(SHEET, "b", "n"));
        assertFalse(WriterPrompt.RULES.isBlank());
    }
}
