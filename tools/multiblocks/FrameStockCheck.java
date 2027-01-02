import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile.rules.multiblock.*;
import com.cybersicilian.exile.rules.multiblock.form.*;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Offline exercise of the real matcher and form layout. No registry, game or world is started. */
public final class FrameStockCheck {
    record Cell(int x, int y, int z) {
        Cell around(Cell c, int rotation) {
            int a = x - c.x, b = y - c.y, d = z - c.z;
            return switch (rotation) {
                case 0 -> new Cell(a, b, d);
                case 1 -> new Cell(-d, b, a);
                case 2 -> new Cell(-a, b, -d);
                default -> new Cell(d, b, -a);
            };
        }
    }
    private static final Cell HOME = new Cell(0, 0, 0);
    private static int turns, strikes, gaps, sockets, addons;

    private static void verify(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static List<BlockMatcher> alternatives(JsonElement v) {
        if (v.isJsonPrimitive()) return List.of(BlockMatcher.parse(v.getAsString()));
        var out = new ArrayList<BlockMatcher>();
        v.getAsJsonArray().forEach(a -> out.add(BlockMatcher.parse(a.getAsString())));
        return out;
    }

    private static Set<Character> names(JsonObject data, String key) {
        var out = new HashSet<Character>();
        if (data.has(key)) data.getAsJsonArray(key).forEach(c -> out.add(c.getAsString().charAt(0)));
        return out;
    }

    private static FormSpec spec(JsonObject form) {
        var parts = new HashMap<Character, String>();
        form.getAsJsonObject("parts").entrySet().forEach(e -> parts.put(e.getKey().charAt(0), e.getValue().getAsString()));
        return new FormSpec(form.has("tool") ? form.get("tool").getAsString() : null,
                form.has("model") ? form.get("model").getAsString() : null,
                parts, form.has("group") ? form.get("group").getAsString() : null, names(form, "keep"));
    }

    private static void check(String name, JsonObject data, Set<String> stock) {
        var layers = new ArrayList<List<String>>();
        Map<Cell, Character> drawing = new HashMap<>();
        for (var y : data.getAsJsonArray("layers")) {
            var rows = new ArrayList<String>();
            for (var z : y.getAsJsonArray()) {
                var row = z.getAsString();
                for (int x = 0; x < row.length(); x++)
                    if (row.charAt(x) != ' ') drawing.put(new Cell(x, layers.size(), rows.size()), row.charAt(x));
                rows.add(row);
            }
            layers.add(rows);
        }
        var keys = new HashMap<Character, List<BlockMatcher>>();
        data.getAsJsonObject("keys").entrySet().forEach(e -> keys.put(e.getKey().charAt(0), alternatives(e.getValue())));
        var kinds = new ArrayList<AddonKind>();
        if (data.has("addons")) for (var e : data.getAsJsonObject("addons").entrySet()) {
            var d = e.getValue().getAsJsonObject();
            kinds.add(new AddonKind(e.getKey(), alternatives(d.get("blocks")),
                    d.has("max") ? d.get("max").getAsInt() : Integer.MAX_VALUE));
        }
        char ctl = data.has("controller") ? data.get("controller").getAsString().charAt(0) : 'C';
        var p = new MultiblockPattern(layers, ctl, keys, names(data, "addon_slots"), kinds);
        Cell origin = drawing.entrySet().stream().filter(e -> e.getValue() == ctl).findFirst().orElseThrow().getKey();
        for (int r = 0; r < 4; r++) {
            var world = new HashMap<Cell, BlockInfo>();
            var blocks = new HashMap<Cell, Character>();
            for (var e : drawing.entrySet()) {
                var at = e.getKey().around(origin, r);
                blocks.put(at, e.getValue());
                if (!keys.containsKey(e.getValue())) continue;
                var match = keys.get(e.getValue()).getFirst();
                verify(match.kind() != BlockMatcher.Kind.TAG, name + " needs a default block for " + e.getValue());
                if (match.kind() == BlockMatcher.Kind.EXACT) world.put(at, BlockInfo.of(match.value()));
            }
            BlockLookup lookup = (x,y,z) -> world.getOrDefault(new Cell(x,y,z), BlockInfo.AIR);
            var fit = p.match(lookup, r);
            verify(fit.isPresent() && fit.get().rotation() == r, name + " failed at turn " + r);
            turns++;
            if (!data.has("form")) {
                for (AddonKind kind : kinds) {
                    var pos = blocks.entrySet().stream().filter(e -> p.addonSlots().contains(e.getValue()))
                            .findFirst().orElseThrow().getKey();
                    var was = world.put(pos, BlockInfo.of(kind.matchers().getFirst().value()));
                    verify(p.match(lookup,r).orElseThrow().addon(kind.name()) == 1, name + " lost " + kind.name());
                    world.put(pos, was);
                    addons++;
                }
                continue;
            }
            var spec = spec(data.getAsJsonObject("form"));
            var layout = new FormLayout(p, r, spec);
            verify(spec.tool().equals(FormSpec.DEFAULT_TOOL), name + " has a different hammer requirement");
            verify(layout.cells().size() + layout.kept().size() + layout.interior().size() == drawing.size(), name);
            for (var part : layout.cells()) {
                var at = new Cell(part.dx(),part.dy(),part.dz());
                verify(blocks.get(at) == part.key(), name + " wrong cell " + at);
                verify(world.containsKey(at), name + " would replace air at " + at);
            }
            verify(FormSearch.missing(p, lookup, r).isEmpty(), name + " rejected its complete default");
            var picked = world.get(HOME);
            verify(picked != null, name + " has no strike block");
            // Exercise every size at its controller, including full-scale Works.
            verify(FormSearch.strike(p, lookup).orElseThrow() instanceof FormSearch.Found, name + " strike");
            strikes++;
            var missing = layout.cells().stream().filter(c -> c.key() != ctl).findFirst().orElseThrow();
            var spot = new Cell(missing.dx(), missing.dy(), missing.dz());
            var piece = world.remove(spot);
            var holes = FormSearch.missing(p, lookup, r);
            verify(holes.size() == 1 && holes.getFirst().key() == missing.key(), name + " did not show gap");
            world.put(spot, piece);
            gaps++;
            if (stock.contains(picked.id())) {
                world.put(HOME, BlockInfo.of("minecraft:gravel"));
                verify(FormSearch.missing(p, lookup, r).size() == 1, name + " accepts a substitute");
                verify(FormSearch.strike(p, lookup).filter(FormSearch.Found.class::isInstance).isEmpty(), name);
                world.put(HOME, picked);
                verify(FormSearch.missing(p, lookup, r).isEmpty(), name + " failed recovery");
                sockets++;
            }
        }
    }

    /** The first riddle needs a bare blade for the stump and a pick for the bed.
     * Count real hits. A bit of stock already chipped away costs no durability.
     */
    private static int shape(Path dir, String part) throws Exception {
        var doc = JsonParser.parseString(Files.readString(dir.resolve(part + ".json"))).getAsJsonObject();
        List<String> rows = new ArrayList<>();
        doc.getAsJsonArray("pattern").forEach(row -> rows.add(row.getAsString()));
        long target = KnapGrid.parse(rows), work = KnapGrid.FULL;
        int strikes = 0;
        for (int row = 0; row < KnapGrid.SIZE; row++) {
            for (int col = 0; col < KnapGrid.SIZE; col++) {
                if (KnapGrid.has(target, col, row)) continue;
                var cut = KnapGrid.strike(work, target, col, row);
                strikes++;
                work = cut.chips();
                verify(cut.outcome() == (work == target ? KnapGrid.Outcome.DONE : KnapGrid.Outcome.CHIPPED), part);
                verify(KnapGrid.strike(work, target, col, row).outcome() == KnapGrid.Outcome.EMPTY, part);
            }
        }
        verify(work == target && KnapGrid.done(work, target) && KnapGrid.nicks(work, target) == 0, part);
        long damaged = KnapGrid.FULL;
        for (int i = 0, n = 0; i < 64; i++) {
            if (!KnapGrid.has(target, i % 8, i / 8)) continue;
            var cut = KnapGrid.strike(damaged, target, i % 8, i / 8);
            damaged = cut.chips();
            if (++n == 2) verify(KnapGrid.cracked(damaged, target), "missing crack");
            if (n == 3) {
                verify(cut.outcome() == KnapGrid.Outcome.RUINED, "third nick");
                break;
            }
        }
        return strikes;
    }

    private static void firstTools(Path dir) throws Exception {
        int blade = shape(dir, "knife_blade"), head = shape(dir, "pick_head");
        var stone = JsonParser.parseString(Files.readString(dir.resolve("stones/stone.json"))).getAsJsonObject();
        int uses = stone.get("hammer_uses").getAsInt();
        int stones = Math.ceilDiv(blade + head, uses);
        verify(blade == 50 && head == 48 && uses == 48 && stones == 3, "update the riddle start directions");
        System.out.printf("First tools: %d + %d blows, %d loose stones at %d blows each%n", blade, head, stones, uses);
    }

    public static void main(String[] args) throws Exception {
        firstTools(Path.of(args[1]));
        var stock = new HashSet<String>();
        JsonParser.parseString(Files.readString(Path.of(args[0]))).getAsJsonObject().entrySet()
                .forEach(e -> stock.add("exile_core:" + e.getValue().getAsJsonObject().get("id").getAsString()));
        for (int i = 2; i < args.length; i++) {
            Path path = Path.of(args[i]);
            check(path.getFileName().toString(), JsonParser.parseString(Files.readString(path)).getAsJsonObject(), stock);
        }
        verify(!stock.isEmpty() && sockets >= 4 * stock.size(), "missing working parts");
        System.out.printf("%d layouts, %d rotations, %d strikes, %d gaps, %d wrong parts, %d addons%n",
                args.length - 2, turns, strikes, gaps, sockets, addons);
    }
}
