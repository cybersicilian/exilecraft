package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.Overachiever;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Overachiever's Humblebrag (#2104): townsfolk within 16 blocks who can see a player work a skill at 99 like them a
 * little more ({@link Relationship.Event#IMPRESSED}), each townsperson once an in-game day per player. Exile Core says
 * when ({@link Overachiever#onShowingOff}); the townsfolk are Commons'.
 */
public final class Humblebrag {
    static final double SEEN_FROM = 16;
    static final long DAY = 24_000;
    /** When each townsperson was last impressed by each character, in game ticks; kept for the session. */
    private static final Map<UUID, Map<UUID, Long>> LAST = new ConcurrentHashMap<>();

    private Humblebrag() {}

    public static void init() { Overachiever.onShowingOff(Humblebrag::seen); }

    static void seen(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        UUID who = Characters.id(p);
        long now = level.getGameTime();
        boolean moved = false;
        for (TownspersonEntity e : level.getEntitiesOfClass(TownspersonEntity.class, p.getBoundingBox().inflate(SEEN_FROM),
                e -> e.hasLineOfSight(p))) {
            Map<UUID, Long> mine = LAST.computeIfAbsent(e.getUUID(), u -> new ConcurrentHashMap<>());
            Long last = mine.get(who);
            if (last != null && now >= last && now - last < DAY) continue;
            var person = TownShop.townOf(level, e.getUUID()).flatMap(t -> t.settlement.person(e.getUUID()));
            if (person.isEmpty()) continue;
            mine.put(who, now);
            person.get().feel(who, Relationship.Event.IMPRESSED);
            moved = true;
        }
        if (moved) SettlementData.get(level.getServer()).setDirty();
    }
}
