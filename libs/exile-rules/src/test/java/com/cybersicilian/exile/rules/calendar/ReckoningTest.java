package com.cybersicilian.exile.rules.calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ReckoningTest {
    private static final Reckoning R = Reckonings.FALL;

    @Test
    void dayZeroIsTheFirstOfThawInTheWakeYear() {
        CalendarDate d = R.date(0);
        assertEquals(61, d.year());
        assertEquals(0, d.month());
        assertEquals(1, d.day());
        assertEquals("the 1st of Thaw, year 61 of the Fall", R.format(0));
        assertEquals("the 14th of Hunger, year 60 of the Fall", R.format(-1));
    }

    @Test
    void theYearIsTwelveMonthsOfFourteenDays() {
        assertEquals(168, R.yearDays());
        assertEquals(3, R.monthsPerSeason());
        assertEquals(Season.SUMMER, R.season(R.day(61, R.monthIndex("reaping"), 14)));
        assertEquals(Season.AUTUMN, R.season(R.day(61, R.monthIndex("cider"), 1)));
    }

    @Test
    void daysAndDatesRoundTrip() {
        for (long day = -400_000; day <= 400_000; day += 37) {
            CalendarDate d = R.date(day);
            assertEquals(day, R.day(d.year(), d.month(), d.day()), "day " + day);
            assertEquals(d.month() * R.daysPerMonth() + d.day() - 1, d.dayOfYear());
        }
    }

    @Test
    void yearsBeforeTheFallCountBack() {
        assertEquals("year 1 of the Fall", R.yearName(1));
        assertEquals("the year before the Fall", R.yearName(0));
        assertEquals("212 years before the Fall", R.yearName(-211));
        CalendarDate deep = R.date(R.yearStart(-211));
        assertTrue(deep.beforeEra());
        assertEquals(212, deep.yearsBefore());
    }

    @Test
    void theStarfallIsOnStarfallNightInYearOne() {
        long starfall = R.feastDay("starfall_night", 1);
        assertEquals("the 7th of Reaping, year 1 of the Fall", R.format(starfall));
        assertEquals("starfall_night", R.feastOn(starfall).orElseThrow().id());
        assertTrue(R.feastOn(starfall + 1).isEmpty());
    }

    @Test
    void theNextFeastWrapsIntoTheNextYear() {
        long afterHearthwatch = R.feastDay("hearthwatch", 61) + 1;
        Reckoning.Upcoming next = R.next(afterHearthwatch).orElseThrow();
        assertEquals("bellmorn", next.feast().id());
        assertEquals(R.yearStart(62), next.day());
        assertEquals(0, R.next(R.yearStart(62)).orElseThrow().inDays(R.yearStart(62)));
    }

    @Test
    void seasonStartsDateTheWorldTurn() {
        assertEquals(R.day(-20, R.monthIndex("frost"), 1), R.seasonStart(-20, Season.WINTER));
    }

    @Test
    void ordinals() {
        List<String> want = List.of("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "111th", "112th");
        long[] n = {1, 2, 3, 4, 11, 12, 13, 21, 22, 111, 112};
        for (int i = 0; i < n.length; i++) assertEquals(want.get(i), Reckoning.ordinal(n[i]));
    }

    @Test
    void badReckoningsAreRefused() {
        List<Month> twelve = R.months();
        assertThrows(IllegalArgumentException.class, () -> new Reckoning("x", twelve.subList(0, 5), 14, 1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Reckoning("x", List.of(twelve.get(3), twelve.get(0),
                twelve.get(6), twelve.get(9)), 14, 1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Reckoning("x", twelve, 14, 1,
                List.of(new Feast("late", "Late", 0, 15, "v", ""))));
        assertThrows(IllegalArgumentException.class, () -> new Reckoning("x", twelve, 14, 1,
                List.of(new Feast("a", "A", 0, 1, "v", ""), new Feast("b", "B", 0, 1, "v", ""))));
    }

    /** A month is a Serene Seasons sub-season: the pack's sub_season_duration must equal the reckoning's month. */
    @Test
    void theMonthIsTheSereneSeasonsSubSeason() throws IOException {
        Path toml = Path.of("../../pack/config/sereneseasons/seasons.toml");
        assumeTrue(Files.exists(toml), "the pack config is not beside this checkout");
        Matcher m = Pattern.compile("(?m)^\\s*sub_season_duration\\s*=\\s*(\\d+)").matcher(Files.readString(toml));
        assertTrue(m.find(), "seasons.toml sets sub_season_duration");
        assertEquals(R.daysPerMonth(), Integer.parseInt(m.group(1)));
    }
}
