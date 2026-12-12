package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Annal pre-history's seats and roads for one world (#3197, #3194): which planet-plan regions were settled, where
 * each region's seat stands and how its history ended, and which neighbouring living seats a road joins. Annal writes
 * them as {@code annal-seats 1} text ({@code cargo run --release -p annal-history --example seats -- SEED [YEARS]}):
 * a header line, then {@code seat region x z fate people} lines (fate {@code none}, {@code ruin} or {@code living};
 * x and z are block coordinates on the region's own cells, not checked for water) and {@code road a b} lines between
 * regions.
 *
 * <p>A world reads its own file, {@code <world>/annal/seats.txt}, else the pack's for its seed,
 * {@code config/exile_command/annal-seats-<seed>.txt}; with neither, history stays {@link SiteHistory#NONE}. Loaded, it
 * is installed as the {@link SiteHistory} worldgen reads: a settlement start within {@link #REACH} blocks of a seat
 * reads that seat's fate. Roads go to Commons through {@code compat/HistoryRoads}.
 */
public final class AnnalSeats {
    public static final String HEADER = "annal-seats 1";
    /** A start this near a seat (blocks, about half a region of the overworld's ~400) reads the seat's fate. */
    static final int REACH = 128;
    private static final int BUCKET = 256;
    private static volatile AnnalSeats loaded;

    /** Lazy holder so plain JUnit tests ({@code AnnalSeatsTest}) can call {@link #parse} without slf4j on the classpath (#3213). */
    private static final class Log {
        static final Logger IT = LoggerFactory.getLogger(ExileCommand.MODID + "/annal");
    }

    /** How a region's history ended. */
    public enum Fate {
        NONE, RUIN, LIVING;

        SiteHistory.Mark mark() {
            return switch (this) {
                case NONE -> SiteHistory.Mark.NONE;
                case RUIN -> SiteHistory.Mark.RUIN;
                case LIVING -> SiteHistory.Mark.LIVING;
            };
        }
    }

    /** A region's seat: where it stands, how its history ended and how many lived there at the end. */
    public record Seat(int region, int x, int z, Fate fate, long people) {
    }

    /** A road the history laid between two neighbouring living regions. */
    public record Road(int a, int b) {
    }

    private final Map<Integer, Seat> byRegion;
    private final List<Road> roads;
    private final Map<Long, List<Seat>> grid = new HashMap<>();

    AnnalSeats(Map<Integer, Seat> byRegion, List<Road> roads) {
        this.byRegion = Map.copyOf(byRegion);
        this.roads = List.copyOf(roads);
        for (Seat s : byRegion.values()) {
            if (s.fate() != Fate.NONE) grid.computeIfAbsent(cell(Math.floorDiv(s.x(), BUCKET), Math.floorDiv(s.z(), BUCKET)), k -> new ArrayList<>()).add(s);
        }
    }

    /** Reads {@code annal-seats 1} text; a malformed line is an error naming it. */
    public static AnnalSeats parse(String text) {
        String[] lines = text.split("\\R");
        if (lines.length == 0 || !lines[0].trim().equals(HEADER)) throw new IllegalArgumentException("not " + HEADER);
        Map<Integer, Seat> seats = new HashMap<>();
        List<Road> roads = new ArrayList<>();
        for (int n = 1; n < lines.length; n++) {
            String line = lines[n].trim();
            if (line.isEmpty()) continue;
            String[] w = line.split("\\s+");
            boolean seat = w[0].equals("seat") && w.length == 6, road = w[0].equals("road") && w.length == 3;
            if (!seat && !road) throw new IllegalArgumentException("line " + (n + 1) + ": " + line);
            try {
                if (seat) {
                    Seat s = new Seat(Integer.parseInt(w[1]), Integer.parseInt(w[2]), Integer.parseInt(w[3]),
                            Fate.valueOf(w[4].toUpperCase(Locale.ROOT)), Long.parseLong(w[5]));
                    seats.put(s.region(), s);
                } else {
                    roads.add(new Road(Integer.parseInt(w[1]), Integer.parseInt(w[2])));
                }
            } catch (IllegalArgumentException e) { // a bad number or fate
                throw new IllegalArgumentException("line " + (n + 1) + ": " + line, e);
            }
        }
        return new AnnalSeats(seats, roads);
    }

    public Optional<Seat> seat(int region) {
        return Optional.ofNullable(byRegion.get(region));
    }

    public List<Road> roads() {
        return roads;
    }

    /** The settled seat (living or ruin) nearest block ({@code x}, {@code z}) within {@code reach}, if any. */
    public Optional<Seat> near(int x, int z, int reach) {
        Seat best = null;
        long bestD = (long) reach * reach;
        int bx = Math.floorDiv(x, BUCKET), bz = Math.floorDiv(z, BUCKET), span = reach / BUCKET + 1;
        for (int i = bx - span; i <= bx + span; i++) {
            for (int j = bz - span; j <= bz + span; j++) {
                for (Seat s : grid.getOrDefault(cell(i, j), List.of())) {
                    long dx = s.x() - x, dz = s.z() - z, d = dx * dx + dz * dz;
                    if (d <= bestD) {
                        bestD = d;
                        best = s;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** These seats as the history worldgen reads: a start within {@link #REACH} of a seat takes its fate. */
    public SiteHistory history() {
        return (seed, x, z) -> near(x, z, REACH).map(s -> s.fate().mark()).orElse(SiteHistory.Mark.NONE);
    }

    private static long cell(int i, int j) {
        return ((long) i << 32) ^ (j & 0xFFFFFFFFL);
    }

    /** The seats of the world now open, if it has any. */
    public static Optional<AnnalSeats> loaded() {
        return Optional.ofNullable(loaded);
    }

    /** Reads the world's seats, or the pack's for its seed, and installs them as worldgen's history. */
    public static void load(MinecraftServer server) {
        long seed = server.getWorldData().worldGenOptions().seed();
        List<Path> tried = List.of(server.getWorldPath(LevelResource.ROOT).resolve("annal").resolve("seats.txt"),
                FMLPaths.CONFIGDIR.get().resolve(ExileCommand.MODID).resolve("annal-seats-" + seed + ".txt"));
        for (Path p : tried) {
            if (!Files.isRegularFile(p)) continue;
            try {
                AnnalSeats seats = parse(Files.readString(p));
                loaded = seats;
                SiteHistory.install(seats.history());
                long living = seats.byRegion.values().stream().filter(s -> s.fate() == Fate.LIVING).count();
                Log.IT.info("Annal seats from {}: {} regions, {} living, {} roads", p, seats.byRegion.size(), living, seats.roads.size());
                return;
            } catch (IOException | IllegalArgumentException e) {
                Log.IT.error("Annal seats in {} could not be read; settlements place without history", p, e);
            }
        }
        Log.IT.info("No Annal seats for seed {} (looked in {}); settlements place without history", seed, tried);
        unload();
    }

    /** Forgets the seats when the world closes. */
    public static void unload() {
        loaded = null;
        SiteHistory.install(SiteHistory.NONE);
    }
}
