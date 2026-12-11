package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;

/**
 * A town's festival (#1181): a fed town with a tavern or a feast hall holds one on Harvest Home (docs/calendar.md) or
 * when a player rings its meeting bell. The town gathers at its square for the afternoon and evening, and its
 * Community rises; Exile Legends calls the gathering, sends a merchant there and lets presents be given. These are
 * the rules only; nothing here touches the world.
 */
public final class Festivals {
    /** How much a festival lifts the town's Community (0 to 100). */
    public static final double LIFT = 10;
    /** Days a rung bell must rest before it calls another festival: a feast a week at most. */
    public static final long BELL_REST_DAYS = 7;
    /** The {@code lastDay} key a town's last festival is kept under. */
    public static final String LAST = "festival";

    private Festivals() {}

    /** Whether the town can hold one: fed, and somewhere to feast (a tavern, or a room whose verb is a feast: a feast hall). */
    public static boolean canHold(Settlement s, CommodityRegistry goods) {
        return s.fed(goods) && (s.rooms.getOrDefault(RoomType.TAVERN, 0) > 0 || RoomVerbs.feast(s));
    }

    /** Whether a bell rung on {@code today} may call one, the last having been on {@code last} (null: never). */
    public static boolean bellReady(Long last, long today) {
        return last == null || today - last >= BELL_REST_DAYS;
    }

    /** Whether a festival held on {@code last} is still on (or just over) on {@code today}: that day and the next. */
    public static boolean festive(Long last, long today) {
        return last != null && today - last >= 0 && today - last <= 1;
    }

    /** The festival's lift to the town's Community, and its rooms' (a dance hall, a tailor's festival dress), capped at 100. */
    public static void lift(Settlement s) {
        s.community = Math.min(100, s.community + LIFT + RoomVerbs.festivalLift(s));
    }
}
