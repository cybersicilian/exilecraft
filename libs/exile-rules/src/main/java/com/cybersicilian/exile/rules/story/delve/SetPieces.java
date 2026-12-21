package com.cybersicilian.exile.rules.story.delve;

import com.cybersicilian.exile.rules.realm.calc.Dice;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.SetPiece.Fit;
import com.cybersicilian.exile.rules.story.delve.SetPiece.Option;
import com.cybersicilian.exile.rules.story.delve.SetPiece.Placement;
import com.cybersicilian.exile.rules.story.delve.SetPiece.Variant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Deterministic matcher and transformer for delve set pieces (#3241, docs/progression/design-calls-endgame-1211.md):
 * picks matching hand-drawn pieces per room from a library, rotates/mirrors them, applies {@code vary:} rules
 * (SUBST/NSUBST/SHUFFLE), and positions them strictly inside the room's box. Pure: seeded by {@code (worldSeed, site,
 * depth, room)} via {@link Dice#hash}.
 */
public final class SetPieces {
    private static final int SALT = 0x5E79;

    private SetPieces() {}

    /**
     * Selects at most one fitting set piece per room of {@code boxes}. A room with no fitting piece stays a plain box.
     */
    public static List<Placement> match(Delve delve, List<Box> boxes, List<SetPiece> library,
                                        long worldSeed, int depth, Set<String> activeOmens) {
        if (library == null || library.isEmpty() || boxes.isEmpty()) return List.of();
        int site = delve.site().id().v();
        Set<String> usedOnce = new HashSet<>();
        List<Placement> placed = new ArrayList<>();

        for (Box box : boxes) {
            Delve.Room room = delve.room(box.room()).orElse(null);
            if (room == null) continue;
            int boxW = box.max().x() - box.min().x() + 1;
            int boxH = box.max().y() - box.min().y() + 1;
            int boxL = box.max().z() - box.min().z() + 1;

            List<Candidate> fits = new ArrayList<>();
            int totalWeight = 0;
            for (SetPiece piece : library) {
                if (piece.once() && usedOnce.contains(piece.name())) continue;
                if (!piece.tags().matches(delve, room, activeOmens)) continue;
                if (piece.height() > boxH) continue;
                List<Orientation> orientations = fittingOrientations(piece, boxW, boxL);
                if (orientations.isEmpty()) continue;
                fits.add(new Candidate(piece, orientations));
                totalWeight += piece.weight();
            }
            if (fits.isEmpty() || totalWeight <= 0) continue;

            long roomSeed = Dice.hash(worldSeed, site, Math.max(0, depth) * 1009 + room.id(), SALT);
            int pick = (int) Math.floorMod(roomSeed, totalWeight);
            int cursor = 0;
            Candidate chosen = fits.get(fits.size() - 1);
            for (Candidate c : fits) {
                cursor += c.piece.weight();
                if (pick < cursor) {
                    chosen = c;
                    break;
                }
            }

            long orientSeed = Dice.hash(roomSeed, room.id(), 1, SALT);
            Orientation orient = chosen.orientations.get((int) Math.floorMod(orientSeed, chosen.orientations.size()));
            List<List<String>> resolved = transform(chosen.piece, orient.rotation, orient.mirrored,
                    Dice.hash(roomSeed, room.id(), 2, SALT));

            int pw = resolved.get(0).get(0).length();
            int pl = resolved.get(0).size();
            int x0 = box.min().x() + (boxW - pw) / 2;
            int y0 = box.min().y();
            int z0 = switch (chosen.piece.fit()) {
                case EDGE -> box.max().z() - pl + 1;
                case WHOLE -> box.min().z();
                case ROOM -> box.min().z() + (boxL - pl) / 2;
            };
            // Clamp strictly within box bounds
            x0 = Math.max(box.min().x(), Math.min(box.max().x() - pw + 1, x0));
            z0 = Math.max(box.min().z(), Math.min(box.max().z() - pl + 1, z0));

            if (chosen.piece.once()) usedOnce.add(chosen.piece.name());
            placed.add(new Placement(chosen.piece.name(), room.id(), x0, y0, z0,
                    orient.rotation, orient.mirrored, resolved));
        }
        return List.copyOf(placed);
    }

    /** Move existing history contents onto compatible role glyphs; glyphs never create contents. */
    public static List<DelveLayout.Thing> anchorContents(Delve delve, DelveLayout base, List<Placement> pieces) {
        List<DelveLayout.Thing> result = new ArrayList<>(base.things());
        Set<DelveLayout.Cell> occupied = new HashSet<>();
        occupied.add(base.entrance());
        for (DelveLayout.Thing thing : result) occupied.add(thing.at());
        for (DelveLayout.Corridor corridor : base.corridors()) {
            for (DelveLayout.Cell cell : corridor.path()) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    occupied.add(new DelveLayout.Cell(cell.x() + dx, cell.y(), cell.z() + dz));
            }
        }
        for (Placement piece : pieces) {
            Delve.Room room = delve.room(piece.room()).orElseThrow();
            Set<Integer> assigned = new HashSet<>();
            List<String> rows = piece.layers().get(0);
            for (int z = 0; z < rows.size(); z++) for (int x = 0; x < rows.get(z).length(); x++) {
                char glyph = rows.get(z).charAt(x);
                DelveLayout.Cell at = new DelveLayout.Cell(piece.x0() + x, piece.y0(), piece.z0() + z);
                if (occupied.contains(at)) continue;
                for (int i = 0; i < result.size(); i++) {
                    DelveLayout.Thing thing = result.get(i);
                    if (thing.room() != room.id() || assigned.contains(thing.index())
                            || !roleMatches(glyph, room.contents().get(thing.index()))) continue;
                    occupied.remove(thing.at());
                    occupied.add(at);
                    result.set(i, new DelveLayout.Thing(thing.room(), thing.index(), at));
                    assigned.add(thing.index());
                    break;
                }
            }
        }
        return List.copyOf(result);
    }

    private static boolean roleMatches(char glyph, Delve.Content content) {
        return switch (glyph) {
            case 'g' -> content instanceof Delve.Content.Grave;
            case 'h' -> content instanceof Delve.Content.Lost;
            case 'b' -> content instanceof Delve.Content.Lair;
            case 't' -> content instanceof Delve.Content.Telling;
            default -> false;
        };
    }

    /** Applies rotation, optional horizontal mirror, and all {@code vary:} rules deterministically. */
    public static List<List<String>> transform(SetPiece piece, int rotation, boolean mirrored, long seed) {
        int layersCount = piece.height();
        List<char[][]> grids = new ArrayList<>(layersCount);
        for (int y = 0; y < layersCount; y++) {
            grids.add(orientLayer(piece.layers().get(y), rotation, mirrored));
        }

        int varIdx = 0;
        for (Variant v : piece.variants()) {
            varIdx++;
            switch (v.kind()) {
                case SHUFFLE -> applyShuffle(grids, v.pool(), Dice.hash(seed, varIdx, 11, SALT));
                case SUBST -> applySubst(grids, v.glyph(), v.options(), Dice.hash(seed, varIdx, 22, SALT));
                case NSUBST -> applyNSubst(grids, v.glyph(), v.count(), v.options(), Dice.hash(seed, varIdx, 33, SALT));
            }
        }

        List<List<String>> out = new ArrayList<>(layersCount);
        for (char[][] g : grids) {
            List<String> rows = new ArrayList<>(g.length);
            for (char[] row : g) rows.add(new String(row));
            out.add(rows);
        }
        return out;
    }

    private static char[][] orientLayer(List<String> rows, int rotation, boolean mirrored) {
        int srcL = rows.size();
        int srcW = rows.get(0).length();
        char[][] tmp = new char[srcL][srcW];
        for (int z = 0; z < srcL; z++) {
            String row = rows.get(z);
            for (int x = 0; x < srcW; x++) {
                int sx = mirrored ? (srcW - 1 - x) : x;
                tmp[z][x] = row.charAt(sx);
            }
        }
        return switch (Math.floorMod(rotation, 360)) {
            case 90 -> {
                char[][] r = new char[srcW][srcL];
                for (int z = 0; z < srcL; z++) {
                    for (int x = 0; x < srcW; x++) r[x][srcL - 1 - z] = tmp[z][x];
                }
                yield r;
            }
            case 180 -> {
                char[][] r = new char[srcL][srcW];
                for (int z = 0; z < srcL; z++) {
                    for (int x = 0; x < srcW; x++) r[srcL - 1 - z][srcW - 1 - x] = tmp[z][x];
                }
                yield r;
            }
            case 270 -> {
                char[][] r = new char[srcW][srcL];
                for (int z = 0; z < srcL; z++) {
                    for (int x = 0; x < srcW; x++) r[srcW - 1 - x][z] = tmp[z][x];
                }
                yield r;
            }
            default -> tmp;
        };
    }

    private static void applyShuffle(List<char[][]> grids, String pool, long seed) {
        char[] orig = pool.toCharArray();
        char[] perm = pool.toCharArray();
        for (int i = perm.length - 1; i > 0; i--) {
            int j = (int) Math.floorMod(Dice.hash(seed, i, perm.length, SALT), i + 1);
            char t = perm[i];
            perm[i] = perm[j];
            perm[j] = t;
        }
        Map<Character, Character> map = new HashMap<>();
        for (int i = 0; i < orig.length; i++) map.put(orig[i], perm[i]);
        for (char[][] g : grids) {
            for (int z = 0; z < g.length; z++) {
                for (int x = 0; x < g[z].length; x++) {
                    Character rep = map.get(g[z][x]);
                    if (rep != null) g[z][x] = rep;
                }
            }
        }
    }

    private static void applySubst(List<char[][]> grids, char target, List<Option> options, long seed) {
        int total = 0;
        for (Option o : options) total += o.weight();
        if (total <= 0) return;
        for (int y = 0; y < grids.size(); y++) {
            char[][] g = grids.get(y);
            for (int z = 0; z < g.length; z++) {
                for (int x = 0; x < g[z].length; x++) {
                    if (g[z][x] != target) continue;
                    int pick = (int) Math.floorMod(Dice.hash(seed, (y * 1024 + z) * 1024 + x, target, SALT), total);
                    g[z][x] = pickOption(options, pick);
                }
            }
        }
    }

    private static void applyNSubst(List<char[][]> grids, char target, int count, List<Option> options, long seed) {
        List<int[]> spots = new ArrayList<>();
        for (int y = 0; y < grids.size(); y++) {
            char[][] g = grids.get(y);
            for (int z = 0; z < g.length; z++) {
                for (int x = 0; x < g[z].length; x++) {
                    if (g[z][x] == target) spots.add(new int[]{y, z, x});
                }
            }
        }
        // Deterministic Fisher-Yates shuffle of matching cells
        for (int i = spots.size() - 1; i > 0; i--) {
            int j = (int) Math.floorMod(Dice.hash(seed, i, spots.size(), SALT), i + 1);
            int[] tmp = spots.get(i);
            spots.set(i, spots.get(j));
            spots.set(j, tmp);
        }
        char chosen = options.get(0).to();
        char rest = options.size() >= 2 ? options.get(1).to() : target;
        int limit = Math.min(count, spots.size());
        for (int i = 0; i < spots.size(); i++) {
            int[] p = spots.get(i);
            grids.get(p[0])[p[1]][p[2]] = (i < limit) ? chosen : rest;
        }
    }

    private static char pickOption(List<Option> options, int pick) {
        int cursor = 0;
        for (Option o : options) {
            cursor += o.weight();
            if (pick < cursor) return o.to();
        }
        return options.get(options.size() - 1).to();
    }

    private static List<Orientation> fittingOrientations(SetPiece piece, int boxW, int boxL) {
        int[] rots = piece.allowRotate() ? new int[]{0, 90, 180, 270} : new int[]{0};
        boolean[] mirrors = piece.allowMirror() ? new boolean[]{false, true} : new boolean[]{false};
        List<Orientation> out = new ArrayList<>();
        for (int r : rots) {
            int w = (r == 90 || r == 270) ? piece.length() : piece.width();
            int l = (r == 90 || r == 270) ? piece.width() : piece.length();
            if (w <= boxW && l <= boxL) {
                for (boolean m : mirrors) out.add(new Orientation(r, m));
            }
        }
        return out;
    }

    private record Orientation(int rotation, boolean mirrored) {}
    private record Candidate(SetPiece piece, List<Orientation> orientations) {}
}
