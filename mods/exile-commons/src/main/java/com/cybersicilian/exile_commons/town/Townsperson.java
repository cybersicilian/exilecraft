package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.WorkerSkills;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One person in a settlement: common folk, or a named specialist when {@code specialist} is set
 * (Exile Frontier's resident definitions). The entity in the world mirrors this record.
 */
public final class Townsperson {
    public final UUID id;
    /** Specialist definition id such as "exile_frontier:mender", or null for common folk. */
    public final String specialist;
    /** Their species (Exile Core's species ids, docs/characters.md § Home settlements); "" until their town gives them one. */
    public String species = "";
    /** Their birth tongue id (#2277): kept when migrating so foreign-born folk keep their home tongue and dialect. */
    public String birthTongue = "";
    /** How well they speak common (0..1, -1 until drawn from their town's common share, #2277). */
    public double commonFluency = -1.0;
    public String profession;

    /** Whether this townsperson knows both their tongue and common well enough to act as an interpreter (#2277). */
    public boolean bilingual() {
        return !birthTongue.isEmpty() && commonFluency >= com.cybersicilian.exile.rules.names.TownTongue.BILINGUAL;
    }
    /** Serialised {@code TownVoice.Voice} profile (temperament, register, talkativeness, idioms; #2278); empty until drawn. */
    public String voice = "";
    public final WorkerSkills skills;
    public WorkPlan workPlan = WorkPlan.DEFAULT;
    public final Map<String, Long> skillXp = new HashMap<>();
    public final Map<UUID, Integer> relationships = new HashMap<>();
    /** What they remember of haggling with each customer (#2280): today's talk and counter, an offence still sour. */
    public final Map<UUID, HaggleMemory> haggles = new HashMap<>();
    public final Needs needs = new Needs();
    public final WorkerDay routine = new WorkerDay();
    /** True until the corresponding world entity has been created successfully. */
    public boolean spawnPending;
    public boolean housed = true;
    /**
     * Came to town for their trade's work site (a core trade: farmer, fletcher, cleric...). A founder keeps that trade
     * for good, like a Terraria townsperson: the job market, the watch and migration leave them alone.
     */
    public boolean founder;
    public double homeValue = 50;
    /**
     * Their own coin, in copper (Ian, 2026-12-03: each their own): wages come into it from the town's treasury, and
     * what they want beyond their needs they buy from the town's stores out of it (docs/economy.md § Purses).
     */
    public long purse;
    /**
     * What their trade has brought in of late, in copper at a price level of 1: each day's work and sales, fading by a
     * tenth a day. It sets how grand a shop they keep ({@code economy/ShopRank}).
     */
    public double turnover;
    /** Distinct food commodities eaten recently, for variety. */
    public int foodVariety;
    /** Settlement day they come of age; 0 for anyone who arrived grown. Until then they are a child (no work, no watch). */
    public long grownOn;
    /** False while they share someone else's bedroom (a child at home); leaving or dying frees no room then. */
    public boolean ownsBedroom = true;
    /**
     * The bed they sleep in (a packed block position), as their body last chose it, or null for none yet: what makes
     * a bedroom theirs (docs/houses.md § Whose room) while their body is away.
     */
    public Long bed;
    /**
     * Where they keep their post away from town (a packed block position), or null for townsfolk who live in town: a
     * tavern's keeper or a camp's villager on the books of the nearest town (#2744, #2746).
     */
    public Long post;
    /** The station they were hired to work from a Command Post, or null. */
    public Employment employment;
    /** Paid through this day when between assignments. An active contract carries its own receipt. */
    public long stationPaidThrough = Long.MIN_VALUE;

    public Townsperson(UUID id, String specialist) {
        this.id = Objects.requireNonNull(id);
        this.skills = WorkerSkills.of(id);
        this.specialist = specialist;
        this.needs.weights = Needs.weightsOf.apply(specialist);
    }

    public boolean isSpecialist() {
        return specialist != null;
    }

    /** A specialist or a founder: someone who came for a reason and stays in their role. */
    public boolean keepsRole() {
        return specialist != null || founder;
    }

    /** The key their likes are filed under: the specialist id, else the trade. */
    public String likesKey() {
        return specialist != null ? specialist : profession;
    }

    /** A child on settlement day {@code day}: born here and not yet come of age. */
    public boolean isChild(long day) {
        return day < grownOn;
    }

    /** Grown, but still living in someone else's room: the next to move out when no bedroom comes free. */
    public boolean livesAtHome(long day) {
        return !ownsBedroom && !isChild(day);
    }

    /** Hired from a Command Post to work a station (#690). */
    public boolean employed() {
        return employment != null;
    }

    public int level(String skill) {
        return Profession.levelForXp(skillXp.getOrDefault(skill, 0L));
    }

    /** Real work, separate from exact XP grants (such as teaching up to a level). */
    public void practice(String skill, long xp) {
        if (xp > 0 && skill != null && !skill.isBlank()) addXp(skill, xp * skills.learning(skill));
    }

    public void addXp(String skill, long xp) {
        skillXp.merge(skill, xp, Long::sum);
    }

    /** What this person feels toward a player: what has happened between them, else a first impression. */
    public int relationship(UUID player) {
        Integer felt = relationships.get(player);
        return felt != null ? felt : Relationship.firstImpression.of(this, player);
    }

    /** A deed of a player's toward this person: their regard moves, and the {@link Relationship#witness} hears of it. */
    public void feel(UUID player, Relationship.Event event) {
        feel(player, event, 0);
    }

    /** Only the actual gift action supplies extra warmth. Other deeds can share its event. */
    public void feel(UUID player, Relationship.Event event, double extra) {
        relationships.put(player, Relationship.apply(relationship(player), event,
                Relationship.warmth.applyAsDouble(player) + extra, java.util.concurrent.ThreadLocalRandom.current().nextDouble()));
        Relationship.witness.felt(this, player, event);
    }
}
