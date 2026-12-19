package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.purse.Purse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.ai.village.poi.PoiManager;

/**
 * Verbs that tell you something and change nothing, as the Herbalist's {@link ReadAir} does (2026-12-18): the Cook
 * reads the town's table, the Beekeeper its hives, the Shipwright the nearest port, the Chronicler the town's
 * record, and the Sexton where you last fell. All free.
 */
public final class ReadVerbs {
    private ReadVerbs() {
    }

    private static final String[] WINDS = {"n", "ne", "e", "se", "s", "sw", "w", "nw"};

    /** The compass point from {@code from} to {@code to}, as a lang key (north is -z, east is +x). */
    static Component heading(BlockPos from, BlockPos to) {
        double turn = Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ()));   // 0 north, quarter turn east
        int point = Math.floorMod((int) Math.round(turn / (Math.PI / 4)), 8);
        return Component.translatable("exile_commons.verb.heading." + WINDS[point]);
    }

    static int blocks(BlockPos from, BlockPos to) {
        return (int) Math.sqrt(from.distSqr(to));
    }

    /** {@code exile_commons:read_table}: how many kinds of food the town's people ate today, on average. */
    static final class ReadTable implements Verb {
        @Override
        public Component press(Context c) {
            int kinds = (int) Math.round(c.town().settlement.people.stream().mapToInt((Townsperson p) -> p.foodVariety)
                    .average().orElse(0));
            String band = kinds <= 1 ? "bare" : kinds <= 3 ? "plain" : kinds <= 5 ? "good" : "rich";
            return Component.translatable("exile_commons.verb.read_table." + band, kinds);
        }
    }

    /** {@code exile_commons:read_hives}: how many hives and nests stand within the town. */
    static final class ReadHives implements Verb {
        @Override
        public Component press(Context c) {
            long hives = c.level().getPoiManager().getCountInRange(h -> h.is(PoiTypeTags.BEE_HOME), c.town().center,
                    c.town().radius(), PoiManager.Occupancy.ANY);
            return Component.translatable("exile_commons.verb.read_hives." + (hives == 0 ? "none" : hives < 4 ? "few" : "many"), hives);
        }
    }

    /** {@code exile_commons:nearest_port}: the nearest other town with a quay house, how far and which way. */
    static final class NearestPort implements Verb {
        @Override
        public Component press(Context c) {
            SettlementData.Town best = null;
            for (SettlementData.Town t : SettlementData.get(c.level().getServer()).towns()) {
                if (t == c.town() || !t.dimension.equals(c.town().dimension)
                        || t.settlement.rooms.getOrDefault(RoomType.QUAY_HOUSE, 0) <= 0) continue;
                if (best == null || t.center.distSqr(c.town().center) < best.center.distSqr(c.town().center)) best = t;
            }
            if (best == null) return Component.translatable("exile_commons.verb.nearest_port.none");
            return Component.translatable("exile_commons.verb.nearest_port.there", best.settlement.name,
                    blocks(c.town().center, best.center), heading(c.town().center, best.center));
        }
    }

    /** {@code exile_commons:town_record}: the town's age in days, its people and what its treasury holds. */
    static final class TownRecord implements Verb {
        @Override
        public Component press(Context c) {
            return Component.translatable("exile_commons.verb.town_record.line", c.town().settlement.name,
                    c.town().settlement.day, c.town().settlement.people.size(),
                    Purse.format(c.town().settlement.market.treasury()));
        }
    }

    /** {@code exile_commons:last_fall}: where you last died, how far and which way from here. */
    static final class LastFall implements Verb {
        @Override
        public Component press(Context c) {
            GlobalPos fell = c.player().getLastDeathLocation().orElse(null);
            if (fell == null) return Component.translatable("exile_commons.verb.last_fall.none");
            if (!fell.dimension().equals(c.level().dimension())) return Component.translatable("exile_commons.verb.last_fall.elsewhere");
            BlockPos here = c.player().blockPosition();
            return Component.translatable("exile_commons.verb.last_fall.there", blocks(here, fell.pos()), heading(here, fell.pos()));
        }
    }
}
