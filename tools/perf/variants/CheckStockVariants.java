import com.cybersicilian.exile_legends.emporium.Oddments;
import com.cybersicilian.exile_legends.emporium.OldOddments;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/** Compare the whole inventory, the generated lots and the random stream after each visit. */
public final class CheckStockVariants {
    private static final Gson GSON = new Gson();
    private static final ThreadMXBean THREAD = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static volatile Object sink;

    @SuppressWarnings("unchecked")
    private static <T> List<T> stock(Class<?> owner, List<T> ledger, List<String> exclusions) throws Exception {
        var method = owner.getDeclaredMethod("stock", List.class, List.class);
        method.setAccessible(true);
        return (List<T>) method.invoke(null, ledger, exclusions);
    }

    private static long allocated(Runnable roll) {
        long start = THREAD.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 100; i++) roll.run();
        return (THREAD.getCurrentThreadAllocatedBytes() - start) / 100;
    }

    private static void compare(List<Oddments.PoolItem> ledger, List<String> skip, boolean linked) throws Exception {
        var baseline = ledger.stream().map(p -> new OldOddments.PoolItem(p.id(), p.act())).toList();
        var before = linked ? new LinkedList<>(baseline) : stock(OldOddments.class, baseline, skip);
        var after = linked ? new LinkedList<>(ledger) : stock(Oddments.class, ledger, skip);
        assert before.size() == after.size();
        for (int i = 0; i < before.size(); i++) {
            assert before.get(i).id().equals(after.get(i).id()) && before.get(i).act() == after.get(i).act();
        }
        var varied = new Oddments.Tables(12, .87, .83, .9, 1, 17, List.of("a", "b", "c"),
                List.of("{item} {owner} {num}"), List.of("d", "e"), List.of("f", "g"),
                List.of("{place} {num}"), List.of(1, 3, 7), .75, 4, List.of("h", "i"));
        int draws = 0;
        for (var current : List.of(Oddments.Tables.EMPTY, varied)) {
            var old = GSON.fromJson(GSON.toJson(current), OldOddments.Tables.class);
            for (int act = -2; act <= 12; act++) {
                for (int seed = 0; seed < 32; seed++) {
                    Random first = new Random(seed * 65537L), second = new Random(seed * 65537L);
                    var expected = OldOddments.roll(first, before, old, act);
                    var actual = Oddments.roll(second, after, current, act);
                    assert expected.toString().equals(actual.toString()) : act + "/" + seed;
                    assert first.nextLong() == second.nextLong();
                    draws++;
                }
            }
        }
        long original = new CheckVariantTables.Graph().measure(before);
        long changed = new CheckVariantTables.Graph().measure(after);
        long oldRoll = 0, newRoll = 0;
        for (int i = 0; i <= 10; i++) {
            int act = i;
            oldRoll += allocated(() -> sink = OldOddments.roll(new Random(71), before, OldOddments.Tables.EMPTY, act));
            newRoll += allocated(() -> sink = Oddments.roll(new Random(71), after, Oddments.Tables.EMPTY, act));
        }
        oldRoll /= 11;
        newRoll /= 11;
        System.out.printf("stock ids=%d rolls=%d bytes=%d -> %d allocated/roll=%d -> %d%n",
                before.size(), draws, original, changed, oldRoll, newRoll);
        if (before.size() > 1000) assert changed < original && newRoll < oldRoll;
    }

    public static void main(String[] args) throws Exception {
        for (String file : args) {
            JsonObject data = JsonParser.parseString(Files.readString(Path.of(file))).getAsJsonObject();
            var ledger = new ArrayList<Oddments.PoolItem>();
            data.getAsJsonObject("exile_legends:pool").entrySet().forEach(e ->
                    ledger.add(new Oddments.PoolItem(e.getKey(), e.getValue().getAsInt())));
            var skip = data.getAsJsonObject("exile_legends:oddments").getAsJsonArray("exclude");
            compare(ledger, List.of(GSON.fromJson(skip, String[].class)), false);
        }
        var repeated = List.of(new Oddments.PoolItem("x:a", 0), new Oddments.PoolItem("x:a", 1),
                new Oddments.PoolItem("x:b", 1), new Oddments.PoolItem("x:c", 3));
        compare(repeated, List.of("x:*"), false);
        compare(repeated, List.of("x:b"), false);
        compare(repeated, List.of(), false);
        compare(repeated, List.of(), true);
    }
}
