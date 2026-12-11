package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_core.cue.Words;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/**
 * A town's milestones said aloud (docs/dialogue/README.md, the town lines): when the town grows or shrinks a tier, the
 * townsperson nearest its hall says so to whoever is in earshot, in the common tongue, with what the change does and
 * what the next tier wants. Nothing is said when nobody of the town is near its hall; the Ledger's town page still has
 * it. Lines: {@code exile_commons.milestone.tier.<tier>} (grown to) and {@code exile_commons.milestone.shrank.<tier>}.
 */
public final class TownCrier {
    /** How far from the hall a townsperson may stand to be the one who says it. */
    static final double REACH = 48;

    private TownCrier() {}

    public static void tier(ServerLevel level, SettlementData.Town town, Tier was, Tier now) {
        if (was == now) return;
        String key = "exile_commons.milestone." + (now.ordinal() > was.ordinal() ? "tier." : "shrank.") + now.name().toLowerCase(Locale.ROOT);
        level.getEntitiesOfClass(TownspersonEntity.class, new AABB(town.center).inflate(REACH), TownspersonEntity::isAlive)
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(town.center.getCenter())))
                .ifPresent(e -> Words.say(e, Component.translatable(key, town.settlement.name)));
    }
}
