package com.cybersicilian.exile_commons.resident;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * What each specialist needs before it moves into a town. The daily step asks {@link #next} who arrives; the Census
 * Board asks {@link #waiting} who hasn't and why. Both read the same checks, so the board can't disagree with the rule.
 */
public final class SpecialistArrivals {
    /** How far from the town centre a specialist's work block counts. */
    static final int WORK_REACH = 8;
    static final int WORK_REACH_Y = 4;
    /** Items named in a "holding" need before the line says "and others". */
    static final int ITEMS_NAMED = 3;

    private static BiPredicate<ServerLevel, String> flags = (level, flag) -> false;
    private static final Map<String, Kind> KINDS = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * An arrival kind a content mod answers for one town (Exile Legends' {@code faction}: friendly standing, #1281),
     * so a specialist can wait on something Commons knows nothing about. Its need is shown on the Census Board.
     */
    @FunctionalInterface
    public interface Kind {
        Need need(ServerLevel level, SettlementData.Town town, ResidentDefinition.Arrival arrival);
    }

    /** One thing a specialist waits for, written for the player, and whether the town has it. */
    public record Need(Component text, boolean met) {
    }

    /** A specialist not living in the town yet, with every need it has. */
    public record Waiting(ResourceLocation id, ResidentDefinition definition, List<Need> needs) {
        public boolean ready() {
            return needs.stream().allMatch(Need::met);
        }
    }

    private SpecialistArrivals() {
    }

    /** Lets a content mod answer progression flags ("boss/foundry_keeper") without Commons depending on it; returns the one it replaced. */
    public static BiPredicate<ServerLevel, String> setFlagPredicate(BiPredicate<ServerLevel, String> predicate) {
        BiPredicate<ServerLevel, String> was = flags;
        flags = Objects.requireNonNull(predicate);
        return was;   // so a GameTest can put it back
    }

    /** Lets a content mod answer the arrival kind {@code kind} ({@code "arrival": {"kind": kind, ...}}). */
    public static void registerKind(String kind, Kind answer) {
        KINDS.put(Objects.requireNonNull(kind), Objects.requireNonNull(answer));
    }

    /** Is a progression flag set in this world (a boss fallen, a captive freed), by Commons or a content mod? */
    public static boolean flag(ServerLevel level, String flag) {
        return com.cybersicilian.exile_commons.world.BossKills.flag(level, flag) || flags.test(level, flag);
    }

    /** The first specialist, in arrival order, whose every need is met; empty while the town centre is unloaded. */
    public static Optional<String> next(ServerLevel level, SettlementData.Town town) {
        if (!level.hasChunkAt(town.center)) return Optional.empty();
        return waiting(level, town).stream().filter(Waiting::ready).map(w -> w.id().toString()).findFirst();
    }

    /** Every specialist not living in the town, in arrival order. */
    public static List<Waiting> waiting(ServerLevel level, SettlementData.Town town) {
        List<Waiting> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ResidentDefinition> entry : ResidentDefinitions.inArrivalOrder()) {
            String id = entry.getKey().toString();
            if (town.settlement.people.stream().anyMatch(p -> id.equals(p.specialist))) continue;
            out.add(new Waiting(entry.getKey(), entry.getValue(), needs(level, town, entry.getKey(), entry.getValue())));
        }
        return out;
    }

    /**
     * A rescued resident's trade, once they are freed, comes to any other town only on about one day in this many
     * that it is otherwise ready (Ian, 2026-12-06: "those become professions that seldom show up in other settlements
     * as well"). The rescued one themselves never comes by the daily step: they lodge until placed ({@link Lodgings}).
     */
    static final int SELDOM = 30;

    /** Is today one of the town's rare days for this rescued trade? The same answer all day, on the board too. */
    static boolean seldomDay(SettlementData.Town town, ResourceLocation id) {
        long seed = town.settlement.id.getLeastSignificantBits() ^ (31L * id.hashCode()) ^ (0x9E3779B97F4A7C15L * town.settlement.day);
        return net.minecraft.util.RandomSource.create(seed).nextInt(SELDOM) == 0;
    }

    static List<Need> needs(ServerLevel level, SettlementData.Town town, ResourceLocation id, ResidentDefinition def) {
        List<Need> needs = new ArrayList<>();
        if (Lodgings.rescued(def) && Lodgings.freed(level, def)) {
            needs.add(new Need(Component.translatable("exile_commons.arrival.seldom"), seldomDay(town, id)));
        }
        long back = town.specialistReturnDay.getOrDefault(id.toString(), 0L);
        if (back > town.settlement.day) {
            needs.add(new Need(Component.translatable("exile_commons.arrival.away", back - town.settlement.day), false));
        }
        arrival(level, town, def.arrival()).ifPresent(needs::add);
        for (ResourceLocation other : def.arrival().with()) {
            ResidentDefinition them = ResidentDefinitions.get(other);
            Component name = them == null ? Component.literal(other.getPath()) : Component.literal(them.name());
            needs.add(new Need(Component.translatable("exile_commons.arrival.with", name),
                    town.settlement.people.stream().anyMatch(p -> other.toString().equals(p.specialist))));
        }
        def.workBlock().ifPresent(block -> needs.add(new Need(
                Component.translatable("exile_commons.arrival.work_block", BuiltInRegistries.BLOCK.get(block).getName()),
                hasBlockNear(level, town.center, block))));
        if (!def.room().equals("bedroom")) {
            RoomType room = RoomType.byId(def.room());
            needs.add(new Need(Component.translatable("exile_commons.arrival.room",
                    Component.translatableWithFallback("exile_commons.room." + def.room(), def.room())),
                    room != null && town.settlement.rooms.getOrDefault(room, 0) > 0));
        }
        return needs;
    }

    private static Optional<Need> arrival(ServerLevel level, SettlementData.Town town, ResidentDefinition.Arrival arrival) {
        return switch (arrival.type()) {
            case "always" -> Optional.empty();
            case "flag" -> Optional.of(arrival.flag()
                    .map(flag -> new Need(Component.translatableWithFallback(
                            "exile_commons.arrival.flag." + flag.replace('/', '.').replace(':', '.'), flag), flag(level, flag)))
                    .orElseGet(() -> new Need(Component.translatable("exile_commons.arrival.unknown", "flag"), false)));
            case "player_has_item", "holding" -> Optional.of(new Need(
                    Component.translatable("exile_commons.arrival.holding", itemNames(arrival.items())),
                    someoneHolds(level, town, arrival.items())));
            default -> Optional.of(KINDS.containsKey(arrival.type()) ? KINDS.get(arrival.type()).need(level, town, arrival)
                    : new Need(Component.translatable("exile_commons.arrival.unknown", arrival.type()), false));
        };
    }

    private static boolean someoneHolds(ServerLevel level, SettlementData.Town town, List<ResourceLocation> items) {
        return level.getServer().getPlayerList().getPlayers().stream().anyMatch(player ->
                player.serverLevel() == level && town.contains(level, player.blockPosition())
                        && player.getInventory().hasAnyMatching(stack ->
                        items.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()))));
    }

    static Component itemNames(List<ResourceLocation> items) {
        MutableComponent out = Component.empty();
        int named = Math.min(ITEMS_NAMED, items.size());
        for (int i = 0; i < named; i++) {
            if (i > 0) out.append(Component.translatable(i == named - 1 && named == items.size()
                    ? "exile_commons.arrival.or" : "exile_commons.arrival.comma"));
            out.append(BuiltInRegistries.ITEM.get(items.get(i)).getDescription());
        }
        if (items.size() > named) out.append(Component.translatable("exile_commons.arrival.and_others"));
        return out;
    }

    // The ledger stores a count of bedrooms, not their positions, so look only at loaded blocks near the centre.
    private static boolean hasBlockNear(ServerLevel level, BlockPos center, ResourceLocation wanted) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-WORK_REACH, -WORK_REACH_Y, -WORK_REACH),
                center.offset(WORK_REACH, WORK_REACH_Y, WORK_REACH))) {
            if (level.hasChunkAt(pos) && BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(wanted)) {
                return true;
            }
        }
        return false;
    }
}
