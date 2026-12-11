package com.cybersicilian.exile_commons.room;

import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.house.RoomCard.Fact;
import com.cybersicilian.exile_core.house.RoomCard.Tone;
import com.cybersicilian.exile_core.house.RoomFacts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * Commons' lines on the room card (#2454, docs/houses.md § The room you stand in): what a town room type opens. The
 * trades it seats ({@link Profession#workRoom}, two to a room), how many of the kind the town counts, and the one
 * thing the type itself does (a market hall's Trading Post, a guardhouse's guard, a command post). Read from the
 * town's own book; nothing here has rules of its own.
 */
public final class CommonsRoomFacts {
    private CommonsRoomFacts() {}

    public static void init() {
        RoomFacts.register(CommonsRoomFacts::add);
    }

    private static void add(RoomFacts.Here h, List<Fact> out) {
        RoomType type = RoomType.byId(h.type());
        if (type == null || type == RoomType.UNKNOWN) return;
        List<String> trades = new ArrayList<>();
        for (Map.Entry<String, Profession> e : DailyTick.professions.entrySet()) if (e.getValue().workRoom() == type) trades.add(e.getKey());
        if (!trades.isEmpty()) {
            trades.sort(String::compareTo);
            // words resolve on the client: the server has no mod lang files
            net.minecraft.network.chat.MutableComponent names = Component.empty();
            for (int i = 0; i < trades.size(); i++) {
                if (i > 0) names.append(", ");
                names.append(Component.translatable("exile_commons.trade." + trades.get(i)));
            }
            out.add(Fact.of("minecraft:iron_pickaxe", Integer.toString(Settlement.WORKERS_PER_ROOM),
                    tr("seats", Settlement.WORKERS_PER_ROOM, names), Tone.PLAIN));
        }
        SettlementData.get(h.level().getServer()).townAt(h.level(), h.feet()).ifPresent(t -> {
            int n = t.settlement.rooms.getOrDefault(type, 0);
            Component kind = Component.translatable("exile_commons.room." + type.id());
            out.add(n > 0
                    ? Fact.of("minecraft:bell", Integer.toString(n), tr("town_counts", t.settlement.name, n, kind), Tone.PLAIN)
                    : Fact.of("minecraft:bell", "0", notCounted(h, t, kind), Tone.LACK));
        });
        String use = switch (type) {
            case MARKET_HALL -> "minecraft:emerald";
            case GUARDHOUSE -> "minecraft:iron_sword";
            case COMMAND_POST -> "minecraft:spyglass";
            case CELL -> "minecraft:iron_bars";
            case MUSEUM -> "minecraft:item_frame";
            case TAVERN -> "minecraft:honey_bottle";
            case BEDROOM -> "minecraft:white_bed";
            case STOREHOUSE -> "minecraft:barrel";
            case SHOP -> "minecraft:gold_nugget";
            case CLINIC -> "minecraft:golden_apple";
            case TOWN_HALL -> "minecraft:lectern";
            case GRAVE, TOMB -> "minecraft:skeleton_skull";
            case DINING_ROOM -> "minecraft:bowl";
            case LIBRARY -> "minecraft:book";
            case BATHROOM -> "minecraft:water_bucket";
            case STABLE -> "minecraft:wheat";
            case GREENHOUSE -> "minecraft:wheat_seeds";
            case APIARY -> "minecraft:honeycomb";
            case COLD_STORE -> "minecraft:packed_ice";
            case MINE -> "minecraft:iron_pickaxe";
            default -> null;
        };
        if (use != null) out.add(Fact.of(use, "", tr("use." + type.id()), Tone.GOOD));
    }

    /**
     * Why the town has none of this kind on its books, checked the way {@link TownRooms} counts: the first thing that
     * keeps a room from counting ({@link HomeScore#problems}); the town reading it as another kind (it types a room
     * with its storey's bounds); part of the town's ground unloaded, so the count waits; or else that it is counted at
     * the next recount, once a minute.
     */
    private static Component notCounted(RoomFacts.Here h, SettlementData.Town town, Component kind) {
        String name = town.settlement.name;
        if (h.room() == null) return tr("town_not_yet", name, kind);
        List<String> problems = HomeScore.problems(h.room());
        if (!problems.isEmpty()) {
            return tr("town_not_yet_lacks", name, kind, Component.translatable("exile_core.ledger.lack." + problems.get(0)));
        }
        var typed = ExileServices.roomTyper().type(h.summary(), 0, town.dimension, HouseScan.bounds(h.room()));
        RoomType as = typed == null ? null : RoomType.byId(typed.type());
        if (as != null && as != RoomType.UNKNOWN && !as.id().equals(h.type()) && !isA(as, RoomType.byId(h.type()))) {
            return tr("town_not_yet_reads", name, kind, Component.translatable("exile_commons.room." + as.id()));
        }
        return TownRooms.loaded(h.level(), town) ? tr("town_not_yet", name, kind) : tr("town_not_yet_unloaded", name, kind);
    }

    /** Whether {@code type} is {@code of} or one of its kinds (a smithy is a workshop). */
    private static boolean isA(RoomType type, RoomType of) {
        for (RoomType t = type; t != null; t = t.parent()) if (t == of) return true;
        return false;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("exile_commons.room_card." + key, args);
    }
}
