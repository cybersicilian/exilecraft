package com.cybersicilian.exile.rules.calendar;

import static com.cybersicilian.exile.rules.calendar.Season.AUTUMN;
import static com.cybersicilian.exile.rules.calendar.Season.SPRING;
import static com.cybersicilian.exile.rules.calendar.Season.SUMMER;
import static com.cybersicilian.exile.rules.calendar.Season.WINTER;

import java.util.List;

/**
 * The pack's reckoning (docs/calendar.md): the Starwatch's count of years from the Starfall, in the months the
 * townsfolk name for their work. Each month is one of Serene Seasons' twelve sub-seasons, so a month is
 * {@code sub_season_duration} days (14 in pack/config/sereneseasons/seasons.toml; a test keeps the two equal) and the
 * year is 168 days.
 *
 * <p>Day 0 is the 1st of Thaw in year 61 of the Fall, the year of the Wake. The Founding Record's sixty years are
 * years 1 to 60; the realms' deep history runs before them.
 */
public final class Reckonings {
    private Reckonings() {
    }

    /** The year the pods opened: the Founding Record's sixty years end the year before. */
    public static final long WAKE_YEAR = 61;

    public static final Reckoning FALL = new Reckoning("the Fall", List.of(
            new Month("thaw", "Thaw", SPRING, "The ice goes off the rivers and the ploughs come out."),
            new Month("sowing", "Sowing", SPRING, "Seed goes into the ground."),
            new Month("blossom", "Blossom", SPRING, "The orchards flower and the bees go out."),
            new Month("haying", "Haying", SUMMER, "Grass is cut, dried and stacked."),
            new Month("highsun", "Highsun", SUMMER, "The longest days, and the water runs low."),
            new Month("reaping", "Reaping", SUMMER, "The grain comes in. The stars fell in this month."),
            new Month("cider", "Cider", AUTUMN, "Apples are picked and pressed."),
            new Month("leaffall", "Leaffall", AUTUMN, "The woods turn and the last crops come in."),
            new Month("salting", "Salting", AUTUMN, "Meat and fish are salted against the winter."),
            new Month("frost", "Frost", WINTER, "The ground hardens and the herds come in."),
            new Month("longnight", "Longnight", WINTER, "The longest nights of the year."),
            new Month("hunger", "Hunger", WINTER, "The stores run thin before the thaw.")),
            14, WAKE_YEAR, List.of(
            new Feast("bellmorn", "Bellmorn", 0, 1, "ring",
                    "The year's first morning. Every town rings its bell, and the Chronicle opens the year."),
            new Feast("starfall_night", "Starfall Night", 5, 7, "watch",
                    "The night the stars came down, in year 1. Folk sit up to watch for falling shards."),
            new Feast("harvest_home", "Harvest Home", 7, 7, "feast",
                    "The autumn feast. Towns gather in the square to eat, trade and give gifts."),
            new Feast("hearthwatch", "Hearthwatch", 10, 7, "keep",
                    "The longest night. Hearths stay lit till dawn. The Hollowed keep it as the Taking.")));
}
