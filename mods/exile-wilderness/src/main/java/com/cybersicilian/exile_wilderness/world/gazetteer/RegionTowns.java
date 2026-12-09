package com.cybersicilian.exile_wilderness.world.gazetteer;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/**
 * The towns in a region, from whichever mod keeps towns. Exile Commons hands over its reader over IMC
 * ("region_towns"), so neither mod needs the other to build. The contract, in JDK types only:
 * {@code BiFunction<ServerPlayer, Predicate<BlockPos>, List<Map<String, Object>>>}: for the asking player, every town
 * whose centre passes the test, one map per town with the keys of {@link Town#from}. This class turns those maps into
 * typed rows at the border and drops any it can't read, so a changed sender can only lose rows, never crash the atlas.
 * Without a sender, a region has no towns. A second reader ("towns", {@code Function<MinecraftServer, List<Map<String,
 * Object>>>}) lists every founded town with no player asking, for the world map ({@link Founded#from}).
 */
public final class RegionTowns {
    private static volatile BiFunction<ServerPlayer, Predicate<BlockPos>, List<Map<String, Object>>> reader;
    private static volatile Function<MinecraftServer, List<Map<String, Object>>> lister;

    private RegionTowns() {
    }

    /**
     * One town as the gazetteer shows it. Figures are as of the town's last daily step.
     *
     * @param wealth     its treasury, already written in coins by the sender
     * @param foodDays   days of food in its stock at its people's use
     * @param mood       its people's average mood, 0 to 100
     * @param standing   the asking player's standing with its people, -100 to 100
     * @param acquainted whether the sender knows the player has dealt with it (an account, a standing)
     * @param bans       for a smuggler with the Contraband line, the grades of goods it bans ("grave", "vice",
     *                   comma-joined); empty when it bans none or the player can't read it (#2720)
     * @param fencePays  what its fence pays for those, in percent of their honest price; 0 without a fence
     */
    public record Town(String name, String tier, int population, String wealth, double foodDays, double mood,
                       double standing, boolean acquainted, int x, int z, String bans, int fencePays) {
        /**
         * Reads one sender row. Keys: name, tier (String); population, x, z (Number); wealth (String); food_days,
         * mood, standing (Number); acquainted (Boolean); optional bans (String) and fence_pays (Number). Null when a
         * required key is missing or of the wrong type.
         */
        static Town from(Map<String, Object> row) {
            if (row.get("name") instanceof String name && row.get("tier") instanceof String tier
                    && row.get("population") instanceof Number pop && row.get("wealth") instanceof String wealth
                    && row.get("food_days") instanceof Number food && row.get("mood") instanceof Number mood
                    && row.get("standing") instanceof Number standing
                    && row.get("acquainted") instanceof Boolean acquainted
                    && row.get("x") instanceof Number x && row.get("z") instanceof Number z) {
                return new Town(name, tier, pop.intValue(), wealth, food.doubleValue(), mood.doubleValue(),
                        standing.doubleValue(), acquainted, x.intValue(), z.intValue(),
                        row.get("bans") instanceof String bans ? bans : "",
                        row.get("fence_pays") instanceof Number pays ? pays.intValue() : 0);
            }
            return null;
        }
    }

    /** A town that has been founded, wherever it is: name, tier, population, dimension and its centre. */
    public record Founded(String name, String tier, int population, String dimension, int x, int z) {
        /** Reads one sender row (name, tier, dimension: String; population, x, z: Number); null when it can't. */
        static Founded from(Map<String, Object> row) {
            if (row.get("name") instanceof String name && row.get("tier") instanceof String tier
                    && row.get("dimension") instanceof String dimension && row.get("population") instanceof Number pop
                    && row.get("x") instanceof Number x && row.get("z") instanceof Number z) {
                return new Founded(name, tier, pop.intValue(), dimension, x.intValue(), z.intValue());
            }
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static void onImc(InterModProcessEvent event) {
        event.getIMCStream("region_towns"::equals).forEach(m -> {
            if (m.messageSupplier().get() instanceof BiFunction<?, ?, ?> f) {
                reader = (BiFunction<ServerPlayer, Predicate<BlockPos>, List<Map<String, Object>>>) f;
                ExileWilderness.LOGGER.info("Gazetteer: towns come from {}", m.senderModId());
            }
        });
        event.getIMCStream("towns"::equals).forEach(m -> {
            if (m.messageSupplier().get() instanceof Function<?, ?> f) {
                lister = (Function<MinecraftServer, List<Map<String, Object>>>) f;
            }
        });
    }

    /** Every founded town in every dimension; none without a sender. Call on the server thread. */
    public static List<Founded> founded(MinecraftServer server) {
        var f = lister;
        if (f == null) {
            return List.of();
        }
        List<Founded> out = new ArrayList<>();
        try {
            for (Map<String, Object> row : f.apply(server)) {
                Founded t = Founded.from(row);
                if (t != null) {
                    out.add(t);
                }
            }
        } catch (RuntimeException e) {
            ExileWilderness.LOGGER.warn("Gazetteer: the town lister failed", e);
        }
        return out;
    }

    /** The towns whose centres pass the test, for this player. Call on the server thread. */
    static List<Town> in(ServerPlayer player, Predicate<BlockPos> inRegion) {
        var f = reader;
        if (f == null) {
            return List.of();
        }
        List<Town> out = new ArrayList<>();
        try {
            for (Map<String, Object> row : f.apply(player, inRegion)) {
                Town t = Town.from(row);
                if (t != null) {
                    out.add(t);
                }
            }
        } catch (RuntimeException e) {
            ExileWilderness.LOGGER.warn("Gazetteer: the town reader failed", e);
        }
        return out;
    }
}
