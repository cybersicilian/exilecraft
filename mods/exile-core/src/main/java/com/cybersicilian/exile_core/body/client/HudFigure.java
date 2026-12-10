package com.cybersicilian.exile_core.body.client;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * The HUD's limb figure in the player's species' shape (#1759): {@code hud_figures.json}, written by
 * {@code tools/gui/body_plates.py} from the same drawing as the Ledger's Body plate, gives each species a 16 x 27 grid
 * whose pixels each show one {@link BodyPart} (or nothing). Each part keeps its box (the pixels' bounds) for the marks
 * drawn across it: bandage, splint, break, the downed vial. A species with no figure, or a missing table, draws the
 * Human's, and failing that the plain boxes the figure had before.
 */
public final class HudFigure {
    public static final int W = 16, H = 27;
    /** A pixel no part covers. */
    public static final int NONE = -1;
    private static final ResourceLocation TABLE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "hud_figures.json");
    private static final String PLAIN = "human";
    /** x, y, width, height of each part, in {@link BodyPart} order (seen from behind): the figure before #1759. */
    private static final int[][] BOXES = {{5, 0, 6, 6}, {5, 7, 6, 9}, {1, 7, 3, 9}, {12, 7, 3, 9}, {5, 17, 3, 10}, {8, 17, 3, 10}};
    private static final HudFigure BOXED = boxed();
    private static Map<String, HudFigure> figures = Map.of();

    /** Part index by pixel, row after row. */
    private final int[] parts;
    /** x, y, width, height of each part's pixels, in {@link BodyPart} order. */
    private final int[][] boxes;

    private HudFigure(int[] parts) {
        this.parts = parts;
        int n = BodyPart.values().length;
        int[] x0 = new int[n], y0 = new int[n], x1 = new int[n], y1 = new int[n];
        Arrays.fill(x0, W);
        Arrays.fill(y0, H);
        Arrays.fill(x1, -1);
        Arrays.fill(y1, -1);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = parts[y * W + x];
                if (p == NONE) continue;
                x0[p] = Math.min(x0[p], x);
                y0[p] = Math.min(y0[p], y);
                x1[p] = Math.max(x1[p], x);
                y1[p] = Math.max(y1[p], y);
            }
        }
        boxes = new int[n][];
        for (int p = 0; p < n; p++) {
            boxes[p] = x1[p] < 0 ? new int[] {0, 0, 0, 0} : new int[] {x0[p], y0[p], x1[p] - x0[p] + 1, y1[p] - y0[p] + 1};
        }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) HudFigure::load));
    }

    /** The figure of the player's species. */
    public static HudFigure of(Player player) { return of(player.getData(Characters.DATA).species()); }

    /** A species' figure; the Human's for one that has none. */
    public static HudFigure of(String species) {
        HudFigure f = figures.get(species);
        if (f == null) f = figures.get(PLAIN);
        return f != null ? f : BOXED;
    }

    /** The part a pixel shows, or {@link #NONE}; outside the figure, none. */
    public int part(int x, int y) { return x < 0 || y < 0 || x >= W || y >= H ? NONE : parts[y * W + x]; }

    /** x, y, width, height of a part's pixels (width 0 when the figure has none of it). */
    public int[] box(int part) { return boxes[part]; }

    private static HudFigure boxed() {
        int[] parts = new int[W * H];
        Arrays.fill(parts, NONE);
        for (int p = 0; p < BOXES.length; p++) {
            int[] b = BOXES[p];
            for (int y = b[1]; y < b[1] + b[3]; y++) for (int x = b[0]; x < b[0] + b[2]; x++) parts[y * W + x] = p;
        }
        return new HudFigure(parts);
    }

    private static void load(ResourceManager rm) {
        Map<String, HudFigure> read = new HashMap<>();
        rm.getResource(TABLE).ifPresent(res -> {
            try (Reader r = res.openAsReader()) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                for (String species : root.keySet()) read.put(species, parse(root.getAsJsonArray(species)));
            } catch (Exception ex) {   // a broken table costs the species' shapes, not the figure
                ExileCore.LOGGER.warn("Could not read {}: {}", TABLE, ex.getMessage());
            }
        });
        figures = read;
    }

    private static HudFigure parse(JsonArray rows) {
        int[] parts = new int[W * H];
        Arrays.fill(parts, NONE);
        int count = BodyPart.values().length;
        for (int y = 0; y < Math.min(H, rows.size()); y++) {
            String line = rows.get(y).getAsString();
            for (int x = 0; x < Math.min(W, line.length()); x++) {
                int p = Character.digit(line.charAt(x), 10);
                if (p >= 0 && p < count) parts[y * W + x] = p;
            }
        }
        return new HudFigure(parts);
    }
}
