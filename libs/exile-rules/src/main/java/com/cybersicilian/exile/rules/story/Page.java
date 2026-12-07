package com.cybersicilian.exile.rules.story;

import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.story.Happening.Kind;
import com.cybersicilian.exile.rules.story.Objective.Carry;
import com.cybersicilian.exile.rules.story.Reply.Does;
import com.cybersicilian.exile.rules.story.Reply.Price;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** An event being written: its facts, cast and replies, each reply naming its price from its own terms and road. */
final class Page {
    /** What a road takes out of the player's hands. */
    private static final Set<Carry> GIVEN = EnumSet.of(Carry.WEREGILD, Carry.RELIEF, Carry.LEVY, Carry.HEIRLOOM);

    private final Circle c;
    private final Kind kind;
    private final String id;
    private final int weight;
    private final List<Fact> facts = new ArrayList<>();
    private final List<Cast> cast = new ArrayList<>();
    private final List<UUID> folk = new ArrayList<>();
    private final List<Reply> replies = new ArrayList<>();
    private Optional<Ref.TownRef> town = Optional.empty();
    private Optional<Scheme> scheme = Optional.empty();

    Page(Circle c, Kind kind, String id, int weight) {
        this.c = c;
        this.kind = kind;
        this.id = kind.name().toLowerCase(Locale.ROOT) + ":" + id;
        this.weight = weight;
    }

    Page cites(Fact f) {
        facts.add(f);
        return this;
    }

    Page tied(PersonId p) {
        if (c.tie(p).isPresent()) facts.add(new Fact.Tied(p));
        return this;
    }

    Page cast(Role r, Ref x) {
        cast.add(new Cast(r, x));
        return this;
    }

    Page cast(Role r, Optional<? extends Ref> x) {
        x.ifPresent(v -> cast(r, v));
        return this;
    }

    Page folk(UUID who) {
        folk.add(who);
        return this;
    }

    Page at(Ref.TownRef t) {
        town = Optional.of(t);
        return this;
    }

    Page of(Scheme s) {
        scheme = Optional.of(s);
        return this;
    }

    Page say(Does does, Price... more) {
        return say(does, Optional.empty(), List.of(), List.of(), more);
    }

    Page say(Does does, Objective road, List<Deed> deeds, List<Reward> terms, Price... more) {
        return say(does, Optional.of(road), deeds, terms, more);
    }

    Page say(Does does, Optional<Objective> road, List<Deed> deeds, List<Reward> terms, Price... more) {
        List<Price> prices = new ArrayList<>();
        for (Reward r : terms) if (r instanceof Reward.Standing s && !s.gained()) prices.add(new Price.Wrongs(s.with()));
        road.filter(o -> GIVEN.contains(o.carry())).ifPresent(o -> prices.add(new Price.Gives(o.carry(), o.target())));
        prices.addAll(Arrays.asList(more));
        String key = "story.event." + kind.name().toLowerCase(Locale.ROOT) + "." + does.name().toLowerCase(Locale.ROOT);
        replies.add(new Reply(key, does, road, deeds, terms, prices, Optional.empty()));
        return this;
    }

    /** The last reply opens a questline. */
    Page opens(Archetype a, String subject) {
        Reply r = replies.remove(replies.size() - 1);
        replies.add(new Reply(r.key(), r.does(), r.road(), r.deeds(), r.terms(), r.prices(),
                Optional.of(new Reply.Opens(a, subject))));
        return this;
    }

    int choices() { return replies.size(); }

    Happening done() {
        return new Happening(id, kind, facts, cast, folk, town, scheme, weight, replies);
    }

    // --- roads ---

    Objective go(Verb v, Ref target) {
        return Objective.of(v, target, c.w().landOf(target).map(Ref::of));
    }

    Objective talk(PersonId who) { return go(Verb.TALK, Ref.of(who)); }

    Objective deliver(PersonId to, Carry what) { return go(Verb.DELIVER, Ref.of(to)).carrying(what); }

    Objective escort(Ref.TownRef town, Carry what) { return go(Verb.ESCORT, town).carrying(what); }

    Reward gain(HouseId h) { return Reward.gain(Ref.of(h)); }

    Reward loss(HouseId h) { return Reward.loss(Ref.of(h)); }

    /** What it risks: someone may come for the player over it. */
    static Price risks(PersonId from) { return new Price.Risks(Ref.of(from)); }
}
