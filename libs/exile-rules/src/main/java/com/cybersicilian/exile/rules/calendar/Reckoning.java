package com.cybersicilian.exile.rules.calendar;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A calendar: a year of equal months grouped by season, years counted from an era, and feasts kept on fixed days. Days
 * are whole numbers on one line: day 0 is the first day of {@code yearOfDayZero}, earlier days are negative. Pure and
 * immutable, so the server, the client and the world-generation simulations all date things the same way.
 *
 * <p>{@code era} names the event the years count from ("the Fall" gives "year 62 of the Fall" and "12 years before
 * the Fall"). Months must run in season order, the same number to each season.
 */
public record Reckoning(String era, List<Month> months, int daysPerMonth, long yearOfDayZero, List<Feast> feasts) {
    public Reckoning {
        months = List.copyOf(months);
        feasts = List.copyOf(feasts);
        int seasons = Season.values().length;
        if (months.isEmpty() || months.size() % seasons != 0)
            throw new IllegalArgumentException("months must split evenly into " + seasons + " seasons");
        if (daysPerMonth < 1) throw new IllegalArgumentException("a month needs at least one day");
        int perSeason = months.size() / seasons;
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < months.size(); i++) {
            Month m = months.get(i);
            if (m.season() != Season.values()[i / perSeason])
                throw new IllegalArgumentException(m.id() + " is out of season order");
            if (!ids.add(m.id())) throw new IllegalArgumentException("two months are called " + m.id());
        }
        Set<String> feastIds = new HashSet<>();
        Set<Integer> feastDays = new HashSet<>();
        for (Feast f : feasts) {
            if (f.month() < 0 || f.month() >= months.size() || f.day() < 1 || f.day() > daysPerMonth)
                throw new IllegalArgumentException(f.id() + " falls outside the year");
            if (!feastIds.add(f.id())) throw new IllegalArgumentException("two feasts are called " + f.id());
            if (!feastDays.add(f.month() * daysPerMonth + f.day()))
                throw new IllegalArgumentException(f.id() + " shares its day with another feast");
        }
    }

    /** An upcoming feast and the day it falls on. */
    public record Upcoming(Feast feast, long day) {
        public long inDays(long from) {
            return day - from;
        }
    }

    public int yearDays() {
        return months.size() * daysPerMonth;
    }

    public int monthsPerSeason() {
        return months.size() / Season.values().length;
    }

    public CalendarDate date(long day) {
        int yd = yearDays();
        long year = yearOfDayZero + Math.floorDiv(day, (long) yd);
        int doy = (int) Math.floorMod(day, (long) yd);
        return new CalendarDate(year, doy / daysPerMonth, doy % daysPerMonth + 1, doy);
    }

    /** The day number of a date; {@code month} is an index, {@code dayOfMonth} starts at 1. */
    public long day(long year, int month, int dayOfMonth) {
        if (month < 0 || month >= months.size()) throw new IllegalArgumentException("no month " + month);
        if (dayOfMonth < 1 || dayOfMonth > daysPerMonth) throw new IllegalArgumentException("no day " + dayOfMonth);
        return (year - yearOfDayZero) * yearDays() + (long) month * daysPerMonth + dayOfMonth - 1;
    }

    public long yearStart(long year) {
        return day(year, 0, 1);
    }

    /** The first day of a season in a year: what a turn of the realms' world turn (one a season) is dated to. */
    public long seasonStart(long year, Season season) {
        return day(year, season.ordinal() * monthsPerSeason(), 1);
    }

    public Month month(long day) {
        return months.get(date(day).month());
    }

    public Season season(long day) {
        return month(day).season();
    }

    public Month month(String id) {
        for (Month m : months) if (m.id().equals(id)) return m;
        throw new IllegalArgumentException("no month " + id);
    }

    public int monthIndex(String id) {
        return months.indexOf(month(id));
    }

    public Feast feast(String id) {
        for (Feast f : feasts) if (f.id().equals(id)) return f;
        throw new IllegalArgumentException("no feast " + id);
    }

    /** The day a feast falls on in a year. */
    public long feastDay(String id, long year) {
        Feast f = feast(id);
        return day(year, f.month(), f.day());
    }

    public Optional<Feast> feastOn(long day) {
        CalendarDate d = date(day);
        for (Feast f : feasts) if (f.month() == d.month() && f.day() == d.day()) return Optional.of(f);
        return Optional.empty();
    }

    /** The next feast on or after {@code from} (today's feast counts), or empty if the reckoning keeps none. */
    public Optional<Upcoming> next(long from) {
        long year = date(from).year();
        Upcoming best = null;
        for (Feast f : feasts) {
            long d = day(year, f.month(), f.day());
            if (d < from) d += yearDays();
            if (best == null || d < best.day()) best = new Upcoming(f, d);
        }
        return Optional.ofNullable(best);
    }

    /** "year 62 of the Fall", "the year before the Fall", "12 years before the Fall". */
    public String yearName(long year) {
        if (year >= 1) return "year " + year + " of " + era;
        long back = 1 - year;
        return back == 1 ? "the year before " + era : back + " years before " + era;
    }

    /** "the 9th of Haying". */
    public String dayName(long day) {
        CalendarDate d = date(day);
        return "the " + ordinal(d.day()) + " of " + months.get(d.month()).name();
    }

    /** "the 9th of Haying, year 62 of the Fall". */
    public String format(long day) {
        return dayName(day) + ", " + yearName(date(day).year());
    }

    /** 1st, 2nd, 3rd, 4th, 11th, 12th, 13th, 21st. */
    public static String ordinal(long n) {
        long tens = Math.floorMod(n, 100L);
        String suffix = tens >= 11 && tens <= 13 ? "th" : switch ((int) Math.floorMod(n, 10L)) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
        return n + suffix;
    }
}
