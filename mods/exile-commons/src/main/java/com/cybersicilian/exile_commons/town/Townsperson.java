package com.cybersicilian.exile_commons.town;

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
    public String profession;
    public final Map<String, Long> skillXp = new HashMap<>();
    public final Map<UUID, Integer> relationships = new HashMap<>();
    public final Needs needs = new Needs();
    /** True until the corresponding world entity has been created successfully. */
    public boolean spawnPending;
    public boolean housed = true;
    /**
     * Came to town for their trade's work site (a core trade: farmer, fletcher, cleric...). A founder keeps that trade
     * for good, like a Terraria townsperson: the job market, the watch and migration leave them alone.
     */
    public boolean founder;
    public double homeValue = 50;
    /** Distinct food commodities eaten recently, for variety. */
    public int foodVariety;
    /** The station they were hired to work from a Command Post, or null. */
    public Employment employment;

    public Townsperson(UUID id, String specialist) {
        this.id = Objects.requireNonNull(id);
        this.specialist = specialist;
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

    public boolean employed() {
        return employment != null;
    }

    public int level(String skill) {
        return Profession.levelForXp(skillXp.getOrDefault(skill, 0L));
    }

    public void addXp(String skill, long xp) {
        skillXp.merge(skill, xp, Long::sum);
    }

    public int relationship(UUID player) {
        return relationships.getOrDefault(player, 0);
    }

    public void feel(UUID player, Relationship.Event event) {
        relationships.put(player, Relationship.apply(relationship(player), event));
    }
}
