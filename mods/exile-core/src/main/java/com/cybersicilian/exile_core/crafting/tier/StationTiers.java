package com.cybersicilian.exile_core.crafting.tier;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import net.minecraft.server.level.ServerLevel;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile.rules.station.StationTier;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * The tier a station stands at now (docs/crafting-stations.md): its family's ladder ({@link StationLadders}), its
 * block, the parts touching it (a workshop scan of the ladder's domain: the multiblock) and its workroom
 * ({@link Workrooms}). Read on the server when the station is used; a reading is kept for {@value #KEEP_TICKS} ticks so
 * a run of clicks scans once.
 */
public final class StationTiers {
    public static final java.util.Set<String> TRAY_UPGRADE_KINDS = java.util.Set.of("speed", "capacity", "extender");
    static final int KEEP_TICKS = 40;
    /** The part kind a formed machine beside a station counts as: {@code formed:<multiblock id>} (#2396). */
    public static final String FORMED = "formed:";
    /**
     * The part kind of the open sky over a station (the observatory, Arcana tier 4, #2904): full sky light just above it,
     * so a glass roof or skylight counts and a stone or wooden one doesn't. Any ladder may name it.
     */
    public static final String OPEN_SKY = "open_sky";

    /**
     * A station's reading: its ladder, the highest tier its block can reach, the tier its room carries now, and the
     * machine upgrades standing against the station block (#2406; the room grows, so only the station is the footprint).
     */
    public record Standing(StationLadder ladder, int blockRank, int built, boolean workroom, UpgradeStats upgrades) {
        public StationTier tier() { return ladder.tier(built); }

        /** Strokes a set of {@code units} takes here: capacity upgrades raise the units a stroke works, speed cuts strokes. */
        public int strokes(int units) {
            int per = Math.max(1, (int) Math.floor(tier().unitsPerStroke() * upgrades.capacity()));
            return upgrades.ticks(Math.max(1, (units + per - 1) / per));
        }

        /** The tier {@code player} works it at: no higher than their act allows (creative: as built). */
        public int usable(ServerPlayer player) {
            return player.getAbilities().instabuild ? built : ladder.usable(built, Acts.of(player));
        }

        /** {@code player}'s level in the skill of the tier they work it at. */
        public int skillLevel(ServerPlayer player) {
            return com.cybersicilian.exile_core.skills.Teaching.level(player,ladder.tier(usable(player)).skill());
        }

        /**
         * The highest grade, on a scale of 0 to {@code max}, that work {@code player} does here is stamped at (a dish's,
         * #2129): the rank of the grade of the tier they work it at (Plain 1, Fine 2, Superior 3); the top tier lifts it.
         */
        public int gradeCap(ServerPlayer player, int max) {
            int rank = usable(player);
            return rank >= ladder.top() ? max : Math.min(max, ladder.tier(rank).grade().ordinal());
        }
    }

    /** {@link Standing#gradeCap} for the station at {@code pos}, or {@code max} off a ladder. */
    public static int gradeCap(Level level, BlockPos pos, ResourceLocation station, ServerPlayer player, int max) {
        return at(level, pos, station).map(s -> s.gradeCap(player, max)).orElse(max);
    }

    private record Kept(long at, Optional<Standing> standing) {}

    private static final Map<Level, Map<BlockPos, Kept>> KEPT = java.util.Collections.synchronizedMap(new WeakHashMap<>());

    private StationTiers() {}

    /** The standing of the station at {@code pos} whose station id is {@code station}; empty when no ladder has it. */
    public static Optional<Standing> at(Level level, BlockPos pos, ResourceLocation station) {
        Map<BlockPos, Kept> here = KEPT.computeIfAbsent(level, l -> new ConcurrentHashMap<>());
        Kept k = here.get(pos);
        long now = level.getGameTime();
        if (k != null && now - k.at() < KEEP_TICKS) return k.standing();
        Optional<Standing> read = read(level, pos, station);
        here.put(pos.immutable(), new Kept(now, read));
        return read;
    }

    /** Drops the kept reading (the station changed: upgraded, broken). */
    public static void forget(Level level, BlockPos pos) {
        Map<BlockPos, Kept> here = KEPT.get(level);
        if (here != null) here.remove(pos);
    }

    static Optional<Standing> read(Level level, BlockPos pos, ResourceLocation station) {
        Optional<StationLadder> found = StationLadders.INSTANCE.forStation(station);
        if (found.isEmpty()) return Optional.empty();
        StationLadder ladder = found.get();
        int blockRank = ladder.blockRank(station.toString());
        boolean workroom = blockRank > 1 && Workrooms.dedicated(level, pos, ladder.family());
        java.util.Set<String> kinds = kinds(level, pos, ladder);
        int built = ladder.built(blockRank, kinds, workroom);
        // Only trays spend strokes. Timed workshop batches read their own table and smoke costs.
        StationKind kind = StationKind.of(station);
        UpgradeStats ups = level instanceof ServerLevel sl && kind != null && kind.tray()
                ? MachineUpgrades.read(sl, java.util.List.of(pos), MachineUpgrades.DEFAULT_SLOTS,
                        ladder.tier(built).act(), TRAY_UPGRADE_KINDS::contains).stats()
                : UpgradeStats.NONE;
        return Optional.of(new Standing(ladder, blockRank, built, workroom, ups));
    }

    /**
     * The part kinds touching the station at {@code pos}: its room's, by a workshop scan of the ladder's domain, the
     * formed machines beside it, and {@link #OPEN_SKY} when the sky is open over it. What a tier's {@code parts} are checked against (the station panel names the missing).
     */
    public static java.util.Set<String> kinds(Level level, BlockPos pos, StationLadder ladder) {
        Workshop.Layout room = WorkshopScanner.room(level, pos, ladder.domain());
        java.util.Set<String> kinds = new java.util.HashSet<>(room.kinds());
        kinds.addAll(formedBeside(level, pos));
        if (level.canSeeSky(pos.above())) kinds.add(OPEN_SKY);
        for (int r = 1; r <= ladder.top(); r++) {
            for (String part : ladder.tier(r).parts()) if (counted(room, part)) kinds.add(part);
        }
        return kinds;
    }

    /**
     * A part written {@code <kind>/<n>} (say {@code metal_cauldron/3}, three iron cauldrons;
     * #2134) stands when the room holds {@code n} blocks of that kind. A kind tag never holds a slash, so it can't clash.
     */
    static boolean counted(Workshop.Layout room, String part) {
        int slash = part.lastIndexOf('/');
        if (slash <= 0 || part.startsWith(FORMED)) return false;
        int want;
        try {
            want = Integer.parseInt(part.substring(slash + 1));
        } catch (NumberFormatException e) {
            return false;
        }
        String kind = part.substring(0, slash);
        return room.blocks().values().stream().filter(k -> k.contains(kind)).count() >= want;
    }

    /** The formed machines the station at {@code pos} stands in or touches (a block away, corners too), as part kinds. */
    static java.util.Set<String> formedBeside(Level level, BlockPos pos) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            com.cybersicilian.exile_core.multiblock.form.FormedParts.master(level, p)
                    .ifPresent(m -> out.add(FORMED + m.definition()));
        }
        return out;
    }
}
