package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.*;

import java.util.ArrayList;
import net.minecraft.network.chat.Component;

/** Eleven-pixel journal stamps. # is the ink outline, + is the coloured detail. */
enum BlueprintInk {
    STOCK("stock", "stock_tip", ".........../##..#######/++..+++++++/.........../##..#######/++..+++++++/.........../##..#######/++..+++++++/.........../..........."),
    GRID("grid", "grid_tip", "###.###.###/#+#.#+#.#+#/###.###.###/.........../###.###.###/#+#.#+#.#+#/###.###.###/.........../###.###.###/#+#.#+#.#+#/###.###.###"),
    ISO("isometric", "iso_tip", "....###..../..##+++##../##+++++++##/#.##+++##+#/#...###+++#/#....#++++#/#....#++++#/#....#++++#/##...#+++##/..##.#++##./....###...."),
    FOLDER("organize", "organize_tip", ".........../.####....../#++++#####./#+++++++++#/#.#########/#.#+++++++#/##+++++++#+/#++++++++#./##########./.........../..........."),
    CAPTURE("capture", "capture_tip", "###.....###/#.........#/#..#####..#/..#+++++#../..#+++++#../..#+++++#../..#+++++#../..#+++++#../#..#####..#/#.........#/###.....###"),
    BENCH("new", "draft_tip", ".........../...#...#.../..##...##../...#...#.../###########/#+++++++++#/###########/.##.....##./.##.....##./.##.....##./..........."),
    PASTE("paste", "paste_tip", "...#####.../.###...###./.#.#####.#./.#.......#./.#...+...#./.#...+...#./.#.+++++.#./.#..+++..#./.#...+...#./.#.......#./.#########."),
    EXPORT("export", "export_tip", "#######..../#.....#..../#.++++#.###/#.....#...#/#.++++#...#/#.....#...#/#.++++#...#/#.....#...#/#######...#/....#.....#/....#######"),
    EDIT("edit", "draft_tip", "........##./.......#++#/......#+++#/.....#+++#./....#+++#../...#+++#.../..#+++#..../.#+++#...../.###......./#.#......../##........."),
    SHARE("share", "share_tip", "........###/........#+#/......#####/....##...../####......./#+#......../####......./....##...../......#####/........#+#/........###"),
    HOLOGRAM("project", "aim", "....###..../..##...##../##.......##/#.##...##.#/#...###...#/#....#....#/.+...#...+./..++.+.++../....+++..../.........../.#########."),
    DRONES("build", "build_tip", "####...####/.##.....##./..#.....#../..#######../.#+++++++#./.#.#+++#.#./.#+++++++#./..#######../...#...#.../..#.....#../.##.....##."),
    PIN("send", "send_tip", "...#####.../..#+++++#../..#++#++#../..#+++++#../...#+++#.../....#+#..../.....#...../.........../..###.###../.#.......#./..#######.."),
    YARD("yard", "yard_tip", ".........../....###..../....#+#..../....###..../.....#...../.#########./.#...#...#./###.###.###/#+#.#+#.#+#/###.###.###/..........."),
    MIRROR("mirrored", "mirror", ".....#...../....+#+..../...#+#+#.../..#.+#+.#../.#..+#+..#./#...+#+...#/#...+#+...#/#...+#+...#/####+#+####/.....#...../.....#.....");

    final String title, tip;
    private final String[] rows;

    BlueprintInk(String title, String tip, String pixels) {
        this.title = title;
        this.tip = tip;
        rows = pixels.split("/");
    }

    void draw(LedgerCtx c, int x, int y, int color, int accent) {
        for (int j = 0; j < rows.length; j++) {
            String row = rows[j];
            for (int i = 0; i < row.length(); i++) {
                char ch = row.charAt(i);
                if (ch != '.') c.g().fill(x + i, y + j, x + i + 1, y + j + 1, ch == '#' ? color : accent);
            }
        }
    }

    @SuppressWarnings("deprecation") // Batch all pixels in a stamp into a single draw.
    void button(LedgerCtx c, int x, int y, int width, boolean selected, Runnable click) {
        boolean hover = c.mouseX() >= x && c.mouseX() < x + width && c.mouseY() >= y && c.mouseY() < y + 15;
        c.g().fill(x, y, x + width, y + 15, selected ? BRASS_DARK : hover && click != null ? PAPER_EDGE : PAPER_SHADE);
        LedgerInk.outline(c.g(), x, y, width, 15, click == null ? PAPER_EDGE : BRASS_DARK);
        int ink = selected ? PAPER : click == null ? FADED : INK;
        int accent = selected || click == null ? PAPER_EDGE : this == HOLOGRAM || this == ISO ? RESONANT : BRASS;
        c.g().drawManaged(() -> draw(c, x + (width - 11) / 2, y + 2, ink, accent));
        var lines = new ArrayList<Component>();
        if (this == YARD && selected) {
            lines.add(tr("frames.yard_return"));
        } else lines.add(tr("frames." + title));
        if (this == CAPTURE || this == DRONES || this == HOLOGRAM) {
            String key = this == CAPTURE ? "capture_keys" : this == DRONES ? "confirm" : "pin";
            lines.add(tr("frames." + key, LedgerClient.OPEN.getTranslatedKeyMessage()));
        }
        lines.add(tr("frames." + tip));
        c.hot().add(x, y, width, 15, click, lines);
    }
}
