package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Needs;

/** A shared word of encouragement improves work and community. Food, housing and safety stay as they are. */
final class WorkerMood {
    private WorkerMood() {}

    static boolean rally(Needs needs, long day, long last, boolean apply) {
        if (day <= last || needs.mood() >= 100) return false;
        double work = needs.work, community = needs.community;
        double before = needs.mood();
        needs.work = Math.min(100, work + 15);
        needs.community = Math.min(100, community + 15);
        boolean lifted = needs.mood() > before;
        if (!lifted || !apply) {
            needs.work = work;
            needs.community = community;
        }
        return lifted;
    }
}
