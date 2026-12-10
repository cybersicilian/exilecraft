package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.folk.Word;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

/**
 * A travelling merchant: one person who works the roads for years, not a one-off peddler. They buy what a town has
 * spare, walk it to a linked town that pays more, sell, stand at that town's square for half a day, and go on. Their
 * coin is their own, and they remember who walked with them and who traded fairly. On the road a merchant is a
 * {@link Traveler} leg ({@link #leg}); in town the same leg stays, standing at its end. They carry the news of the town
 * they left to the next ({@link #words}, #1901). No Minecraft types.
 */
public final class Merchant {
    /** Towns remembered, so a circuit goes round instead of back and forth. */
    public static final int MEMORY = 3;

    public final UUID id;
    public final String name;
    public final String dimension;
    /** Copper in the purse. */
    public long purse;
    /** The town they are at or bound for. */
    public UUID town;
    public String townName;
    /** The current leg on the road or the stay at its end, or null between them. */
    @Nullable public UUID leg;
    /** Fractional day the stay in {@link #town} ends; below 0 while on the road. */
    public double stayUntil = -1;
    /** Last towns visited, newest first. */
    public final Deque<UUID> recent = new ArrayDeque<>();
    /** Goodwill per player: escorts and trades raise it; it buys a discount. */
    public final Map<UUID, Integer> regard = new HashMap<>();
    public int trips;
    /** The fresh words of the last town they left, told at the next one's square (Grapevine's word by road). */
    public List<Word> words = List.of();

    public Merchant(UUID id, String name, String dimension, UUID town, String townName, long purse) {
        this.id = id;
        this.name = name;
        this.dimension = dimension;
        this.town = town;
        this.townName = townName;
        this.purse = purse;
    }

    public boolean staying(double now) {
        return stayUntil >= 0 && now < stayUntil;
    }

    public boolean readyToLeave(double now) {
        return stayUntil >= 0 && now >= stayUntil;
    }

    /** Reached a town: remember it and stand at its square until {@code until}. */
    public void reached(UUID at, String atName, double until) {
        town = at;
        townName = atName;
        stayUntil = until;
        recent.remove(at);
        recent.addFirst(at);
        while (recent.size() > MEMORY) recent.removeLast();
        trips++;
    }

    public void setOut(UUID to, String toName, UUID legId) {
        town = to;
        townName = toName;
        leg = legId;
        stayUntil = -1;
    }

    public void thank(UUID player, int by) {
        regard.merge(player, by, Integer::sum);
    }

    public int regard(UUID player) {
        return regard.getOrDefault(player, 0);
    }
}
