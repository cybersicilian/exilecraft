package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.net.PostingNetwork.Opening;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory.Trade;
import com.cybersicilian.exile.rules.XpCurve;
import java.util.UUID;

/** Stable identity and terms of a reviewed vacancy. A free-list filter alone never grants permission. */
record PostingReview(UUID town, String trade, Opening opening, UUID id, String name, int plan, int level) {
    boolean matches(SkillNetwork.Row who) {
        return id.equals(who.worker()) && name.equals(who.name()) && who.job().isBlank()
                && who.pin().isBlank() && who.held().isBlank() && plan == who.state().plan();
    }

    static PostingReview prepare(JobNetwork.Book jobs, JobNetwork.Row intent, Trade job, SkillNetwork.Book staff,
                                 SkillNetwork.Row who, boolean free) {
        if (!free || jobs == null || intent == null || job == null || staff == null || who == null
                || !jobs.mayEdit() || jobs.changed() || !staff.header().mayEdit() || staff.header().changed()
                || job.workplace().isEmpty() || job.workplace().get().free() < 1
                || !jobs.town().equals(staff.header().query().town()) || !jobs.rows().contains(intent)
                || !job.id().equals(staff.header().query().trade()) || !staff.people().contains(who)) return null;
        int slot = staff.skills().indexOf(job.skill());
        if (slot < 0 || slot >= who.cells().size()) return null;
        var current = new Opening(intent.people(), intent.posts(), intent.pinned(), jobs.pinVersion(), job.skill());
        if (!current.fits(jobs, intent, job.id(), job.skill())) return null;
        var review = new PostingReview(jobs.town(), job.id(), current, who.worker(), who.name(), who.state().plan(),
                XpCurve.levelForXp(who.cells().get(slot).xp()));
        return review.matches(who) ? review : null;
    }
}
