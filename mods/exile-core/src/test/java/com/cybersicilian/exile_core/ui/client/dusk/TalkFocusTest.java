package com.cybersicilian.exile_core.ui.client.dusk;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class TalkFocusTest {
    @Test void allAnswersReachableEvenPastNineAndWithShortSecondColumn() {
        for (int n = 1; n <= 19; n++) {
            for (int rows : new int[]{n, (n + 1) / 2}) {
                int at = -1;
                for (int i = 0; i < n; i++) {
                    at = TalkFocus.move(at, n, rows, 1, 0);
                    assertEquals(i, at);
                    int other = TalkFocus.move(at, n, rows, 0, 1);
                    assertTrue(other >= 0 && other < n);
                }
                assertEquals(0, TalkFocus.move(at, n, rows, 1, 0));
                assertEquals(n - 1, TalkFocus.move(0, n, rows, -1, 0));
            }
        }
        assertEquals(8, TalkFocus.move(4, 9, 5, 0, 1));
        assertEquals(3, TalkFocus.move(8, 9, 5, 0, -1));
    }
}
