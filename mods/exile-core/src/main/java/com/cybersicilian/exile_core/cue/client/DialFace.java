package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Cue.Gauge;
import com.cybersicilian.exile_core.hud.client.Bezel;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** Crown-style pixel dials. Each cell belongs to exactly one surface, even on an oblique machine plate. */
public final class DialFace {
    private DialFace() {}

    // Seven-pixel silhouettes. Cream, material colour and shadow stay readable against the dark centre.
    public enum Mark {
        HAMMER("..##...", ".####..", "..####.", "...#.##", "..##..+", ".##....", "+#....."),
        FIRE("...#...", "...##..", ".#.##..", ".#####+", "##+#+##", ".#+++#+", "..+++.."),
        BUCKET("..###..", ".#...#.", "#######", "#.....#", ".#+++#.", ".#+++#.", ".#####."),
        THERMOMETER("..##...", "..##.#.", "..#+...", "..#+.#.", ".#++#..", ".#++#..", "..##..."),
        DROP("...#...", "..##+..", "..##+..", ".####+.", ".#+##+.", ".+##++.", "..+++.."),
        CRACK("####.##", "###.##+", "##.###+", "####.#+", ".##.#+.", "..#.+..", "...+..."),
        HEART(".##.##.", "#######", "#######", "+#####+", ".+###+.", "..+#+..", "...+..."),
        SAND("#######", ".#+++#.", "..#+#..", "...#...", "..#.#..", ".#+++#.", "#######"),
        ROSE("...+...", "...+...", "..+++..", "+++.+++", "..+++..", "...+...", "...+..."),
        ITEM(); // the caller draws the actual stack or moving hands

        private final String[] rows;
        Mark(String... rows) { this.rows = rows; }
    }

    /** Glance and tell packets carry the gauge's tint. Keep the wire format and resolve it here. */
    private static final Gauge[] GAUGES = Gauge.values();

    public static Mark mark(int tint) {
        for (Gauge gauge : GAUGES) {
            if (gauge.tint == tint) return switch (gauge) {
                case PROGRESS -> Mark.HAMMER;
                case HEAT -> Mark.THERMOMETER;
                case FILL -> Mark.BUCKET;
                case FUEL -> Mark.FIRE;
                case WATER -> Mark.DROP;
                case WEAR -> Mark.CRACK;
                case LIFE -> Mark.HEART;
                case TIME -> Mark.SAND;
            };
        }
        return Mark.HAMMER;
    }

    private static final int HALF = 11, SIZE = 2 * HALF + 1;
    // At least two track pixels per stop. A normal treatment advances one stop per tick.
    private static final int STEPS = 40;
    private static final int EDGE = DuskArt.opaque(Dusk.EDGE), RIM = DuskArt.opaque(Dusk.GILT);
    private static final int LIGHT = DuskArt.opaque(Dusk.GILT_HI), INK = DuskArt.opaque(Dusk.TEXT);
    private static final int PANEL = DuskArt.opaque(Dusk.PANEL);
    private static final int[] FACE = layout();

    /** Negative entries are opaque colours, positive entries are positions around the track. */
    private static int[] layout() {
        int[] cells = new int[SIZE * SIZE];
        int i = 0;
        for (int y = -HALF; y <= HALF; y++) {
            for (int x = -HALF; x <= HALF; x++) {
                int a = Math.abs(x), b = Math.abs(y), r = Math.max(a, b), s = a + b;
                int colour = 0;
                if (r <= 10 && s <= 15) colour = EDGE;
                if (r <= 9 && s <= 14) colour = RIM;
                if (r <= 8 && s <= 12) colour = EDGE;
                if (r <= 7 && s <= 10 && (r > 4 || s > 7)) {
                    double turn = Math.atan2(x, -y) / (2 * Math.PI);
                    colour = 1 + Math.floorMod((int) Math.round(turn * STEPS), STEPS);
                }
                if (r <= 4 && s <= 7) colour = PANEL;
                // Four gilt points at the cardinal marks.
                int d = Math.abs(r - 9) + Math.min(a, b);
                if (d <= 2) colour = d == 0 ? LIGHT : d == 1 ? RIM : EDGE;
                cells[i++] = colour;
            }
        }
        return cells;
    }

    public static void draw(VertexConsumer v, Matrix4f m, float radius, int tint, float share, boolean gui, Mark mark) {
        paint(v, m, radius, tint, Math.round(Math.clamp(share, 0f, 1f) * STEPS), gui, mark, 0);
    }

    /** An instrument on a plate or in a lesson. Use the same steps, pointer and inset item as the world dial. */
    public static void icon(GuiGraphics g, int x, int y, int size, int tint, float share, ItemStack item) {
        float radius = size / 2f;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + radius, y + radius, 0);
        draw(g.bufferSource().getBuffer(RenderType.gui()), pose.last().pose(), radius, tint, share, true,
                item.isEmpty() ? mark(tint) : Mark.ITEM);
        pose.popPose();
        g.flush();
        if (item.isEmpty()) return;
        pose.pushPose();
        pose.translate(x + radius / 2f, y + radius / 2f, 10);
        pose.scale(radius / 16f, radius / 16f, 1f);
        g.renderFakeItem(item, 0, 0);
        pose.popPose();
    }

    /** Compass and watch have fixed divisions and live hands instead of a progress sweep. */
    public static void instrument(VertexConsumer v, Matrix4f m, boolean watch, boolean working) {
        Mark mark = watch ? (working ? Mark.ITEM : Mark.SAND) : Mark.ROSE;
        paint(v, m, 10, DuskArt.opaque(Dusk.GILT_DIM), 0, true, mark, watch ? 12 : 8);
    }

    private static boolean division(int step, int divisions) {
        int nearest = Math.round((float) step * divisions / STEPS);
        return step == Math.round((float) nearest * STEPS / divisions);
    }

    private static void paint(VertexConsumer v, Matrix4f m, float radius, int tint, int end, boolean gui, Mark mark, int divisions) {
        float unit = radius * 2 / SIZE;
        int track = Bezel.mix(tint, Dusk.EDGE, 0.72f);
        int accent = Bezel.mix(tint, Dusk.TEXT, 0.25f);
        for (int y = 0; y < SIZE; y++) {
            int last = 0, start = 0;
            for (int x = 0; x <= SIZE; x++) {
                int c = x == SIZE ? 0 : FACE[y * SIZE + x];
                if (c > 0) {
                    int step = c - 1;
                    if (divisions != 0) c = division(step, divisions) ? RIM : track;
                    else c = step == end % STEPS ? LIGHT : step < end ? tint : track;
                } else if (mark != Mark.ITEM && x >= 8 && x <= 14 && y >= 8 && y <= 14) {
                    c = switch (mark.rows[y - 8].charAt(x - 8)) {
                        case '#' -> INK;
                        case '+' -> accent;
                        default -> PANEL;
                    };
                }
                if (c == last) continue;
                if (last != 0) {
                    float left = start * unit - radius, right = x * unit - radius;
                    float top = (gui ? y : SIZE - 1 - y) * unit - radius;
                    float bottom = top + unit;
                    v.addVertex(m, left, top, 0).setColor(last);
                    v.addVertex(m, left, bottom, 0).setColor(last);
                    v.addVertex(m, right, bottom, 0).setColor(last);
                    v.addVertex(m, right, top, 0).setColor(last);
                }
                last = c;
                start = x;
            }
        }
    }
}
