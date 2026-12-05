package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile.rules.names.Script;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;

/**
 * The Urun cut in the Grove of Einhar (docs/grove-of-einhar.md § Lore, docs/urun.md): the fourteen cant posts round
 * the wood and the boundary stone where the Wake Road leaves it. Their words, and those of the name stone, the grave,
 * the colliers' charm and Hodd's letter key, come from {@code data/exile_frontier/grove/inscriptions.json}, which tools/urun writes from
 * English so every line keeps Urun's grammar. Urun lines are cut in its own letters ({@link Script#URUN}).
 *
 * <p>A post goes only on open natural ground (soil under it, air above), so it never lands on the road, a ruin, the
 * hall's works or another piece of the Grove; a post with no such spot near its place is left out.
 */
final class GroveLore {
    private static final String FILE = "/data/exile_frontier/grove/inscriptions.json";
    private static final int CANTS = 14;
    /** The near cant, due in year 59 and left uncut, stands first past the door, east of the road. */
    private static final int NEAR = 3;
    private static final int[] RADII = {38, 44, 50, 32};
    private static final double[] SWAY = {0, 0.3, -0.3, 0.45, -0.45};
    /** The road and its ruins and earthworks: |x| up to this, south of the library. */
    private static final int ROAD = 14;
    /** The pieces EinharsGrove builds, as centres and how far to keep off them. */
    private static final int[][] KEEP_OFF = {
            {EinharsGrove.OAK_X + 1, EinharsGrove.OAK_Z + 1, 12},
            {EinharsGrove.LODGE_X + 3, EinharsGrove.LODGE_Z + 3, 9},
            {EinharsGrove.HEARTH_X, EinharsGrove.HEARTH_Z, 9},
            {EinharsGrove.STONE_X, EinharsGrove.STONE_Z, 4}};
    private static Map<String, List<Component>> lines;

    private GroveLore() {}

    /** The sign lines of one inscription, top to bottom (at most four), centred; Urun in its own letters. */
    static Component[] lines(String id) {
        List<Component> l = all().getOrDefault(id, List.of());
        Component[] out = new Component[4];
        int top = (4 - l.size()) / 2;
        for (int i = 0; i < 4; i++) {
            out[i] = i >= top && i - top < l.size() ? l.get(i - top) : Component.empty();
        }
        return out;
    }

    /**
     * A line as the inscription file says to cut it (docs/urun-script.md): {@code plain} in our letters, {@code loose}
     * in Urun's runes one per letter (the key), {@code bound} with each consonant and its vowel in one rune.
     */
    static Component cut(String line, String mode) {
        String runes = switch (mode) {
            case "loose" -> Script.URUN.loose(line);
            case "bound" -> Script.URUN.spell(line);
            default -> null;
        };
        return runes == null ? Component.literal(line)
                : Component.literal(runes).withStyle(s -> s.withFont(ResourceLocation.parse(Script.URUN.font())));
    }

    /** Puts the cant posts and the boundary stone; returns how many stood. */
    static int build(EinharsGrove g) {
        int built = 0;
        for (int i = 0; i < CANTS; i++) {
            int cant = (i + NEAR - 1) % CANTS + 1; // clockwise from the door, in the order the round cut them
            if (post(g, i, cant)) {
                built++;
            }
        }
        if (boundary(g)) {
            built++;
        }
        ExileFrontier.LOG.info("Grove of Einhar: {} of {} cant posts and the boundary stone cut in Urun", built, CANTS);
        return built;
    }

    /** A stripped-oak post two high in its cant's sector, its board facing the hall. */
    private static boolean post(EinharsGrove g, int sector, int cant) {
        for (int r : RADII) {
            for (double sway : SWAY) {
                double a = 2 * Math.PI * (sector + 0.5 + sway) / CANTS;
                int x = (int) Math.round(Math.sin(a) * r);
                int z = (int) Math.round(Math.cos(a) * r);
                Direction face = Math.abs(x) > Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST)
                        : (z > 0 ? Direction.NORTH : Direction.SOUTH);
                if (clear(x, z) && open(g, x, z, face)) {
                    int floor = Earthworks.bed(g.level, g.ox + x, g.oz + z);
                    g.b.set(g.ox + x, floor + 1, g.oz + z, Blocks.STRIPPED_OAK_LOG);
                    g.b.set(g.ox + x, floor + 2, g.oz + z, Blocks.STRIPPED_OAK_LOG);
                    g.sign(g.ox + x + face.getStepX(), floor + 2, g.oz + z + face.getStepZ(), face, lines("cant_" + cant));
                    return true;
                }
            }
        }
        return false;
    }

    /** A mossy stone on the road's verge where the order's wood ended, its face to the road. */
    private static boolean boundary(EinharsGrove g) {
        for (int z : new int[] {62, 60, 58}) {
            for (int x : new int[] {-WakeRoad.VERGE - 2, WakeRoad.VERGE + 2}) {
                Direction face = x < 0 ? Direction.EAST : Direction.WEST;
                if (open(g, x, z, face)) {
                    int floor = Earthworks.bed(g.level, g.ox + x, g.oz + z);
                    g.b.set(g.ox + x, floor + 1, g.oz + z, Blocks.MOSSY_STONE_BRICKS);
                    g.b.set(g.ox + x, floor + 2, g.oz + z, Blocks.MOSSY_STONE_BRICK_WALL);
                    g.sign(g.ox + x + face.getStepX(), floor + 1, g.oz + z + face.getStepZ(), face, lines("boundary"));
                    return true;
                }
            }
        }
        return false;
    }

    /** Clear of the road's corridor and of the Grove's other pieces. */
    private static boolean clear(int x, int z) {
        if (Math.abs(x) <= ROAD && z > WakeGround.SOUTH - 4) {
            return false;
        }
        for (int[] k : KEEP_OFF) {
            if ((x - k[0]) * (x - k[0]) + (z - k[1]) * (z - k[1]) < k[2] * k[2]) {
                return false;
            }
        }
        return true;
    }

    /** Soil underfoot, nothing built above it or where the board hangs, and no water. */
    private static boolean open(EinharsGrove g, int x, int z, Direction face) {
        int wx = g.ox + x;
        int wz = g.oz + z;
        if (g.wet(wx, wz)) {
            return false;
        }
        int floor = Earthworks.bed(g.level, wx, wz);
        if (!g.level.getBlockState(new BlockPos(wx, floor, wz)).is(BlockTags.DIRT)) {
            return false;
        }
        for (int y = floor + 1; y <= floor + 3; y++) {
            if (!g.level.getBlockState(new BlockPos(wx, y, wz)).canBeReplaced()) {
                return false;
            }
        }
        return g.level.getBlockState(new BlockPos(wx + face.getStepX(), floor + 2, wz + face.getStepZ())).canBeReplaced();
    }

    private static synchronized Map<String, List<Component>> all() {
        if (lines == null) {
            Map<String, List<Component>> out = new HashMap<>();
            try (InputStream in = GroveLore.class.getResourceAsStream(FILE)) {
                if (in == null) {
                    throw new IllegalStateException("missing " + FILE);
                }
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("inscriptions").entrySet()) {
                    JsonObject ins = e.getValue().getAsJsonObject();
                    JsonArray text = ins.getAsJsonArray("lines");
                    JsonArray script = ins.getAsJsonArray("script");
                    List<Component> l = new ArrayList<>();
                    for (int i = 0; i < text.size(); i++) {
                        String line = text.get(i).getAsString();
                        l.add(cut(line, script == null ? "plain" : script.get(i).getAsString()));
                    }
                    out.put(e.getKey(), List.copyOf(l));
                }
            } catch (Exception ex) {
                ExileFrontier.LOG.error("Grove of Einhar: could not read {}: {}", FILE, ex.toString());
            }
            lines = Map.copyOf(out);
        }
        return lines;
    }
}
